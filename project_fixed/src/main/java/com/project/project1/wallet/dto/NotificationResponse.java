package com.project.project1.wallet.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class NotificationResponse {
    private String notificationId;
    private String title;
    private String message;
    private String type;
    private Double amount;
    private boolean isRead;
    private long unreadCount;
    private LocalDateTime createdAt;
}
