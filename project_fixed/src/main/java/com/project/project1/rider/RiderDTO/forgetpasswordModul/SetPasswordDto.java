package com.project.project1.rider.RiderDTO.forgetpasswordModul;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
public class SetPasswordDto {
    private String useremail;

    private String password;
    private String confirmPassword;

    public String getUseremail() {
        return useremail != null && !useremail.isEmpty() ? useremail : "Enter the email in the input filed";
    }

    public String getConformpassword() {
        return confirmPassword != null && !confirmPassword.isEmpty() ? confirmPassword : "Enter the confrom password";
    }
}
