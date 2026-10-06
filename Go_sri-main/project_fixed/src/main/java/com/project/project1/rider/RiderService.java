package com.project.project1.rider;

import java.io.IOException;
import java.util.Base64;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class RiderService {

    @Autowired
    RiderRepository riderRepository;

    @Autowired
    RiderprofileRepository riderProfileRepository;

    @Autowired
    PasswordEncoder passwordEncoder;

    public RiderEntity savedata(RiderEntity u) {
        return riderRepository.save(u);
    }

    public RiderEntity loginUser(String email, String password) {
        Optional<RiderEntity> optionalRider = riderRepository.findByUseremail(email);
        if (optionalRider.isPresent()) {
            RiderEntity rider = optionalRider.get();
            String dbPass = rider.getPassword();
            if (dbPass != null) {
                if (passwordEncoder.matches(password, dbPass) || password.equals(dbPass)) {
                    // Auto-encrypt plain text password to BCrypt
                    if (!dbPass.startsWith("$2a$") && !dbPass.startsWith("$2b$") && !dbPass.startsWith("$2y$")) {
                        rider.setPassword(passwordEncoder.encode(password));
                        rider.setConformpassword(passwordEncoder.encode(password));
                        riderRepository.save(rider);
                    }
                    return rider;
                }
            }
        }
        return null;
    }

    public RiderProfile saveProfile(RiderProfile riderProfile, MultipartFile imageFile) throws IOException {
        if (imageFile != null && !imageFile.isEmpty()) {
            String base64Image = convertToBase64(imageFile);
            riderProfile.setProfileImage(base64Image);
            riderProfile.setImageType(imageFile.getContentType());
            riderProfile.setImageSize(imageFile.getSize());
        }

        // Also update userName and phone_no in RiderEntity
        Optional<RiderEntity> optionalRider = riderRepository.findByUseremail(riderProfile.getUserEmail());
        if (optionalRider.isPresent()) {
            RiderEntity rider = optionalRider.get();
            rider.setUserName(riderProfile.getUserName());
            rider.setPhone_no(riderProfile.getPhoneNo());
            riderRepository.save(rider);
        }

        return riderProfileRepository.save(riderProfile);
    }

    private String convertToBase64(MultipartFile file) throws IOException {
        byte[] fileBytes = file.getBytes();
        return Base64.getEncoder().encodeToString(fileBytes);
    }

    public RiderProfile getProfileByEmail(String email) {
        Optional<RiderProfile> profile = riderProfileRepository.findByUserEmail(email);
        return profile.orElse(null);
    }

    public RiderProfile updateProfile(String email, RiderProfile riderProfile, MultipartFile imageFile)
            throws IOException {
        Optional<RiderProfile> existingProfile = riderProfileRepository.findByUserEmail(email);

        // Also update userName and phone_no in RiderEntity
        Optional<RiderEntity> optionalRider = riderRepository.findByUseremail(email);
        if (optionalRider.isPresent()) {
            RiderEntity rider = optionalRider.get();
            rider.setUserName(riderProfile.getUserName());
            rider.setPhone_no(riderProfile.getPhoneNo());
            riderRepository.save(rider);
        }

        if (existingProfile.isPresent()) {
            RiderProfile profile = existingProfile.get();
            profile.setUserName(riderProfile.getUserName());
            profile.setPhoneNo(riderProfile.getPhoneNo());
            profile.setUserEmail(riderProfile.getUserEmail());
            profile.setStreet(riderProfile.getStreet());
            profile.setCity(riderProfile.getCity());
            profile.setDistrict(riderProfile.getDistrict());
            profile.setState(riderProfile.getState());
            if (imageFile != null && !imageFile.isEmpty()) {
                String base64Image = convertToBase64(imageFile);
                profile.setProfileImage(base64Image);
                profile.setImageType(imageFile.getContentType());
                profile.setImageSize(imageFile.getSize());
            }
            return riderProfileRepository.save(profile);
        } else {
            return saveProfile(riderProfile, imageFile);
        }
    }

    public RiderEntity updatePassword(String email, String password, String confirmPassword) {
        Optional<RiderEntity> optionalRider = riderRepository.findByUseremail(email);
        if (optionalRider.isPresent()) {
            RiderEntity rider = optionalRider.get();
            rider.setPassword(passwordEncoder.encode(password));
            rider.setConformpassword(passwordEncoder.encode(confirmPassword));
            return riderRepository.save(rider);
        }
        return null;
    }

    public boolean forgetpassword(String userEmail) {
        Optional<RiderEntity> checkEmail = riderRepository.findByUseremail(userEmail);
        return checkEmail.isPresent();
    }

    public boolean isEmailWithPasswordSet(String userEmail) {
        Optional<RiderEntity> optionalRider = riderRepository.findByUseremail(userEmail);
        if (optionalRider.isPresent()) {
            RiderEntity rider = optionalRider.get();
            return rider.getPassword() != null && !rider.getPassword().isEmpty();
        }
        return false;
    }

    public Optional<RiderEntity> getUserByEmail(String email) {
        return riderRepository.findByUseremail(email);
    }
}
