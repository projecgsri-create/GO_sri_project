package com.project.project1.BookRideSendNotification;

import java.util.List;
import java.time.LocalDateTime;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface BookRideRepository extends MongoRepository<BookRideEntity, String> {
    List<BookRideEntity> findByCaptainEmailAndStatus(String captainEmail, String status);
    List<BookRideEntity> findByCaptainEmailAndStatusIn(String captainEmail, List<String> statuses);
    List<BookRideEntity> findByStatusAndCreatedAtBefore(String status, LocalDateTime cutoffTime);
    List<BookRideEntity> findByRiderEmailAndCreatedAtAfter(String riderEmail, LocalDateTime cutoffTime);
}
