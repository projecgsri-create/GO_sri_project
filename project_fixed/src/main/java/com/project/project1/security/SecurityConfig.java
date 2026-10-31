package com.project.project1.security;

import com.project.project1.jwt.JwtFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

        @Autowired
        private JwtFilter jwtFilter;

        @Value("${admin.username}")
        private String adminUsername;
        @Value("${admin.password}")
        private String adminPassword;

        private static final String[] ADMIN_URLS = {
                        "/document-verify", "/document-verify.html", "/document/verify", "/uploads/metadata/json",
                        "/api/captains/online"
        };

        @Bean
        public InMemoryUserDetailsManager userDetailsService() {
                UserDetails admin = User
                                .withUsername(adminUsername)
                                .password(passwordEncoder().encode(adminPassword))
                                .roles("ADMIN")
                                .build();
                return new InMemoryUserDetailsManager(admin);
        }

        @Bean
        public AccessDeniedHandler customAccessDeniedHandler() {
                return (HttpServletRequest request, HttpServletResponse response,
                                org.springframework.security.access.AccessDeniedException ex) -> {
                        response.setStatus(jakarta.servlet.http.HttpServletResponse.SC_FORBIDDEN);
                        response.setContentType("application/json");
                        try {
                                response.getWriter().write(
                                                "{\"status\":\"error\",\"error\":\"Forbidden\",\"message\":\"Access Denied: You do not have permission to access this resource.\"}");
                        } catch (java.io.IOException ignored) {
                        }
                };
        }

        private boolean isAdminUrl(String path) {
                for (String adminUrl : ADMIN_URLS) {
                        if (path.startsWith(adminUrl))
                                return true;
                }
                return false;
        }

        @Bean
        public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
                http
                                .csrf(csrf -> csrf.disable())
                                .headers(headers -> headers.frameOptions(frame -> frame.sameOrigin()))
                                .httpBasic(basic -> basic.disable())
                                .sessionManagement(session -> session
                                                .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED))
                                .exceptionHandling(ex -> ex
                                                .accessDeniedHandler(customAccessDeniedHandler())
                                                .authenticationEntryPoint((request, response, authException) -> {
                                                        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                                                        response.setContentType("application/json");
                                                        try {
                                                                response.getWriter().write(
                                                                                "{\"status\":\"error\",\"error\":\"Unauthorized\",\"message\":\"Please authenticate with a valid JWT Bearer token to access this resource.\"}");
                                                        } catch (java.io.IOException ignored) {
                                                        }
                                                }))
                                .authorizeHttpRequests(auth -> auth

                                                // Captain sign-up: profile save (token abhi nahi hota)
                                                .requestMatchers(org.springframework.http.HttpMethod.POST,
                                                                "/captainprofile")

                                                .permitAll()
                                                .requestMatchers("/document/upload", "/image/upload", "/Idproof/upload")
                                                .permitAll()
                                                .requestMatchers(org.springframework.http.HttpMethod.POST,
                                                                "/auth/refresh", "/auth/logout")
                                                .permitAll()
                                                .requestMatchers(org.springframework.http.HttpMethod.GET,
                                                                "/quick/image/**")
                                                .permitAll()

                                                // ── Public: admin login + sirf health check ──
                                                // (yeh ADMIN wale rules se PEHLE hona zaroori hai, kyunki pehla match
                                                // jeet-ta hai)
                                                .requestMatchers(
                                                                "/admin/login", "/admin-login", "/admin-login.html",
                                                                "/actuator/health", "/actuator/health/**")
                                                .permitAll()

                                                // ── ADMIN only ──
                                                .requestMatchers(
                                                                "/document-verify.html", "/document/verify",
                                                                "/uploads/metadata/json",
                                                                "/stock/register","/document/approved",
                                                                // Actuator (health ke alawa) + Spring Boot Admin
                                                                // dashboard
                                                                "/actuator/**", "/admin", "/admin/**",
                                                                "/instances/**", "/applications/**", "/wallboard/**")
                                                .hasRole("ADMIN")
                                                // - stock admin only
                                                .requestMatchers("/add", "/quick/**", "/stock/me")
                                                .hasRole("STOCK_ADMIN")

                                                // ── CAPTAIN or ADMIN ──
                                                .requestMatchers("/document/view")
                                                .hasAnyRole("CAPTAIN", "ADMIN")

                                                // ── RIDER only ──
                                                .requestMatchers(
                                                                "/riderGetUserData", "/riderGetProfile",
                                                                "/api/captains/online",
                                                                "/riderSaveProfile",
                                                                "/RiderWallet.html", "/bookRide/rider/**",
                                                                "/homepage.html", "/rider_available_captains.html",
                                                                "/go-sri-booking.html",
                                                                "/riderLogout",
                                                                "/bookRideSaveData_sendNotification",
                                                                "/bookRiderSaveData_sendNotification",
                                                                "/bookRide/rider/notifications",
                                                                "/bookRide/rider/remove",
                                                                "/bookRide/rider/complete",
                                                                "/bookRide/broadcast",

                                                                "/api/captains/nearby", "/api/captains/match",
                                                                "/api/flutter/captains/nearby",
                                                                "/api/flutter/book", "/api/flutter/captains",
                                                                "/api/flutter/ride/match",
                                                                "/profilepage.html")
                                                .hasRole("RIDER")

                                                // ── CAPTAIN only ──
                                                .requestMatchers(
                                                                "/CaptainWallet.html",
                                                                "/document/status", "/api/captain/document-status",
                                                                "/bookRide/updateStatus",
                                                                "/api/captain/location", "/api/captain/offline",
                                                                "/captain-dashboard.html", "/captain_homepage.html",
                                                                "/captaine_metadata_store",
                                                                "/document-upload.html",
                                                                "/Riderprofilepage.html", "/captainprofile",
                                                                "/captainprofile/data", "/CaptainProfile.html",
                                                                "/captainLogout",
                                                                "/read_data", "/saveCaptaineVerifiction",
                                                                "/homepagecaptainredirect",
                                                                "/document/approved", "/bookRide/notifications",
                                                                "/bookRide/remove",
                                                                "/bookRide/tracking/update-coords",
                                                                "/bookRide/tracking/simulate")
                                                .hasRole("CAPTAIN")

                                                // ── RIDER or CAPTAIN ──
                                                .requestMatchers(
                                                                "/bookRide/tracking/**", "/ride-tracking.html",
                                                                "/api/estimate-fare", "/api/me",
                                                                "/bookRide/status", "/bookRide/payment-details",
                                                                "/bookRide/markSeen",
                                                                "/api/flutter/tracking/**",
                                                                "/api/flutter/estimate-fare",
                                                                "/api/flutter/wallet/**", "/api/flutter/ride/**",
                                                                "/api/wallet/**",
                                                                "/api/chat/**")
                                                .hasAnyRole("RIDER", "CAPTAIN")

                                                // ── RIDER, CAPTAIN or ADMIN ──
                                                .requestMatchers(
                                                                "/document/file", "/document/file/**")
                                                .hasAnyRole("RIDER", "CAPTAIN", "ADMIN")

                                                // ── Public (no auth required) ──
                                                .requestMatchers(
                                                                "/", "/index.html", "/firstpage.html", "/api/test/docs",
                                                                "/stock/login",

                                                                // Rider auth flow
                                                                "/riderLogin", "/riderSignInForm",
                                                                "/riderVerifyOtp", "/riderotpverify",
                                                                "/riderotpverify.html", "/RiderOTPverify.html",
                                                                "/riderSetPassword", "/setpassword.html",
                                                                "/riderForgetPassword", "/forgetpassword.html",
                                                                "/riderResetPassword", "/resetpassword.html",
                                                                "/rider/sendOtp", "/rider/verifyOtp", "/verify/OTP",
                                                                "/riderVerifyForgetOtp",
                                                                "/ridersign-in.html",

                                                                // Captain auth flow
                                                                "/saveCaptaindata", "/captainotpverify",
                                                                "/SendOTPonemail",
                                                                "/CaptainOTPverify.html", "/verifyOTP",
                                                                "/captainprofile",
                                                                "/captainsetpassword", "/Captainsignsetpassword.html",
                                                                "/login/captain", "/CaptainLoginpage.html",
                                                                "/captainsign-in.html",
                                                                "/CaptainloginOTP.html", "/Captainforgetpassword",
                                                                "/RiderLoginpage.html", "/RiderloginOTP.html",
                                                                "/captaine_metadata_store",
                                                                "/Ridersignsetpassword.html",
                                                                "/rider/resendOtp", "/captain/resendOtp",

                                                                // Public pages
                                                                "/captain_book.html", "/captaine_book.html",
                                                                "/add-money.html", "/payment.html",
                                                                "/captainResetPassword",
                                                                "/captainResetPasswordCheck",
                                                                "/setpassword_after_loginpage_redirect.html",
                                                                "/api_documents.html",

                                                                // Flutter public endpoints (login & signup)
                                                                "/api/flutter/login", "/api/flutter/captain/login",
                                                                "/api/flutter/fare/configurations/**",
                                                                "/api/flutter/register", "/api/flutter/verify-otp",
                                                                "/api/flutter/set-password",
                                                                "/api/flutter/captain/register",
                                                                "/api/flutter/captain/verify-otp",
                                                                "/api/flutter/captain/set-password",

                                                                // Static resources & Test pages
                                                                "/css/**", "/js/**", "/images/**", "/error",
                                                                "/chat-test.html",

                                                                // Swagger
                                                                "/swagger-ui/**", "/swagger-ui.html",
                                                                "/v3/api-docs/**", "/v3/api-docs",

                                                                // WebSocket
                                                                "/ws/**",
                                                                // Spring Boot Admin UI ki static files (andar koi data
                                                                // nahi)
                                                                "/assets/**")
                                                .permitAll()

                                                .anyRequest().authenticated());

                http.addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
                return http.build();
        }

        @Bean
        public PasswordEncoder passwordEncoder() {
                return new BCryptPasswordEncoder();
        }
}