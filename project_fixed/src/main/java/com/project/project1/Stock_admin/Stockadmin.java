package com.project.project1.Stock_admin;

import java.time.LocalDateTime;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import lombok.Data;

// Collection ka naam wahi hai jo pehle tha (class name se banta tha), isliye purana data safe rahega
@Document(collection = "stockadmin")
@Data
public class Stockadmin {

    @Id
    private String id;

    // Hamesha chhote letters me save hota hai (service karti hai)
    @Indexed(unique = true)
    private String useremail;

    private String name;

    // BCrypt hash. Asli password kabhi save nahi hota
    private String passwordHash;

    // false kar do to ye admin login nahi kar paayega aur refresh bhi band ho jayega
    private boolean active = true;

    private LocalDateTime createdAt;
    private LocalDateTime lastLoginAt;
}