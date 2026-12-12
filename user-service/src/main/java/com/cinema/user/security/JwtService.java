package com.cinema.user.security;

import com.cinema.user.model.UserAccount;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/** Cấp JWT (HS256). API Gateway dùng cùng khóa để kiểm tra chữ ký. */
@Service
public class JwtService {
    private final SecretKey key;
    private final long hours;

    public JwtService(@Value("${app.jwt-secret}") String secret, @Value("${app.jwt-hours}") long hours) {
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.hours = hours;
    }

    public String issue(UserAccount u) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(u.id))
                .claim("role", u.role)
                .claim("name", u.fullName)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plusSeconds(hours * 3600)))
                .signWith(key)
                .compact();
    }
}
