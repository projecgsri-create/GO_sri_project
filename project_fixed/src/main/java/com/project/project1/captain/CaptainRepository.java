package com.project.project1.captain;

import java.util.Optional;
import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface CaptainRepository extends MongoRepository<Captain, String> {
    @Query("{'useremail': { $regex: '^?0$', $options: 'i' }}")
    Optional<Captain> findByUseremail(String useremail);
    String findByemail(String email);

    @Query("{'phone_no': ?0}")
    Optional<Captain> findByPhone_no(String phone_no);
}
