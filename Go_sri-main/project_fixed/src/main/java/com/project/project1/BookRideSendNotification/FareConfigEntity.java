package com.project.project1.BookRideSendNotification;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Document("fare_configurations")
public class FareConfigEntity {
    @Id
    private String id;

    @Indexed(unique = true)
    @Field("rideType")
    private String rideType;

    @Field("label")
    private String label;

    @Field("baseFare")
    private double baseFare;

    @Field("perKmRate")
    private double perKmRate;

    @Field("minimumFare")
    private double minimumFare;
}
