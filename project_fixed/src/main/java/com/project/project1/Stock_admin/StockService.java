package com.project.project1.Stock_admin;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class StockService {

    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final int MIN_PASSWORD_LENGTH = 8;

    @Autowired
    private Stockrepository repo;

    // SecurityConfig me jo PasswordEncoder bean hai (BCrypt), wahi use hota hai
    @Autowired
    private PasswordEncoder passwordEncoder;

    // ─────────────────────────────────────────────
    //  REGISTER  (sirf ADMIN kar sakta hai, SecurityConfig me rule hai)
    // ─────────────────────────────────────────────
    public Map<String, Object> register(String name, String email, String password) {

        if (name == null || name.isBlank()) {
            return error("Name is required", 400);
        }
        if (email == null || !EMAIL.matcher(email.trim()).matches()) {
            return error("Valid email is required", 400);
        }
        if (password == null || password.length() < MIN_PASSWORD_LENGTH) {
            return error("Password must be at least " + MIN_PASSWORD_LENGTH + " characters", 400);
        }

        String cleanEmail = email.trim().toLowerCase();

        if (repo.findByUseremailIgnoreCase(cleanEmail).isPresent()) {
            return error("User already exist", 409);
        }

        Stockadmin admin = new Stockadmin();
        admin.setName(name.trim());
        admin.setUseremail(cleanEmail);
        admin.setPasswordHash(passwordEncoder.encode(password));
        admin.setActive(true);
        admin.setCreatedAt(LocalDateTime.now());

        try {
            repo.save(admin);
        } catch (DuplicateKeyException e) {
            return error("User already exist", 409);
        }

        Map<String, Object> res = new HashMap<>();
        res.put("status", "success");
        res.put("message", "Stock admin created successfully");
        res.put("email", cleanEmail);
        res.put("name", admin.getName());
        return res;
    }

    // ─────────────────────────────────────────────
    //  LOGIN CHECK
    //  Email ya password galat ho to null. Sahi ho to Stockadmin (active hai ya nahi, controller dekhta hai)
    // ─────────────────────────────────────────────
    public Stockadmin authenticate(String email, String password) {
        if (email == null || password == null) {
            return null;
        }
        Optional<Stockadmin> found = repo.findByUseremailIgnoreCase(email.trim());
        if (found.isEmpty()) {
            return null;
        }
        Stockadmin admin = found.get();
        if (admin.getPasswordHash() == null || !passwordEncoder.matches(password, admin.getPasswordHash())) {
            return null;
        }
        return admin;
    }

    // Login hone ke baad last login time save karo
    public void markLoggedIn(Stockadmin admin) {
        admin.setLastLoginAt(LocalDateTime.now());
        repo.save(admin);
    }

    // ─────────────────────────────────────────────
    //  MY PROFILE  (passwordHash kabhi bahar nahi jata)
    // ─────────────────────────────────────────────
    public Map<String, Object> getProfile(String email) {
        if (email == null) {
            return error("Not logged in", 401);
        }
        Optional<Stockadmin> found = repo.findByUseremailIgnoreCase(email.trim());
        if (found.isEmpty()) {
            return error("Stock admin not found", 404);
        }
        Stockadmin a = found.get();

        Map<String, Object> res = new HashMap<>();
        res.put("status", "success");
        res.put("name", a.getName());
        res.put("email", a.getUseremail());
        res.put("role", "ROLE_STOCK_ADMIN");
        res.put("active", a.isActive());
        res.put("createdAt", a.getCreatedAt());
        res.put("lastLoginAt", a.getLastLoginAt());
        return res;
    }

    private Map<String, Object> error(String message, int code) {
        Map<String, Object> res = new HashMap<>();
        res.put("status", "error");
        res.put("code", code);
        res.put("message", message);
        return res;
    }
}