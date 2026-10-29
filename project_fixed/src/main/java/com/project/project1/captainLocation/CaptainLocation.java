package com.project.project1.captainLocation;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.index.CompoundIndexes;
import org.springframework.data.mongodb.core.index.GeoSpatialIndexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;

import lombok.Getter;
import lombok.Setter;

// FIX: Changed from @Data to @Getter/@Setter.
// @Data on a class with boolean fields named "isXxx" causes Lombok to generate
// isIsXxx() getters and setIsXxx() setters, which Spring Data MongoDB cannot
// map to the MongoDB field named "isXxx". This was causing isAvailable and
// isDocumentApproved to always be read/written incorrectly (defaulting to true/false
// instead of the stored value), making all captains appear ONLINE.
@Getter
@Setter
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

    // FIX: renamed from isAvailable -> available so Lombok generates
    // getAvailable()/setAvailable(). Spring Data then correctly maps this
    // to the MongoDB field "isAvailable" via the @Field annotation.
    // Default changed to false – explicitly set on every save.
    @Field("isAvailable")
    private boolean available = false;

    // FIX: Changed from primitive long to boxed Long so the null-check
    // in autoOfflineStaleCaptains() (lastUpdated == null) actually works.
    @Field("lastUpdated")
    private Long lastUpdated;

    @Field("averageRating")
    private Double averageRating = 0.0;

    @Field("completedRides")
    private Integer completedRides = 0;

    @Field("rideType")
    private String rideType = "bike";

    // FIX: renamed from isDocumentApproved -> documentApproved for the same
    // Lombok boolean naming reason as above.
    @Field("isDocumentApproved")
    private boolean documentApproved = false;
}
