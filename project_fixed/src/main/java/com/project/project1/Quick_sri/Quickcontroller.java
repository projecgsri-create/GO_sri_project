package com.project.project1.Quick_sri;

import java.security.Principal;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import org.springframework.web.bind.annotation.RequestBody;

@RestController 
public class Quickcontroller {

    @Autowired 
    private Quickservice ser;
    

    @PostMapping("/add")
    public String add_data(@RequestBody Quickcollection data,Principal principal)
    {
        return ser.save_product_data(data);
    }

    
}
