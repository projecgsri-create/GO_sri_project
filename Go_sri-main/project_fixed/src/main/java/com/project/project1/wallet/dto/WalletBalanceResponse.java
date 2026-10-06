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
public class WalletBalanceResponse {
    private String email;
    private Double balance;
    private String currency;
    private LocalDateTime lastUpdated;
}
