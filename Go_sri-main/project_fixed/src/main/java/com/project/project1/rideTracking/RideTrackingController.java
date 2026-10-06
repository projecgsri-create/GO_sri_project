package com.project.project1.rideTracking;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import com.project.project1.BookRideSendNotification.BookRideEntity;
import com.project.project1.BookRideSendNotification.BookRideRepository;
import com.project.project1.BookRideSendNotification.BookRideService;

@Controller
public class RideTrackingController {

    @Autowired
    private RideTrackingService rideTrackingService;
    @Autowired
    private BookRideRepository bookRideRepository;
    @Autowired
    private BookRideService bookRideService;

    @MessageMapping("/location/{rideId}")
    public void receiveRiderLocation(@DestinationVariable String rideId, @Payload Map<String, String> payload) {
        double lat = Double.parseDouble(payload.get("lat"));
        double lng = Double.parseDouble(payload.get("lng"));
        rideTrackingService.handleRiderLocation(rideId, lat, lng);
    }

    @MessageExceptionHandler
    public void handleMessageException(Exception ex, org.springframework.messaging.simp.stomp.StompHeaderAccessor accessor) {
        System.err.println("[WS] Error in message handler: " + ex.getMessage());
        String rideId = null;
        if (accessor != null && accessor.getHeader("stompCommand") != null) {
            // Try to extract rideId from destination
            String destination = accessor.getDestination();
            if (destination != null && destination.startsWith("/app/location/")) {
                rideId = destination.substring("/app/location/".length());
            }
        }
        if (rideId != null) {
            try {
                Map<String, Object> errorPayload = new HashMap<>();
                errorPayload.put("error", "Invalid location data");
                errorPayload.put("lat", 0.0);
                errorPayload.put("lng", 0.0);
                errorPayload.put("status", "ERROR");
            } catch (Exception ignored) {}
        }
    }

    @GetMapping("/bookRide/tracking/{bookingId}")
    @ResponseBody
    public ResponseEntity<?> getTrackingData(@PathVariable String bookingId) {
        try {
            Optional<BookRideEntity> bookingOpt = bookRideRepository.findById(bookingId);
            if (bookingOpt.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Booking not found"));
            }
            BookRideEntity booking = bookingOpt.get();
            String email = bookRideService.getLoggedInUserEmail();
            boolean isOwner = email.equalsIgnoreCase(booking.getRiderEmail())
                    || email.equalsIgnoreCase(booking.getCaptainEmail());
            if (!isOwner) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Not authorized"));
            }
            Map<String, Object> data = new HashMap<>();
            data.put("bookingId", booking.getId());
            data.put("pickup", booking.getPickup());
            data.put("drop", booking.getDrop());
            data.put("pickupLat", booking.getPickupLat() != null ? booking.getPickupLat() : 28.6139);
            data.put("pickupLng", booking.getPickupLng() != null ? booking.getPickupLng() : 77.2090);
            data.put("dropLat", booking.getDropLat() != null ? booking.getDropLat() : 28.7041);
            data.put("dropLng", booking.getDropLng() != null ? booking.getDropLng() : 77.1025);
            data.put("rideType", booking.getRideType() != null ? booking.getRideType() : "bike");
            data.put("status", booking.getStatus());
            data.put("offer", booking.getOffer());
            data.put("captainEmail", booking.getCaptainEmail());
            data.put("riderEmail", booking.getRiderEmail());
            return ResponseEntity.ok(data);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/bookRide/tracking/update-coords")
    @ResponseBody
    public ResponseEntity<?> updateCoordinates(
            @RequestParam String bookingId, @RequestParam Double pickupLat,
            @RequestParam Double pickupLng, @RequestParam Double dropLat, @RequestParam Double dropLng) {
        try {
            Optional<BookRideEntity> bookingOpt = bookRideRepository.findById(bookingId);
            if (bookingOpt.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Booking not found"));
            }
            BookRideEntity booking = bookingOpt.get();
            String email = bookRideService.getLoggedInUserEmail();
            if (!email.equalsIgnoreCase(booking.getRiderEmail()) && !email.equalsIgnoreCase(booking.getCaptainEmail())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("message", "Not authorized"));
            }
            booking.setPickupLat(pickupLat);
            booking.setPickupLng(pickupLng);
            booking.setDropLat(dropLat);
            booking.setDropLng(dropLng);
            bookRideRepository.save(booking);
            return ResponseEntity.ok(Map.of("success", true, "message", "Coordinates updated"));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(Map.of("message", e.getMessage()));
        }
    }

    @PostMapping("/bookRide/tracking/simulate")
    @ResponseBody
    public ResponseEntity<?> simulateRiderLocation(
            @RequestParam String bookingId, @RequestParam double lat, @RequestParam double lng) {
        try {
            Optional<BookRideEntity> bookingOpt = bookRideRepository.findById(bookingId);
            if (bookingOpt.isEmpty()) {
                return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Booking not found"));
            }
            BookRideEntity booking = bookingOpt.get();
            String email = bookRideService.getLoggedInUserEmail();
            if (!email.equalsIgnoreCase(booking.getCaptainEmail())) {
                return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Map.of("success", false, "message", "Only the assigned captain can simulate location updates"));
            }
            rideTrackingService.handleRiderLocation(bookingId, lat, lng);
            return ResponseEntity.ok(Map.of("success", true, "message", "Location broadcasted via WebSocket"));
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }
}
