package com.gss.plantmap.controller;

import com.gss.plantmap.model.User;
import com.gss.plantmap.repository.UserRepository;
import com.gss.plantmap.security.JwtService;
import com.gss.plantmap.security.SecurityUtils;
import com.gss.plantmap.security.UserPrincipal;
import com.gss.plantmap.service.DocumentStoreService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.*;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
  private final JwtService jwt;
  private final UserRepository userRepository;
  private final PasswordEncoder passwordEncoder;
  private final DocumentStoreService documentStore;

  @Value("${app.auth.username:admin}")
  private String authUsername;

  @Value("${app.auth.password:admin123}")
  private String authPassword;

  private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$");

  public AuthController(
      JwtService jwt,
      UserRepository userRepository,
      PasswordEncoder passwordEncoder,
      DocumentStoreService documentStore) {
    this.jwt = jwt;
    this.userRepository = userRepository;
    this.passwordEncoder = passwordEncoder;
    this.documentStore = documentStore;
  }

  @PostMapping("/register")
  public Map<String, Object> register(@RequestBody Map<String, String> body) {
    String fullName = body.getOrDefault("fullName", "").trim();
    String email = body.getOrDefault("email", "").trim().toLowerCase(Locale.ROOT);
    String usn = body.getOrDefault("usn", "").trim().toUpperCase(Locale.ROOT);
    String password = body.getOrDefault("password", "");
    String confirmPassword = body.getOrDefault("confirmPassword", "");

    if (fullName.length() < 2) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Full name must be at least 2 characters.");
    }
    if (email.isBlank() || !EMAIL_PATTERN.matcher(email).matches()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please provide a valid student email address.");
    }
    if (usn.length() < 3) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Please provide a valid student USN / Student ID.");
    }
    if (password.length() < 6) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be at least 6 characters long.");
    }
    if (!confirmPassword.isBlank() && !password.equals(confirmPassword)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Passwords do not match.");
    }

    if (userRepository.existsByEmailIgnoreCase(email)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An account with this email address already exists. Please sign in instead.");
    }
    if (userRepository.existsByUsnIgnoreCase(usn)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "An account with this USN / Student ID already exists. Please sign in instead.");
    }

    String id = UUID.randomUUID().toString();
    String hash = passwordEncoder.encode(password);
    User user = new User(id, fullName, email, usn, hash, "ROLE_STUDENT", System.currentTimeMillis());
    userRepository.save(user);

    UserPrincipal principal = new UserPrincipal(id, fullName, email, usn, "ROLE_STUDENT", hash);
    String token = jwt.generateForUser(principal);

    Map<String, Object> userMap = new LinkedHashMap<>();
    userMap.put("id", id);
    userMap.put("fullName", fullName);
    userMap.put("email", email);
    userMap.put("usn", usn);
    userMap.put("role", "ROLE_STUDENT");

    Map<String, Object> response = new LinkedHashMap<>();
    response.put("ok", true);
    response.put("message", "Registration successful. Welcome to EcoTrace!");
    response.put("token", token);
    response.put("user", userMap);
    return response;
  }

  @PostMapping("/login")
  public Map<String, Object> login(@RequestBody Map<String, String> body) {
    String identifier = body.getOrDefault("username", "");
    if (identifier.isBlank()) identifier = body.getOrDefault("email", "");
    if (identifier.isBlank()) identifier = body.getOrDefault("usn", "");
    identifier = identifier.trim();

    String password = body.getOrDefault("password", "");
    if (identifier.isBlank() || password.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Student Email/USN and password are required.");
    }

    Optional<User> found = userRepository.findByEmailIgnoreCase(identifier);
    if (found.isEmpty()) {
      found = userRepository.findByUsnIgnoreCase(identifier);
    }

    if (found.isPresent()) {
      User user = found.get();
      if (!passwordEncoder.matches(password, user.getPasswordHash())) {
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid student credentials.");
      }

      UserPrincipal principal = new UserPrincipal(user.getId(), user.getFullName(), user.getEmail(), user.getUsn(), user.getRole(), user.getPasswordHash());
      String token = jwt.generateForUser(principal);

      Map<String, Object> userMap = new LinkedHashMap<>();
      userMap.put("id", user.getId());
      userMap.put("fullName", user.getFullName());
      userMap.put("email", user.getEmail());
      userMap.put("usn", user.getUsn());
      userMap.put("role", user.getRole());

      return Map.of("ok", true, "token", token, "username", user.getEmail(), "user", userMap);
    }

    // Admin fallback credentials
    if (authUsername != null && !authUsername.isBlank() && authUsername.equalsIgnoreCase(identifier)) {
      boolean adminPassMatches = authPassword != null &&
          (authPassword.equals(password) || passwordEncoder.matches(password, authPassword));
      if (adminPassMatches) {
        UserPrincipal adminPrincipal = new UserPrincipal("admin", "Administrator", "admin@ecotrace.local", "ADMIN", "ROLE_ADMIN", "");
        String token = jwt.generateForUser(adminPrincipal);
        Map<String, Object> adminMap = Map.of(
            "id", "admin",
            "fullName", "Administrator",
            "email", "admin@ecotrace.local",
            "usn", "ADMIN",
            "role", "ROLE_ADMIN"
        );
        return Map.of("ok", true, "token", token, "username", "admin", "user", adminMap);
      }
    }

    throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid student credentials.");
  }

  @GetMapping("/me")
  public Map<String, Object> me() {
    UserPrincipal user = SecurityUtils.getCurrentUser();
    if (user == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Not authenticated.");
    }
    return Map.of(
        "id", user.getId(),
        "fullName", user.getFullName() == null ? "" : user.getFullName(),
        "email", user.getEmail() == null ? "" : user.getEmail(),
        "usn", user.getUsn() == null ? "" : user.getUsn(),
        "role", user.getRole()
    );
  }

  @PostMapping("/reset-password")
  public Map<String, Object> resetPassword(@RequestBody Map<String, String> body) {
    String email = body.getOrDefault("email", "").trim().toLowerCase(Locale.ROOT);
    String usn = body.getOrDefault("usn", "").trim().toUpperCase(Locale.ROOT);
    String newPassword = body.getOrDefault("newPassword", "");
    String confirmPassword = body.getOrDefault("confirmPassword", "");

    if (email.isBlank() || usn.isBlank() || newPassword.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email, USN, and new password are required.");
    }
    if (!confirmPassword.isBlank() && !newPassword.equals(confirmPassword)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Passwords do not match.");
    }
    if (newPassword.length() < 6) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "New password must be at least 6 characters.");
    }

    Optional<User> found = userRepository.findByEmailIgnoreCase(email);
    if (found.isEmpty() || !usn.equalsIgnoreCase(found.get().getUsn())) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "No registered account matches both this email and USN.");
    }

    User user = found.get();
    user.setPasswordHash(passwordEncoder.encode(newPassword));
    userRepository.save(user);

    return Map.of("ok", true, "message", "Password has been successfully updated. You can now log in.");
  }

  @GetMapping("/legacy-unassigned")
  public List<Map<String, Object>> listLegacyUnassigned() {
    return documentStore.listUnassignedCampuses();
  }

  @PostMapping("/claim-legacy")
  public Map<String, Object> claimLegacy(@RequestBody Map<String, String> body) {
    String userId = SecurityUtils.getCurrentUserId();
    if (userId == null) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required.");
    }
    String campusId = body.getOrDefault("campusId", "").trim();
    if (campusId.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "campusId is required.");
    }

    boolean claimed = documentStore.claimLegacyCampus(campusId, userId);
    if (!claimed) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This survey is either already claimed or does not exist.");
    }
    return Map.of("ok", true, "message", "Survey records successfully assigned to your account.");
  }

  @PostMapping("/admin/assign-legacy")
  public Map<String, Object> adminAssignLegacy(@RequestBody Map<String, String> body) {
    UserPrincipal principal = SecurityUtils.getCurrentUser();
    if (principal == null || !"ROLE_ADMIN".equals(principal.getRole())) {
      throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Administrative privileges required.");
    }

    String campusId = body.getOrDefault("campusId", "").trim();
    String target = body.getOrDefault("targetEmailOrUsn", "").trim();
    if (campusId.isBlank() || target.isBlank()) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "campusId and targetEmailOrUsn are required.");
    }

    Optional<User> student = userRepository.findByEmailIgnoreCase(target);
    if (student.isEmpty()) {
      student = userRepository.findByUsnIgnoreCase(target);
    }
    if (student.isEmpty()) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Target student not found.");
    }

    boolean ok = documentStore.assignCampusOwner(campusId, student.get().getId());
    if (!ok) {
      throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Campus not found.");
    }
    return Map.of("ok", true, "message", "Assigned campus and related survey records to " + student.get().getFullName());
  }
}
