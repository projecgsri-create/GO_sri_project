package com.project.project1.Captaineverify_onSecond_app;

import org.springframework.data.mongodb.repository.MongoRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface CaptioneVerifyResposotory extends MongoRepository<CaptoineVerifyEntity, String> {

}
