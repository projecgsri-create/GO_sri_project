package com.project.project1.rider.RiderDTO;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Data;

@Data
public class LoginOTPverify {

    @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    @JsonAlias({"useremail", "userEmail"})
    private String useremail;

    @NotBlank(message = "OTP is required")
    @Pattern(regexp = "\\d{4}", message = "OTP must be 4 digits")
    private String otp;
}