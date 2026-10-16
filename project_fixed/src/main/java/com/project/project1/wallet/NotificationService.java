package com.project.project1.wallet;

import com.project.project1.wallet.dto.NotificationResponse;
import com.project.project1.wallet.entity.NotificationEntity;
import com.project.project1.wallet.repository.NotificationRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificationService {

    private final NotificationRepository notificationRepository;

    public void sendDepositNotification(String email, Double amount, Double newBalance, String txnId, String role) {
        NotificationEntity notif = NotificationEntity.builder()
            .id("NOTIF_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
            .recipientEmail(email)
            .title("Money Added! 💰")
            .message("₹" + amount.intValue() + " added to your wallet. New balance: ₹" + newBalance.intValue())
            .type("DEPOSIT")
            .rideId(null)
            .amount(amount)
            .role(role)
            .isRead(false)
            .createdAt(LocalDateTime.now())
            .build();

        notificationRepository.save(notif);
        log.info("Deposit notification sent to {}", email);
    }

    public void sendPaymentNotifications(String passengerEmail, String captainEmail, Double amount, String rideId) {
        notificationRepository.save(NotificationEntity.builder()
            .id("NOTIF_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
            .recipientEmail(passengerEmail)
            .title("Payment Sent 💸")
            .message("₹" + amount.intValue() + " paid for ride " + rideId)
            .type("PAYMENT_SENT")
            .rideId(rideId)
            .amount(amount)
            .role("RIDER")
            .isRead(false)
            .createdAt(LocalDateTime.now())
            .build());

        notificationRepository.save(NotificationEntity.builder()
            .id("NOTIF_" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
            .recipientEmail(captainEmail)
            .title("Payment Received! 🎉")
            .message("₹" + amount.intValue() + " received for ride " + rideId)
            .type("PAYMENT_RECEIVED")
            .rideId(rideId)
            .amount(amount)
            .role("CAPTAIN")
            .isRead(false)
            .createdAt(LocalDateTime.now())
            .build());
    }

    public void markAsRead(String notificationId) {
        NotificationEntity notif = notificationRepository.findById(notificationId)
            .orElseThrow(() -> new RuntimeException("Notification not found"));
        notif.setRead(true);
        notif.setReadAt(LocalDateTime.now());
        notificationRepository.save(notif);
    }

    public void markAllAsRead(String email, String role) {
        if (role == null || role.trim().isEmpty()) {
            role = "RIDER";
        }
        final String finalRole = role.toUpperCase();
        List<NotificationEntity> unread = notificationRepository.findByRecipientEmailAndIsReadFalse(email);
        List<NotificationEntity> toMark = unread.stream()
            .filter(n -> {
                String r = n.getRole();
                if ("CAPTAIN".equals(finalRole)) {
                    return "CAPTAIN".equalsIgnoreCase(r);
                } else {
                    return r == null || r.trim().isEmpty() || "RIDER".equalsIgnoreCase(r);
                }
            })
            .collect(Collectors.toList());
        toMark.forEach(n -> { n.setRead(true); n.setReadAt(LocalDateTime.now()); });
        notificationRepository.saveAll(toMark);
    }

    public void deleteNotification(String notificationId) {
        notificationRepository.deleteById(notificationId);
        log.info("Notification {} deleted", notificationId);
    }

    public List<NotificationResponse> getNotifications(String email, String role) {
        if (role == null || role.trim().isEmpty()) {
            role = "RIDER";
        }
        final String finalRole = role.toUpperCase();
        
        List<NotificationEntity> allNotifs = notificationRepository.findByRecipientEmailOrderByCreatedAtDesc(email);
        
        List<NotificationEntity> filteredNotifs = allNotifs.stream()
            .filter(n -> {
                String r = n.getRole();
                if ("CAPTAIN".equals(finalRole)) {
                    return "CAPTAIN".equalsIgnoreCase(r);
                } else {
                    return r == null || r.trim().isEmpty() || "RIDER".equalsIgnoreCase(r);
                }
            })
            .collect(Collectors.toList());

        long unreadCount = filteredNotifs.stream().filter(n -> !n.isRead()).count();

        return filteredNotifs.stream()
            .map(n -> NotificationResponse.builder()
                .notificationId(n.getId())
                .title(n.getTitle())
                .message(n.getMessage())
                .type(n.getType())
                .amount(n.getAmount())
                .isRead(n.isRead())
                .unreadCount(unreadCount)
                .createdAt(n.getCreatedAt())
                .build())
            .collect(Collectors.toList());
    }
}
