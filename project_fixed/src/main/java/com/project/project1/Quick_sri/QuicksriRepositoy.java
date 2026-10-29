package com.project.project1.Quick_sri;

import java.util.List;
import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Repository;

@Repository
public interface QuicksriRepositoy extends MongoRepository<Quickcollection, String> {

    
    
     Optional<Quickcollection> findByProductId(String productId);
 
    boolean existsByProductId(String productId);
 
    List<Quickcollection> findByCategoryIgnoreCase(String category, Sort sort);
}
