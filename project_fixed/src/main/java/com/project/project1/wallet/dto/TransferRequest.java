package com.project.project1.wallet.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Data;

@Data
public class TransferRequest {
    @NotBlank
    private String captainEmail;

    @NotNull @Positive
    private Double amount;

    private String rideId;
    
    private Integer rating;
}
