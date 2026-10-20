package com.project.project1.rider.RiderDTO.forgetpasswordModul;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
public class ResetPasswordDto {
    private String useremail;

    private String password;
    private String confirmPassword;

  
}
