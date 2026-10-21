package com.project.project1.captain;

import com.project.project1.jwt.JwtUtil;
import com.project.project1.document.DocumentServies;
import java.io.IOException;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

import com.project.project1.captain.CaptaineDTO.firstSendOTP;
import com.project.project1.captain.CaptaineDTO.welcometotherteam;
import com.project.project1.captain.CaptaineDTO.VerifyOTP;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@RestController
@Tag(name = "Captain Controller", description = "Captain Registration, Login, OTP, Password, ResetPassword and Profile REST APIs")
public class CaptainController {

    @Autowired
    CaptainService captainService;

    @Autowired
    CaptainRepository captainRepository;

    @Autowired
    CaptainProfileRepository captainProfileRepository;

    @Autowired
    private com.project.project1.config.EmailService emailService;

    @Autowired
    JwtUtil jwtUtil;

    @Autowired
    DocumentServies documentServies;

    public static final Map<String, String> storeOTP = new ConcurrentHashMap<>();
    public static final Map<String, Captain> tempCaptains = new ConcurrentHashMap<>();

    private String generateOtp() {
        return String.valueOf(1000 + new Random().nextInt(9000));
    }

    @Operation(summary = "Get Captain Registration Form Info")
    @GetMapping("/saveCaptaindata")
    public ResponseEntity<Map<String, Object>> getCaptains() {
        return ResponseEntity.ok(Map.of("status", "success", "message", "Captain registration endpoint"));
    }

    @Operation(summary = "1...... SEND THE OTP WAYA EMAIL ")
    @PostMapping("/SendOTPonemail")
    public ResponseEntity<Map<String, Object>> sendotp(@RequestBody firstSendOTP send) {
        Map<String, Object> response = new HashMap<>();
        String email = send.getEmail();
        String otp = generateOtp();

        storeOTP.put(email, otp);
        emailService.sendEmail(email, "OTP Verification - Project", "Your OTP is: " + otp);
        response.put("status", "success");
        response.put("message", "OTP sent");
        response.put("email", email);
        response.put("otp", otp);
        return ResponseEntity.ok(response);

    }

    @Operation(summary = "2...... verify the OPT that right or not ")
    @PostMapping("/verifyOTP")
    public ResponseEntity verifyOTP(@RequestBody VerifyOTP verify) {
        Map<String, Object> response = new HashMap<>();
        String email = verify.getEmail();
        String otp = verify.getOTP();
        String savedOtp = storeOTP.get(email);
        if (savedOtp != null && savedOtp.equals(otp)) {
            CaptainProfile data = new CaptainProfile();
            if (captainProfileRepository.findByUserEmail(email).isEmpty())
            {
            data.setUserEmail(email);
            captainProfileRepository.save(data);
            storeOTP.remove(email);
            response.put("status", "success");
            response.put("message", "OTP verified successfully");
            response.put("email", email);
            return ResponseEntity.ok(response);
            }
            else{
               //  captainProfileRepository.save(data);
            storeOTP.remove(email);
            response.put("status", "success");
            response.put("message", "already register");
            response.put("email", email);
            return ResponseEntity.ok(response);
            }
        }
        response.put("status", "error");
        response.put("message", "invalidOtp");
        return ResponseEntity.badRequest().body(response);
    }

    @Operation(summary = "Save Captain Data and Send OTP")
    @PostMapping("/saveCaptaindata")
    public ResponseEntity<Map<String, Object>> savedata(
            @RequestParam String userName,
            @RequestParam String useremail,
            @RequestParam String phone_no,
            @RequestParam String gender) {

        Map<String, Object> response = new HashMap<>();
        try {
            Captain u = new Captain();
            Optional<Captain> check = captainRepository.findByUseremail(useremail);
            u.setUserName(userName);
            u.setUseremail(useremail);
            u.setPhone_no(phone_no);
            u.setGender(gender);

            if (check.isPresent()) {
                if (captainService.checkCaptainPassword(useremail)) {
                    response.put("status", "error");
                    response.put("message", "accountExists");
                    return ResponseEntity.badRequest().body(response);
                }
            }

            tempCaptains.put(useremail, u);
            String otp = generateOtp();
            storeOTP.put(useremail, otp);
            emailService.sendEmail(useremail, "OTP Verification - Project", "Your OTP is: " + otp);

            response.put("status", "success");
            response.put("message", "OTP sent");
            response.put("email", useremail);
            response.put("otp", otp);
            return ResponseEntity.ok(response);

        } catch (Exception e) {
            e.printStackTrace();
            response.put("status", "error");
            response.put("message", e.getMessage() != null ? e.getMessage() : "Registration failed");
            return ResponseEntity.badRequest().body(response);
        }
    }

