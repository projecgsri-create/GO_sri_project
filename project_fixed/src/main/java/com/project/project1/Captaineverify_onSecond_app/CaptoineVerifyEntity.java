package com.project.project1.Captaineverify_onSecond_app;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import lombok.Data;

@Data
@Document("Capatine_verify")
public class CaptoineVerifyEntity {

    @Id
    private String id;

    @Indexed
    @Field("user_name")
    private String username;

    @Indexed
    @Field("captaine_can_ride_the_city")
    private String city;

    @Indexed
    @Field("user_mobile_number")
    private String mobileno;

    @Indexed
    @Field("Status_verification")
    private String status;

    private Double averageRating;
    private Integer completedRides;
    
    // Storing email to fetch from Ridersign easily
    private String email;
}
