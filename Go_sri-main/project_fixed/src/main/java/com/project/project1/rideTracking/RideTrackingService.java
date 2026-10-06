package com.project.project1.rideTracking;

import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import com.project.project1.BookRideSendNotification.BookRideEntity;
import com.project.project1.BookRideSendNotification.BookRideRepository;

@Service
public class RideTrackingService {

    @Autowired
    private SimpMessagingTemplate messagingTemplate;
    @Autowired
    private BookRideRepository bookRideRepository;

    private static final double ARRIVAL_THRESHOLD_METERS = 50.0;

    public void handleRiderLocation(String rideId, double lat, double lng) {
        Optional<BookRideEntity> bookingOpt = bookRideRepository.findById(rideId);
        if (bookingOpt.isEmpty()) return;
        BookRideEntity booking = bookingOpt.get();
        String status = booking.getStatus();
        if ("ACCEPTED".equals(status)) {
            status = "ON_THE_WAY";
            if (booking.getPickupLat() != null && booking.getPickupLng() != null) {
                double distance = haversine(lat, lng, booking.getPickupLat(), booking.getPickupLng());
                if (distance <= ARRIVAL_THRESHOLD_METERS) {
                    status = "ARRIVED";
                }
            }
        }
        RideLocationMessage message = new RideLocationMessage(lat, lng, status);
        messagingTemplate.convertAndSend("/topic/ride/" + rideId, message);
    }

    public double haversine(double lat1, double lon1, double lat2, double lon2) {
        final double R = 6371000.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return R * c;
    }

    public static class RideLocationMessage {
        private double lat, lng;
        private String status;
        public RideLocationMessage() {}
        public RideLocationMessage(double lat, double lng, String status) { this.lat = lat; this.lng = lng; this.status = status; }
        public double getLat() { return lat; }
        public void setLat(double lat) { this.lat = lat; }
        public double getLng() { return lng; }
        public void setLng(double lng) { this.lng = lng; }
        public String getStatus() { return status; }
        public void setStatus(String status) { this.status = status; }
    }
}
