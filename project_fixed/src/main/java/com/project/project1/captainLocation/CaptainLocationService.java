package com.project.project1.captainLocation;

import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationResults;
import org.springframework.data.mongodb.core.aggregation.GeoNearOperation;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;

import com.project.project1.BookRideSendNotification.BookRideEntity;
import com.project.project1.BookRideSendNotification.BookRideRepository;
import com.project.project1.BookRideSendNotification.BookRideService;
import com.project.project1.BookRideSendNotification.DistanceCalculator;
import com.project.project1.captain.Captain;
import com.project.project1.captain.CaptainRepository;
import com.project.project1.document.DocumentServies;
import com.project.project1.rider.RiderEntity;
import com.project.project1.rider.RiderService;
import com.project.project1.rideTracking.RideTrackingService;

@Service
public class CaptainLocationService {

    private static final double DEFAULT_RADIUS_KM = 2.0;
    private static final long STALENESS_CUTOFF_MS = 5 * 60 * 1000;
    private static final long AUTO_OFFLINE_THRESHOLD_MS = 2 * 60 * 1000;

    private static final long CAPTAIN_CACHE_TTL_MS = 30 * 60 * 1000;
    private static final long DOC_CACHE_TTL_MS = 60 * 60 * 1000;
    private static final long ACTIVE_RIDES_CACHE_TTL_MS = 10 * 1000;

    private final Map<String, CaptainMeta> captainCache = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String, DocMeta> docCache = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String, Set<String>> activeRidesCache = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String, Long> activeRidesCacheTime = new java.util.concurrent.ConcurrentHashMap<>();

    private static class CaptainMeta {
        String username, phone, rideType;
        double averageRating;
        int completedRides;
        long cachedAt;
    }

    private static class DocMeta {
        boolean approved;
        long cachedAt;
    }

    @Autowired
    private CaptainLocationRepository captainLocationRepository;
    @Autowired
    private BookRideRepository bookRideRepository;
    @Autowired
    private BookRideService bookRideService;
    @Autowired
    private CaptainRepository captainRepository;
    @Autowired
    private RiderService riderService;
    @Autowired
    private RideTrackingService rideTrackingService;
    @Autowired
    private DocumentServies documentServies;
    @Autowired
    private CaptainStatusBroadcastService captainStatusBroadcastService;
    @Autowired
    private MongoTemplate mongoTemplate;

    @jakarta.annotation.PostConstruct
    public void initIndexes() {
        try {
            mongoTemplate.indexOps("captain_locations")
                    .ensureIndex(new org.springframework.data.mongodb.core.index.GeospatialIndex("location")
                            .typed(org.springframework.data.mongodb.core.index.GeoSpatialIndexType.GEO_2DSPHERE));
            System.out.println(
                    "[CaptainLocationService] Successfully ensured 2dsphere index on captain_locations.location");
        } catch (Exception e) {
            System.err.println(
                    "[CaptainLocationService] Could not create 2dsphere index automatically: " + e.getMessage());
        }
    }

    private static final long LIVE_THRESHOLD_MS = 10 * 1000;   // 30 sec ke andar location aayi = "live"
    private volatile String lastOnlineSignature = null;

    public Map<String, Object> getAllOnlineCaptains(String rideType) {
        return buildOnlineCaptains(rideType, false);
    }

