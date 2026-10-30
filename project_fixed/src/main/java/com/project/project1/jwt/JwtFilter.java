package com.project.project1.jwt;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

@Component
public class JwtFilter extends OncePerRequestFilter {

    @Autowired
    private JwtUtil jwtUtil;

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return path.equals("/auth/refresh") ||
               path.equals("/auth/logout") ||
               path.startsWith("/css/") ||
               path.startsWith("/js/") ||
               path.startsWith("/images/") ||
               path.startsWith("/swagger-ui/") ||
               path.equals("/swagger-ui.html") ||
               path.startsWith("/v3/api-docs");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain)
            throws ServletException, IOException {

        String token = null;

        // Cookie se token nikalo
        Cookie[] cookies = request.getCookies();
        if (cookies != null) {
            for (Cookie cookie : cookies) {
                if ("jwt".equals(cookie.getName())) {
                    token = cookie.getValue();
                    break;
                }
            }
        }

        // Header se bhi check karo
        if (token == null) {
            String authHeader = request.getHeader("Authorization");
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                token = authHeader.substring(7);
            }
        }

        // Query parameter se bhi check karo (useful for WebSockets or simple query requests)
        if (token == null) {
            token = request.getParameter("token");
        }
        if (token == null) {
            token = request.getParameter("jwt");
        }

        // Token valid hai to SecurityContext set karo
        // (Admin ke liye token nahi hoga — Spring Security session se auth hota hai)
        if (token != null && jwtUtil.validateToken(token)) {
            String email = jwtUtil.extractEmail(token);
            String role = jwtUtil.extractRole(token);
            // Only set JWT auth if no existing authentication OR existing is not Admin (don't override active admin session)
            org.springframework.security.core.Authentication existingAuth = SecurityContextHolder.getContext().getAuthentication();
            boolean hasAdmin = false;
            if (existingAuth != null && existingAuth.getAuthorities() != null) {
                for (org.springframework.security.core.GrantedAuthority authority : existingAuth.getAuthorities()) {
                    if ("ROLE_ADMIN".equals(authority.getAuthority())) {
                        hasAdmin = true;
                        break;
                    }
                }
            }

            boolean isAdminUrl = isAdminUrl(request.getRequestURI());
            if (existingAuth == null || !hasAdmin || !isAdminUrl) {
                List<GrantedAuthority> authorities = new ArrayList<>();
                if (role != null && !role.trim().isEmpty()) {
                    authorities.add(new SimpleGrantedAuthority(role));
                }
                UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(email, null,
                        authorities);
                auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                SecurityContextHolder.getContext().setAuthentication(auth);
            }
        } else if (token != null) {
            String path = request.getRequestURI();
            boolean isPublic = isPublicUrl(path);

            // Always clear the expired cookie so subsequent browser requests don't keep carrying dead token
            Cookie dead = new Cookie("jwt", "");
            dead.setPath("/");
            dead.setHttpOnly(true);
            dead.setMaxAge(0);
            response.addCookie(dead);

            if (isPublic) {
                // Public endpoints do not require authentication, let request proceed
                filterChain.doFilter(request, response);
                return;
            } else {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                response.setContentType("application/json");
                response.getWriter().write("{\"status\":\"error\",\"code\":\"TOKEN_EXPIRED\",\"error\":\"Unauthorized\",\"message\":\"Access token expired. Please refresh.\"}");
                return;
            }
        }

        filterChain.doFilter(request, response);
    }

    private boolean isPublicUrl(String path) {
        if (path == null) return false;
        return path.equals("/riderLogin") || path.equals("/login/captain") ||path.equals("/stock/login")||
               path.equals("/SendOTPonemail") || path.equals("/verifyOTP") ||
               path.equals("/saveCaptaindata") || path.equals("/captainotpverify") ||
               path.equals("/captainsetpassword") || path.equals("/Captainforgetpassword") ||
               path.equals("/captainResetPassword") || path.equals("/captainResetPasswordCheck") ||
               path.startsWith("/auth/") || path.startsWith("/rider/") ||
               path.startsWith("/api/flutter/") || path.startsWith("/swagger") ||
               path.startsWith("/v3/api-docs") || path.startsWith("/ws/") ||
               path.endsWith(".html") || path.endsWith(".css") || path.endsWith(".js") ||
               path.endsWith(".png") || path.endsWith(".jpg") || path.endsWith(".ico");
    }

    private boolean isAdminUrl(String path) {
        String[] adminUrls = {
            "/document-verify", "/document-verify.html", "/document/verify", "/uploads/metadata/json"
        };
        for (String adminUrl : adminUrls) {
            if (path.startsWith(adminUrl))
                return true;
        }
        return false;
    }
}
