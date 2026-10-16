package com.project.project1.Captaineverify_onSecond_app;

import java.util.List;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class CaptioneVerifyService {

    @Autowired
    private CaptioneVerifyResposotory resposotory;

    public Optional<CaptoineVerifyEntity> sevalldata(CaptoineVerifyEntity captianedata) {

        return Optional.of(resposotory.save(captianedata));
    }

    public List<CaptoineVerifyEntity> findAll() {
        return resposotory.findAll();
    }

}