    private Map<String, Object> buildOnlineCaptains(String rideType, boolean forLivePush) {
        long now = System.currentTimeMillis();
        Query query = new Query(Criteria.where("status").is("ONLINE")
                .and("isAvailable").is(true)
                .and("isDocumentApproved").is(true)
                .and("lastUpdated").gt(now - STALENESS_CUTOFF_MS));
        List<CaptainLocation> online = mongoTemplate.find(query, CaptainLocation.class);

        List<Map<String, Object>> captains = new ArrayList<>();
        int liveCount = 0;
        for (CaptainLocation c : online) {
            if (c.getEmail() == null)
                continue;
            if (!forLivePush && captainRepository.findByUseremail(c.getEmail().trim()).isEmpty())
                continue;
            if (rideType != null && !rideType.isBlank() && !"all".equalsIgnoreCase(rideType)
                    && !rideType.equalsIgnoreCase(c.getRideType()))
                continue;

            long ageMs = now - c.getLastUpdated();
            boolean live = ageMs <= LIVE_THRESHOLD_MS;
            if (live)
                liveCount++;

            Map<String, Object> m = new HashMap<>();
            m.put("email", c.getEmail());
            m.put("username", c.getUsername());
            if (!forLivePush)
                m.put("phone", c.getPhone());          // phone sirf REST me, WebSocket me nahi
            m.put("lat", c.getLat());
            m.put("lng", c.getLng());
            m.put("status", c.getStatus());
            m.put("averageRating", c.getAverageRating());
            m.put("completedRides", c.getCompletedRides());
            m.put("rideType", c.getRideType() != null ? c.getRideType() : "bike");
            m.put("lastUpdated", c.getLastUpdated());
            m.put("lastSeenSecondsAgo", ageMs / 1000);
            m.put("isLive", live);
            captains.add(m);
        }

        Map<String, Object> response = new HashMap<>();
        response.put("captains", captains);
        response.put("count", captains.size());
        response.put("liveCount", liveCount);
        response.put("rideType", rideType != null && !rideType.isBlank() ? rideType : "all");
        response.put("serverTime", now);
        return response;
    }

