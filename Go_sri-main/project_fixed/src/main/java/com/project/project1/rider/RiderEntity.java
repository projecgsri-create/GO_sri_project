package com.project.project1.rider;

import lombok.Data;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

@Data
@Document(collection = "riders")
public class RiderEntity {
    @Id
    private String id;
    private String userName;
    private String useremail;
    private String phone_no;
    private String gender;
    private String password;
    private String conformpassword;
    private Double walletBalance = 500.0;
}
