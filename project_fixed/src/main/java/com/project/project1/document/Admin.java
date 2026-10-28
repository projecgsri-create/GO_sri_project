package com.project.project1.document;

import org.springframework.data.annotation.Id;

import lombok.Data;

@Data
public class Admin {
    
    @Id 
    private String id;
    private String username;
    private String password;

}