    @Operation(summary = "Show Captain OTP Page Info")
    @GetMapping("/captainotpverify")
    public ResponseEntity<Map<String, Object>> showOtpPage(@RequestParam String email,
            @RequestParam(required = false) String error) {
        Map<String, Object> resp = new HashMap<>();
        resp.put("status", "success");
        resp.put("email", email);
        String savedOtp = storeOTP.get(email);
        if (savedOtp != null) {
            resp.put("otp", savedOtp);
        }
        if (error != null)
            resp.put("error", error);
        resp.put("message", "Captain OTP verify endpoint");
        return ResponseEntity.ok(resp);
    }

    @Operation(summary = "OTP Verify karo")
    @PostMapping("/captainotpverify")
    public ResponseEntity<Map<String, Object>> verifyOtp(@RequestParam String otp, @RequestParam String email) {
        Map<String, Object> response = new HashMap<>();
        String savedOtp = storeOTP.get(email);
        if (savedOtp != null && savedOtp.equals(otp)) {
            storeOTP.remove(email);
            response.put("status", "success");
            response.put("message", "OTP verified successfully");
            response.put("email", email);
            return ResponseEntity.ok(response);
        }
        response.put("status", "error");
        response.put("message", "invalidOtp");
        return ResponseEntity.badRequest().body(response);
    }

    @Operation(summary = "Resend Captain OTP")
    @GetMapping("/captain/resendOtp")
    public ResponseEntity<Map<String, Object>> resendOtp(@RequestParam String email) {
        Map<String, Object> response = new HashMap<>();
        try {
            String otp = generateOtp();
            storeOTP.put(email, otp);
            emailService.sendEmail(email, "Resend OTP - Project", "Your OTP is: " + otp);
            response.put("status", "success");
            response.put("message", "OTP resent successfully");
            response.put("email", email);
            response.put("otp", otp);
            return ResponseEntity.ok(response);
        } catch (Exception e) {
            e.printStackTrace();
            response.put("status", "error");
            response.put("message", "failed");
            return ResponseEntity.status(500).body(response);
        }
    }

    @Operation(summary = "Show Set Password Page Info")
    @GetMapping("/captainsetpassword")
    public ResponseEntity<Map<String, Object>> getMethodName(@RequestParam String email) {
        return ResponseEntity
                .ok(Map.of("status", "success", "email", email, "message", "Captain set password endpoint"));
    }

    @Operation(summary = "Set Password after OTP Verification")
    @PostMapping("/captainsetpassword")
    public ResponseEntity<Map<String, Object>> setPassword(
            @RequestParam String email,
            @RequestParam String password,
            @RequestParam String conformpassword,
            HttpServletResponse response) {
        Map<String, Object> resp = new HashMap<>();
        if (!password.equals(conformpassword)) {
            resp.put("status", "error");
            resp.put("message", "passwordMismatch");
            return ResponseEntity.badRequest().body(resp);
        }

        try {
            if (tempCaptains.containsKey(email)) {
                Captain tempCaptain = tempCaptains.get(email);
                captainRepository.save(tempCaptain);
            }

            captainService.updateCaptainPassword(email, password, conformpassword);
            tempCaptains.remove(email);
            String token = jwtUtil.generateToken(email, "ROLE_CAPTAIN");
            Cookie jwtCookie = new Cookie("jwt", token);
            jwtCookie.setHttpOnly(true);
            jwtCookie.setPath("/");
            jwtCookie.setMaxAge(86400);
            response.addCookie(jwtCookie);

            Cookie expiryCookie = new Cookie("jwt_expiry", String.valueOf(System.currentTimeMillis() + 86400000));
            expiryCookie.setHttpOnly(false);
            expiryCookie.setPath("/");
            expiryCookie.setMaxAge(86400);
            response.addCookie(expiryCookie);

            resp.put("status", "success");
            resp.put("message", "Password set successfully");
            resp.put("token", token);
            resp.put("email", email);
            return ResponseEntity.ok(resp);
        } catch (Exception e) {
            e.printStackTrace();
            resp.put("status", "error");
            resp.put("message", e.getMessage() != null ? e.getMessage() : "Internal server error");
            return ResponseEntity.status(500).body(resp);
        }
    }

    @Operation(summary = "Show Captain Profile Page Info")
    @GetMapping("/captainprofile")
    public ResponseEntity<Map<String, Object>> captainprofile_show_page(@RequestParam String email) {
        return ResponseEntity.ok(Map.of("status", "success", "email", email, "message", "Captain profile endpoint"));
    }

