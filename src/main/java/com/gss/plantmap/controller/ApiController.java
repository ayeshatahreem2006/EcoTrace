package com.gss.plantmap.controller;

import com.gss.plantmap.security.SecurityUtils;
import com.gss.plantmap.service.DocumentStoreService;
import com.gss.plantmap.service.SyncService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

@RestController
@RequestMapping("/api")
public class ApiController {
  private final DocumentStoreService store;
  private final SyncService sync;
  private final Path uploadDir;
  private final String mapsKey;

  public ApiController(
      DocumentStoreService store,
      SyncService sync,
      @Value("${app.upload-dir:./uploads}") String uploadDir,
      @Value("${app.maps-api-key:}") String mapsKey) throws IOException {
    this.store = store;
    this.sync = sync;
    this.mapsKey = mapsKey;
    this.uploadDir = Paths.get(uploadDir).toAbsolutePath().normalize();
    Files.createDirectories(this.uploadDir);
  }

  @GetMapping("/health")
  public Map<String, Object> health() {
    return Map.of("ok", true, "storage", "postgresql");
  }

  @GetMapping("/config/maps")
  public Map<String, Object> mapsConfig() {
    return Map.of("apiKey", mapsKey == null ? "" : mapsKey);
  }

  @GetMapping("/pull")
  public Map<String, Object> pull(@RequestParam(required = false) String campusId) {
    String actorId = SecurityUtils.getCurrentUserId();
    List<Map<String, Object>> allCampuses = store.listAllCampusesWithStats();
    if (actorId != null) {
      for (Map<String, Object> c : allCampuses) {
        c.put("isOwner", actorId.equals(c.get("ownerId")));
      }
    }

    boolean hasCampus = (campusId != null && !campusId.isBlank());
    return Map.of(
        "campuses", allCampuses,
        "plantMaster", store.list("plantMaster", Map.of()),
        "areas", hasCampus ? store.list("areas", Map.of("campusId", campusId)) : List.of(),
        "observations", hasCampus ? store.list("observations", Map.of("campusId", campusId)) : List.of(),
        "auditLogs", hasCampus ? store.list("auditLogs", Map.of("campusId", campusId)) : List.of(),
        "tombstones", actorId != null ? store.tombstones(actorId) : store.tombstones()
    );
  }

  @PostMapping("/sync")
  public Map<String, Object> sync(@RequestBody Map<String, Object> body) {
    String actorId = SecurityUtils.getCurrentUserId();
    return sync.sync(body, actorId);
  }

  @PostMapping(value = "/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public Map<String, Object> uploadMultipart(@RequestPart("file") MultipartFile file) throws IOException {
    if (file.isEmpty()) throw new IllegalArgumentException("Empty file");
    String contentType = Optional.ofNullable(file.getContentType()).orElse("").toLowerCase(Locale.ROOT);
    if (!Set.of("image/jpeg", "image/png", "image/webp", "image/gif").contains(contentType)) {
      throw new IllegalArgumentException("Only JPG, PNG, WEBP and GIF images are allowed");
    }
    String original = Optional.ofNullable(file.getOriginalFilename()).orElse("photo");
    String safe = original.replaceAll("[^a-zA-Z0-9._-]", "_");
    String name = UUID.randomUUID() + "_" + safe;
    Files.copy(file.getInputStream(), uploadDir.resolve(name), StandardCopyOption.REPLACE_EXISTING);
    return Map.of("id", name, "url", "/uploads/" + name);
  }

  @PostMapping(value = "/upload", consumes = MediaType.APPLICATION_JSON_VALUE)
  public Map<String, Object> uploadJson(@RequestBody Map<String, String> body) throws IOException {
    String data = body.get("data");
    String filename = body.getOrDefault("filename", "photo.jpg");
    if (data == null || !data.contains(",")) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid image data payload");
    }

    String[] parts = data.split(",", 2);
    String header = parts[0];
    String base64 = parts[1];

    String ext = ".jpg";
    if (header.contains("image/png")) ext = ".png";
    else if (header.contains("image/webp")) ext = ".webp";
    else if (header.contains("image/gif")) ext = ".gif";

    byte[] bytes = Base64.getDecoder().decode(base64);
    String safeName = filename.replaceAll("[^a-zA-Z0-9._-]", "_");
    if (!safeName.contains(".")) safeName += ext;
    String name = UUID.randomUUID() + "_" + safeName;
    Files.write(uploadDir.resolve(name), bytes, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING);
    return Map.of("id", name, "url", "/uploads/" + name);
  }
}
