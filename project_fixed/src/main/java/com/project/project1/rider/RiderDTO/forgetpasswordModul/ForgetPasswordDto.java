package com.project.project1.rider.RiderDTO.forgetpasswordModul;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
public class ForgetPasswordDto {
    private String email;

    public String getEmail() {
        return email != null && !email.isEmpty() ? email : "Enter the input filed ";
    }
}
