package com.project.project1.document;

import java.util.List;
import java.util.Optional;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.data.mongodb.repository.Query;
import org.springframework.stereotype.Repository;

@Repository
public interface DocumentUploadRepository extends MongoRepository<DoucmentUpload, String> {

    // Find all uploads by email
    List<DoucmentUpload> findByEmailId(String emailId);

    // Find latest upload by email
    Optional<DoucmentUpload> findTopByEmailIdOrderByUploadedAtDesc(String emailId);

    // Check if email already uploaded
    boolean existsByEmailId(String emailId);

    // Fetch only metadata fields — no binary data loaded into memory
    // (use MongoTemplate in service for projection, see DocumentServies)
    @Query(value = "{ 'email_id': ?0 }", fields = "{ 'email_id': 1, 'uploaded_at': 1 }")
    List<DoucmentUpload> findMetadataByEmailId(String emailId);
}
