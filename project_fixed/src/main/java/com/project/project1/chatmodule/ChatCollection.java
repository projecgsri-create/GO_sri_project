package com.project.project1.chatmodule;

import java.time.LocalDateTime;
import java.util.Date;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import com.fasterxml.jackson.annotation.JsonIgnore;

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
    private String code;           // preset message ka code (jaise "REACHED"); free-text me null
    private String content;        // screen par dikhne wala text
    private LocalDateTime timestamp;
    private boolean read = false;

    /** MongoDB TTL: is time ke baad message apne aap delete ho jata hai (storage control). */
    @JsonIgnore
    @Indexed(expireAfterSeconds = 0)
    private Date expiresAt;
}
