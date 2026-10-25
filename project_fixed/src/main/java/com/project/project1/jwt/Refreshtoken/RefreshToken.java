package com.project.project1.jwt.Refreshtoken;

import java.time.LocalDateTime;
import java.util.Date;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import lombok.Data;

@Document("refresh_tokens")
@Data
public class RefreshToken {
    @Id
    private String id;
    @Indexed(unique = true)
    private String tokenHash;      // asli token nahi, uska SHA-256 hash
    private String email;
    private String role;           // ROLE_RIDER / ROLE_CAPTAIN
    private boolean revoked;
    private LocalDateTime revokedAt;
    @Indexed(expireAfterSeconds = 0)
    private Date expiresAt;        // MongoDB expire hone par TTL index se auto delete karega
    private LocalDateTime createdAt;
}
