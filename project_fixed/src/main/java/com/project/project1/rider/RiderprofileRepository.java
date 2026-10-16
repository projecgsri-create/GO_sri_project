package com.project.project1.rider;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface RiderprofileRepository extends MongoRepository<RiderProfile, String> {
    @Query("{'userEmail': { $regex: '^?0$', $options: 'i' }}")
    Optional<RiderProfile> findByUserEmail(String email);
}
