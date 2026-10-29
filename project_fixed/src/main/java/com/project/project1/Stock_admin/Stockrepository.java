package com.project.project1.Stock_admin;

import java.lang.foreign.Linker.Option;
import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

@Repository 
public interface Stockrepository extends MongoRepository<Stockadmin,String>  {

    Optional<Stockadmin> findByUseremail(String email);
    static Optional<Stockadmin> findByUseremailIgnoreCase(String email) {
        // TODO Auto-generated method stub
        throw new UnsupportedOperationException("Unimplemented method 'findByUseremailIgnoreCase'");
    }
    
}
