package com.project.project1.BookRideSendNotification;

public class DistanceCalculator {
    private static final double EARTH_RADIUS_KM = 6371.0;

    public static boolean isValidCoordinate(double lat, double lng) {
        return lat >= -90.0 && lat <= 90.0 && lng >= -180.0 && lng <= 180.0;
    }

    public static double calculateDistance(double lat1, double lng1, double lat2, double lng2) {
        if (!isValidCoordinate(lat1, lng1)) throw new IllegalArgumentException("Invalid pickup coordinate");
        if (!isValidCoordinate(lat2, lng2)) throw new IllegalArgumentException("Invalid drop coordinate");
        if (lat1 == lat2 && lng1 == lng2) return 0.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                        * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        a = Math.min(1.0, Math.max(0.0, a));
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return Math.round(EARTH_RADIUS_KM * c * 100.0) / 100.0;
    }
}
