package in.ac.bmsce.bmsathi.security;

import in.ac.bmsce.bmsathi.config.AppProperties;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Component;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;

@Component
public class JwtUtil {

    private final SecretKey key;
    private final long expirationMs;

    public JwtUtil(AppProperties props) {
        String raw = props.getJwtSecret();
        if (raw == null || raw.length() < 32) {
            raw = (raw == null ? "" : raw) + "-bmsathi-padding-key-2026-secure-min-32";
        }
        this.key = Keys.hmacShaKeyFor(raw.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = props.getJwtExpirationMs();
    }

    public String generateToken(long userId, String email, String name, String role) {
        Date now = new Date();
        Date exp = new Date(now.getTime() + expirationMs);
        return Jwts.builder()
                .subject(String.valueOf(userId))
                .claim("email", email)
                .claim("name", name)
                .claim("role", role.toLowerCase())
                .issuedAt(now)
                .expiration(exp)
                .signWith(key)
                .compact();
    }

    public AuthenticatedUser parseToken(String token) {
        Claims claims = Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
        long userId = Long.parseLong(claims.getSubject());
        String email = claims.get("email", String.class);
        String name = claims.get("name", String.class);
        String role = claims.get("role", String.class);
        return new AuthenticatedUser(userId, email, name, role == null ? "student" : role.toLowerCase());
    }
}
