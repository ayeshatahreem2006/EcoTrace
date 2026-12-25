package com.gss.plantmap.security;

import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
public class JwtFilter extends OncePerRequestFilter {
  private final JwtService jwt;

  public JwtFilter(JwtService jwt) {
    this.jwt = jwt;
  }

  @Override
  protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
      throws IOException, ServletException {
    String header = req.getHeader("Authorization");
    if (header != null && header.startsWith("Bearer ")) {
      String token = header.substring(7).trim();
      try {
        Claims claims = jwt.parseClaims(token);
        String subject = claims.getSubject();
        String userId = claims.get("userId", String.class);
        if (userId == null || userId.isBlank()) {
          userId = subject;
        }
        String email = claims.get("email", String.class);
        if (email == null) {
          email = (subject != null && subject.contains("@")) ? subject : "";
        }
        String usn = claims.get("usn", String.class);
        String fullName = claims.get("fullName", String.class);
        String role = claims.get("role", String.class);
        if (role == null || role.isBlank()) {
          role = "ROLE_STUDENT";
        }

        UserPrincipal principal = new UserPrincipal(userId, fullName, email, usn, role, "");
        var auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
      } catch (Exception ignored) {
        // Token invalid or expired - leave unauthenticated
      }
    }
    chain.doFilter(req, res);
  }
}
