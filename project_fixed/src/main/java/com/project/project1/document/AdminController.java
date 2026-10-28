package com.project.project1.document;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

import org.springframework.beans.factory.annotation.Autowired;

import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.project.project1.jwt.JwtUtil;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;

@RestController
@RequestMapping("/admin")
@Tag(name = "Admin APIs", description = "Admin authentication endpoints")
public class AdminController {

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private AdminRepository adminRepository;

    private static final String ADMIN_USERNAME = "admin";
    private static final String ADMIN_PASSWORD = "221579@#";

    
    @PostMapping("/login")
    @Operation(summary = "Admin Login", description = "Login with admin credentials to get JWT token")
    public ResponseEntity<?> adminLogin(@RequestBody AdminLoginRequest loginRequest) {
        if (loginRequest == null || loginRequest.getUsername() == null || loginRequest.getPassword() == null) {
            Map<String, Object> error = new HashMap<>();
            error.put("success", false);
            error.put("message", "Username and password are required");
            return ResponseEntity.badRequest().body(error);
        }

        String username = loginRequest.getUsername();
        String password = loginRequest.getPassword();

        boolean isValid = false;

        if (ADMIN_USERNAME.equals(username) && ADMIN_PASSWORD.equals(password)) {
            isValid = true;
        } else {
           
            
                if (password.equals("221579@#") && username.equals("admin")) {
                    isValid = true;
                }
            
        }

        if (isValid) {
            String token = jwtUtil.generateToken(username, "ROLE_ADMIN");  // "ROLE_" prefix zaroori: hasRole("ADMIN") ko "ROLE_ADMIN" chahiye

            UsernamePasswordAuthenticationToken authToken = new UsernamePasswordAuthenticationToken(
                    username,
                    null,
                    Collections.singletonList(new SimpleGrantedAuthority("ROLE_ADMIN"))
            );
            SecurityContextHolder.getContext().setAuthentication(authToken);

            Map<String, Object> response = new HashMap<>();
            response.put("success", true);
            response.put("message", "Admin login successful");
            response.put("token", token);
            response.put("role", "ROLE_ADMIN");
            response.put("username", username);
            return ResponseEntity.ok(response);
        }

        Map<String, Object> error = new HashMap<>();
        error.put("success", false);
        error.put("message", "Invalid admin credentials");
        return ResponseEntity.status(401).body(error);
    }

    public static class AdminLoginRequest {
        private String username;
        private String password;

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }
    }
}