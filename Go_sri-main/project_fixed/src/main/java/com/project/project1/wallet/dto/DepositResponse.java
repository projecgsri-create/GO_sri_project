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
public class DepositResponse {
    private String email;
    private Double amountAdded;
    private Double previousBalance;
    private Double newBalance;
    private String transactionId;
    private String message;
    private LocalDateTime timestamp;
}