    /*
     * @Operation(summary = "Get Captain Profile Data")
     * 
     * @GetMapping("/captainprofile/data")
     * public ResponseEntity<?> getCaptainProfileData(@RequestParam(required =
     * false) String email) {
     * try {
     * String loggedInEmail = getLoggedInUserEmail();
     * String targetEmail = (email != null && !email.trim().isEmpty()) ? email :
     * loggedInEmail;
     * if (!loggedInEmail.equalsIgnoreCase(targetEmail)) {
     * return ResponseEntity.status(403)
     * .body(Map.of("success", false, "message", "Access denied: Not authorized"));
     * }
     * Map<String, String> data = new HashMap<>();
     * Optional<Captain> optionalCaptain =
     * captainRepository.findByUseremail(targetEmail);
     * if (optionalCaptain.isPresent()) {
     * Captain captain = optionalCaptain.get();
     * data.put("userName", captain.getUserName());
     * data.put("phone_no", captain.getPhone_no());
     * data.put("useremail", captain.getUseremail());
     * }
     * Optional<CaptainProfile> optionalProfile =
     * captainProfileRepository.findByUserEmail(targetEmail);
     * if (optionalProfile.isPresent()) {
     * CaptainProfile profile = optionalProfile.get();
     * 
     * String street = profile.getStreet();
     * data.put("street", street != null ? street : "");
     * 
     * String city = profile.getCity();
     * data.put("city", city != null ? city : "");
     * 
     * String district = profile.getDistrict();
     * data.put("district", district != null ? district : "");
     * 
     * String state = profile.getState();
     * data.put("state", state != null ? state : "");
     * 
     * String profileImage = profile.getProfileImage();
     * data.put("profileImage", profileImage != null ? profileImage : "");
     * 
     * String imageType = profile.getImageType();
     * data.put("imageType", imageType != null ? imageType : "");
     * 
     * String rideType = profile.getRideType();
     * data.put("rideType", rideType != null ? rideType : "bike");
     * }
     * return ResponseEntity.ok(data);
     * } catch (Exception e) {
     * return ResponseEntity.status(403).body(Map.of("success", false, "message",
     * e.getMessage()));
     * }
     * }
     */
    private String currentEmailOrNull() {
    Authentication auth = SecurityContextHolder.getContext().getAuthentication();
    if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) return null;
    return auth.getName();
}

   @Operation(summary = "3........Save or Update Captain Profile with Image")
