package com.project.project1.Stock_admin;

import java.util.Optional;

import org.apache.hc.client5.http.auth.AuthStateCacheable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import io.swagger.v3.oas.annotations.parameters.RequestBody;

@Service 
public class StockService {

    @Autowired 
    private Stockrepository repo;

    public String save_data(@RequestBody Stockadmin userdata)
    {
        Optional<Stockadmin> data= repo.findByUseremail(userdata.getUseremail());
        if(data.isPresent())
        {
            return "User already exist";
        }
        else{
            repo.save(userdata);
            return "User data saved successfully";
        }
    }

   
    
}
