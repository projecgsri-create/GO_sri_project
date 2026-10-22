package com.project.project1.Captaineverify_onSecond_app;

import java.util.List;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.view.RedirectView;
import com.project.project1.document.DoucmentUpload;
import com.project.project1.document.DocumentServies;
import com.project.project1.captain.Captain;
import com.project.project1.captain.CaptainProfile;
import com.project.project1.captain.CaptainProfileRepository;
import com.project.project1.captain.CaptainRepository;

@RestController
public class ControllerCaptaineVerify {

    @Autowired
    private CaptioneVerifyService service;
    @Autowired
    private DocumentServies documentServies;
    @Autowired
    private CaptainRepository captainRepository;

    @Autowired
    private CaptainProfileRepository captaineProfileRepository;

    @GetMapping("/saveCaptaineVerifiction")
    public RedirectView savealldata(@RequestParam("email") String email) {
        Optional<Captain> captainOpt = captainRepository.findByUseremail(email);
        Optional<DoucmentUpload> docOpt = documentServies.getLatestByEmail(email);
        Optional<CaptainProfile> captainProfileOpt = captaineProfileRepository.findByUserEmail(email);
        
        if (captainOpt.isPresent() && docOpt.isPresent()) {
            Captain captainData = captainOpt.get();
            DoucmentUpload doucmentUpload = docOpt.get();
            CaptainProfile captaineProfile = captainProfileOpt.get();
            CaptoineVerifyEntity captaineverification = new CaptoineVerifyEntity();
            captaineverification.setUsername(captainData.getUserName());
            captaineverification.setMobileno(captainData.getPhone_no());
            captaineverification.setStatus(doucmentUpload.getVerificationStatus());
            captaineverification.setCity(captaineProfile.getWhereyourwanttorider());
            captaineverification.setEmail(email);
            if ("APPROVED".equalsIgnoreCase(doucmentUpload.getVerificationStatus()) ||
                    "Approve".equalsIgnoreCase(doucmentUpload.getVerificationStatus())) {
                service.sevalldata(captaineverification);
            }
        }
        return new RedirectView("/read_data");
    }

    @GetMapping("/read_data")
    public ResponseEntity<List<CaptoineVerifyEntity>> read_data_string() {
        List<CaptoineVerifyEntity> list = service.findAll();
        for (CaptoineVerifyEntity entity : list) {
            if (entity.getEmail() != null) {
                Optional<Captain> captainOpt = captainRepository.findByUseremail(entity.getEmail());
                if (captainOpt.isPresent()) {
                    Captain captain = captainOpt.get();
                    entity.setAverageRating(captain.getAverageRating() != null ? captain.getAverageRating() : 0.0);
                    entity.setCompletedRides(captain.getCompletedRides() != null ? captain.getCompletedRides() : 0);
                }
            } else {
                Optional<Captain> captainOpt = captainRepository.findAll().stream()
                        .filter(r -> entity.getMobileno().equals(r.getPhone_no())).findFirst();
                if (captainOpt.isPresent()) {
                    Captain captain = captainOpt.get();
                    entity.setAverageRating(captain.getAverageRating() != null ? captain.getAverageRating() : 0.0);
                    entity.setCompletedRides(captain.getCompletedRides() != null ? captain.getCompletedRides() : 0);
                }
            }
        }
        return ResponseEntity.ok(list);
    }
}
