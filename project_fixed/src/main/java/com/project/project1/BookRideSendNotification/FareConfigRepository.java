package com.project.project1.BookRideSendNotification;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface FareConfigRepository extends MongoRepository<FareConfigEntity, String> {
    Optional<FareConfigEntity> findByRideType(String rideType);
}
