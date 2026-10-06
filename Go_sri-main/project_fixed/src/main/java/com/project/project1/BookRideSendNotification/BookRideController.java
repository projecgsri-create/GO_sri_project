package com.project.project1.BookRideSendNotification;

import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.Optional;
import java.time.LocalDateTime;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import com.project.project1.rider.RiderService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

import com.project.project1.rider.RiderEntity;
import com.project.project1.captain.CaptainRepository;
import com.project.project1.captain.Captain;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

@RestController
@Tag(name = "Book Ride Controller", description = "Ride Booking, Accept, Status Update and Cancellation REST APIs for Rider & Captain Frontend Apps")
public class BookRideController {

    @Autowired
    BookRideService bookRideService;
    @Autowired
    RiderService riderService;
    @Autowired
    CaptainRepository captainRepository;
    @Autowired
    MongoTemplate mongoTemplate;
    @Autowired
    FareService fareService;


        @Operation(summary = "Save Ride Booking Data and Send Notification to Captains", description = "Rider app calls this endpoint when clicking 'Book Ride'. Saves pickup/dropoff locations, GPS coordinates, vehicle type (bike/auto/cab), and estimated fare into MongoDB ('book_rides'), then notifies nearby online Captains.")
    @PostMapping("/bookRideSaveData_sendNotification")
    public ResponseEntity<?> saveBooking(
            @RequestParam String captainPhone,
            @RequestParam String pick_up,
            @RequestParam String Drop_area,
            @RequestParam String distance,
            @RequestParam String offer,
            @RequestParam(required = false) String rideType,
            @RequestParam(required = false) Double pickupLat,
            @RequestParam(required = false) Double pickupLng,
            @RequestParam(required = false) Double dropLat,
            @RequestParam(required = false) Double dropLng) {
        try {
            String riderEmail = bookRideService.getLoggedInUserEmail();
            Query verifyQuery = new Query(
                    Criteria.where("user_mobile_number").is(captainPhone)
                            .and("Status_verification").regex("^(APPROVED|Approve)$", "i"));
            boolean isApproved = mongoTemplate.exists(verifyQuery, "Capatine_verify");
            if (!isApproved) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN)
                        .body(Map.of("success", false, "message", "This captain is not yet approved."));
            }
            String captainEmail = bookRideService.resolveCaptainEmailByPhone(captainPhone);
            String userName = riderEmail != null ? riderEmail.split("@")[0] : "Guest";
            String mobileNo = "";
            if (riderEmail != null && !riderEmail.isEmpty()) {
                Optional<RiderEntity> riderOpt = riderService.getUserByEmail(riderEmail);
                if (riderOpt.isPresent()) {
                    RiderEntity rider = riderOpt.get();
                    userName = rider.getUserName();
                    mobileNo = rider.getPhone_no();
                    Double walletBalance = rider.getWalletBalance();
                    if (walletBalance == null) walletBalance = 500.0;
                    Double offerAmount;
                    try { offerAmount = Double.parseDouble(offer); } catch (NumberFormatException e) {
                        return ResponseEntity.badRequest().body(Map.of("message", "Invalid offer amount"));
                    }
                    if (walletBalance < offerAmount) {
                        return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED).body(Map.of(
                                "success", false, "message", "Insufficient wallet balance. You have " + walletBalance.intValue() + " but need " + offerAmount.intValue() + "."));
                    }
                }
            }

            double computedDistance = 0.0;
            if (pickupLat != null && pickupLng != null && dropLat != null && dropLng != null) {
                try {
                    computedDistance = DistanceCalculator.calculateDistance(pickupLat, pickupLng, dropLat, dropLng);
                } catch (Exception ignored) {}
            }
            String distanceStr = (computedDistance > 0.0) ? String.valueOf(computedDistance) : distance;

            BookRideEntity entityFile = new BookRideEntity();
            entityFile.setUserName(userName);
            entityFile.setMobileNo(mobileNo);
            entityFile.setPickup(pick_up);
            entityFile.setDrop(Drop_area);
            entityFile.setRiderDistance(distanceStr);
            entityFile.setOffer(offer);
            entityFile.setCaptainEmail(captainEmail);
            entityFile.setRiderEmail(riderEmail);
            entityFile.setStatus("PENDING");
            entityFile.setSeenByCaptain(false);
            entityFile.setSeenByRider(true);
            entityFile.setRideType(rideType != null ? rideType : "bike");
            entityFile.setPickupLat(pickupLat != null ? pickupLat : 28.6139);
            entityFile.setPickupLng(pickupLng != null ? pickupLng : 77.2090);
            entityFile.setDropLat(dropLat != null ? dropLat : 28.7041);
            entityFile.setDropLng(dropLng != null ? dropLng : 77.1025);
            entityFile.setCreatedAt(LocalDateTime.now());
            entityFile.setUpdatedAt(LocalDateTime.now());
            BookRideEntity savedBooking = bookRideService.BookRide(entityFile);
            return ResponseEntity.ok(savedBooking);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/bookRide/notifications")
    public ResponseEntity<?> getNotifications() {
        try {
            String loggedInEmail = bookRideService.getLoggedInUserEmail();
            List<BookRideEntity> pending = bookRideService.getPendingBookingsForCaptain(loggedInEmail);
            return ResponseEntity.ok(pending);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", e.getMessage()));
        }
    }

    @GetMapping("/bookRide/rider/notifications")
    public ResponseEntity<?> getRiderNotifications() {
        try {
            String loggedInEmail = bookRideService.getLoggedInUserEmail();
            List<BookRideEntity> bookings = bookRideService.getBookingsForRider(loggedInEmail);
            for (BookRideEntity b : bookings) {
                if (b.getCaptainEmail() != null && !b.getCaptainEmail().isEmpty()) {
                    Optional<Captain> captainOpt = captainRepository.findByUseremail(b.getCaptainEmail());
                    if (captainOpt.isPresent()) {
                        b.setCaptainName(captainOpt.get().getUserName());
                        b.setCaptainMobile(captainOpt.get().getPhone_no());
                    }
                }
            }
            return ResponseEntity.ok(bookings);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", e.getMessage()));
        }
    }
    @Operation(summary = "Update Ride Status", description = "Updates the status of a booking (e.g., ACCEPTED, REJECTED, ONGOING, COMPLETED). Called by Captain App or System.")
    @PostMapping("/bookRide/updateStatus")
    public ResponseEntity<?> updateStatus(@RequestParam String bookingId, @RequestParam String newStatus) {
        try {
            String loggedInEmail = bookRideService.getLoggedInUserEmail();
            boolean success;
            if ("ACCEPTED".equalsIgnoreCase(newStatus) || "REJECTED".equalsIgnoreCase(newStatus)) {
                success = bookRideService.acceptOrRejectBooking(bookingId, loggedInEmail, newStatus);
            } else {
                success = bookRideService.updateBookingStatus(bookingId, loggedInEmail, newStatus);
            }
            if (!success) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("success", false, "message", "This offer was already handled or doesn't belong to you."));
            }
            return ResponseEntity.ok(Map.of("success", true, "message", "Status updated to " + newStatus));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("success", false, "message", e.getMessage()));
        }
    }
    @Operation(summary = "Mark Booking as Seen", description = "Marks a booking as seen by the recipient (Rider or Captain). Prevents duplicate notifications.")
    @PostMapping("/bookRide/markSeen")
    public ResponseEntity<?> markSeen(@RequestParam String bookingId, @RequestParam String role) {
        try {
            String email = bookRideService.getLoggedInUserEmail();
            bookRideService.markSeen(bookingId, role, email);
            return ResponseEntity.ok(Map.of("success", true));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("success", false, "message", "Not authorized"));
        }
    }
    @Operation(summary = "Get Current Booking Status", description = "Fetches the real-time status of a specific booking by ID. Returns status, timestamps, and ride details.")
    @GetMapping("/bookRide/status")
    public ResponseEntity<?> getBookingStatus(@RequestParam String bookingId) {
        try {
            String email = bookRideService.getLoggedInUserEmail();
            BookRideEntity booking = bookRideService.getStatusIfOwner(bookingId, email);
            return ResponseEntity.ok(Map.of("status", booking.getStatus(), "updatedAt", booking.getUpdatedAt() != null ? booking.getUpdatedAt() : LocalDateTime.now()));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", e.getMessage()));
        }
    }
     @Operation(summary = "Remove Booking for Captain", description = "Removes a booking request from the Captain's view. The booking remains in the system for the Rider until completed.")
    @PostMapping("/bookRide/remove")
    public ResponseEntity<?> removeBookingForCaptain(@RequestParam String bookingId) {
        try {
            String email = bookRideService.getLoggedInUserEmail();
            boolean success = bookRideService.removeBookingForCaptain(bookingId, email);
            return ResponseEntity.ok(Map.of("success", success, "message", "Request removed successfully"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("success", false, "message", "Not authorized"));
        }
    }
     @Operation(summary = "Rider Cancel or Remove Ride Request", description = "Called by Rider App when rider clicks 'Cancel Ride' before captain arrives. Cancels pending booking request and resets UI back to homepage.")
    @PostMapping("/bookRide/rider/remove")
    public ResponseEntity<?> removeBookingForRider(@RequestParam String bookingId) {
        try {
            String email = bookRideService.getLoggedInUserEmail();
            boolean success = bookRideService.removeBookingForRider(bookingId, email);
            return ResponseEntity.ok(Map.of("success", success, "message", "Request removed successfully"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("success", false, "message", "Not authorized"));
        }
    }
     @Operation(summary = "Get Payment Details", description = "Fetches booking details including fare, distance, and payment status for a specific booking.")
    @GetMapping("/bookRide/payment-details")
    public ResponseEntity<?> getPaymentDetails(@RequestParam String bookingId) {
        try {
            String loggedInEmail = bookRideService.getLoggedInUserEmail();
            BookRideEntity booking = bookRideService.getStatusIfOwner(bookingId, loggedInEmail);
            String riderName = "Guest";
            String riderMobile = "";
            Optional<RiderEntity> riderOpt = riderService.getUserByEmail(booking.getRiderEmail());
            if (riderOpt.isPresent()) {
                RiderEntity rider = riderOpt.get();
                riderName = rider.getUserName();
                riderMobile = rider.getPhone_no();
            }
            String captainName = "";
            String captainMobile = "";
            String captainId = "";
            Optional<Captain> captainOpt = captainRepository.findByUseremail(booking.getCaptainEmail());
            if (captainOpt.isPresent()) {
                Captain captain = captainOpt.get();
                captainName = captain.getUserName();
                captainMobile = captain.getPhone_no();
                captainId = captain.getId();
            }
            Map<String, Object> details = new HashMap<>();
            details.put("bookingId", booking.getId());
            details.put("rideOffer", booking.getOffer());
            details.put("pickup", booking.getPickup());
            details.put("drop", booking.getDrop());
            details.put("status", booking.getStatus());
            details.put("riderEmail", booking.getRiderEmail());
            details.put("riderName", riderName);
            details.put("riderMobile", riderMobile);
            details.put("captainEmail", booking.getCaptainEmail());
            details.put("captainName", captainName);
            details.put("captainMobile", captainMobile);
            details.put("captainId", captainId);
            return ResponseEntity.ok(details);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", e.getMessage()));
        }
    }
    @Operation(summary = "Estimate Ride Fare", description = "Calculates estimated fare and distance for a ride based on pickup/dropoff locations and ride type (bike, auto, cab).")
    @GetMapping("/api/estimate-fare")
    public ResponseEntity<?> estimateFare(
            @RequestParam double pickupLat, @RequestParam double pickupLng,
            @RequestParam double dropLat, @RequestParam double dropLng,
            @RequestParam(defaultValue = "bike") String rideType) {
        try {
            double distance = DistanceCalculator.calculateDistance(pickupLat, pickupLng, dropLat, dropLng);
            FareService.FareEstimate estimate = fareService.estimate(distance, rideType);
            Map<String, Object> result = new HashMap<>();
            result.put("distanceKm", estimate.distanceKm);
            result.put("baseFare", estimate.baseFare);
            result.put("perKmRate", estimate.perKmRate);
            result.put("totalFare", estimate.totalFare);
            result.put("estimatedMins", estimate.estimatedMins);
            result.put("rideType", estimate.rideType);
            result.put("pickupLat", pickupLat);
            result.put("pickupLng", pickupLng);
            result.put("dropLat", dropLat);
            result.put("dropLng", dropLng);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("message", e.getMessage()));
        }
    }
     @Operation(summary = "Get Current User Info", description = "Returns the email and role (RIDER/CAPTAIN/ADMIN) of the currently logged-in user.")
    @GetMapping("/api/me")
    public ResponseEntity<?> getMe() {
        try {
            String email = bookRideService.getLoggedInUserEmail();
            String role = "RIDER";
            try {
                var auth = org.springframework.security.core.context.SecurityContextHolder.getContext().getAuthentication();
                if (auth != null && auth.getAuthorities() != null) {
                    for (var a : auth.getAuthorities()) {
                        if (a.getAuthority().contains("CAPTAIN")) { role = "CAPTAIN"; break; }
                        if (a.getAuthority().contains("ADMIN")) { role = "ADMIN"; break; }
                    }
                }
            } catch (Exception ignored) {}
            return ResponseEntity.ok(Map.of("email", email, "role", role));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", e.getMessage()));
        }
    }
    @Operation(summary = "Complete Ride", description = "Marks a ride as completed by the Rider. Can include optional rating and final amount.")
    @PostMapping("/bookRide/rider/complete")
    public ResponseEntity<?> completeRide(
            @RequestParam String bookingId,
            @RequestParam(required = false) Integer rating,
            @RequestParam(required = false) Double amount) {
        try {
            String riderEmail = bookRideService.getLoggedInUserEmail();
            boolean success = bookRideService.completeBooking(bookingId, riderEmail, rating, amount);
            if (!success) {
                return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("success", false, "message", "Unable to complete this ride."));
            }
            return ResponseEntity.ok(Map.of("success", true, "message", "Ride marked as completed successfully."));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Map.of("success", false, "message", e.getMessage()));
        }
    }
}
