package com.project.project1.rider.RiderDTO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
public class ForgetPasswordDto {
    private String email;
    private String useremail;
    private String otp;

    public String getEmail() {
        return email != null && !email.isEmpty() ? email : useremail;
    }
}
