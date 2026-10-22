package com.project.project1.captain;

import java.io.IOException;
import java.util.Base64;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class CaptainService {

    @Autowired
    private CaptainRepository captainRepository;

    @Autowired
    private CaptainProfileRepository captainProfileRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    public boolean checkCaptainPassword(String useremail) {
        Optional<Captain> optionalCaptain = captainRepository.findByUseremail(useremail);
        if (optionalCaptain.isPresent()) {
            Captain captain = optionalCaptain.get();
            if (captain.getPassword() != null && !captain.getPassword().isEmpty()) {
                return true;
            }
        }
        return false;
    }

    public Captain updateCaptainPassword(String email, String password, String confirmPassword) {
        Optional<Captain> optionalCaptain = captainRepository.findByUseremail(email);
        if (optionalCaptain.isPresent()) {
            Captain captain = optionalCaptain.get();
            captain.setPassword(passwordEncoder.encode(password));
            captain.setConformpassword(passwordEncoder.encode(confirmPassword));
            return captainRepository.save(captain);
        }
        return null;
    }

    public boolean validateCaptainCredentials(String email, String password) {
        Optional<Captain> optionalCaptain = captainRepository.findByUseremail(email);
        if (optionalCaptain.isPresent()) {
            Captain captain = optionalCaptain.get();
            String dbPass = captain.getPassword();
            if (dbPass != null) {
                if (passwordEncoder.matches(password, dbPass) || password.equals(dbPass)) {
                    // Auto-encrypt plain text password to BCrypt
                    if (!dbPass.startsWith("$2a$") && !dbPass.startsWith("$2b$") && !dbPass.startsWith("$2y$")) {
                        captain.setPassword(passwordEncoder.encode(password));
                        captain.setConformpassword(passwordEncoder.encode(password));
                        captainRepository.save(captain);
                    }
                    return true;
                }
            }
        }
        return false;
    }

    public CaptainProfile saveProfile(CaptainProfile captainProfile, MultipartFile imageFile) throws IOException {
        if (imageFile != null && !imageFile.isEmpty()) {
            String base64Image = convertToBase64(imageFile);
            captainProfile.setProfileImage(base64Image);
            captainProfile.setImageType(imageFile.getContentType());
            captainProfile.setImageSize(imageFile.getSize());
        }

        Optional<Captain> optionalCaptain = captainRepository.findByUseremail(captainProfile.getUserEmail());
        if (optionalCaptain.isPresent()) {
            Captain captain = optionalCaptain.get();
            captain.setUserName(captainProfile.getUserName());
            
            captain.setRideType(captainProfile.getRideType());
            captainRepository.save(captain);
        }

        return captainProfileRepository.save(captainProfile);
    }

    private String convertToBase64(MultipartFile file) throws IOException {
        byte[] fileBytes = file.getBytes();
        return Base64.getEncoder().encodeToString(fileBytes);
    }

  public CaptainProfile updateProfile(String email, CaptainProfile captainProfile, MultipartFile imageFile)
            throws IOException {
        
        // 1. Check karein ki profile pehle se hai ya nahi
        Optional<CaptainProfile> existingProfile = captainProfileRepository.findByUserEmail(email);

        // 2. Captain entity mein bhi name update karein agar available ho
        Optional<Captain> optionalCaptain = captainRepository.findByUseremail(email);
        if (optionalCaptain.isPresent()) {
            Captain captain = optionalCaptain.get();
            captain.setUserName(captainProfile.getUserName());
            captainRepository.save(captain);
        }

        CaptainProfile profile;

        if (existingProfile.isPresent()) {
            // Agar profile pehle se bani hai toh purani wali nikal kar update karein
            profile = existingProfile.get();
            profile.setUserName(captainProfile.getUserName());
            profile.setUserEmail(captainProfile.getUserEmail());
            profile.setData_of_birth(captainProfile.getData_of_birth());
            profile.setWhereyourwanttorider(captainProfile.getWhereyourwanttorider());
            profile.setGender(captainProfile.getGender());
        } else {
            // Agar pehle se nahi hai toh nayi profile use karein
            profile = captainProfile;
            profile.setUserEmail(email);
        }

        // 3. Image handle karein (agar image aayi hai toh)
        if (imageFile != null && !imageFile.isEmpty()) {
            String base64Image = convertToBase64(imageFile); // Aapka helper method
            profile.setProfileImage(base64Image);
            profile.setImageType(imageFile.getContentType());
            profile.setImageSize(imageFile.getSize());
        }

        // 4. Final save database mein
        return captainProfileRepository.save(profile);
    }
}
