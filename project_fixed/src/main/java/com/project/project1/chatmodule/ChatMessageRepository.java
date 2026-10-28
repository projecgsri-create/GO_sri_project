package com.project.project1.chatmodule;


import java.util.Collection;
import java.util.List;

import org.springframework.data.mongodb.repository.MongoRepository;

public interface ChatMessageRepository extends MongoRepository<ChatCollection, String> {
    List<ChatCollection> findByRideIdOrderByTimestampAsc(String rideId);

    List<ChatCollection> findByRideIdAndReceiverEmailIgnoreCaseAndReadFalse(String rideId, String receiverEmail);
}
