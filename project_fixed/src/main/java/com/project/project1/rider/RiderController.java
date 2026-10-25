package com.project.project1.rider;

import com.project.project1.jwt.JwtUtil;
import com.project.project1.jwt.Refreshtoken.AuthCookieService;
import com.project.project1.rider.RiderDTO.RiderLoginDto;
import com.project.project1.rider.RiderDTO.SendOtpDto;
import com.project.project1.rider.RiderDTO.forgetpasswordModul.ResetPasswordDto;
//import com.project.project1.rider.RiderDTO.forgetpasswordModul.SetPasswordDto;
import com.project.project1.rider.RiderDTO.forgetpasswordModul.sendOTPRequestForgertpassword;
import com.project.project1.rider.RiderDTO.LoginOTPverify;


import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

@RestController
@Tag(name = "Rider Controller", description = "Rider Registration, Login, OTP, Password and Profile REST APIs")
public class RiderController {

    @Autowired
    RiderService riderService;

    @Autowired
    private AuthCookieService authCookieService;

    private final PasswordEncoder encode;

    public RiderController(PasswordEncoder encode) {
        this.encode = encode;
    }

    @Autowired
    JwtUtil jwtUtil;

    @Autowired
    RiderRepository riderRepository;


    @Autowired
    private com.project.project1.config.EmailService emailService;

    public static final Map<String, String> storeOTP = new java.util.concurrent.ConcurrentHashMap<>();
    public static final Map<String, RiderEntity> tempRiders = new java.util.concurrent.ConcurrentHashMap<>();

    @Operation(summary = "API Health Check / Root")
    @GetMapping("/")
    public ResponseEntity<Map<String, Object>> firstpage() {
        return ResponseEntity.ok(Map.of("status", "success", "message", "GoSri REST API Backend is running"));
    }

    @Operation(summary = "Rider Sign-up Form Info")
    @GetMapping("/riderSignInForm")
    public ResponseEntity<Map<String, Object>> riderSignInForm() {
        return ResponseEntity.ok(Map.of("status", "success", "message", "Rider registration endpoint"));
    }

   @Operation(summary = "1..... send OTP why Email ")
@PostMapping("/rider/sendOtp")
public ResponseEntity<Map<String, Object>> sendOtp(@Valid @RequestBody SendOtpDto dto) {
    Map<String, Object> response = new HashMap<>();
    try {
        String email = dto.getUseremail().trim().toLowerCase();
        String otp = String.valueOf(1000 + new Random().nextInt(9000));

        sendOtpEmail(email, otp, "OTP Verification - Project1");  // pehle mail bhejo
        storeOTP.put(email, otp);                                  // mail gayi, tabhi OTP store karo

        response.put("status", "success");
        response.put("message", "OTP sent successfully");
        response.put("email", email);
        response.put("otp", otp);   // live ke liye band rakho
        return ResponseEntity.ok(response);
    } catch (Exception e) {
        e.printStackTrace();
        response.put("status", "error");
        response.put("message", "failed to send OTP");
        return ResponseEntity.status(500).body(response);
    }
}

@Operation(summary = "2.... Very the OTP ")
@PostMapping("/rider/verifyOtp")
public ResponseEntity<Map<String, Object>> verifyOtpONsecondpage(@Valid @RequestBody LoginOTPverify dto) {
    Map<String, Object> response = new HashMap<>();
    try {
        String email = dto.getUseremail().trim().toLowerCase();
        String storedOtp = storeOTP.get(email);

        if (storedOtp == null) {
            response.put("status", "error");
            response.put("message", "OTP has expired or not found");
            return ResponseEntity.badRequest().body(response);
        }
        if (!storedOtp.equals(dto.getOtp())) {
            response.put("status", "error");
            response.put("message", "Invalid OTP");
            return ResponseEntity.badRequest().body(response);
        }

        storeOTP.remove(email);
        response.put("status", "success");
        response.put("message", "OTP verified successfully");
        response.put("email", email);
        return ResponseEntity.ok(response);
    } catch (Exception e) {
        e.printStackTrace();
        response.put("status", "error");
        response.put("message", "failed");
        return ResponseEntity.status(500).body(response);
    }
}
    @Operation(summary = "3..... Rider Register karo aur OTP bhejo")
    @PostMapping("/riderSignInForm")
    public ResponseEntity<Map<String, Object>> savedata(
            @RequestBody RiderEntity u) {
        Map<String, Object> response = new HashMap<>();
        try {

            String useremail = u.getUseremail();
            Optional<RiderEntity> check = riderRepository.findByUseremail(useremail);

            String password = u.getPassword();
            String confrom_pass = u.getConformpassword();

            if (check.isPresent()) {
                if (riderService.isEmailWithPasswordSet(useremail)) {

                    response.put("status", "error");
                    response.put("message", "accountExists");
                    return ResponseEntity.badRequest().body(response);
                } /*
                   * // String otp = String.valueOf(1000 + new Random().nextInt(9000));
                   * // storeOTP.put(useremail, otp);
                   * // tempRiders.put(useremail, u);
                   * // sendOtpEmail(useremail, otp, "OTP Verification - Project");
                   */
                if (password != null && password.equals(confrom_pass)
                        || confrom_pass != null && confrom_pass.equals(password)) {
                    response.put("status", "success");
                    response.put("message", "Sing_up");
                    response.put("email", useremail);
                    riderRepository.save(u);
                    return ResponseEntity.ok(response);
                    // response.put("otp", otp);

                } else {
                    response.put("status", "error:- something wrong in the password input filed check password filed");
                    return ResponseEntity.badRequest().body(response);
                }

            } else {
                // tempRiders.put(useremail, u);
                //// String otp = String.valueOf(1000 + new Random().nextInt(9000));
                // storeOTP.put(useremail, otp);
                // sendOtpEmail(useremail, otp, "OTP Verification - Project");
                response.put("status", "success");
                response.put("message", "save data succesfull");
                response.put("email", useremail);
                riderRepository.save(u);
                // response.put("otp", otp);
                return ResponseEntity.ok(response);
            }
        } catch (Exception e) {
            e.printStackTrace();
            response.put("status", "error");
            response.put("message", e.getMessage() != null ? e.getMessage() : "Registration failed");
            return ResponseEntity.badRequest().body(response);
        }
    }

