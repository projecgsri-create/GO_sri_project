package com.project.project1.captain;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import lombok.Data;

@Document(collection = "captain_profiles")
@Data
public class CaptainProfile {
    @Id
    private String id;
    private String userName;
    private String phoneNo;
    private String userEmail;
    private String street;
    private String city;
    private String district;
    private String state;
    private String profileImage;
    private String imageType;
    private Long imageSize;
    private String rideType = "bike";
}
