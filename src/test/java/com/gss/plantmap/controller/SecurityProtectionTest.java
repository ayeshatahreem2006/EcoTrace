package com.gss.plantmap.controller;

import com.gss.plantmap.security.UserPrincipal;
import com.gss.plantmap.service.DocumentStoreService;
import com.gss.plantmap.service.SyncService;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class SecurityProtectionTest {
  private DocumentStoreService store;
  private ExcelController excelController;
  private ApiController apiController;

  @BeforeEach
  void setUp() throws IOException {
    store = mock(DocumentStoreService.class);
    SyncService syncService = mock(SyncService.class);
    excelController = new ExcelController(store);
    apiController = new ApiController(store, syncService, "./target/test-uploads", "");
  }

  @AfterEach
  void tearDown() {
    SecurityContextHolder.clearContext();
  }

  private void authenticateAs(String userId) {
    UserPrincipal principal = new UserPrincipal(userId, "Test Student", "student@college.edu", "USN001", "ROLE_STUDENT", "");
    var auth = new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities());
    SecurityContextHolder.getContext().setAuthentication(auth);
  }

  @Test
  void excelExportReturnsNotFoundForMissingCampus() throws IOException {
    authenticateAs("student-b");
    when(store.campusExists("missing-camp")).thenReturn(false);

    ResponseEntity<byte[]> response = excelController.plants("missing-camp");
    assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
  }

  @Test
  void excelExportIncludesManualPlantNamesAndScientificNames() throws IOException {
    authenticateAs("student-b");
    when(store.campusExists("camp-1")).thenReturn(true);
    when(store.list("observations", Map.of("campusId", "camp-1"))).thenReturn(List.of(
        Map.of(
            "id", "obs-manual-1",
            "campusId", "camp-1",
            "areaId", "area-1",
            "plantSource", "manual",
            "plantNameSnapshot", "Plumeria",
            "manualScientificName", "Plumeria rubra",
            "count", 4,
            "health", "healthy"
        )
    ));
    when(store.list("plantMaster", Map.of())).thenReturn(List.of());
    when(store.list("areas", Map.of("campusId", "camp-1"))).thenReturn(List.of(
        Map.of("id", "area-1", "name", "East Garden")
    ));

    ResponseEntity<byte[]> response = excelController.plants("camp-1");
    assertEquals(HttpStatus.OK, response.getStatusCode());
    assertNotNull(response.getBody());

    try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(response.getBody()))) {
      var row = wb.getSheetAt(0).getRow(1);
      assertEquals("Plumeria", row.getCell(0).getStringCellValue());
      assertEquals("Plumeria rubra", row.getCell(1).getStringCellValue());
      assertEquals("manual", row.getCell(2).getStringCellValue());
      assertEquals("East Garden", row.getCell(3).getStringCellValue());
    }
  }

  @Test
  void pullEndpointReturnsSharedCampusesWithOwnershipFlag() {
    authenticateAs("student-b");
    Map<String, Object> sharedCampus = new LinkedHashMap<>();
    sharedCampus.put("id", "camp-1");
    sharedCampus.put("ownerId", "student-a");
    sharedCampus.put("campusName", "Shared Campus");
    when(store.listAllCampusesWithStats()).thenReturn(List.of(sharedCampus));
    when(store.list(eq("plantMaster"), anyMap())).thenReturn(List.of());
    when(store.list("areas", Map.of("campusId", "camp-1"))).thenReturn(List.of(Map.of("id", "a1", "name", "Lawn")));
    when(store.list("observations", Map.of("campusId", "camp-1"))).thenReturn(List.of());
    when(store.list("auditLogs", Map.of("campusId", "camp-1"))).thenReturn(List.of());
    when(store.tombstones("student-b")).thenReturn(new HashSet<>());

    Map<String, Object> res = apiController.pull("camp-1");
    List<?> campuses = (List<?>) res.get("campuses");
    assertEquals(1, campuses.size());
    assertEquals(Boolean.FALSE, ((Map<?, ?>) campuses.get(0)).get("isOwner"));
    assertEquals(1, ((List<?>) res.get("areas")).size());
  }
}
