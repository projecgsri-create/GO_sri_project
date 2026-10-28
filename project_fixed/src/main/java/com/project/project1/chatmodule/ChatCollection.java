package com.project.project1.chatmodule;



import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.LocalDateTime;
import lombok.Data;

/** Ek chat message (MongoDB collection: chat_messages). Har message ek ride se juda hota hai. */
@Data
@Document("chat_messages")
@CompoundIndex(name = "ride_time_idx", def = "{'rideId': 1, 'timestamp': 1}")
public class ChatCollection {
    @Id
    private String id;
    private String rideId;
    private String senderEmail;
    private String senderRole;     // "RIDER" ya "CAPTAIN"
    private String receiverEmail;
    private String content;
    private LocalDateTime timestamp;
    private boolean read = false;
}