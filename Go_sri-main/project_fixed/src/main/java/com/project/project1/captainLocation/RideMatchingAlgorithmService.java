package com.project.project1.captainLocation;

import java.util.*;
import java.util.stream.Collectors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.project.project1.BookRideSendNotification.DistanceCalculator;
import com.project.project1.captain.Captain;
import com.project.project1.captain.CaptainRepository;

@Service
public class RideMatchingAlgorithmService {

    private static final double MAX_RADIUS_KM = 5.0;
    private static final long STALENESS_CUTOFF_MS = 5 * 60 * 1000;

    private static final double WEIGHT_DISTANCE = 0.50;
    private static final double WEIGHT_RATING = 0.30;
    private static final double WEIGHT_EXPERIENCE = 0.20;

    @Autowired private CaptainLocationRepository captainLocationRepository;
    @Autowired private CaptainRepository captainRepository;

    /**
     * RIDE MATCHING ALGORITHM
     * ────────────────────────────────────────────────────────────────
     * Purpose : Find the BEST captain for a rider based on smart scoring.
     *
     * Algorithm Steps:
     *  1. FILTER  — Get all ONLINE captains within radius, updated in last 5 min
     *  2. SCORE   — Each captain gets a score (0.0 to 1.0) based on:
     *       a) Distance from rider  (closer = higher score, weight: 50%)
     *       b) Captain rating       (higher = higher score, weight: 30%)
     *       c) Completed rides      (more = higher score, weight: 20%)
     *  3. SORT    — Captains sorted by score (highest first)
     *  4. RETURN  — Top N captains with full details
     *
     * Score Formula:
     *   score = (Wd × distanceScore) + (Wr × ratingScore) + (We × experienceScore)
     *
     *   distanceScore  = 1.0 - (distanceKm / maxRadiusKm)
     *   ratingScore    = captainRating / 5.0
     *   experienceScore = min(completedRides / 1000.0, 1.0)
     *
     * Example:
     *   Captain A: 0.5km away, 4.8 rating, 500 rides
     *     distanceScore = 1 - (0.5/5) = 0.90
     *     ratingScore   = 4.8/5 = 0.96
     *     experienceScore = min(500/1000, 1) = 0.50
     *     score = (0.5×0.90) + (0.3×0.96) + (0.2×0.50) = 0.45 + 0.288 + 0.10 = 0.838
     *
     *   Captain B: 1.2km away, 4.2 rating, 200 rides
     *     score = (0.5×0.76) + (0.3×0.84) + (0.2×0.20) = 0.38 + 0.252 + 0.04 = 0.672
     *
     *   Captain A wins (0.838 > 0.672)
     *
     * ────────────────────────────────────────────────────────────────
     *
     * @param riderLat    Rider's current latitude
     * @param riderLng    Rider's current longitude
     * @param radiusKm    Search radius in km (default 5km)
     * @param maxResults  Max captains to return (default 10)
     * @param rideType    Requested ride type (bike/auto/car) — for future filtering
     * @return Map with ranked captains, scores, and algorithm metadata
     */
    public Map<String, Object> findBestCaptains(
            double riderLat, double riderLng,
            double radiusKm, int maxResults, String rideType) {

        long startTime = System.currentTimeMillis();
        double effectiveRadius = Math.min(radiusKm, MAX_RADIUS_KM);

        // Step 1: FILTER — online captains within radius, recently active
        long cutoff = System.currentTimeMillis() - STALENESS_CUTOFF_MS;
        List<CaptainLocation> allOnline = captainLocationRepository.findAll()
                .stream()
                .filter(c -> "ONLINE".equals(c.getStatus()))
                .filter(CaptainLocation::isAvailable)
                .filter(c -> c.getLastUpdated() > cutoff)
                .collect(Collectors.toList());

        // Step 2: SCORE each captain
        List<Map<String, Object>> scoredCaptains = new ArrayList<>();
        for (CaptainLocation captain : allOnline) {
            double distanceKm = DistanceCalculator.calculateDistance(
                    riderLat, riderLng, captain.getLat(), captain.getLng());

            if (distanceKm > effectiveRadius) continue;

            // Sub-scores (each 0.0 to 1.0)
            double distanceScore = 1.0 - (distanceKm / effectiveRadius);
            double ratingScore = (captain.getAverageRating() != null ? captain.getAverageRating() : 0.0) / 5.0;
            double experienceScore = Math.min(
                    (captain.getCompletedRides() != null ? captain.getCompletedRides() : 0) / 1000.0, 1.0);

            // Weighted final score
            double finalScore = (WEIGHT_DISTANCE * distanceScore)
                    + (WEIGHT_RATING * ratingScore)
                    + (WEIGHT_EXPERIENCE * experienceScore);

            // Fetch full captain details from Captain collection
            String captainName = captain.getUsername();
            String captainPhone = captain.getPhone();
            Optional<Captain> captainDetails = captainRepository.findByUseremail(captain.getEmail());
            if (captainDetails.isPresent()) {
                Captain c = captainDetails.get();
                if (captainName == null || captainName.isEmpty()) captainName = c.getUserName();
                if (captainPhone == null || captainPhone.isEmpty()) captainPhone = c.getPhone_no();
            }

            Map<String, Object> scoredCaptain = new HashMap<>();
            scoredCaptain.put("email", captain.getEmail());
            scoredCaptain.put("name", captainName);
            scoredCaptain.put("phone", captainPhone);
            scoredCaptain.put("lat", captain.getLat());
            scoredCaptain.put("lng", captain.getLng());
            scoredCaptain.put("distanceKm", Math.round(distanceKm * 100.0) / 100.0);
            scoredCaptain.put("averageRating", captain.getAverageRating());
            scoredCaptain.put("completedRides", captain.getCompletedRides());
            scoredCaptain.put("score", Math.round(finalScore * 1000.0) / 1000.0);
            scoredCaptain.put("scoreBreakdown", Map.of(
                    "distanceScore", Math.round(distanceScore * 100.0) / 100.0,
                    "ratingScore", Math.round(ratingScore * 100.0) / 100.0,
                    "experienceScore", Math.round(experienceScore * 100.0) / 100.0));
            scoredCaptains.add(scoredCaptain);
        }

        // Step 3: SORT by score descending
        scoredCaptains.sort((a, b) -> Double.compare((double) b.get("score"), (double) a.get("score")));

        // Step 4: RETURN top N
        List<Map<String, Object>> topCaptains = scoredCaptains.stream()
                .limit(maxResults)
                .collect(Collectors.toList());

        long executionTimeMs = System.currentTimeMillis() - startTime;

        Map<String, Object> response = new HashMap<>();
        response.put("success", true);
        response.put("algorithm", "weighted_multi_factor");
        response.put("weights", Map.of(
                "distance", WEIGHT_DISTANCE,
                "rating", WEIGHT_RATING,
                "experience", WEIGHT_EXPERIENCE));
        response.put("totalOnline", allOnline.size());
        response.put("withinRadius", scoredCaptains.size());
        response.put("returned", topCaptains.size());
        response.put("radiusKm", effectiveRadius);
        response.put("rideType", rideType);
        response.put("riderLat", riderLat);
        response.put("riderLng", riderLng);
        response.put("executionTimeMs", executionTimeMs);
        response.put("captains", topCaptains);

        return response;
    }

    /**
     * Broadcast ride to top-scored captains only (instead of all within 2km).
     * Returns captains sorted by algorithm score — Flutter can show them ranked.
     */
    public Map<String, Object> findAndRankCaptainsForBroadcast(
            double riderLat, double riderLng, String rideType) {
        return findBestCaptains(riderLat, riderLng, MAX_RADIUS_KM, 10, rideType);
    }
}
