package com.project.project1.jwt.Refreshtoken;

import java.time.Duration;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.stereotype.Component;

import com.project.project1.jwt.JwtUtil;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

@Component
public class AuthCookieService {

    @Autowired
    private JwtUtil jwtUtil;

    @Autowired
    private RefreshTokenService refreshTokenService;

    @Value("${jwt.refresh-expiration-days:7}")
    private long refreshDays;

    @Value("${app.cookie.secure:false}")
    private boolean secureCookie;

    // Login ke time: access token + refresh token generate karo aur cookies set karo
    public Map<String, String> issueTokens(HttpServletResponse response, String email, String role) {
        String access = jwtUtil.generateToken(email, role);
        String refresh = refreshTokenService.create(email, role);
        setCookies(response, access, refresh);
        return Map.of("accessToken", access, "refreshToken", refresh);
    }

    // Response cookies set karo
    public void setCookies(HttpServletResponse response, String access, String refresh) {
        Duration life = Duration.ofDays(refreshDays);
        add(response, "jwt", access, true, life);
        add(response, "refresh_token", refresh, true, life);
        long expiryAt = System.currentTimeMillis() + jwtUtil.getAccessExpirationMs();
        add(response, "jwt_expiry", String.valueOf(expiryAt), false, life);
    }

    // Saare authentication cookies delete/clear karo
    public void clear(HttpServletResponse response) {
        for (String n : new String[]{"jwt", "refresh_token", "jwt_expiry"}) {
            add(response, n, "", !n.equals("jwt_expiry"), Duration.ZERO);
        }
    }

    // Request cookie se refresh token nikal kar DB me revoke karo
    public void revokeFromRequest(HttpServletRequest request) {
        if (request.getCookies() == null) {
            return;
        }
        for (Cookie c : request.getCookies()) {
            if ("refresh_token".equals(c.getName())) {
                refreshTokenService.revoke(c.getValue());
            }
        }
    }

    // Helper method to add ResponseCookie to response header
    private void add(HttpServletResponse r, String name, String value, boolean httpOnly, Duration age) {
        ResponseCookie c = ResponseCookie.from(name, value)
                .httpOnly(httpOnly)
                .secure(secureCookie)
                .path("/")
                .sameSite("Lax")
                .maxAge(age)
                .build();
        r.addHeader(HttpHeaders.SET_COOKIE, c.toString());
    }
}
