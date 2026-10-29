package com.project.project1.captainLocation;

import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import com.project.project1.BookRideSendNotification.BookRideService;

@RestController
@Tag(name = "Captain Location APIs", description = "Captain ki location, nearby/available captains aur ride matching ke endpoints")
public class CaptainLocationController {

    @Autowired
    private CaptainLocationService captainLocationService;
    @Autowired
    private RideMatchingAlgorithmService rideMatchingAlgorithmService;
    @Autowired
    private BookRideService bookRideService;

    @MessageMapping("/captain/location")
    public void receiveCaptainLocationWS(@Payload Map<String, Object> payload,
            java.security.Principal principal) {
        try {
            double lat = Double.parseDouble(payload.get("lat").toString());
            double lng = Double.parseDouble(payload.get("lng").toString());
            String status = payload.get("status") != null ? payload.get("status").toString() : "ONLINE";

            String email = null;
            if (principal != null) {
                email = principal.getName();
            }
            if (email == null) {
                System.err.println("[WS-Captain] No authenticated user found in WebSocket session");
                return;
            }
            captainLocationService.updateLocationFast(lat, lng, status, email);
        } catch (Exception e) {
            System.err.println("[WS-Captain] Location update error: " + e.getMessage());
        }
    }

    @PostMapping("/api/captain/location")
    @Operation(summary = "captaine status captaine ke status check karna ki ye online hai yaa offline",
               description = "Captaine ka status btnata hai ki offline hai kya online hai. "
                           + "FIX: status is now REQUIRED — caller must explicitly send ONLINE or OFFLINE. "
                           + "Old defaultValue=ONLINE was silently marking captains ONLINE on every location ping.")
    public ResponseEntity<?> updateCaptainLocation(
            @RequestParam double lat,
            @RequestParam double lng,
            // FIX: removed defaultValue="ONLINE". The caller must now explicitly pass
            // status=ONLINE or status=OFFLINE. Previously, any ping without a status
            // parameter would override a real OFFLINE state back to ONLINE.
            @RequestParam String status) {
        try {
            // Validate status value
            if (!"ONLINE".equalsIgnoreCase(status) && !"OFFLINE".equalsIgnoreCase(status) && !"BUSY".equalsIgnoreCase(status)) {
                return ResponseEntity.badRequest()
                        .body(Map.of("success", false, "message", "Invalid status. Use ONLINE, OFFLINE, or BUSY."));
            }
            String email = bookRideService.getLoggedInUserEmail();
            Map<String, Object> result = captainLocationService.updateLocationFast(lat, lng, status.toUpperCase(), email);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @GetMapping("/api/captains/online")
    @Operation(summary = "Saare ONLINE captains ki list",
               description = "ONLINE + available + document APPROVED + pichhle 5 minute me location bheji ho. Location ki zaroorat nahi.")
    public ResponseEntity<?> getAllOnlineCaptains(
            @Parameter(description = "bike / car ya khali", example = "bike")
            @RequestParam(required = false) String rideType) {
        try {
            return ResponseEntity.ok(captainLocationService.getAllOnlineCaptains(rideType));
        } catch (Exception e) {
            return ResponseEntity.badRequest()
                    .body(Map.of("success", false, "message", String.valueOf(e.getMessage())));
        }
    }

    @GetMapping("/api/captains/nearby")
    @Operation(summary = "get the nearby captains", description = "get the nearby captation ")
    public ResponseEntity<?> getNearbyCaptains(
            @RequestParam double lat, @RequestParam double lng,
            @RequestParam(defaultValue = "2") double radiusKm,
            @RequestParam(required = false) String rideType) {
        try {
            Map<String, Object> result = captainLocationService.getOnlineCaptainsWithMeta(lat, lng, radiusKm, rideType);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/bookRide/broadcast")
    public ResponseEntity<?> broadcastRideRequest(
            @RequestParam String pick_up, @RequestParam String Drop_area,
            @RequestParam String distance, @RequestParam String offer,
            @RequestParam(required = false, defaultValue = "bike") String rideType,
            @RequestParam(required = false) Double pickupLat,
            @RequestParam(required = false) Double pickupLng,
            @RequestParam(required = false) Double dropLat,
            @RequestParam(required = false) Double dropLng) {
        try {
            String riderEmail = bookRideService.getLoggedInUserEmail();
            Map<String, Object> result = captainLocationService.broadcastRideRequest(
                    pick_up, Drop_area, distance, offer, rideType,
                    pickupLat, pickupLng, dropLat, dropLng, riderEmail);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @PostMapping("/api/captain/offline")
    public ResponseEntity<?> setCaptainOffline() {
        try {
            String email = bookRideService.getLoggedInUserEmail();
            Map<String, Object> result = captainLocationService.setCaptainOffline(email);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("success", false, "message", e.getMessage()));
        }
    }

    @GetMapping("/api/captains/match")
    public ResponseEntity<?> matchCaptains(
            @RequestParam double lat, @RequestParam double lng,
            @RequestParam(defaultValue = "5") double radiusKm,
            @RequestParam(defaultValue = "10") int maxResults,
            @RequestParam(defaultValue = "bike") String rideType) {
        try {
            Map<String, Object> result = rideMatchingAlgorithmService.findBestCaptains(
                    lat, lng, radiusKm, maxResults, rideType);
            return ResponseEntity.ok(result);
        } catch (Exception e) {
            return ResponseEntity.badRequest().body(Map.of("success", false, "message", e.getMessage()));
        }
    }
}
