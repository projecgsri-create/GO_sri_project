package com.project.project1.captainLocation;

import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

@Service
public class CaptainStatusBroadcastService {

    @Autowired
    private SimpMessagingTemplate messagingTemplate;

    public void broadcastCaptainLocation(String email, double lat, double lng, String username) {
        broadcastCaptainLocation(email, lat, lng, username, "bike", 5.0, 0, "ONLINE");
    }

    public void broadcastCaptainLocation(String email, double lat, double lng, String username, String rideType, double averageRating, int completedRides, String status) {
        java.util.Map<String, Object> payload = new java.util.HashMap<>();
        payload.put("type", "LOCATION_UPDATE");
        payload.put("email", email);
        payload.put("lat", lat);
        payload.put("lng", lng);
        payload.put("username", username != null ? username : "");
        payload.put("rideType", rideType != null ? rideType : "bike");
        payload.put("averageRating", averageRating);
        payload.put("completedRides", completedRides);
        payload.put("status", status != null ? status : "ONLINE");
        payload.put("timestamp", System.currentTimeMillis());
        messagingTemplate.convertAndSend("/topic/captains/location-updates", payload);
    }

    public void broadcastCaptainStatus(String email, String status) {
        Map<String, Object> payload = Map.of(
                "type", "STATUS_CHANGE",
                "email", email,
                "status", status,
                "timestamp", System.currentTimeMillis()
        );
        messagingTemplate.convertAndSend("/topic/captain/status", payload);
    }

    public void broadcastNearbyCaptains(double riderLat, double riderLng, List<Map<String, Object>> captains) {
        Map<String, Object> payload = Map.of(
                "type", "NEARBY_CAPTAINS",
                "riderLat", riderLat,
                "riderLng", riderLng,
                "captains", captains,
                "count", captains.size(),
                "timestamp", System.currentTimeMillis()
        );
        messagingTemplate.convertAndSend("/topic/captains/nearby-updates", payload);
    }
        public void broadcastOnlineCaptains(Map<String, Object> snapshot) {
        java.util.Map<String, Object> payload = new java.util.HashMap<>(snapshot);
        payload.put("type", "ONLINE_CAPTAINS");
        messagingTemplate.convertAndSend("/topic/captains/online", payload);
    }
}
