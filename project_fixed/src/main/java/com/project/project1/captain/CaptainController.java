package com.project.project1.captain;

import com.project.project1.jwt.JwtUtil;
import com.project.project1.jwt.Refreshtoken.AuthCookieService;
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
    private AuthCookieService authCookieService;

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
        if (send == null || send.getEmail() == null || send.getEmail().trim().isEmpty()) {
            response.put("status", "error");
            response.put("message", "Email is required");
            return ResponseEntity.badRequest().body(response);
        }

        String rawEmail = send.getEmail().trim();
        String cleanEmail = rawEmail.toLowerCase();
        String otp = generateOtp();

        storeOTP.put(cleanEmail, otp);
        storeOTP.put(rawEmail, otp);

        emailService.sendEmail(cleanEmail, "OTP Verification - Project", "Your OTP is: " + otp);

        boolean isRegistered = captainRepository.findByUseremail(cleanEmail).isPresent()
                || captainProfileRepository.findByUserEmail(cleanEmail).isPresent()
                || captainRepository.findByUseremail(rawEmail).isPresent()
                || captainProfileRepository.findByUserEmail(rawEmail).isPresent();

        response.put("status", "success");
        response.put("message", "OTP sent");
        response.put("email", cleanEmail);
        response.put("otp", otp);
        response.put("alreadyRegistered", isRegistered);
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "2...... verify the OPT that right or not ")
    @PostMapping("/verifyOTP")
    public ResponseEntity<Map<String, Object>> verifyOTP(@RequestBody VerifyOTP verify,
            HttpServletResponse httpServletResponse) {
        Map<String, Object> response = new HashMap<>();
        if (verify == null || verify.getEmail() == null || verify.getOTP() == null) {
            response.put("status", "error");
            response.put("message", "Email and OTP are required");
            return ResponseEntity.badRequest().body(response);
        }

        String rawEmail = verify.getEmail().trim();
        String cleanEmail = rawEmail.toLowerCase();
        String otp = verify.getOTP().trim();

        String savedOtp = storeOTP.get(cleanEmail);
        if (savedOtp == null) {
            savedOtp = storeOTP.get(rawEmail);
        }

        if (savedOtp != null && savedOtp.equals(otp)) {
            storeOTP.remove(cleanEmail);
            storeOTP.remove(rawEmail);

            boolean isRegistered = captainRepository.findByUseremail(cleanEmail).isPresent()
                    || captainProfileRepository.findByUserEmail(cleanEmail).isPresent()
                    || captainRepository.findByUseremail(rawEmail).isPresent()
                    || captainProfileRepository.findByUserEmail(rawEmail).isPresent();

            if (isRegistered) {
                // Email is already registered: issue JWT access token, refresh token, set
                // cookies, and provide redirect URL
                Map<String, String> tokens = authCookieService.issueTokens(httpServletResponse, cleanEmail,
                        "ROLE_CAPTAIN");
                String accessToken = tokens.get("accessToken");
                String refreshToken = tokens.get("refreshToken");

                response.put("status", "success");
                response.put("message", "already register");
                response.put("alreadyRegistered", true);
                response.put("redirectUrl", "/captain_homepage.html");
                response.put("token", accessToken);
                response.put("refreshToken", refreshToken);
                response.put("email", cleanEmail);
                return ResponseEntity.ok(response);
            } else {
                // New registration: create initial profile record
                CaptainProfile data = new CaptainProfile();
                data.setUserEmail(cleanEmail);
                captainProfileRepository.save(data);

                response.put("status", "success");
                response.put("message", "OTP verified successfully");
                response.put("alreadyRegistered", false);
                response.put("redirectUrl", "/captainsetpassword?email=" + cleanEmail);
                response.put("email", cleanEmail);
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
            Map<String, String> t = authCookieService.issueTokens(response, email, "ROLE_CAPTAIN");
            String token = t.get("accessToken");

            resp.put("status", "success");
            resp.put("message", "Password set successfully");
            resp.put("token", token);
            resp.put("refreshToken", t.get("refreshToken"));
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
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken)
            return null;
        return auth.getName();
    }

    @Operation(summary = "3........Save or Update Captain Profile with Image")
    @PostMapping(value = "/captainprofile", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> saveProfile(
            @ModelAttribute welcometotherteam wt,
            @RequestPart(value = "profileImage", required = false) MultipartFile profileImage)
            throws IOException {

        Map<String, Object> response = new HashMap<>();

        // String email = currentEmailOrNull();
        /*
         * if (email == null) {
         * 
         * response.put("status", "error");
         * response.put("message", "Unauthenticated");
         * return ResponseEntity.status(401).body(response);
         * }
         * if (captainRepository.findByUseremail(wt.getUseremail()).isEmpty()) {
         * response.put("status", "error");
         * response.put("message", "Captain not registered");
         * return ResponseEntity.status(404).body(response);
         * }
         */
        if (captainProfileRepository.findByUserEmail(wt.getUseremail()).isPresent()) {
            CaptainProfile p = new CaptainProfile();
            p.setUserEmail(wt.getUseremail());
            p.setUserName(wt.getUserName());
            p.setData_of_birth(wt.getDateOfBirth());
            p.setWhereyourwanttorider(wt.getWhereyourwanttorider());
            p.setGender(wt.getGender());

            //
            captainService.updateProfile(wt.getUseremail(), p, profileImage);

            response.put("status", "success");
            response.put("message", "Profile saved successfully with image!");
            response.put("email", wt.getUseremail());
            return ResponseEntity.ok(response);

        } else {
            response.put("status", "error");
            response.put("message", "Profile not exists");
            return ResponseEntity.status(403).body(response);
        }

    }

    @Operation(summary = "Captain Logout")
    @GetMapping("/captainLogout")
    public ResponseEntity<Map<String, Object>> logout(HttpServletResponse response, HttpServletRequest request) {
        authCookieService.revokeFromRequest(request);
        authCookieService.clear(response);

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
            Map<String, String> t = authCookieService.issueTokens(response, email, "ROLE_CAPTAIN");
            String token = t.get("accessToken");

            resp.put("status", "success");
            resp.put("message", "Login successful");
            resp.put("token", token);
            resp.put("refreshToken", t.get("refreshToken"));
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

    @Operation(summary = "6..... Upload Captain Documents ( RC, Insurance)")
    @PostMapping(value = "/document/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadDocument(
            @RequestParam("useremail") String useremail,
            @RequestParam(value = "you_want_City_ride", required = false) String vechile_number,
            @RequestParam(value = "idproof1", required = false) MultipartFile insurance1,
            @RequestParam(value = "idproof2", required = false) MultipartFile rc1,
            @RequestParam(value = "licence1", required = false) MultipartFile insurance2,
            @RequestParam(value = "licence2", required = false) MultipartFile rc2)
            throws IOException {

        Map<String, Object> response = new HashMap<>();

        ResponseEntity<Map<String, Object>> authError = checkEmailExists(useremail, response);
        if (authError != null)
            return authError;

        if (!hasFile(insurance1) && !hasFile(insurance2) && !hasFile(rc1) && !hasFile(rc2)) {
            response.put("status", "error");
            response.put("message", "Please upload at least one document.");
            return ResponseEntity.badRequest().body(response);
        }

        String result = documentServies.document_proof(
                useremail, vechile_number, rc1, rc2, insurance1, insurance2);

        return buildResult(result, "Documents uploaded successfully", response);
    }

    @Operation(summary = "4..... Upload Captain Documents ( RC, Insurance)")
    @PostMapping(value = "/Idproof/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadDocument(
            @RequestParam("useremail") String useremail,
            @RequestParam(value = "idproof1", required = false) MultipartFile IdProof1,
            @RequestParam(value = "idproof2", required = false) MultipartFile IdProof2,
            @RequestParam(value = "licence1", required = false) MultipartFile IdProof3,
            @RequestParam(value = "licence2", required = false) MultipartFile IdProof4)
            throws IOException {

        Map<String, Object> response = new HashMap<>();

        ResponseEntity<Map<String, Object>> authError = checkEmailExists(useremail, response);
        if (authError != null)
            return authError;

        if (!hasFile(IdProof1) && !hasFile(IdProof2) && !hasFile(IdProof3) && !hasFile(IdProof4)) {
            response.put("status", "error");
            response.put("message", "Please upload at least one document.");
            return ResponseEntity.badRequest().body(response);
        }

        String result = documentServies.Idproof_data(
                useremail, IdProof1, IdProof2, IdProof3, IdProof4);

        return buildResult(result, "IDproof  uploaded successfully", response);
    }

    @Operation(summary = "5....... Upload Captain Vehicle Images")
    @PostMapping(value = "/image/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<Map<String, Object>> uploadImages(
            @RequestParam("useremail") String useremail,
            @RequestParam(value = "vical_photo1", required = false) MultipartFile photo1,
            @RequestParam(value = "vical_photo2", required = false) MultipartFile photo2,
            @RequestParam(value = "vical_photo3", required = false) MultipartFile photo3,
            @RequestParam(value = "vical_photo4", required = false) MultipartFile photo4,
            @RequestParam(value = "Ride_type") String ridetype)
            throws IOException {

        Map<String, Object> response = new HashMap<>();

        ResponseEntity<Map<String, Object>> authError = checkEmailExists(useremail, response);
        if (authError != null)
            return authError;

        if (!hasFile(photo1) && !hasFile(photo2) && !hasFile(photo3) && !hasFile(photo4)) {
            response.put("status", "error");
            response.put("message", "Please upload at least one image.");
            return ResponseEntity.badRequest().body(response);
        }

        // sirf image type allow karo
        for (MultipartFile f : new MultipartFile[] { photo1, photo2, photo3, photo4 }) {
            if (hasFile(f)) {
                String ct = f.getContentType();
                if (ct == null || !ct.startsWith("image/")) {
                    response.put("status", "error");
                    response.put("message", "Only image files are allowed for vehicle photos.");
                    return ResponseEntity.badRequest().body(response);
                }
            }
        }

        String result = documentServies.SaveImages(useremail, photo1, photo2, photo3,photo4);
        CaptainProfile data= new CaptainProfile();
        data.setRideType(ridetype);

        return buildResult(result, "Images uploaded successfully", response);
    }

    // ---------- helper methods (dono APIs me common) ----------

    private boolean hasFile(MultipartFile f) {
        return f != null && !f.isEmpty();
    }

    private ResponseEntity<Map<String, Object>> checkEmailExists(String useremail, Map<String, Object> response) {
        if (useremail == null || useremail.trim().isEmpty()) {
            response.put("status", "error");
            response.put("message", "Email is required.");
            return ResponseEntity.badRequest().body(response);
        }
        if (captainProfileRepository.findByUserEmail(useremail.trim()).isEmpty()) {
            response.put("status", "error");
            response.put("message", "Email does not exist. Please register first.");
            return ResponseEntity.status(404).body(response);
        }
        return null;
    }

    private ResponseEntity<Map<String, Object>> buildResult(String result, String successMsg,
            Map<String, Object> response) {
        if ("SUCCESS".equals(result)) {
            response.put("status", "success");
            response.put("message", successMsg);
            return ResponseEntity.ok(response);
        }
        response.put("status", "error");
        response.put("message", "Upload failed: " + result);
        return ResponseEntity.status(500).body(response);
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