@PostMapping(value = "/captainprofile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
public ResponseEntity<Map<String, Object>> saveProfile(
        @RequestPart("data") String dataJson,
        @RequestPart(value = "profileImage", required = false) MultipartFile profileImage) {

    Map<String, Object> response = new HashMap<>();
    // Swagger "data" part ko text/plain bhejta hai, isliye String lekar khud JSON parse karte hain
    welcometotherteam wt;
    try {
        com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
        mapper.registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule());
        wt = mapper.readValue(dataJson, welcometotherteam.class);
    } catch (Exception e) {
        response.put("status", "error");
        response.put("message", "Invalid JSON in 'data': " + e.getMessage());
        return ResponseEntity.badRequest().body(response);
    }
    try {
        CaptainProfile getemail=new CaptainProfile();
            
        String email=getemail.getUserEmail();
            // login hai to token wala email

        if (email == null) {                            // sign-up: email body se
            email = wt.getUseremail() == null ? "" : wt.getUseremail().trim();
            if (email.isEmpty()) {
                response.put("status", "error");
                response.put("message", "Email is required");
                return ResponseEntity.badRequest().body(response);
            }
            // guard: captain registered ho, aur profile pehle se na bani ho
            if (captainRepository.findByUseremail(email).isEmpty()) {
                response.put("status", "error");
                response.put("message", "Captain not registered");
                return ResponseEntity.status(404).body(response);
            }
            if (captainProfileRepository.findByUserEmail(email)
                    .map(pr -> pr.getUserName() != null && !pr.getUserName().isBlank()).orElse(false)) {
                response.put("status", "error");
                response.put("message", "Profile already exists. Please login to update.");
                return ResponseEntity.status(403).body(response);
            }
        }

        CaptainProfile p = new CaptainProfile();
        p.setUserEmail(email);
        p.setUserName(wt.getUserName());
        p.setData_of_birth(wt.getDateOfBirth());
        p.setWhereyourwanttorider(wt.getWhereyourwanttorider());
        p.setGender(wt.getGender());

        captainService.updateProfile(email, p, profileImage);

        response.put("status", "success");
        response.put("message", "Profile saved successfully with image!");
        response.put("email", email);
        return ResponseEntity.ok(response);
    } catch (IOException e) {
        e.printStackTrace();
        response.put("status", "error");
        response.put("message", "uploadFailed");
        return ResponseEntity.status(500).body(response);
    }
}

    @Operation(summary = "Captain Logout")
    @GetMapping("/captainLogout")
    public ResponseEntity<Map<String, Object>> logout(HttpServletResponse response, HttpServletRequest request) {
        Cookie jwtCookie = new Cookie("jwt", "");
        jwtCookie.setHttpOnly(true);
        jwtCookie.setPath("/");
        jwtCookie.setMaxAge(0);
        response.addCookie(jwtCookie);

        Cookie expiryCookie = new Cookie("jwt_expiry", "");
        expiryCookie.setHttpOnly(false);
        expiryCookie.setPath("/");
        expiryCookie.setMaxAge(0);
        response.addCookie(expiryCookie);

        SecurityContextHolder.clearContext();
        jakarta.servlet.http.HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }

        Map<String, Object> resp = new HashMap<>();
        resp.put("status", "success");
        resp.put("message", "Logged out successfully");
        return ResponseEntity.ok(resp);
    }

    @Operation(summary = "Show Captain Login Page Info")
    @GetMapping("/login/captain")
    public ResponseEntity<Map<String, Object>> captainLogin(
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String error) {
        Map<String, Object> resp = new HashMap<>();
        resp.put("status", "success");
        if (email != null)
            resp.put("email", email);
        if (error != null)
            resp.put("error", error);
        resp.put("message", "Captain login endpoint");
        return ResponseEntity.ok(resp);
    }

    @Operation(summary = "Captain Login")
    @PostMapping("/login/captain")
    public ResponseEntity<Map<String, Object>> loginCaptains(
            @RequestParam String email,
            @RequestParam String password,
            HttpServletResponse response) {
        Map<String, Object> resp = new HashMap<>();
        boolean valid = captainService.validateCaptainCredentials(email, password);
        if (valid) {
            String token = jwtUtil.generateToken(email, "ROLE_CAPTAIN");
            Cookie jwtCookie = new Cookie("jwt", token);
            jwtCookie.setHttpOnly(true);
            jwtCookie.setPath("/");
            jwtCookie.setMaxAge(86400);
            response.addCookie(jwtCookie);

            Cookie expiryCookie = new Cookie("jwt_expiry", String.valueOf(System.currentTimeMillis() + 86400000));
            expiryCookie.setHttpOnly(false);
            expiryCookie.setPath("/");
            expiryCookie.setMaxAge(86400);
            response.addCookie(expiryCookie);

            resp.put("status", "success");
            resp.put("message", "Login successful");
            resp.put("token", token);
            resp.put("email", email);
            return ResponseEntity.ok(resp);
        }
        resp.put("status", "error");
        resp.put("message", "invalidCredentials");
        return ResponseEntity.badRequest().body(resp);
    }

    @Operation(summary = "Forget Password - Send OTP or Verify OTP Only OTP Verify karega")
    @PostMapping("/Captainforgetpassword")
    public ResponseEntity<Map<String, Object>> sendForgetOtp(
            @RequestParam String email,
            @RequestParam(required = false) String otp) {
        Map<String, Object> response = new HashMap<>();

        // If OTP is provided, verify it
        if (otp != null && !otp.trim().isEmpty()) {
            String savedOtp = storeOTP.get(email);
            if (savedOtp != null && savedOtp.equals(otp.trim())) {
                storeOTP.remove(email);
                response.put("status", "success");
                response.put("message", "OTP verified successfully");
                response.put("email", email);
                return ResponseEntity.ok(response);
            } else {
                response.put("status", "error");
                response.put("message", "invalidOtp");
                return ResponseEntity.badRequest().body(response);
            }
        }

        // If OTP is NOT provided, generate and send OTP
        Optional<Captain> userExists = captainRepository.findByUseremail(email);
        if (userExists.isPresent()) {
            String generatedOtp = String.valueOf(100000 + new Random().nextInt(900000));
            storeOTP.put(email, generatedOtp);
            emailService.sendEmail(email, "OTP for Password Reset - Project",
                    "Your OTP for password reset is: " + generatedOtp);
            response.put("status", "success");
            response.put("message", "OTP sent for password reset");
            response.put("email", email);
            response.put("otp", generatedOtp);
            return ResponseEntity.ok(response);
        }

        response.put("status", "error");
        response.put("message", "emailNotFound");
        return ResponseEntity.badRequest().body(response);
    }

    @Operation(summary = "Show Password Reset Page Info")
    @GetMapping("/captainResetPasswordCheck")
    public ResponseEntity<Map<String, Object>> redirectupdatepassString(@RequestParam String email) {
        return ResponseEntity
                .ok(Map.of("status", "success", "email", email, "message", "Captain password reset endpoint"));
    }

    @Operation(summary = "Reset Captain Password")
    @PostMapping("/captainResetPassword")
    public ResponseEntity<Map<String, Object>> updatepasswordString(
            @RequestParam String email,
            @RequestParam String password,
            @RequestParam String conformpassword) {
        Map<String, Object> response = new HashMap<>();
        Optional<Captain> checkemail = captainRepository.findByUseremail(email);
        if (checkemail.isPresent()) {
            if (password != null && conformpassword != null && password.equals(conformpassword)) {
                captainService.updateCaptainPassword(email, password, conformpassword);
                response.put("status", "success");
                response.put("message", "Password Reset Successfully");
                return ResponseEntity.ok(response);
            } else {
                response.put("status", "error");
                response.put("message", "passwordMismatch");
                return ResponseEntity.badRequest().body(response);
            }
        } else {
            response.put("status", "error");
            response.put("message", "emailNotFound");
            return ResponseEntity.badRequest().body(response);
        }
    }

    @Operation(summary = "Redirect to Captain Homepage Info")
    @GetMapping("/homepagecaptainredirect")
    public ResponseEntity<Map<String, Object>> homepagecaptainredirect(@RequestParam String email) {
        return ResponseEntity.ok(Map.of("status", "success", "email", email, "message", "Captain homepage endpoint"));
    }

    @Operation(summary = "Show Document Upload Form Info")
    @GetMapping("/document/upload")
    public ResponseEntity<Map<String, Object>> showUploadForm(@RequestParam(required = false) String email) {
        Map<String, Object> resp = new HashMap<>();
        resp.put("status", "success");
        if (email != null)
            resp.put("email", email);
        resp.put("message", "Captain document upload endpoint");
        return ResponseEntity.ok(resp);
    }

    @Operation(summary = "Upload Captain Documents")
    @PostMapping("/document/upload")
    public ResponseEntity<Map<String, Object>> uploadDocument(
            @RequestParam("useremail") String useremail,
            @RequestParam("you_want_City_ride") String youWantCityRide,
            @RequestParam("idproof") MultipartFile idProof,
            @RequestParam("RC") MultipartFile rc,
            @RequestParam("Insurance") MultipartFile insurance,
            @RequestParam("Pollution") MultipartFile pollution,
            @RequestParam("vical_photo1") MultipartFile vehiclePhoto1,
            @RequestParam("vical_photo2") MultipartFile vehiclePhoto2,
            @RequestParam("vical_photo3") MultipartFile vehiclePhoto3,
            @RequestParam("vical_photo4") MultipartFile vehiclePhoto4) throws IOException {
        Map<String, Object> response = new HashMap<>();
        if (useremail == null || useremail.trim().isEmpty()) {
            response.put("status", "error");
            response.put("message", "Email is required.");
            return ResponseEntity.badRequest().body(response);
        }
        String loggedInEmail = getLoggedInUserEmail();
        if (!loggedInEmail.equalsIgnoreCase(useremail.trim())) {
            response.put("status", "error");
            response.put("message", "Access denied: Not authorized to upload documents for this email.");
            return ResponseEntity.status(403).body(response);
        }
        if (idProof.isEmpty() && rc.isEmpty() && insurance.isEmpty() && pollution.isEmpty()) {
            response.put("status", "error");
            response.put("message", "Please upload at least one document.");
            return ResponseEntity.badRequest().body(response);
        }
        String result = documentServies.SaveDocument(
                useremail, youWantCityRide, idProof, rc, insurance, pollution,
                vehiclePhoto1, vehiclePhoto2, vehiclePhoto3, vehiclePhoto4);
        if ("SUCCESS".equals(result)) {
            response.put("status", "success");
            response.put("message", "Documents uploaded successfully");
            return ResponseEntity.ok(response);
        } else {
            response.put("status", "error");
            response.put("message", "Upload failed: " + result);
            return ResponseEntity.status(500).body(response);
        }
    }

    private String getLoggedInUserEmail() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();

        if (auth == null || !auth.isAuthenticated() ||
                auth instanceof AnonymousAuthenticationToken) {
            throw new org.springframework.security.access.AccessDeniedException("Not authenticated");
        }
        return auth.getName();
    }
}