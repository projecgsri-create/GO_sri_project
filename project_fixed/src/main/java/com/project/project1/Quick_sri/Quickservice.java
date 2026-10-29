package com.project.project1.Quick_sri;

import java.lang.foreign.Linker.Option;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;


@Service 
public class Quickservice {

    

    @Autowired 
    private QuicksriRepositoy repo;


    public String save_product_data(Quickcollection data) {

        Optional<Quickcollection> productid = this.repo.findByProductId(data.getProductId());
        if(productid.isPresent())
        {
            return "Product already exists";
        }
        else{
            this.repo.save(data);
            return "Product added successfully";
        }
        
    
    }

    
}
