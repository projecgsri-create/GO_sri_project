package com.project.project1.jwt.Refreshtoken;

import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.project.project1.Stock_admin.Stockrepository;
import com.project.project1.captain.CaptainRepository;
import com.project.project1.jwt.JwtUtil;
import com.project.project1.rider.RiderRepository;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@RestController
@Tag(name = "Authentication & Token Controller", description = "Refresh Token Rotation and Logout APIs")
public class AuthController {

    @Autowired
    private RefreshTokenService refreshTokenService;

    @Autowired
    private AuthCookieService authCookieService;

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private RiderRepository riderRepository;

    @Autowired
    private CaptainRepository captainRepository;

    @Autowired 
    private Stockrepository stockRepository;

    @Operation(summary = "Naya access token lo (refresh token se)")
    @PostMapping("/auth/refresh")
    public ResponseEntity<Map<String, Object>> refresh(
            @RequestBody(required = false) Map<String, String> body,
            HttpServletRequest request,
            HttpServletResponse response) {

        String raw = null;
        if (request.getCookies() != null) {
            for (Cookie c : request.getCookies()) {
                if ("refresh_token".equals(c.getName())) {
                    raw = c.getValue();
                    break;
                }
            }
        }
        if (raw == null && body != null) {
            raw = body.get("refreshToken"); // Mobile / Flutter app body support
        }

        RefreshTokenService.Rotated r = refreshTokenService.rotate(raw);
        if (r == null) {
            return unauthorized(response);
        }

        // Check if user still exists in DB
    boolean exists;
if ("ROLE_RIDER".equals(r.role())) {
    exists = riderRepository.findByUseremail(r.email()).isPresent();
} else if ("ROLE_STOCK_ADMIN".equals(r.role())) {
    exists = stockRepository.findByUseremailIgnoreCase(r.email())
            .map(com.project.project1.Stock_admin.Stockadmin::isActive).orElse(false);
} else {
    exists = captainRepository.findByUseremail(r.email()).isPresent();
}

        if (!exists) {
            refreshTokenService.revokeAllForUser(r.email());
            return unauthorized(response);
        }

        String access = jwtUtil.generateToken(r.email(), r.role());
        authCookieService.setCookies(response, access, r.refreshToken());

        Map<String, Object> resp = new HashMap<>();
        resp.put("status", "success");
        resp.put("token", access);
        resp.put("refreshToken", r.refreshToken());
        resp.put("email", r.email());
        resp.put("role", r.role());
        return ResponseEntity.ok(resp);
    }

    @Operation(summary = "Global Logout - revoke refresh token and clear cookies")
    @PostMapping("/auth/logout")
    public ResponseEntity<Map<String, Object>> logout(HttpServletRequest request, HttpServletResponse response) {
        authCookieService.revokeFromRequest(request);
        authCookieService.clear(response);

        Map<String, Object> resp = new HashMap<>();
        resp.put("status", "success");
        resp.put("message", "Logged out successfully");
        return ResponseEntity.ok(resp);
    }

    private ResponseEntity<Map<String, Object>> unauthorized(HttpServletResponse response) {
        authCookieService.clear(response);
        return ResponseEntity.status(401).body(Map.of(
                "status", "error",
                "code", "REFRESH_INVALID",
                "message", "Session expired. Please login again."));
    }
}
