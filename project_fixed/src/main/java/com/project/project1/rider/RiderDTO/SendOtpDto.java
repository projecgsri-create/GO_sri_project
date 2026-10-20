package com.project.project1.rider.RiderDTO;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class SendOtpDto {

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    @JsonAlias({"useremail", "userEmail"})
    private String useremail;
}