    @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 3000)
    @SuppressWarnings("unchecked")
    public void pushLiveOnlineCaptains() {
        try {
            Map<String, Object> snapshot = buildOnlineCaptains(null, true);
            List<Map<String, Object>> list = (List<Map<String, Object>>) snapshot.get("captains");

            long maxUpdated = 0;
            for (Map<String, Object> m : list) {
                Object v = m.get("lastUpdated");
                if (v instanceof Long l && l > maxUpdated)
                    maxUpdated = l;
            }
            // kuch badla hai? (captain aaya/gaya, ya kisi ki nayi location aayi) tabhi push karo
            String signature = list.size() + ":" + snapshot.get("liveCount") + ":" + maxUpdated;
            if (signature.equals(lastOnlineSignature))
                return;
            lastOnlineSignature = signature;

            captainStatusBroadcastService.broadcastOnlineCaptains(snapshot);
        } catch (Exception e) {
            System.err.println("[LivePush] Online captains push failed: " + e.getMessage());
        }
    }
        @org.springframework.context.event.EventListener
    public void onOnlineTopicSubscribe(org.springframework.web.socket.messaging.SessionSubscribeEvent event) {
        String dest = org.springframework.messaging.simp.stomp.StompHeaderAccessor
                .wrap(event.getMessage()).getDestination();
        if ("/topic/captains/online".equals(dest)) {
            lastOnlineSignature = null;   // agle tick (3 sec ke andar) poori list dobara push hogi
        }
    }
    

    private CaptainMeta getOrFetchCaptainMeta(String email) {
        CaptainMeta meta = captainCache.get(email);
        if (meta != null && (System.currentTimeMillis() - meta.cachedAt) < CAPTAIN_CACHE_TTL_MS) {
            return meta;
        }
        meta = new CaptainMeta();
        Optional<Captain> captainOpt = captainRepository.findByUseremail(email);
        if (captainOpt.isPresent()) {
            Captain captain = captainOpt.get();
            meta.username = captain.getUserName();
            meta.phone = captain.getPhone_no();
            meta.averageRating = captain.getAverageRating();
            meta.completedRides = captain.getCompletedRides();
            meta.rideType = captain.getRideType() != null ? captain.getRideType() : "bike";
        } else {
            meta.username = email.split("@")[0];
            meta.phone = "";
            meta.rideType = "bike";
        }
        meta.cachedAt = System.currentTimeMillis();
        captainCache.put(email, meta);
        return meta;
    }

    private boolean getOrFetchDocApproval(String email) {
        DocMeta meta = docCache.get(email);
        if (meta != null && (System.currentTimeMillis() - meta.cachedAt) < DOC_CACHE_TTL_MS) {
            return meta.approved;
        }
        meta = new DocMeta();
        Optional<com.project.project1.document.DoucmentUpload> docOpt = documentServies.getLatestByEmail(email);
        if (docOpt.isPresent()) {
            meta.approved = "APPROVED".equalsIgnoreCase(docOpt.get().getVerificationStatus());
        } else {
            meta.approved = false;
        }
        meta.cachedAt = System.currentTimeMillis();
        docCache.put(email, meta);
        return meta.approved;
    }

    public void updateDocumentApprovalStatus(String email, boolean approved) {
        if (email == null) return;
        docCache.remove(email.trim());
        Optional<CaptainLocation> locOpt = captainLocationRepository.findByEmail(email.trim());
        if (locOpt.isPresent()) {
            CaptainLocation loc = locOpt.get();
            loc.setDocumentApproved(approved);
            captainLocationRepository.save(loc);
        }
    }

    private Set<String> getActiveRideIds(String captainEmail) {
        Long lastFetch = activeRidesCacheTime.get(captainEmail);
        if (lastFetch != null && (System.currentTimeMillis() - lastFetch) < ACTIVE_RIDES_CACHE_TTL_MS) {
            return activeRidesCache.getOrDefault(captainEmail, Collections.emptySet());
        }
        List<BookRideEntity> active = bookRideRepository
                .findByCaptainEmailAndStatusIn(captainEmail, List.of("ACCEPTED", "ARRIVED", "TRAVELLING"));
        Set<String> ids = active.stream().map(BookRideEntity::getId).collect(Collectors.toSet());
        activeRidesCache.put(captainEmail, ids);
        activeRidesCacheTime.put(captainEmail, System.currentTimeMillis());
        return ids;
    }

    public Map<String, Object> updateLocationFast(double lat, double lng, String status, String email) {
        CaptainMeta meta = getOrFetchCaptainMeta(email);
        boolean docApproved = getOrFetchDocApproval(email);

        Optional<CaptainLocation> existingOpt = captainLocationRepository.findByEmail(email);
        CaptainLocation location;
        if (existingOpt.isPresent()) {
            location = existingOpt.get();
        } else {
            location = new CaptainLocation();
            location.setEmail(email);
        }
        location.setLat(lat);
        location.setLng(lng);
        location.setLocation(new double[] { lng, lat });
        location.setStatus(status);
        location.setAvailable("ONLINE".equals(status));
        location.setLastUpdated(System.currentTimeMillis());
        location.setUsername(meta.username);
        location.setPhone(meta.phone);
        location.setAverageRating(meta.averageRating);
        location.setCompletedRides(meta.completedRides);
        location.setRideType(meta.rideType);
        location.setDocumentApproved(docApproved);
        captainLocationRepository.save(location);

        try {
            captainStatusBroadcastService.broadcastCaptainLocation(email, lat, lng, meta.username, meta.rideType,
                    meta.averageRating, meta.completedRides, status);
        } catch (Exception ex) {
            System.err.println("Failed to broadcast captain location: " + ex.getMessage());
        }

        try {
            Set<String> rideIds = getActiveRideIds(email);
            for (String rideId : rideIds) {
                rideTrackingService.handleRiderLocation(rideId, lat, lng);
            }
        } catch (Exception ex) {
            System.err.println("Failed to broadcast to active rides: " + ex.getMessage());
        }

        return Map.of("success", true, "message", "Location updated");
    }

    public Map<String, Object> updateLocation(double lat, double lng, String status, String email) {
        Optional<CaptainLocation> existingOpt = captainLocationRepository.findByEmail(email);
        CaptainLocation location;
        if (existingOpt.isPresent()) {
            location = existingOpt.get();
        } else {
            location = new CaptainLocation();
            location.setEmail(email);
        }
        location.setLat(lat);
        location.setLng(lng);
        location.setLocation(new double[] { lng, lat });
        location.setStatus(status);
        location.setAvailable("ONLINE".equals(status));
        location.setLastUpdated(System.currentTimeMillis());
        Optional<Captain> captainOpt = captainRepository.findByUseremail(email);
        if (captainOpt.isPresent()) {
            Captain captain = captainOpt.get();
            location.setUsername(captain.getUserName());
            location.setPhone(captain.getPhone_no());
            location.setAverageRating(captain.getAverageRating());
            location.setCompletedRides(captain.getCompletedRides());
            location.setRideType(captain.getRideType() != null ? captain.getRideType() : "bike");
        }

        // Check if captain's documents are approved
        Optional<com.project.project1.document.DoucmentUpload> docOpt = documentServies.getLatestByEmail(email);
        if (docOpt.isPresent()) {
            String docStatus = docOpt.get().getVerificationStatus();
            location.setDocumentApproved("APPROVED".equalsIgnoreCase(docStatus));
        }

        captainLocationRepository.save(location);

        broadcastToActiveRides(email, lat, lng);

        try {
            captainStatusBroadcastService.broadcastCaptainLocation(email, lat, lng, location.getUsername(),
                    location.getRideType(), location.getAverageRating(), location.getCompletedRides(), status);
        } catch (Exception ex) {
            System.err.println("Failed to broadcast captain location via WebSocket: " + ex.getMessage());
        }

        return Map.of("success", true, "message", "Location updated");
    }

    private void broadcastToActiveRides(String captainEmail, double lat, double lng) {
        try {
            List<BookRideEntity> activeBookings = bookRideRepository
                    .findByCaptainEmailAndStatusIn(captainEmail, List.of("ACCEPTED", "ARRIVED", "TRAVELLING"));
            if (activeBookings != null) {
                for (BookRideEntity booking : activeBookings) {
                    rideTrackingService.handleRiderLocation(booking.getId(), lat, lng);
                }
            }
        } catch (Exception ex) {
            System.err.println("Failed to broadcast captain location: " + ex.getMessage());
        }
    }

    public List<Map<String, Object>> findNearbyCaptains(double lat, double lng, double radiusKm) {
        return findNearbyCaptains(lat, lng, radiusKm, null);
    }

    public List<Map<String, Object>> findNearbyCaptains(double lat, double lng, double radiusKm, String rideType) {
        try {
            return findNearbyCaptainsGeoNear(lat, lng, radiusKm, rideType);
        } catch (Exception e) {
            System.err
                    .println("[CaptainLocation] $geoNear failed, falling back to in-memory filter: " + e.getMessage());
            return findNearbyCaptainsFallback(lat, lng, radiusKm, rideType);
        }
    }

    private List<Map<String, Object>> findNearbyCaptainsGeoNear(double lat, double lng, double radiusKm,
            String rideType) {
        long cutoff = System.currentTimeMillis() - STALENESS_CUTOFF_MS;
        double radiusMeters = radiusKm * 1000;

        org.springframework.data.mongodb.core.query.NearQuery nearQuery = org.springframework.data.mongodb.core.query.NearQuery
                .near(lng, lat)
                .maxDistance(radiusMeters);
        GeoNearOperation geoNear = Aggregation.geoNear(nearQuery, "location");

        org.springframework.data.mongodb.core.aggregation.MatchOperation match = Aggregation.match(
                Criteria.where("status").is("ONLINE")
                        .and("isAvailable").is(true)
                        .and("isDocumentApproved").is(true)
                        .and("lastUpdated").gt(cutoff));

        org.springframework.data.mongodb.core.aggregation.ProjectionOperation project = Aggregation.project()
                .and("email").as("email")
                .and("username").as("username")
                .and("phone").as("phone")
                .and("lat").as("lat")
                .and("lng").as("lng")
                .and("status").as("status")
                .and("averageRating").as("averageRating")
                .and("completedRides").as("completedRides")
                .and("rideType").as("rideType")
                .and("distance.calculated").divide(1000.0).as("distanceKm");

        Aggregation aggregation;
        String normType = normalizeRideType(rideType);
        if (normType != null && !normType.isEmpty() && !"all".equalsIgnoreCase(normType)) {
            if ("car".equalsIgnoreCase(normType) || "mini".equalsIgnoreCase(normType)) {
                // Mini, Sedan, Car teeno types ke captains ko match karega
                aggregation = Aggregation.newAggregation(geoNear, match,
                        Aggregation.match(Criteria.where("rideType").in("mini", "car", "sedan", "suv", "Mini Cab")),
                        project);
            } else {
                aggregation = Aggregation.newAggregation(geoNear, match,
                        Aggregation.match(Criteria.where("rideType").regex("^" + Pattern.quote(normType) + "$", "i")),
                        project);
            }
        } else {
            aggregation = Aggregation.newAggregation(geoNear, match, project);
        }

        AggregationResults<Map> results = mongoTemplate.aggregate(aggregation, "captain_locations", Map.class);
        List<Map<String, Object>> nearbyCaptains = new ArrayList<>();
        for (Map doc : results.getMappedResults()) {
            String cEmail = (String) doc.get("email");
            if (cEmail == null || captainRepository.findByUseremail(cEmail.trim()).isEmpty()) {
                continue;
            }
            Map<String, Object> captainData = new HashMap<>();
            captainData.put("email", doc.get("email"));
            captainData.put("username", doc.get("username"));
            captainData.put("phone", doc.get("phone"));
            captainData.put("lat", doc.get("lat"));
            captainData.put("lng", doc.get("lng"));
            double distanceKm = 0.0;
            if (doc.get("distanceKm") instanceof Number) {
                distanceKm = Math.round(((Number) doc.get("distanceKm")).doubleValue() * 100.0) / 100.0;
            }
            captainData.put("distanceKm", distanceKm);
            captainData.put("status", doc.get("status"));
            captainData.put("averageRating", doc.get("averageRating"));
            captainData.put("completedRides", doc.get("completedRides"));
            captainData.put("rideType", doc.get("rideType") != null ? doc.get("rideType") : "bike");
            nearbyCaptains.add(captainData);
        }
        return nearbyCaptains;
    }

    private List<Map<String, Object>> findNearbyCaptainsFallback(double lat, double lng, double radiusKm,
            String rideType) {
        long cutoff = System.currentTimeMillis() - STALENESS_CUTOFF_MS;
        Query onlineQuery = new Query(Criteria.where("status").is("ONLINE")
                .and("isAvailable").is(true)
                .and("lastUpdated").gt(cutoff));
        List<CaptainLocation> allOnline = mongoTemplate.find(onlineQuery, CaptainLocation.class);

        List<Map<String, Object>> nearbyCaptains = new ArrayList<>();
        for (CaptainLocation captain : allOnline) {
            if (!captain.isDocumentApproved())
                continue;
            if (captain.getEmail() == null || captainRepository.findByUseremail(captain.getEmail().trim()).isEmpty()) {
                continue;
            }
            if (rideType != null && !rideType.isEmpty() && !"all".equalsIgnoreCase(rideType)
                    && !rideType.equalsIgnoreCase(captain.getRideType()))
                continue;
            double distance = DistanceCalculator.calculateDistance(lat, lng, captain.getLat(), captain.getLng());
            if (distance <= radiusKm) {
                Map<String, Object> captainData = new HashMap<>();
                captainData.put("email", captain.getEmail());
                captainData.put("username", captain.getUsername());
                captainData.put("phone", captain.getPhone());
                captainData.put("lat", captain.getLat());
                captainData.put("lng", captain.getLng());
                captainData.put("distanceKm", Math.round(distance * 100.0) / 100.0);
                captainData.put("status", captain.getStatus());
                captainData.put("averageRating", captain.getAverageRating());
                captainData.put("completedRides", captain.getCompletedRides());
                captainData.put("rideType", captain.getRideType() != null ? captain.getRideType() : "bike");
                nearbyCaptains.add(captainData);
            }
        }
        nearbyCaptains.sort((a, b) -> Double.compare((double) a.get("distanceKm"), (double) b.get("distanceKm")));
        return nearbyCaptains;
    }

    public Map<String, Object> getOnlineCaptainsWithMeta(double lat, double lng, double radiusKm) {
        return getOnlineCaptainsWithMeta(lat, lng, radiusKm, null);
    }

    public Map<String, Object> getOnlineCaptainsWithMeta(double lat, double lng, double radiusKm, String rideType) {
        List<Map<String, Object>> captains = findNearbyCaptains(lat, lng, radiusKm, rideType);
        Map<String, Object> response = new HashMap<>();
        response.put("captains", captains);
        response.put("count", captains.size());
        response.put("radiusKm", radiusKm);
        response.put("riderLat", lat);
        response.put("riderLng", lng);
        response.put("rideType", rideType != null ? rideType : "all");
        return response;
    }

    public Map<String, Object> broadcastRideRequest(
            String pickUp, String dropArea, String distance, String offer,
            String rideType, Double pickupLat, Double pickupLng,
            Double dropLat, Double dropLng, String riderEmail) {

        String userName = riderEmail != null ? riderEmail.split("@")[0] : "Guest";
        String mobileNo = "";

        if (riderEmail != null) {
            Optional<RiderEntity> riderOpt = riderService.getUserByEmail(riderEmail);
            if (riderOpt.isPresent()) {
                RiderEntity rider = riderOpt.get();
                userName = rider.getUserName();
            
                Double walletBalance = rider.getWalletBalance();
                if (walletBalance == null)
                    walletBalance = 500.0;
                Double offerAmount;
                try {
                    offerAmount = Double.parseDouble(offer);
                } catch (NumberFormatException e) {
                    return Map.of("success", false, "message", "Invalid offer amount");
                }
            }
        }

        double searchLat = pickupLat != null ? pickupLat : 28.6139;
        double searchLng = pickupLng != null ? pickupLng : 77.2090;

        List<Map<String, Object>> nearbyMaps = findNearbyCaptains(searchLat, searchLng, DEFAULT_RADIUS_KM, rideType);

        if (nearbyMaps.isEmpty()) {
            String vehicleLabel = rideType != null ? rideType.toUpperCase() : "matching";
            return Map.of(
                    "success", false,
                    "message", "No ONLINE " + vehicleLabel + " captains found nearby! Request cannot be sent.",
                    "broadcastCount", 0);
        }

        double computedDistance = 0.0;
        if (pickupLat != null && pickupLng != null && dropLat != null && dropLng != null) {
            try {
                computedDistance = DistanceCalculator.calculateDistance(pickupLat, pickupLng, dropLat, dropLng);
            } catch (Exception ignored) {
            }
        }
        String distanceStr = (computedDistance > 0.0) ? String.valueOf(computedDistance) : distance;

        List<Map<String, Object>> broadcastResults = new ArrayList<>();
        int broadcastCount = 0;

        for (Map<String, Object> captain : nearbyMaps) {
            String captainEmail = (String) captain.get("email");
            String captainName = (String) captain.get("username");
            double distFromRider = captain.get("distanceKm") instanceof Number
                    ? ((Number) captain.get("distanceKm")).doubleValue()
                    : 0.0;

            BookRideEntity entity = new BookRideEntity();
            entity.setUserName(userName);
            entity.setMobileNo(mobileNo);
            entity.setPickup(pickUp);
            entity.setDrop(dropArea);
            entity.setRiderDistance(distanceStr);
            entity.setOffer(offer);
            entity.setCaptainEmail(captainEmail);
            entity.setRiderEmail(riderEmail);
            entity.setStatus("PENDING");
            entity.setSeenByCaptain(false);
            entity.setSeenByRider(true);
            entity.setRideType(rideType);
            entity.setPickupLat(pickupLat != null ? pickupLat : 28.6139);
            entity.setPickupLng(pickupLng != null ? pickupLng : 77.2090);
            entity.setDropLat(dropLat != null ? dropLat : 28.7041);
            entity.setDropLng(dropLng != null ? dropLng : 77.1025);
            entity.setCreatedAt(LocalDateTime.now());
            entity.setUpdatedAt(LocalDateTime.now());
            BookRideEntity saved = bookRideRepository.save(entity);

            Map<String, Object> bookingInfo = new HashMap<>();
            bookingInfo.put("id", saved.getId());
            bookingInfo.put("captainEmail", captainEmail);
            bookingInfo.put("captainName", captainName);
            bookingInfo.put("distanceFromCaptainKm", Math.round(distFromRider * 100.0) / 100.0);
            bookingInfo.put("status", "PENDING");
            broadcastResults.add(bookingInfo);
            broadcastCount++;
        }

        try {
            captainStatusBroadcastService.broadcastNearbyCaptains(searchLat, searchLng, broadcastResults);
        } catch (Exception ex) {
            System.err.println("Failed to broadcast nearby captains via WebSocket: " + ex.getMessage());
        }

        return Map.of(
                "success", true,
                "message", "Ride request broadcasted to " + broadcastCount + " captain(s) within 2km",
                "broadcastCount", broadcastCount,
                "bookings", broadcastResults);
    }

    @org.springframework.scheduling.annotation.Scheduled(fixedRate = 30000)
    public void autoOfflineStaleCaptains() {
        Query onlineQuery = new Query(Criteria.where("status").is("ONLINE"));
        List<CaptainLocation> onlineCaptains = mongoTemplate.find(onlineQuery, CaptainLocation.class);
        long now = System.currentTimeMillis();
        for (CaptainLocation loc : onlineCaptains) {
            Long lastUpdated = loc.getLastUpdated();
            if (lastUpdated == null || (now - lastUpdated) > AUTO_OFFLINE_THRESHOLD_MS) {
                loc.setStatus("OFFLINE");
                loc.setAvailable(false);
                captainLocationRepository.save(loc);
                try {
                    captainStatusBroadcastService.broadcastCaptainStatus(loc.getEmail(), "OFFLINE");
                } catch (Exception ignored) {}
                System.out.println("[Auto-Offline] Marked inactive captain as OFFLINE: " + loc.getEmail());
            }
        }
    }

    public Map<String, Object> setCaptainOffline(String email) {
        Optional<CaptainLocation> existingOpt = captainLocationRepository.findByEmail(email);
        if (existingOpt.isPresent()) {
            CaptainLocation location = existingOpt.get();
            location.setStatus("OFFLINE");
            location.setAvailable(false);
            location.setLastUpdated(System.currentTimeMillis());
            captainLocationRepository.save(location);
            try {
                captainStatusBroadcastService.broadcastCaptainStatus(email, "OFFLINE");
            } catch (Exception ex) {
                System.err.println("Failed to broadcast captain offline status: " + ex.getMessage());
            }
        }
        return Map.of("success", true, "message", "Captain set to offline");
    }

    private String normalizeRideType(String rideType) {
        if (rideType == null || rideType.trim().isEmpty() || "all".equalsIgnoreCase(rideType)) {
            return "all";
        }
        String lower = rideType.toLowerCase().trim();
        if (lower.contains("bike"))
            return "bike";
        if (lower.contains("auto") || lower.contains("tempu") || lower.contains("moped"))
            return "auto";
        if (lower.contains("mini"))
            return "mini";
        if (lower.contains("car") || lower.contains("sedan") || lower.contains("suv")
                || lower.contains("premium") || lower.contains("ev") || lower.contains("cab") || lower.contains("taxi"))
            return "car";
        return lower;
    }

    private boolean isRideTypeMatch(String requestedType, String captainRideType) {
        String reqNorm = normalizeRideType(requestedType);
        if ("all".equalsIgnoreCase(reqNorm))
            return true;
        String capNorm = normalizeRideType(captainRideType);
        if (reqNorm.equals(capNorm))
            return true;
        if ("car".equals(reqNorm) && ("mini".equals(capNorm) || "sedan".equals(capNorm) || "suv".equals(capNorm)
                || "premium".equals(capNorm) || "ev".equals(capNorm))) {
            return true;
        }
        return false;
    }
}
