package com.project.project1.BookRideSendNotification;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import lombok.Data;

@Data

@Document("BookRide_By_User")
public class BookRideEntity {
    @Id
    private String id;

    @Indexed @Field("UserName")
    private String userName;
    @Indexed @Field("MobileNo")
    private String mobileNo;
    @Indexed @Field("Pickup")
    private String pickup;
    @Indexed @Field("Drop")
    private String drop;
    @Indexed @Field("riderDistance")
    private String riderDistance;
    @Indexed @Field("offer")
    private String offer;
    @Indexed @Field("captainEmail")
    private String captainEmail;
    @Indexed @Field("riderEmail")
    private String riderEmail;

    @Field("seenByCaptain")
    private boolean seenByCaptain = false;
    @Field("seenByRider")
    private boolean seenByRider = true;
    @Field("removedByCaptain")
    private boolean removedByCaptain = false;
    @Field("removedByRider")
    private boolean removedByRider = false;

    @Indexed @Field("status")
    private String status;
    @Field("rideType")
    private String rideType;
    @Field("pickupLat")
    private Double pickupLat;
    @Field("pickupLng")
    private Double pickupLng;
    @Field("dropLat")
    private Double dropLat;
    @Field("dropLng")
    private Double dropLng;
    @Field("createdAt")
    private java.time.LocalDateTime createdAt;
    @Field("updatedAt")
    private java.time.LocalDateTime updatedAt;

    @org.springframework.data.annotation.Transient
    private String captainName;
    @org.springframework.data.annotation.Transient
    private String captainMobile;
}
