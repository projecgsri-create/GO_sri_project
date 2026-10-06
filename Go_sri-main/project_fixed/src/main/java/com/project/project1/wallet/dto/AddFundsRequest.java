package com.project.project1.wallet.dto;

import lombok.Data;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

@Data
public class AddFundsRequest {
    @NotNull(message = "Amount required hai")
    @Positive(message = "Amount positive hona chahiye")
    @Max(value = 100000, message = "Ek baar mein max ₹1,00,000 add kar sakte ho")
    private Double amount;
    
    private String role;
}
