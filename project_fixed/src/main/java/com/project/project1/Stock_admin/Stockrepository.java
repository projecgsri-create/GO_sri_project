package com.project.project1.Stock_admin;

import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface Stockrepository extends MongoRepository<Stockadmin, String> {

    // Pehle se tha
    Optional<Stockadmin> findByUseremail(String email);

    // Naya: chhote-bade letters ka farak nahi (login aur refresh me use hota hai)
    Optional<Stockadmin> findByUseremailIgnoreCase(String email);

    boolean existsByUseremail(String email);
}