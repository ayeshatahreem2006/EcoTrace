package com.gss.plantmap.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;

@Service
public class JwtService {
  private final SecretKey key;
  private final long expirationMs;

  public JwtService(
      @Value("${app.jwt.secret}") String secret,
      @Value("${app.jwt.expiration-minutes:480}") long mins) {
    String s = (secret == null || secret.length() < 32)
        ? String.format("%-32s", secret == null ? "" : secret).replace(' ', 'x')
        : secret;
    this.key = Keys.hmacShaKeyFor(s.getBytes(StandardCharsets.UTF_8));
    this.expirationMs = mins * 60_000L;
  }

  public String generate(String username) {
    return generate(username, Map.of());
  }

  public String generate(String subject, Map<String, Object> claims) {
    var builder = Jwts.builder()
        .subject(subject)
        .issuedAt(new Date())
        .expiration(new Date(System.currentTimeMillis() + expirationMs));
    if (claims != null && !claims.isEmpty()) {
      claims.forEach(builder::claim);
    }
    return builder.signWith(key).compact();
  }

  public String generateForUser(UserPrincipal user) {
    return generate(user.getId(), Map.of(
        "userId", user.getId(),
        "email", user.getEmail() == null ? "" : user.getEmail(),
        "usn", user.getUsn() == null ? "" : user.getUsn(),
        "fullName", user.getFullName() == null ? "" : user.getFullName(),
        "role", user.getRole()
    ));
  }

  public Claims parseClaims(String token) {
    return Jwts.parser()
        .verifyWith(key)
        .build()
        .parseSignedClaims(token)
        .getPayload();
  }

  public String username(String token) {
    return parseClaims(token).getSubject();
  }
}
