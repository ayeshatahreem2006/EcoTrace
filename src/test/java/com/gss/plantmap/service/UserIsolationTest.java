package com.gss.plantmap.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class UserIsolationTest {
  private DocumentStoreService store;
  private SyncService syncService;

  @BeforeEach
  void setUp() {
    store = mock(DocumentStoreService.class);
    when(store.isScoped(anyString())).thenAnswer(i -> DocumentStoreService.SCOPED_COLLECTIONS.contains(i.getArgument(0)));
    syncService = new SyncService(store);
  }

  @Test
  void syncAttachesActorIdAndReturnsCampusWithOwnershipFlag() {
    String studentA = "student-a-uuid";
    when(store.tombstones(studentA)).thenReturn(new HashSet<>());
    Map<String, Object> camp = new LinkedHashMap<>(Map.of("id", "camp-1", "ownerId", studentA));
    when(store.listAllCampusesWithStats()).thenReturn(List.of(camp));
    when(store.list(eq("observations"), anyMap()))
        .thenReturn(List.of(Map.of("id", "obs-1", "campusId", "camp-1", "ownerId", studentA)));

    Map<String, Object> body = Map.of(
        "campusId", "camp-1",
        "campuses", List.of(Map.of("id", "camp-1", "campusName", "Main Campus")),
        "plantMaster", List.of(Map.of("id", "neem", "commonName", "Neem")),
        "areas", List.of(Map.of("id", "area-1", "name", "North Lawn")),
        "observations", List.of(Map.of("id", "obs-1", "count", 3, "plantId", "neem")),
        "auditLogs", List.of(),
        "deleted", Map.of()
    );

    Map<String, Object> result = syncService.sync(body, studentA);

    verify(store).upsertMany(eq("campuses"), anyList(), eq(studentA));
    verify(store).upsertMany(eq("areas"), anyList(), eq(studentA));
    verify(store).upsertMany(eq("observations"), anyList(), eq(studentA));
    verify(store).upsertMany(eq("plantMaster"), anyList());

    List<?> campuses = (List<?>) result.get("campuses");
    assertEquals(1, campuses.size());
    Map<?, ?> c = (Map<?, ?>) campuses.get(0);
    assertEquals(studentA, c.get("ownerId"));
    assertEquals(Boolean.TRUE, c.get("isOwner"));
  }

  @Test
  void teamMemberCanCollaborateOnSharedCampusWithoutStealingOwnership() {
    String studentA = "student-a-uuid";
    String studentB = "student-b-uuid";

    when(store.tombstones(studentB)).thenReturn(new HashSet<>());
    Map<String, Object> sharedCamp = new LinkedHashMap<>(Map.of("id", "camp-1", "ownerId", studentA));
    when(store.listAllCampusesWithStats()).thenReturn(List.of(sharedCamp));
    when(store.list("areas", Map.of("campusId", "camp-1")))
        .thenReturn(List.of(Map.of("id", "b-area", "name", "Team Area", "campusId", "camp-1")));
    when(store.list("observations", Map.of("campusId", "camp-1")))
        .thenReturn(List.of(Map.of("id", "b-obs", "plantNameSnapshot", "Plumeria", "campusId", "camp-1")));

    Map<String, Object> studentBPayload = Map.of(
        "campusId", "camp-1",
        "campuses", List.of(),
        "plantMaster", List.of(),
        "areas", List.of(Map.of("id", "b-area", "name", "Team Area")),
        "observations", List.of(Map.of("id", "b-obs", "plantSource", "manual", "plantNameSnapshot", "Plumeria", "count", 2)),
        "auditLogs", List.of(),
        "deleted", Map.of()
    );

    Map<String, Object> result = syncService.sync(studentBPayload, studentB);

    verify(store).upsertMany(eq("areas"), anyList(), eq(studentB));
    verify(store).upsertMany(eq("observations"), anyList(), eq(studentB));

    List<?> campuses = (List<?>) result.get("campuses");
    assertEquals(1, campuses.size());
    assertEquals(Boolean.FALSE, ((Map<?, ?>) campuses.get(0)).get("isOwner"));
    assertEquals(1, ((List<?>) result.get("observations")).size());
  }

  @Test
  void deletionDelegatesWithActorIdForOwnershipEnforcement() {
    String studentA = "student-a-uuid";
    when(store.tombstones(studentA)).thenReturn(new HashSet<>());
    when(store.listAllCampusesWithStats()).thenReturn(List.of());

    Map<String, Object> body = Map.of(
        "deleted", Map.of(
            "campuses", List.of("camp-1"),
            "observations", List.of("obs-1", "obs-2")
        ),
        "campuses", List.of(),
        "plantMaster", List.of()
    );

    syncService.sync(body, studentA);

    verify(store).removeMany("campuses", List.of("camp-1"), studentA);
    verify(store).removeMany("observations", List.of("obs-1", "obs-2"), studentA);
  }
}
