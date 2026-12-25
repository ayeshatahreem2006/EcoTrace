package com.gss.plantmap.controller;

import com.gss.plantmap.model.User;
import com.gss.plantmap.repository.UserRepository;
import com.gss.plantmap.security.JwtService;
import com.gss.plantmap.security.UserPrincipal;
import com.gss.plantmap.service.DocumentStoreService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AuthControllerTest {
  private UserRepository userRepository;
  private PasswordEncoder passwordEncoder;
  private JwtService jwtService;
  private DocumentStoreService documentStore;
  private AuthController authController;

  @BeforeEach
  void setUp() {
    userRepository = mock(UserRepository.class);
    passwordEncoder = new BCryptPasswordEncoder();
    jwtService = new JwtService("a-very-long-secret-key-that-is-at-least-32-chars-long", 480);
    documentStore = mock(DocumentStoreService.class);
    authController = new AuthController(jwtService, userRepository, passwordEncoder, documentStore);
  }

  @Test
  void registerSuccessfullyCreatesStudent() {
    when(userRepository.existsByEmailIgnoreCase(anyString())).thenReturn(false);
    when(userRepository.existsByUsnIgnoreCase(anyString())).thenReturn(false);
    when(userRepository.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

    Map<String, String> body = Map.of(
        "fullName", "Ananya Sharma",
        "email", "ananya@student.gsss.edu",
        "usn", "4GW21CS001",
        "password", "EcoPass123",
        "confirmPassword", "EcoPass123"
    );

    Map<String, Object> res = authController.register(body);
    assertTrue((Boolean) res.get("ok"));
    assertNotNull(res.get("token"));
    Map<?, ?> userMap = (Map<?, ?>) res.get("user");
    assertEquals("Ananya Sharma", userMap.get("fullName"));
    assertEquals("ananya@student.gsss.edu", userMap.get("email"));
    assertEquals("4GW21CS001", userMap.get("usn"));

    verify(userRepository).save(argThat(u ->
        u.getEmail().equals("ananya@student.gsss.edu") &&
        passwordEncoder.matches("EcoPass123", u.getPasswordHash())
    ));
  }

  @Test
  void registerRejectsDuplicateEmail() {
    when(userRepository.existsByEmailIgnoreCase("ananya@student.gsss.edu")).thenReturn(true);

    Map<String, String> body = Map.of(
        "fullName", "Ananya Sharma",
        "email", "ananya@student.gsss.edu",
        "usn", "4GW21CS001",
        "password", "EcoPass123"
    );

    ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> authController.register(body));
    assertEquals(400, ex.getStatusCode().value());
    assertTrue(ex.getReason().contains("email address already exists"));
  }

  @Test
  void registerRejectsDuplicateUsn() {
    when(userRepository.existsByEmailIgnoreCase(anyString())).thenReturn(false);
    when(userRepository.existsByUsnIgnoreCase("4GW21CS001")).thenReturn(true);

    Map<String, String> body = Map.of(
        "fullName", "Ananya Sharma",
        "email", "ananya@student.gsss.edu",
        "usn", "4GW21CS001",
        "password", "EcoPass123"
    );

    ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> authController.register(body));
    assertEquals(400, ex.getStatusCode().value());
    assertTrue(ex.getReason().contains("USN / Student ID already exists"));
  }

  @Test
  void registerRejectsMismatchedPassword() {
    Map<String, String> body = Map.of(
        "fullName", "Ananya Sharma",
        "email", "ananya@student.gsss.edu",
        "usn", "4GW21CS001",
        "password", "EcoPass123",
        "confirmPassword", "DifferentPass"
    );

    ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> authController.register(body));
    assertEquals(400, ex.getStatusCode().value());
    assertTrue(ex.getReason().contains("Passwords do not match"));
  }

  @Test
  void loginSucceedsWithEmail() {
    String hash = passwordEncoder.encode("EcoPass123");
    User u = new User("u1", "Ananya Sharma", "ananya@student.gsss.edu", "4GW21CS001", hash, "ROLE_STUDENT", System.currentTimeMillis());
    when(userRepository.findByEmailIgnoreCase("ananya@student.gsss.edu")).thenReturn(Optional.of(u));

    Map<String, Object> res = authController.login(Map.of("username", "ananya@student.gsss.edu", "password", "EcoPass123"));
    assertTrue((Boolean) res.get("ok"));
    assertNotNull(res.get("token"));
    Map<?, ?> userMap = (Map<?, ?>) res.get("user");
    assertEquals("u1", userMap.get("id"));
  }

  @Test
  void loginSucceedsWithUsn() {
    String hash = passwordEncoder.encode("EcoPass123");
    User u = new User("u1", "Ananya Sharma", "ananya@student.gsss.edu", "4GW21CS001", hash, "ROLE_STUDENT", System.currentTimeMillis());
    when(userRepository.findByEmailIgnoreCase("4GW21CS001")).thenReturn(Optional.empty());
    when(userRepository.findByUsnIgnoreCase("4GW21CS001")).thenReturn(Optional.of(u));

    Map<String, Object> res = authController.login(Map.of("username", "4GW21CS001", "password", "EcoPass123"));
    assertTrue((Boolean) res.get("ok"));
    assertNotNull(res.get("token"));
  }

  @Test
  void loginRejectsWrongPassword() {
    String hash = passwordEncoder.encode("EcoPass123");
    User u = new User("u1", "Ananya Sharma", "ananya@student.gsss.edu", "4GW21CS001", hash, "ROLE_STUDENT", System.currentTimeMillis());
    when(userRepository.findByEmailIgnoreCase("ananya@student.gsss.edu")).thenReturn(Optional.of(u));

    ResponseStatusException ex = assertThrows(ResponseStatusException.class, () ->
        authController.login(Map.of("username", "ananya@student.gsss.edu", "password", "WrongPass"))
    );
    assertEquals(401, ex.getStatusCode().value());
  }

  @Test
  void resetPasswordUpdatesStudentPasswordWhenEmailAndUsnMatch() {
    String oldHash = passwordEncoder.encode("OldPass123");
    User u = new User("u1", "Ananya Sharma", "ananya@student.gsss.edu", "4GW21CS001", oldHash, "ROLE_STUDENT", System.currentTimeMillis());
    when(userRepository.findByEmailIgnoreCase("ananya@student.gsss.edu")).thenReturn(Optional.of(u));

    Map<String, String> body = Map.of(
        "email", "ananya@student.gsss.edu",
        "usn", "4GW21CS001",
        "newPassword", "NewPass456",
        "confirmPassword", "NewPass456"
    );

    Map<String, Object> res = authController.resetPassword(body);
    assertTrue((Boolean) res.get("ok"));
    verify(userRepository).save(argThat(saved -> passwordEncoder.matches("NewPass456", saved.getPasswordHash())));
  }
}

