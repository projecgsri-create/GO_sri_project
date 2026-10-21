package com.project.project1.captain.CaptaineDTO;

import java.time.LocalDate;

import com.fasterxml.jackson.annotation.JsonAlias;

import lombok.Data;

@Data
public class welcometotherteam {
    private String userName;
    private LocalDate dateOfBirth;
    private String whereyourwanttorider;
    private String gender;

     @JsonAlias({"email", "userEmail"})
    private String useremail;  

}