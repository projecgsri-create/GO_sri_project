package com.project.project1.Quick_sri;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;

import lombok.Data;

@Data
public class Quickcollection {
      @Id
    private String id;
 
    @Indexed(unique = true)
    private String productId;
 
    private String productName;
    private String description;
    private String category;
    private String brand;
    private String unit;          // jaise "500 g", "1 L", "6 pcs"
    private double price;         // selling price
    private Double mrp;           // original price (optional)
    private int stock;
    private List<String> images = new ArrayList<>();
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    
}
