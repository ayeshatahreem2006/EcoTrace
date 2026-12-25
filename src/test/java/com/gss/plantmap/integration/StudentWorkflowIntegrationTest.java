package com.gss.plantmap.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.bson.Document;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.io.ByteArrayInputStream;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
    "spring.data.mongodb.uri=mongodb://localhost:27017/campus_ecomap_test",
    "app.auth-required=true",
    "app.jwt.secret=integration-test-secret-that-is-at-least-32-characters-long"
})
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class StudentWorkflowIntegrationTest {

  @Autowired
  private MockMvc mvc;

  @Autowired
  private ObjectMapper objectMapper;

  @Autowired
  private MongoTemplate mongoTemplate;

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
  static void cleanDatabaseBefore(@Autowired MongoTemplate mongo) {
    mongo.getDb().drop();
  }

  @Test
  @Order(1)
  @DisplayName("TEST 1: Student A registers and logs in")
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
    Map<?, ?> userMap = (Map<?, ?>) regResponse.get("user");
    studentAId = (String) userMap.get("id");
    assertNotNull(studentAId);

    Map<String, String> loginBody = Map.of(
        "username", "4GW21CS001",
        "password", "StudentPass123"
    );
    MvcResult loginResult = mvc.perform(post("/api/auth/login")
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(loginBody)))
        .andExpect(status().isOk())
        .andReturn();

    Map<?, ?> loginResponse = objectMapper.readValue(loginResult.getResponse().getContentAsString(), Map.class);
    assertTrue((Boolean) loginResponse.get("ok"));
    assertNotNull(loginResponse.get("token"));
  }

  @Test
  @Order(2)
  @DisplayName("TEST 2: Student A creates a campus with dataset, manual (Plumeria), and unknown plants")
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
                Map.entry("areaId", "area-a-1")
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
    List<?> observations = (List<?>) response.get("observations");
    assertEquals(3, observations.size());
  }

  @Test
  @Order(3)
  @DisplayName("TEST 3: Student B registers and views Student A's campus in Shared / Team Surveys")
  void test3_studentBViewsSharedSurveyWithoutCreatingNewOne() throws Exception {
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

    // Pull shared surveys list
    MvcResult res = mvc.perform(get("/api/pull")
            .header("Authorization", "Bearer " + tokenStudentB))
        .andExpect(status().isOk())
        .andReturn();

    Map<?, ?> response = objectMapper.readValue(res.getResponse().getContentAsString(), Map.class);
    List<?> campuses = (List<?>) response.get("campuses");
    assertEquals(1, campuses.size(), "Shared campus must be visible in team surveys!");
    Map<?, ?> sharedCampus = (Map<?, ?>) campuses.get(0);
    assertEquals(CAMPUS_A_ID, sharedCampus.get("id"));
    assertEquals(Boolean.FALSE, sharedCampus.get("isOwner"));
    assertEquals(1, sharedCampus.get("areaCount"));
    assertEquals(3, sharedCampus.get("observationCount"));
    assertEquals(9, ((Number) sharedCampus.get("totalPlantCount")).intValue());

    // Open the shared campus directly
    MvcResult openRes = mvc.perform(get("/api/pull?campusId=" + CAMPUS_A_ID)
            .header("Authorization", "Bearer " + tokenStudentB))
        .andExpect(status().isOk())
        .andReturn();
    Map<?, ?> openData = objectMapper.readValue(openRes.getResponse().getContentAsString(), Map.class);
    assertEquals(1, ((List<?>) openData.get("areas")).size());
    assertEquals(3, ((List<?>) openData.get("observations")).size());
  }

  @Test
  @Order(4)
  @DisplayName("TEST 4: Student B adds/edits observations on shared survey; campus ownerId stays Student A")
  void test4_studentBEditsSharedSurveyAndPreservesOwner() throws Exception {
    Map<String, Object> collabSync = Map.of(
        "campusId", CAMPUS_A_ID,
        "campuses", List.of(),
        "plantMaster", List.of(),
        "areas", List.of(),
        "observations", List.of(Map.of(
            "id", "test-obs-b-collab",
            "plantSource", "manual",
            "plantNameSnapshot", "Tabebuia rosea",
            "manualScientificName", "Tabebuia rosea",
            "identificationStatus", "manual",
            "count", 2,
            "health", "healthy",
            "campusId", CAMPUS_A_ID,
            "areaId", "area-a-1"
        )),
        "auditLogs", List.of(),
        "deleted", Map.of()
    );

    mvc.perform(post("/api/sync")
            .header("Authorization", "Bearer " + tokenStudentB)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(collabSync)))
        .andExpect(status().isOk());

    // Verify campus ownerId remained Student A
    Document campusInDb = mongoTemplate.findOne(Query.query(Criteria.where("id").is(CAMPUS_A_ID)), Document.class, "campuses");
    assertNotNull(campusInDb);
    assertEquals(studentAId, campusInDb.getString("ownerId"));

    // Verify Student A sees the new observation added by Student B
    MvcResult pullA = mvc.perform(get("/api/pull?campusId=" + CAMPUS_A_ID)
            .header("Authorization", "Bearer " + tokenStudentA))
        .andExpect(status().isOk())
        .andReturn();
    Map<?, ?> dataA = objectMapper.readValue(pullA.getResponse().getContentAsString(), Map.class);
    List<?> obsA = (List<?>) dataA.get("observations");
    assertEquals(4, obsA.size());
    assertTrue(obsA.stream().anyMatch(o -> "Tabebuia rosea".equals(((Map<?, ?>) o).get("plantNameSnapshot"))));
  }

  @Test
  @Order(5)
  @DisplayName("TEST 5: Student B creates their own campus; records stay separate between campuses")
  void test5_studentBCreatesOwnCampusAndDataDoesNotMix() throws Exception {
    Map<String, Object> syncPayload = Map.of(
        "campusId", CAMPUS_B_ID,
        "campuses", List.of(Map.of(
            "id", CAMPUS_B_ID,
            "campusName", "Beta Engineering Campus",
            "collegeName", "Mysore University",
            "city", "Mysuru"
        )),
        "plantMaster", List.of(),
        "areas", List.of(Map.of(
            "id", "area-b-1",
            "name", "Quadrangle B",
            "campusId", CAMPUS_B_ID
        )),
        "observations", List.of(Map.of(
            "id", OBS_B_ID,
            "plantId", "neem-tree",
            "count", 12,
            "campusId", CAMPUS_B_ID,
            "areaId", "area-b-1"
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
    List<?> obsB = (List<?>) response.get("observations");
    assertEquals(1, obsB.size());
    assertEquals(OBS_B_ID, ((Map<?, ?>) obsB.get(0)).get("id"));
  }

  @Test
  @Order(6)
  @DisplayName("TEST 6: Unauthenticated user cannot access protected APIs")
  void test6_unauthenticatedUserDeniedAccess() throws Exception {
    mvc.perform(get("/api/pull")).andExpect(status().isUnauthorized());
    mvc.perform(post("/api/sync").contentType(MediaType.APPLICATION_JSON).content("{}")).andExpect(status().isUnauthorized());
    mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized());
    mvc.perform(get("/api/export/plants.xlsx?campusId=" + CAMPUS_A_ID)).andExpect(status().isUnauthorized());
  }

  @Test
  @Order(7)
  @DisplayName("TEST 7: Student B cannot delete Student A's campus; Excel export includes manual plants")
  void test7_campusDeletionProtectedAndExcelIncludesManualPlants() throws Exception {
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

    assertTrue(mongoTemplate.exists(Query.query(Criteria.where("id").is(CAMPUS_A_ID)), "campuses"),
        "Student B must not be able to delete Student A's campus!");

    // Excel export includes manual plants (Plumeria, Tabebuia rosea)
    MvcResult excelRes = mvc.perform(get("/api/export/plants.xlsx?campusId=" + CAMPUS_A_ID)
            .header("Authorization", "Bearer " + tokenStudentB))
        .andExpect(status().isOk())
        .andReturn();

    try (XSSFWorkbook wb = new XSSFWorkbook(new ByteArrayInputStream(excelRes.getResponse().getContentAsByteArray()))) {
      var sheet = wb.getSheetAt(0);
      List<String> exportedNames = new ArrayList<>();
      for (int i = 1; i <= sheet.getLastRowNum(); i++) {
        exportedNames.add(sheet.getRow(i).getCell(0).getStringCellValue());
      }
      assertTrue(exportedNames.contains("Plumeria"));
      assertTrue(exportedNames.contains("Tabebuia rosea"));
    }
  }

  @Test
  @Order(8)
  @DisplayName("TEST 8: Legacy unowned records remain preserved and claimable")
  void test8_existingUnownedRecordsPreservedAndClaimable() throws Exception {
    Document legacyCampus = new Document(Map.of(
        "id", LEGACY_CAMPUS_ID,
        "campusName", "Legacy Heritage Campus",
        "collegeName", "Historic College",
        "surveyorName", "Old Surveyor"
    ));
    mongoTemplate.save(legacyCampus, "campuses");

    Document legacyObservation = new Document(Map.of(
        "id", "legacy-obs-1",
        "campusId", LEGACY_CAMPUS_ID,
        "plantNameSnapshot", "Heritage Banyan Tree",
        "count", 1
    ));
    mongoTemplate.save(legacyObservation, "observations");

    Document found = mongoTemplate.findOne(Query.query(Criteria.where("id").is(LEGACY_CAMPUS_ID)), Document.class, "campuses");
    assertNotNull(found);
    assertNull(found.getString("ownerId"));

    mvc.perform(post("/api/auth/claim-legacy")
            .header("Authorization", "Bearer " + tokenStudentA)
            .contentType(MediaType.APPLICATION_JSON)
            .content(objectMapper.writeValueAsString(Map.of("campusId", LEGACY_CAMPUS_ID))))
        .andExpect(status().isOk());

    Document claimed = mongoTemplate.findOne(Query.query(Criteria.where("id").is(LEGACY_CAMPUS_ID)), Document.class, "campuses");
    assertNotNull(claimed);
    assertEquals(studentAId, claimed.getString("ownerId"));
  }
}
