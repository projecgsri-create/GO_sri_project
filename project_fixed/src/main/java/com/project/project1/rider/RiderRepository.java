package com.project.project1.rider;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface RiderRepository extends MongoRepository<RiderEntity, String> {
    @Query("{'useremail': { $regex: '^?0$', $options: 'i' }}")
    Optional<RiderEntity> findByUseremail(String useremail);
}
