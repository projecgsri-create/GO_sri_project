package com.project.project1.rider.RiderDTO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data

public class SendOtpDto {
    private String useremail;
    private String email;

    public String getUseremail() {
        return useremail != null && !useremail.isEmpty() ? useremail : email;
    }
}
