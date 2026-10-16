package com.project.project1.BookRideSendNotification;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import jakarta.annotation.PostConstruct;
import java.util.List;
import java.util.Optional;

@Service
public class FareService {

    @Autowired
    private FareConfigRepository fareConfigRepository;

    @PostConstruct
    public void initDefaultFares() {
        try {
            saveOrUpdateConfig("bike", "Bike Taxi", 0.0, 10.0, 10.0);
            saveOrUpdateConfig("auto", "Tempu / Auto", 0.0, 15.0, 15.0);
            saveOrUpdateConfig("car", "Cab / Car", 0.0, 20.0, 20.0);
            System.out.println("[FareService] Successfully initialized default fare configurations.");
        } catch (Exception e) {
            System.err.println("[FareService] Could not initialize default fares at startup: " + e.getMessage());
        }
    }

    private void saveOrUpdateConfig(String type, String label, double base, double perKm, double min) {
        Optional<FareConfigEntity> existingOpt = fareConfigRepository.findByRideType(type);
        if (existingOpt.isPresent()) {
            FareConfigEntity existing = existingOpt.get();
            existing.setLabel(label);
            existing.setBaseFare(base);
            existing.setPerKmRate(perKm);
            existing.setMinimumFare(min);
            fareConfigRepository.save(existing);
        } else {
            fareConfigRepository.save(new FareConfigEntity(null, type, label, base, perKm, min));
        }
    }

    public List<FareConfigEntity> getAllConfigs() {
        return fareConfigRepository.findAll();
    }

    public FareConfigEntity updateConfig(String rideType, FareConfigEntity updatedConfig) {
        String normalizedType = rideType.toLowerCase().trim();
        FareConfigEntity existing = fareConfigRepository.findByRideType(normalizedType)
                .orElseThrow(() -> new IllegalArgumentException("Fare configuration not found for: " + rideType));

        existing.setLabel(updatedConfig.getLabel() != null ? updatedConfig.getLabel() : existing.getLabel());
        existing.setBaseFare(updatedConfig.getBaseFare());
        existing.setPerKmRate(updatedConfig.getPerKmRate());
        existing.setMinimumFare(updatedConfig.getMinimumFare());

        return fareConfigRepository.save(existing);
    }

    public FareEstimate estimate(double distanceKm, String rideType) {
        String normalizedType = rideType != null ? rideType.toLowerCase().trim() : "bike";
        
        // Find configuration in database
        FareConfigEntity config = fareConfigRepository.findByRideType(normalizedType)
                .orElseGet(() -> fareConfigRepository.findByRideType("bike")
                        .orElseGet(() -> new FareConfigEntity(null, "bike", "Bike", 0.0, 10.0, 10.0)));

        double calculatedFare = config.getBaseFare() + (distanceKm * config.getPerKmRate());
        if (calculatedFare < config.getMinimumFare()) {
            calculatedFare = config.getMinimumFare();
        }
        
        double totalFare = Math.round(calculatedFare * 100.0) / 100.0;
        int estimatedMins = Math.max(5, (int) Math.ceil(distanceKm / 25.0 * 60));

        return new FareEstimate(config.getLabel(), config.getBaseFare(), config.getPerKmRate(), distanceKm, totalFare, estimatedMins);
    }

    public static class FareEstimate {
        public final String rideType;
        public final double baseFare, perKmRate, distanceKm, totalFare;
        public final int estimatedMins;

        public FareEstimate(String rideType, double baseFare, double perKmRate, double distanceKm, double totalFare, int estimatedMins) {
            this.rideType = rideType;
            this.baseFare = baseFare;
            this.perKmRate = perKmRate;
            this.distanceKm = distanceKm;
            this.totalFare = totalFare;
            this.estimatedMins = estimatedMins;
        }
    }
}
