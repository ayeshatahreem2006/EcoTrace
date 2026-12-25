package com.gss.plantmap.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.Resource;
import org.springframework.core.io.UrlResource;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

import java.nio.file.*;

@RestController
@RequestMapping("/uploads")
public class UploadResourceController {
  private final Path dir;

  public UploadResourceController(@Value("${app.upload-dir:./uploads}") String dir) {
    this.dir = Paths.get(dir).toAbsolutePath().normalize();
  }

  @GetMapping("/{name:.+}")
  public ResponseEntity<Resource> get(@PathVariable String name) throws Exception {
    Path p = dir.resolve(name).normalize();
    if (!p.startsWith(dir) || !Files.exists(p) || !Files.isRegularFile(p)) {
      return ResponseEntity.notFound().build();
    }
    Resource r = new UrlResource(p.toUri());
    String ct = Files.probeContentType(p);
    MediaType mediaType = MediaType.parseMediaType(ct == null ? "application/octet-stream" : ct);
    return ResponseEntity.ok().contentType(mediaType).body(r);
  }
}
