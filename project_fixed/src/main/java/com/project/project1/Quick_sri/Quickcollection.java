package com.project.project1.Quick_sri;

import java.lang.foreign.Linker.Option;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.apache.hc.core5.http.HttpStatus;
import org.springframework.boot.actuate.web.exchanges.HttpExchange.Principal;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import com.fasterxml.jackson.annotation.JsonAlias;

import io.swagger.v3.oas.annotations.Operation;
import lombok.Data;


@Document(collection = "quickcollection")
@Data
public class Quickcollection {


    public static final List<String> ALLOWED_CATEGORIES = List.of(
            "Fruits & Vegetables",
            "Dairy & Breakfast",
            "Staples & Grains",
            "Snacks & Biscuits",
            "Beverages",
            "Household Essentials");

    @Id
    private String id;

    @Indexed(unique = true)
    private String productId;

   
   
    @Indexed(unique = true, sparse = true)
    private String skuCode;

    
    private String productName;

    
    private String brand;

    
    private String category;

    
    private String unit;

    
    private String description;

    
    private double mrp;

    
    @JsonAlias("sellingPrice")
    private double price;

    
    @JsonAlias("initialStock")
    private int stock;

    
    private int lowStockThreshold;

    
    private boolean active = true;

  
    private List<String> images = new ArrayList<>();

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

  
    @Transient
    public int getDiscountPercent() {
        if (mrp <= 0 || price >= mrp) {
            return 0;
        }
        return (int) Math.round((mrp - price) * 100.0 / mrp);
    }

  
    @Transient
    public String getDiscountLabel() {
        int d = getDiscountPercent();
        return d > 0 ? d + "% OFF" : "";
    }

  public String validateAndNormalize() {
 
        if (isBlank(productName)) return "Product name is required";
        if (isBlank(brand)) return "Brand is required";
        if (isBlank(skuCode)) return "SKU code is required";
        if (isBlank(category)) return "Category is required";
        if (isBlank(unit)) return "Pack size / unit is required";
 
        // category ko dropdown wali exact spelling me badlo
        String matched = null;
        for (String c : ALLOWED_CATEGORIES) {
            if (c.equalsIgnoreCase(category.trim())) {
                matched = c;
                break;
            }
        }
        if (matched == null) {
            return "Invalid category. Allowed: " + String.join(", ", ALLOWED_CATEGORIES);
        }
 
        if (mrp <= 0) return "MRP must be greater than 0";
        if (price <= 0) return "Selling price must be greater than 0";
        if (price > mrp) return "Selling price cannot be more than MRP";
        if (stock < 0) return "Stock cannot be negative";
        if (lowStockThreshold < 0) return "Low-stock threshold cannot be negative";
 
        productName = productName.trim();
        brand = brand.trim();
        unit = unit.trim();
        category = matched;
        description = description == null ? "" : description.trim();
        skuCode = skuCode.trim().toUpperCase();
        productId = skuCode; // SKU hi product ka unique id
 
        return null;
    }
 
    private static boolean isBlank(String s) {
        return s == null || s.trim().isEmpty();
    }


 
   
}