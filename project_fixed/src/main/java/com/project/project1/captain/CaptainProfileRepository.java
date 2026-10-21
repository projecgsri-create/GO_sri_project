package com.project.project1.captain;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.Optional;

@Repository
public interface CaptainProfileRepository extends MongoRepository<CaptainProfile, String> {
    Optional<CaptainProfile> findByUserEmail(String email);

    Object findByemail(String email);
}
