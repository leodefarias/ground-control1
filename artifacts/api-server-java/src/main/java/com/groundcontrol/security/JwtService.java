package com.groundcontrol.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;

/**
 * Emite e valida JWT (HS256). O segredo vem de configuração (env app.jwt.secret),
 * nunca embutido no token. O payload carrega apenas identificadores e a role —
 * jamais dados sensíveis ou o próprio segredo (slide 12).
 */
@Service
public class JwtService {

    public static final String CLAIM_ROLE = "role";
    public static final String CLAIM_MISSION = "missionId";

    private final SecretKey key;
    private final long expMinutes;

    public JwtService(
            @Value("${app.jwt.secret}") String secret,
            @Value("${app.jwt.exp-minutes:120}") long expMinutes) {
        byte[] bytes = secret.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            throw new IllegalStateException(
                    "app.jwt.secret precisa de ao menos 32 bytes (256 bits) para HS256");
        }
        this.key = Keys.hmacShaKeyFor(bytes);
        this.expMinutes = expMinutes;
    }

    /** Emite um token assinado. {@code missionId} pode ser null para roles globais. */
    public String issue(String subject, String role, String missionId) {
        Instant now = Instant.now();
        var builder = Jwts.builder()
                .subject(subject)
                .claim(CLAIM_ROLE, role)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(expMinutes * 60))) // expiração obrigatória (slide 13)
                .signWith(key);
        if (missionId != null) {
            builder.claim(CLAIM_MISSION, missionId);
        }
        return builder.compact();
    }

    /** Valida assinatura + expiração e devolve os claims. Lança JwtException se inválido. */
    public Jws<Claims> parse(String token) {
        return Jwts.parser().verifyWith(key).build().parseSignedClaims(token);
    }

    public long getExpMinutes() {
        return expMinutes;
    }
}
