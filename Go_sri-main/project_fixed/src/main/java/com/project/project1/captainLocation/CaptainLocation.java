package com.project.project1.captainLocation;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.GeoSpatialIndexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import lombok.Data;

@Data
@Document("captain_locations")
@CompoundIndexes({
    @CompoundIndex(name = "email_idx", def = "{'email': 1}", unique = true)
})
public class CaptainLocation {

    @Id
    private String id;

    @Field("email")
    private String email;

    @Field("username")
    private String username;

    @Field("phone")
    private String phone;

    @Field("city")
    private String city;

    @GeoSpatialIndexed
    @Field("location")
    private double[] location; // [longitude, latitude] - MongoDB GeoJSON format

    @Field("lat")
    private double lat;

    @Field("lng")
    private double lng;

    @Field("status")
    private String status; // ONLINE, OFFLINE, BUSY

    @Field("isAvailable")
    private boolean isAvailable = true;

    @Field("lastUpdated")
    private long lastUpdated;

    @Field("averageRating")
    private Double averageRating = 0.0;

    @Field("completedRides")
    private Integer completedRides = 0;

    @Field("rideType")
    private String rideType = "bike";

    @Field("isDocumentApproved")
    private boolean isDocumentApproved = false;
}
