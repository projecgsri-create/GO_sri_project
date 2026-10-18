package com.project.project1.rider.RiderDTO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data

public class RiderRegisterDto {
    private String userName;
    private String useremail;
    private String email;
    private String password;
    private String conformpassword;
    private String confirmPassword;

    public String getUseremail() {
        return useremail != null && !useremail.isEmpty() ? useremail : email;
    }

    public String getConformpassword() {
        return conformpassword != null && !conformpassword.isEmpty() ? conformpassword : confirmPassword;
    }
}
