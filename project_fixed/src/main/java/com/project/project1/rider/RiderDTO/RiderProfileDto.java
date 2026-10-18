package com.project.project1.rider.RiderDTO;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data

public class RiderProfileDto {
    private String userName;
    private String phoneNo;
    private String userEmail;
    private String email;
    private String street;
    private String city;
    private String district;
    private String state;

    public String getUserEmail() {
        return userEmail != null && !userEmail.isEmpty() ? userEmail : email;
    }
}
