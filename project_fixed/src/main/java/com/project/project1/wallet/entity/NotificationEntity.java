package com.project.project1.wallet.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
@Document(collection = "notifications")
public class NotificationEntity {
    @Id
    private String id;
    private String recipientEmail;
    private String title;
    private String message;
    private String type;
    private String rideId;
    private Double amount;
    private String role;
    private boolean isRead;
    private LocalDateTime readAt;
    private LocalDateTime createdAt;
}
