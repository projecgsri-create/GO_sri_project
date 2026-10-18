package com.project.project1.rider.RiderDTO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data

public class RiderLoginDto {

    private String useremail;   // <- ye missing tha
    private String password;

    public String getUseremail() {
        return useremail != null && !useremail.isEmpty() ? useremail :"data are not available";
    }
}
