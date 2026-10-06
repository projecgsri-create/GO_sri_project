package com.project.project1.BookRideSendNotification;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

public class DistanceCalculatorTest {

    @Test
    public void testValidDistance() {
        // Delhi Coordinates
        double lat1 = 28.6139;
        double lng1 = 77.2090;
        double lat2 = 28.7041;
        double lng2 = 77.1025;

        double distance = DistanceCalculator.calculateDistance(lat1, lng1, lat2, lng2);
        assertTrue(distance > 0.0, "Distance should be positive");
        assertEquals(14.41, distance, 0.1, "Distance should be approximately 14.41 km");
    }

    @Test
    public void testZeroCoordinates() {
        // Test distance from (0, 0) to (0, 0)
        double distance = DistanceCalculator.calculateDistance(0.0, 0.0, 0.0, 0.0);
        assertEquals(0.0, distance);

        // Test distance from (0, 0) to another point
        double distanceToPoint = DistanceCalculator.calculateDistance(0.0, 0.0, 1.0, 1.0);
        assertTrue(distanceToPoint > 0.0, "Distance from 0,0 to 1,1 should be positive");
    }

    @Test
    public void testIdenticalCoordinates() {
        double lat = 12.9716;
        double lng = 77.5946;
        double distance = DistanceCalculator.calculateDistance(lat, lng, lat, lng);
        assertEquals(0.0, distance);
    }

    @Test
    public void testInvalidCoordinates() {
        // Test invalid latitude
        assertThrows(IllegalArgumentException.class, () -> {
            DistanceCalculator.calculateDistance(95.0, 77.0, 12.0, 77.0);
        });

        // Test invalid longitude
        assertThrows(IllegalArgumentException.class, () -> {
            DistanceCalculator.calculateDistance(12.0, -190.0, 12.0, 77.0);
        });
    }
}
