package com.gss.plantmap.security;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class JwtServiceTest {
  @Test
  void generatedTokenContainsUsername() {
    JwtService service = new JwtService("test-secret-that-is-at-least-32-characters-long", 60);
    String token = service.generate("admin");
    assertNotNull(token);
    assertEquals("admin", service.username(token));
  }

  @Test
  void invalidTokenIsRejected() {
    JwtService service = new JwtService("test-secret-that-is-at-least-32-characters-long", 60);
    assertThrows(Exception.class, () -> service.username("not-a-jwt"));
  }
}
