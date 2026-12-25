package com.gss.plantmap.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.gss.plantmap.model.Campus;
import com.gss.plantmap.model.Observation;
import com.gss.plantmap.repository.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Full end-to-end PostgreSQL integration suite.
 * Uses a SEPARATE dedicated PostgreSQL test database (name MUST be exactly campus_ecomap_test).
 * Enabled when TEST_DB_PASSWORD is provided in the environment.
 */
@SpringBootTest
@AutoConfigureMockMvc
@EnabledIfEnvironmentVariable(named = "TEST_DB_PASSWORD", matches = ".+")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class StudentWorkflowIntegrationTest {

  private static String resolvedTestDbUrl() {
    String url = System.getenv().getOrDefault("TEST_DB_URL", "jdbc:postgresql://localhost:5432/campus_ecomap_test");
    if (!url.startsWith("jdbc:postgresql://")) {
      throw new IllegalStateException("SAFETY GUARD: TEST_DB_URL must start with 'jdbc:postgresql://'");
    }
    String dbName = url.contains("/") ? url.substring(url.lastIndexOf('/') + 1).split("\\?")[0] : "";
    if (!"campus_ecomap_test".equals(dbName)) {
      throw new IllegalStateException("SAFETY GUARD: TEST_DB_URL database name must be exactly 'campus_ecomap_test', got: " + dbName);
    }
    return url;
  }

  @DynamicPropertySource
  static void configureTestDb(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", StudentWorkflowIntegrationTest::resolvedTestDbUrl);
    registry.add("spring.datasource.username", () -> System.getenv().getOrDefault("TEST_DB_USERNAME", "postgres"));
    registry.add("spring.datasource.password", () -> System.getenv("TEST_DB_PASSWORD"));
    registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    registry.add("spring.flyway.enabled", () -> "true");
    registry.add("app.auth-required", () -> "true");
    registry.add("app.jwt.secret", () -> "integration-test-secret-that-is-at-least-32-characters-long");
  }

  @Autowired
  private MockMvc mvc;

  @Autowired
  private ObjectMapper objectMapper;

  @Autowired
  private JdbcTemplate jdbc;

  @Autowired
  private CampusRepository campusRepository;

  @Autowired
  private ObservationRepository observationRepository;

  @Autowired
  private TombstoneRepository tombstoneRepository;

  private static String tokenStudentA;
  private static String studentAId;
  private static String tokenStudentB;
  private static String studentBId;

  private static final String CAMPUS_A_ID = "test-campus-a";
  private static final String CAMPUS_B_ID = "test-campus-b";
  private static final String OBS_A_DATASET = "test-obs-a-1";
  private static final String OBS_A_MANUAL = "test-obs-a-manual";
  private static final String OBS_A_UNKNOWN = "test-obs-a-unknown";
  private static final String OBS_B_ID = "test-obs-b-1";
  private static final String LEGACY_CAMPUS_ID = "legacy-campus-unowned-1";

  @BeforeAll
  static void cleanDatabaseBefore(@Autowired JdbcTemplate jdbc) {
    jdbc.execute("TRUNCATE TABLE tombstones, audit_logs, observations, areas, plant_master, campuses, users");
  }

  @Test
  @Order(1)
  @DisplayName("TEST 1: Student A registers and logs in (preserving case-insensitive uniqueness)")
  void test1_studentARegistersAndLogsIn() throws Exception {
    Map<String, String> regBody = Map.of(
        "fullName", "Student Alpha",
        "email", "student.a@college.edu",
        "usn", "4GW21CS001",
        "password", "StudentPass123",
        "confirmPassword", "StudentPass123"
    );

    MvcResult regResult = mvc.perform(post("/api/auth/register")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(regBody)))
        .andExpect(status().isOk())
        .andReturn();

    Map<?, ?> regResponse = objectMapper.readValue(regResult.getResponse().getContentAsString(), Map.class);
    assertTrue((Boolean) regResponse.get("ok"));
    assertNotNull(regResponse.get("token"));
    tokenStudentA = (String) regResponse.get("token");
    studentAId = (String) ((Map<?, ?>) regResponse.get("user")).get("id");
    assertNotNull(studentAId);

    Map<String, String> loginBody = Map.of("username", "4gw21cs001", "password", "StudentPass123");
    mvc.perform(post("/api/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(loginBody)))
        .andExpect(status().isOk());
  }

  @Test
  @Order(2)
  @DisplayName("TEST 2: Student A creates a campus with dataset, manual, unknown plants + unknown extra_data")
  void test2_studentACreatesCampusAndObservations() throws Exception {
    Map<String, Object> syncPayload = Map.of(
        "campusId", CAMPUS_A_ID,
        "campuses", List.of(Map.of(
            "id", CAMPUS_A_ID,
            "campusName", "Alpha Tech Main Campus",
            "collegeName", "GSSS Institute",
            "city", "Mysuru",
            "surveyName", "Spring 2026 Survey",
            "surveyorName", "Student Alpha"
        )),
        "plantMaster", List.of(Map.of(
            "id", "neem-tree",
            "commonName", "Neem",
            "scientificName", "Azadirachta indica"
        )),
        "areas", List.of(Map.of(
            "id", "area-a-1",
            "name", "Botanical Garden A",
            "campusId", CAMPUS_A_ID
        )),
        "observations", List.of(
            Map.ofEntries(
                Map.entry("id", OBS_A_DATASET),
                Map.entry("plantId", "neem-tree"),
                Map.entry("plantSource", "dataset"),
                Map.entry("plantNameSnapshot", "Neem"),
                Map.entry("identificationStatus", "identified"),
                Map.entry("count", 5),
                Map.entry("latitude", 12.345),
                Map.entry("longitude", 76.543),
                Map.entry("health", "healthy"),
                Map.entry("campusId", CAMPUS_A_ID),
                Map.entry("areaId", "area-a-1"),
                Map.entry("legacyNestedMeta", Map.of("tag", "north-quad", "priority", 2))
            ),
            Map.of(
                "id", OBS_A_MANUAL,
                "plantSource", "manual",
                "plantNameSnapshot", "Plumeria",
                "manualScientificName", "Plumeria rubra",
                "manualPlantType", "Tree",
                "identificationStatus", "manual",
                "count", 3,
                "health", "healthy",
                "campusId", CAMPUS_A_ID,
                "areaId", "area-a-1"
            ),
            Map.of(
                "id", OBS_A_UNKNOWN,
                "plantSource", "unknown",
                "plantNameSnapshot", "Unknown shrub near gate",
                "unknownLabel", "Unknown shrub near gate",
                "identificationStatus", "pending",
                "count", 1,
                "health", "good",
                "campusId", CAMPUS_A_ID,
                "areaId", "area-a-1"
            )
        ),
        "auditLogs", List.of(),
        "deleted", Map.of()
    );

    MvcResult res = mvc.perform(post("/api/sync")
            .header("Authorization", "Bearer " + tokenStudentA)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(syncPayload)))
        .andExpect(status().isOk())
        .andReturn();

    Map<?, ?> response = objectMapper.readValue(res.getResponse().getContentAsString(), Map.class);
    List<?> campuses = (List<?>) response.get("campuses");
    assertEquals(1, campuses.size());
    assertEquals(Boolean.TRUE, ((Map<?, ?>) campuses.get(0)).get("isOwner"));
    assertEquals(3, ((List<?>) response.get("observations")).size());
  }

  @Test
  @Order(3)
  @DisplayName("TEST 3: Student B views shared survey with accurate SQL stats and isOwner=false")
  void test3_studentBViewsSharedSurvey() throws Exception {
    Map<String, String> regBody = Map.of(
        "fullName", "Student Beta",
        "email", "student.b@college.edu",
        "usn", "4GW21CS002",
        "password", "StudentPass456",
        "confirmPassword", "StudentPass456"
    );

    MvcResult regResult = mvc.perform(post("/api/auth/register")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(regBody)))
        .andExpect(status().isOk())
        .andReturn();

    Map<?, ?> regResponse = objectMapper.readValue(regResult.getResponse().getContentAsString(), Map.class);
    tokenStudentB = (String) regResponse.get("token");
    studentBId = (String) ((Map<?, ?>) regResponse.get("user")).get("id");
    assertNotEquals(studentAId, studentBId);

    MvcResult res = mvc.perform(get("/api/pull").header("Authorization", "Bearer " + tokenStudentB))
        .andExpect(status().isOk())
        .andReturn();

    Map<?, ?> response = objectMapper.readValue(res.getResponse().getContentAsString(), Map.class);
    List<?> campuses = (List<?>) response.get("campuses");
    assertEquals(1, campuses.size());
    Map<?, ?> sharedCampus = (Map<?, ?>) campuses.get(0);
    assertEquals(CAMPUS_A_ID, sharedCampus.get("id"));
    assertEquals(Boolean.FALSE, sharedCampus.get("isOwner"));
    assertEquals(1, sharedCampus.get("areaCount"));
    assertEquals(3, sharedCampus.get("observationCount"));
    assertEquals(9, ((Number) sharedCampus.get("totalPlantCount")).intValue());
  }

  @Test
  @Order(4)
  @DisplayName("TEST 4: Partial update preserves unknown extra_data; collaborator preserves campus ownerId")
  void test4_partialUpdateAndCollaborationPreserveData() throws Exception {
    Map<String, Object> collabSync = Map.of(
        "campusId", CAMPUS_A_ID,
        "campuses", List.of(),
        "plantMaster", List.of(),
        "areas", List.of(),
        "observations", List.of(
            Map.of("id", OBS_A_DATASET, "remarks", "Partial edit without legacyNestedMeta"),
            Map.of(
                "id", "test-obs-b-collab",
                "plantSource", "manual",
                "plantNameSnapshot", "Tabebuia rosea",
                "manualScientificName", "Tabebuia rosea",
                "identificationStatus", "manual",
                "count", 2,
                "health", "healthy",
                "campusId", CAMPUS_A_ID,
                "areaId", "area-a-1"
            )
        ),
        "auditLogs", List.of(),
        "deleted", Map.of()
    );

    mvc.perform(post("/api/sync")
            .header("Authorization", "Bearer " + tokenStudentB)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(collabSync)))
        .andExpect(status().isOk());

    Campus campusInDb = campusRepository.findById(CAMPUS_A_ID).orElseThrow();
    assertEquals(studentAId, campusInDb.getOwnerId());

    Observation updatedObs = observationRepository.findById(OBS_A_DATASET).orElseThrow();
    assertEquals(5, updatedObs.getCount());
    assertEquals(Map.of("tag", "north-quad", "priority", 2), updatedObs.getExtraData().get("legacyNestedMeta"));
  }

  @Test
  @Order(5)
  @DisplayName("TEST 5: Out-of-order offline sync succeeds without FK failures")
  void test5_offlineOutOfOrderSyncSucceeds() throws Exception {
    Map<String, Object> syncPayload = Map.of(
        "campusId", CAMPUS_B_ID,
        "campuses", List.of(Map.of(
            "id", CAMPUS_B_ID,
            "campusName", "Beta Engineering Campus",
            "collegeName", "Mysore University",
            "city", "Mysuru"
        )),
        "plantMaster", List.of(),
        "areas", List.of(),
        "observations", List.of(Map.of(
            "id", OBS_B_ID,
            "plantId", "not-yet-synced-plant",
            "count", 12,
            "campusId", CAMPUS_B_ID,
            "areaId", "not-yet-synced-area"
        )),
        "auditLogs", List.of(),
        "deleted", Map.of()
    );

    MvcResult res = mvc.perform(post("/api/sync")
            .header("Authorization", "Bearer " + tokenStudentB)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(syncPayload)))
        .andExpect(status().isOk())
        .andReturn();

    Map<?, ?> response = objectMapper.readValue(res.getResponse().getContentAsString(), Map.class);
    assertEquals(1, ((List<?>) response.get("observations")).size());
  }

  @Test
  @Order(6)
  @DisplayName("TEST 6: Unauthenticated user denied protected APIs")
  void test6_unauthenticatedDenied() throws Exception {
    mvc.perform(get("/api/health")).andExpect(status().isOk())
        .andExpect(jsonPath("$.storage").value("postgresql"));
    mvc.perform(get("/api/pull")).andExpect(status().isUnauthorized());
    mvc.perform(post("/api/sync").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
    mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    mvc.perform(get("/api/export/plants.xlsx?campusId=" + CAMPUS_A_ID)).andExpect(status().isUnauthorized());
  }

  @Test
  @Order(7)
  @DisplayName("TEST 7: Unauthorized campus delete rejected without tombstone poisoning; Excel export works")
  void test7_campusDeletionProtectedAndExcelWorks() throws Exception {
    Map<String, Object> maliciousDelete = Map.of(
        "deleted", Map.of("campuses", List.of(CAMPUS_A_ID)),
        "campuses", List.of(),
        "plantMaster", List.of()
    );
    mvc.perform(post("/api/sync")
            .header("Authorization", "Bearer " + tokenStudentB)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(maliciousDelete)))
        .andExpect(status().isOk());

    assertTrue(campusRepository.existsByIdAndDeletedFalse(CAMPUS_A_ID));
    assertFalse(tombstoneRepository.existsById(CAMPUS_A_ID));

    MvcResult excelRes = mvc.perform(get("/api/export/plants.xlsx?campusId=" + CAMPUS_A_ID)
            .header("Authorization", "Bearer " + tokenStudentB))
        .andExpect(status().isOk())
        .andReturn();

    try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(excelRes.getResponse().getContentAsByteArray()))) {
      var sheet = wb.getSheetAt(0);
      List<String> names = new ArrayList<>();
      for (int i = 1; i <= sheet.getLastRowNum(); i++) {
        names.add(sheet.getRow(i).getCell(0).getStringCellValue());
      }
      assertTrue(names.contains("Plumeria"));
      assertTrue(names.contains("Tabebuia rosea"));
    }
  }

  @Test
  @Order(8)
  @DisplayName("TEST 8: Legacy unowned records preserved & claimable; archive table is immutable")
  void test8_legacyClaimAndRawArchiveImmutability() throws Exception {
    Campus legacyCampus = new Campus();
    legacyCampus.applyMap(Map.of(
        "id", LEGACY_CAMPUS_ID,
        "campusName", "Legacy Heritage Campus",
        "collegeName", "Historic College",
        "surveyorName", "Old Surveyor"
    ), true);
    campusRepository.save(legacyCampus);

    Observation legacyObs = new Observation();
    legacyObs.applyMap(Map.of(
        "id", "legacy-obs-1",
        "campusId", LEGACY_CAMPUS_ID,
        "plantNameSnapshot", "Heritage Banyan Tree",
        "count", 1
    ), true);
    observationRepository.save(legacyObs);

    mvc.perform(post("/api/auth/claim-legacy")
            .header("Authorization", "Bearer " + tokenStudentA)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(Map.of("campusId", LEGACY_CAMPUS_ID))))
        .andExpect(status().isOk());

    Campus claimed = campusRepository.findById(LEGACY_CAMPUS_ID).orElseThrow();
    assertEquals(studentAId, claimed.getOwnerId());

    byte[] raw = "dummy-bson".getBytes(StandardCharsets.UTF_8);
    jdbc.update("""
        INSERT INTO migration_raw_documents
          (collection_name, mongo_id_key, mongo_id_ejson, doc_id, raw_bson, bson_byte_length, raw_bson_sha256, raw_ejson, raw_ejson_sha256, migrated_at)
        VALUES (?, ?, ?::jsonb, ?, ?, ?, ?, ?::jsonb, ?, ?)
        ON CONFLICT (collection_name, mongo_id_key) DO NOTHING
        """, "test_col", "k1", "\"k1\"", "d1", raw, raw.length, "sha", "{}", "sha2", System.currentTimeMillis());

    assertThrows(Exception.class, () ->
        jdbc.update("UPDATE migration_raw_documents SET doc_id = 'mutated' WHERE collection_name = 'test_col' AND mongo_id_key = 'k1'"));
    assertThrows(Exception.class, () ->
        jdbc.update("DELETE FROM migration_raw_documents WHERE collection_name = 'test_col' AND mongo_id_key = 'k1'"));
  }
}
