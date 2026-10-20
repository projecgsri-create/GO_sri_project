package com.project.project1.rider.RiderDTO.forgetpasswordModul;

import com.fasterxml.jackson.annotation.JsonAlias;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
public class sendOTPRequestForgertpassword {

       @NotBlank(message = "Email is required")
    @Email(message = "Invalid email format")
    @JsonAlias({"useremail", "userEmail"})
    private String email;

  
}
