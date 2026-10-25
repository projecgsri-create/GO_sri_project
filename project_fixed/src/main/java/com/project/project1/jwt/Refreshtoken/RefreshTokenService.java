package com.project.project1.jwt.Refreshtoken;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.Date;
import java.util.HexFormat;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
public class RefreshTokenService {

    public record Rotated(String refreshToken, String email, String role) {}

    @Autowired
    private RefreshTokenRepository repo;

    @Value("${jwt.refresh-expiration-days:7}")
    private long refreshDays;

    private final SecureRandom random = new SecureRandom();

    // Naya refresh token generate karo aur hash ke saath MongoDB me save karo
    public String create(String email, String role) {
        byte[] b = new byte[48];
        random.nextBytes(b);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(b);

        RefreshToken rt = new RefreshToken();
        rt.setTokenHash(hash(raw));
        rt.setEmail(email);
        rt.setRole(role);
        rt.setRevoked(false);
        rt.setCreatedAt(LocalDateTime.now());
        rt.setExpiresAt(Date.from(Instant.now().plus(refreshDays, ChronoUnit.DAYS)));
        repo.save(rt);
        return raw; // Sirf client ko raw token milega, DB me SHA-256 hash rahega
    }

    // Purana token verify karo, revoke karo aur naya token issue karo (Token Rotation)
    public Rotated rotate(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }

        RefreshToken old = repo.findByTokenHash(hash(raw)).orElse(null);
        if (old == null) {
            return null;
        }

        // Agar token pehle se revoked hai
        if (old.isRevoked()) {
            // 10 second grace window: 2 tabs ek saath refresh karein toh user logout na ho
            if (old.getRevokedAt() != null &&
                Duration.between(old.getRevokedAt(), LocalDateTime.now()).getSeconds() <= 10) {
                // Grace window ke dauran naya token create karke return karo (race condition protection)
                return new Rotated(create(old.getEmail(), old.getRole()), old.getEmail(), old.getRole());
            }

            // Asli token theft (10s se zyada purana revoked token dobara use hua): saare sessions revoke karo
            revokeAllForUser(old.getEmail());
            return null;
        }

        // Token expired check
        if (old.getExpiresAt() != null && old.getExpiresAt().before(new Date())) {
            return null;
        }

        // Purana token revoke karo
        old.setRevoked(true);
        old.setRevokedAt(LocalDateTime.now());
        repo.save(old);

        // Naya rotated token issue karo
        String newRaw = create(old.getEmail(), old.getRole());
        return new Rotated(newRaw, old.getEmail(), old.getRole());
    }

    // Single token revoke (Logout ke liye)
    public void revoke(String raw) {
        if (raw == null || raw.isBlank()) {
            return;
        }
        repo.findByTokenHash(hash(raw)).ifPresent(t -> {
            t.setRevoked(true);
            t.setRevokedAt(LocalDateTime.now());
            repo.save(t);
        });
    }

    // User ke saare refresh tokens revoke karo
    public void revokeAllForUser(String email) {
        for (RefreshToken t : repo.findByEmail(email)) {
            t.setRevoked(true);
            t.setRevokedAt(LocalDateTime.now());
            repo.save(t);
        }
    }

    // SHA-256 Hashing helper
    private String hash(String raw) {
        try {
            byte[] d = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(d);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm not available in current JVM", e);
        }
    }
}