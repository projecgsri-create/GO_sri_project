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
@Document(collection = "wallet_transactions")
public class WalletTransactionEntity {
    @Id
    private String id;
    private String senderEmail;
    private String receiverEmail;
    private Double amount;
    private String rideId;
    private String type; // CREDIT or DEBIT
    private String role; // RIDER or CAPTAIN
    private String status;
    private String description;
    private LocalDateTime timestamp;
}
