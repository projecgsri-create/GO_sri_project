package com.project.project1.captainLocation;

import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CaptainLocationRepository extends MongoRepository<CaptainLocation, String> {
    Optional<CaptainLocation> findByEmail(String email);
    void deleteByEmail(String email);
}