  /*  @Operation(summary = "4......Login Page Info")
    @GetMapping("/riderLogin")
    public ResponseEntity<Map<String, Object>> showLoginPage(
            @RequestParam(required = false) String error,
            @RequestParam(required = false) String success) {
        Map<String, Object> resp = new HashMap<>();
        resp.put("status", "success");
        if (error != null)
            resp.put("error", error);
        if (success != null)
            resp.put("success", success);
        resp.put("message", "Rider login endpoint");
        return ResponseEntity.ok(resp);
    }*/

     @Operation(summary = "4.1........Login karo")
    @PostMapping("/riderLogin")
    public ResponseEntity<Map<String, Object>> loginRider(
            @RequestBody RiderLoginDto user_login_deatail,
            HttpServletResponse response) {
       
        Map<String, Object> resp = new HashMap<>();
         String email = user_login_deatail.getUseremail();
        String password = user_login_deatail.getPassword();
        RiderEntity rider = riderService.loginUser(email, password);
        if (rider != null) {
            Map<String, String> t = authCookieService.issueTokens(response, email, "ROLE_RIDER");
            String token = t.get("accessToken");
            resp.put("redirect", "homepage");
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
    @Operation(summary = "4......Login Page Info (already login ho to homepage redirect)")
@GetMapping("/riderLogin")
public ResponseEntity<Map<String, Object>> showLoginPage(
        @RequestParam(required = false) String error,
        @RequestParam(required = false) String success,
        HttpServletRequest request) {

    Map<String, Object> resp = new HashMap<>();

    // ---- token check ----
    String token = extractToken(request);
    if (token != null && jwtUtil.validateToken(token)) {
        String role = jwtUtil.extractRole(token);
        String email = jwtUtil.extractEmail(token);

        // role RIDER ho aur rider DB me abhi bhi exist karta ho
        if ("ROLE_RIDER".equals(role) && riderRepository.findByUseremail(email).isPresent()) {
            resp.put("status", "success");
            resp.put("loggedIn", true);
            resp.put("redirect", "homepage");
            resp.put("email", email);
            resp.put("token",token);
            resp.put("message", "Already logged in");
            return ResponseEntity.ok(resp);
        }
    }

    // ---- login nahi hai: pehle jaisa hi ----
    resp.put("status", "success");
    resp.put("loggedIn", false);
    if (error != null) resp.put("error", error);
    if (success != null) resp.put("success", success);
    resp.put("message", "Rider login endpoint");
    return ResponseEntity.ok(resp);
}

// cookie "jwt" pehle, phir Authorization: Bearer header
private String extractToken(HttpServletRequest request) {
    jakarta.servlet.http.Cookie[] cookies = request.getCookies();
    if (cookies != null) {
        for (jakarta.servlet.http.Cookie c : cookies) {
            if ("jwt".equals(c.getName())) return c.getValue();
        }
    }
    String h = request.getHeader("Authorization");
    if (h != null && h.startsWith("Bearer ")) return h.substring(7);
    return null;
}

    @Operation(summary = "Resend Rider OTP")
    @GetMapping("/rider/resendOtp")
    public ResponseEntity<Map<String, Object>> resendOtp(@RequestParam String email) {
        Map<String, Object> response = new HashMap<>();
        try {
            String otp = String.valueOf(1000 + new Random().nextInt(9000));
            storeOTP.put(email, otp);
            sendOtpEmail(email, otp, "Resend OTP - Project1");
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

    @Operation(summary = "OTP Page Info")
    @GetMapping("/riderotpverify")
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
        resp.put("message", "Rider OTP verify endpoint");
        return ResponseEntity.ok(resp);
    }

    @Operation(summary = "OTP Verify karo")
    @PostMapping("/riderotpverify")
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

    @Operation(summary = "Set Password Page Info")
    @GetMapping("/riderSetPassword")
    public ResponseEntity<Map<String, Object>> showSetPasswordPage(
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String error) {
        Map<String, Object> resp = new HashMap<>();
        resp.put("status", "success");
        if (email != null)
            resp.put("email", email);
        if (error != null)
            resp.put("error", error);
        resp.put("message", "Rider set password endpoint");
        return ResponseEntity.ok(resp);
    }

  /*   @Operation(summary = "Password Save karo")
    @PostMapping("/riderSetPassword")
    public ResponseEntity<Map<String, Object>> updatePassword(
           @RequestBody SetPasswordDto user_set_password,
            HttpServletResponse response) {
                String email = user_set_password.getUseremail();
                String password = user_set_password.getPassword();
                String confirmPassword = user_set_password.getConformpassword();
        Map<String, Object> resp = new HashMap<>();
        if (password == null || password.isEmpty() || confirmPassword == null || confirmPassword.isEmpty()) {
            resp.put("status", "error");
            resp.put("message", "emptyFields");
            return ResponseEntity.badRequest().body(resp);
        }
        if (!password.equals(confirmPassword)) {
            resp.put("status", "error");
            resp.put("message", "passwordMismatch");
            return ResponseEntity.badRequest().body(resp);
        }

        try {
            if (tempRiders.containsKey(email)) {
                RiderEntity tempRider = tempRiders.get(email);
                riderRepository.save(tempRider);
            }

            RiderEntity updatedRider = riderService.updatePassword(email, password, confirmPassword);
            if (updatedRider != null) {
                tempRiders.remove(email);
                Map<String, String> t = authCookieService.issueTokens(response, email, "ROLE_RIDER");
                String token = t.get("accessToken");

                resp.put("status", "success");
                resp.put("message", "Password set successfully");
                resp.put("token", token);
                resp.put("refreshToken", t.get("refreshToken"));
                resp.put("email", email);
                return ResponseEntity.ok(resp);
            }
            resp.put("status", "error");
            resp.put("message", "riderNotFound");
            return ResponseEntity.badRequest().body(resp);
        } catch (Exception e) {
            e.printStackTrace();
            resp.put("status", "error");
            resp.put("message", e.getMessage() != null ? e.getMessage() : "Internal server error");
            return ResponseEntity.status(500).body(resp);
        }
    }*/

    @Operation(summary = "Logout karo")
    @GetMapping("/riderLogout")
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

    @Operation(summary = "Profile Save karo with Image")
    @PostMapping("/riderSaveProfile")
    public ResponseEntity<Map<String, Object>> saveProfile(
            @RequestBody RiderProfile data) {
        Map<String, Object> response = new HashMap<>();
        try {
            String loggedInEmail = getLoggedInUserEmail();
            if (!loggedInEmail.equalsIgnoreCase(data.getUserEmail())) {
                response.put("status", "error");
                response.put("message", "unauthorized");
                return ResponseEntity.status(403).body(response);
            }
            RiderProfile riderProfile = new RiderProfile();
            riderProfile.setUserName(data.getUserName());
            riderProfile.setPhoneNo(data.getPhoneNo());
            riderProfile.setUserEmail(data.getUserEmail());
            riderProfile.setStreet(data.getStreet());
            riderProfile.setCity(data.getCity());
            riderProfile.setDistrict(data.getDistrict());
            riderProfile.setState(data.getState());
            RiderProfile savedProfile = riderService.updateProfile(riderProfile);
            response.put("status", "success");
            response.put("message", "Profile saved successfully !");
            response.put("email", data.getUserEmail());
            return ResponseEntity.ok(response);
        } catch (IOException e) {
            e.printStackTrace();
            response.put("status", "error");
            response.put("message", "uploadFailed");
            return ResponseEntity.status(500).body(response);
        }
    }

    @Operation(summary = "Sign-in mein jo data fill hua woh fetch karo")
    @GetMapping("/riderGetUserData")
    public ResponseEntity<?> getUserData(@RequestParam(required = false) String email) {
        try {
            String loggedInEmail = getLoggedInUserEmail();
            String targetEmail = (email != null && !email.trim().isEmpty()) ? email : loggedInEmail;
            if (!loggedInEmail.equalsIgnoreCase(targetEmail)) {
                return ResponseEntity.status(403)
                        .body(Map.of("success", false, "message", "Access denied: Not authorized to view this data"));
            }
            Optional<RiderEntity> rider = riderRepository.findByUseremail(targetEmail);
            if (rider.isPresent()) {
                RiderEntity riderData = rider.get();
                return ResponseEntity.ok(riderData);
            } else {
                return ResponseEntity.status(404).body("Rider not found");
            }
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500).body("Error fetching rider data");
        }
    }

    @Operation(summary = "Rider ka profile data fetch karo")
    @GetMapping("/riderGetProfile")
    public ResponseEntity<?> getProfile(@RequestParam(required = false) String email) {
        try {
            String loggedInEmail = getLoggedInUserEmail();
            String targetEmail = (email != null && !email.trim().isEmpty()) ? email : loggedInEmail;
            if (!loggedInEmail.equalsIgnoreCase(targetEmail)) {
                return ResponseEntity.status(403).body(
                        Map.of("success", false, "message", "Access denied: Not authorized to view this profile"));
            }
            RiderProfile profile = riderService.getProfileByEmail(targetEmail);
            if (profile != null) {
                return ResponseEntity.ok(profile);
            } else {
                return ResponseEntity.status(404).body("Profile not found");
            }
        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500).body("Error fetching profile");
        }
    }

    @Operation(summary = "Forget Password Page Info")
    @GetMapping("/riderForgetPassword")
    public ResponseEntity<Map<String, Object>> showForgetPasswordPage(@RequestParam(required = false) String error) {
        Map<String, Object> resp = new HashMap<>();
        resp.put("status", "success");
        if (error != null)
            resp.put("error", error);
        resp.put("message", "Rider forget password endpoint");
        return ResponseEntity.ok(resp);
    }
    //------------------------------------FORGETPASSWORD------------------------------------------------

    @Operation(summary = "5......  Forget Password - Send OTP or Verify OTP")
    @PostMapping("/riderForgetPassword")
    public ResponseEntity<Map<String, Object>> sendForgetOtp(
            @RequestBody sendOTPRequestForgertpassword email
        ) {
        Map<String, Object> response = new HashMap<>();

    

        // If OTP is NOT provided, generate and send OTP
        boolean riderExists = riderService.forgetpassword(email.getEmail());
        if (riderExists) {
            String generatedOtp = String.valueOf(100000 + new Random().nextInt(900000));
            storeOTP.put(email.getEmail(), generatedOtp);
            sendOtpEmail(email.getEmail(), generatedOtp, "Forget Password OTP - Project");
            response.put("status", "success");
            response.put("message", "OTP sent for password reset");
            response.put("email", email.getEmail());
            response.put("otp", generatedOtp);
            return ResponseEntity.ok(response);
        }
        response.put("status", "error");
        response.put("message", "emailNotFound");
        return ResponseEntity.badRequest().body(response);
    }

    @Operation(summary="5.1......VERY OTP THAT ARE SEND FORGET THE PASSWORD THAT MEAN HERE BE OTP CHECK KARNA HAI KI OTP SHI EMAIL PER GYI HAI YAA NHI ISLYE VERIFY KARTE HAI  ")
    @PostMapping("/verify/OTP")
    public ResponseEntity<Map<String ,String>> checkOTP(@RequestBody OTPverfyforSetpassword checkemail){
        String email = checkemail.getEmail();
        String otp = checkemail.getOTP();
        
        
        Map<String ,String> response = new HashMap<>();
        String savedOtp = storeOTP.get(email);
        if(savedOtp != null && savedOtp.equals(otp)){
            storeOTP.remove(email);
            response.put("status", "success");
            response.put("message", "OTP verified successfully");
            response.put("email", email);
            response.put("otp", otp);
            return ResponseEntity.ok(response);
        }
        response.put("status", "error");
        response.put("message", "invalidOtp");
        return ResponseEntity.badRequest().body(response);
    }
     @Operation(summary = "6....... naya password save karo")
    @PostMapping("/riderResetPassword")
    public ResponseEntity<Map<String, Object>> resetPassword(
            @RequestBody ResetPasswordDto resetpassword,
            HttpServletResponse response) {
        Map<String, Object> resp = new HashMap<>();
                
        String email = resetpassword.getUseremail();
        String password = resetpassword.getPassword();
        String confirmPassword = resetpassword.getConfirmPassword();

        if (password == null || password.isEmpty() || confirmPassword == null || confirmPassword.isEmpty()) {
            resp.put("status", "error");
            resp.put("message", "emptyFields");
            return ResponseEntity.badRequest().body(resp);
        }
        if (!password.equals(confirmPassword)) {
            resp.put("status", "error");
            resp.put("message", "passwordMismatch");
            return ResponseEntity.badRequest().body(resp);
        }
        RiderEntity updatedRider = riderService.updatePassword(email, password, confirmPassword);
        if (updatedRider != null) {
            resp.put("status", "success");
            resp.put("message", "Password reset successfully");
            resp.put("email", email);
            return ResponseEntity.ok(resp);
        }
        resp.put("status", "error");
        resp.put("message", "updateFailed");
        return ResponseEntity.badRequest().body(resp);
    }


//-----------------------------------------------end forget password -----------------------------------------------------------------------
    @Operation(summary = "Forget Password OTP page Info")
    @GetMapping("/riderVerifyForgetOtp")
    public ResponseEntity<Map<String, Object>> showVerifyForgetOtpPage(
            @RequestParam String email,
            @RequestParam(required = false) String error) {
        Map<String, Object> resp = new HashMap<>();
        resp.put("status", "success");
        resp.put("email", email);
        String savedOtp = storeOTP.get(email);
        if (savedOtp != null)
            resp.put("otp", savedOtp);
        if (error != null)
            resp.put("error", error);
        resp.put("message", "Rider verify forget password OTP endpoint");
        return ResponseEntity.ok(resp);
    }

    @Operation(summary = "Forget Password OTP verify karo")
    @PostMapping("/riderVerifyForgetOtp")
    public ResponseEntity<Map<String, Object>> verifyForgetOtp(@RequestParam String otp, @RequestParam String email) {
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

    @Operation(summary = "Reset Password page Info")
    @GetMapping("/riderResetPassword")
    public ResponseEntity<Map<String, Object>> showResetPasswordPage(
            @RequestParam String email,
            @RequestParam(required = false) String error) {
        Map<String, Object> resp = new HashMap<>();
        resp.put("status", "success");
        resp.put("email", email);
        if (error != null)
            resp.put("error", error);
        resp.put("message", "Rider reset password endpoint");
        return ResponseEntity.ok(resp);
    }

   
    private void sendOtpEmail(String toEmail, String otp, String subject) {
        String body = "Namaste!\n\nYour OTP is: " + otp + "\n\nDo not share this with anyone.\n\nProject Team";
        emailService.sendEmail(toEmail, subject, body);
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
