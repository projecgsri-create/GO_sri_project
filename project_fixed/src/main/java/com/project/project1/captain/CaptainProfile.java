package com.project.project1.captain;

import java.time.LocalDate;

import javax.annotation.processing.Generated;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import lombok.Data;

@Document(collection = "captain_profiles")
@Data
public class CaptainProfile {

    @Id 
    private String id;
    private String userName;
    private String userEmail;
    private String phone_no;
    private String gender;
    private String password;
    private String conformpassword;
    private Double walletBalance = 500.0;
    private Double averageRating = 0.0;
    private Integer totalRatingsCount = 0;
    private Integer completedRides = 0;
    private LocalDate data_of_birth;
    private String whereyourwanttorider;
    private String profileImage;
    private String imageType;
    private Long imageSize;
    private String rideType ;
}
