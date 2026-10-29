package com.project.project1.Stock_admin;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;

import lombok.Data;

@Data
public class Stockadmin {

     @Id private String id;
    @Indexed(unique = true) private String useremail;
    private String name;
    private String passwordHash;    
    private boolean active = true;
    
}
