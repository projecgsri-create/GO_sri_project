package com.project.project1.chatmodule;

import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface ChatMessageRepository extends MongoRepository<ChatCollection, String> {

    List<ChatCollection> findByRideIdOrderByTimestampAsc(String rideId);

    List<ChatCollection> findByRideIdAndReceiverEmailIgnoreCaseAndReadFalse(String rideId, String receiverEmail);

    // spam control ke liye
    long countByRideIdAndSenderEmailIgnoreCase(String rideId, String senderEmail);

    ChatCollection findTopByRideIdAndSenderEmailIgnoreCaseOrderByTimestampDesc(String rideId, String senderEmail);
}
