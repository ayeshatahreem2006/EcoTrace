package com.gss.plantmap.service;

import com.gss.plantmap.model.*;
import com.gss.plantmap.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class DocumentStorePreservationTest {
  private CampusRepository campuses;
  private AreaRepository areas;
  private PlantMasterRepository plantMaster;
  private ObservationRepository observations;
  private AuditLogRepository auditLogs;
  private TombstoneRepository tombstones;
  private DocumentStoreService store;

  @BeforeEach
  void setUp() {
    campuses = mock(CampusRepository.class);
    areas = mock(AreaRepository.class);
    plantMaster = mock(PlantMasterRepository.class);
    observations = mock(ObservationRepository.class);
    auditLogs = mock(AuditLogRepository.class);
    tombstones = mock(TombstoneRepository.class);
    store = new DocumentStoreService(campuses, areas, plantMaster, observations, auditLogs, tombstones);
  }

  @Test
  void unauthorizedCampusDeleteDoesNotSoftDeleteOrCreateTombstone() {
    when(campuses.findActiveOwnedByIds(List.of("camp-a"), "student-b")).thenReturn(List.of());

    store.removeMany("campuses", List.of("camp-a"), "student-b");

    verify(campuses, never()).saveAll(anyList());
    verify(tombstones, never()).save(any(Tombstone.class));
  }

  @Test
  void authorizedCampusDeleteSoftDeletesAndWritesTombstoneWithMetadata() {
    Campus c = new Campus();
    c.setId("camp-a");
    c.setOwnerId("student-a");
    when(campuses.findActiveOwnedByIds(List.of("camp-a"), "student-a")).thenReturn(List.of(c));
    when(tombstones.findById("camp-a")).thenReturn(Optional.empty());

    store.removeMany("campuses", List.of("camp-a"), "student-a");

    assertTrue(c.isDeleted());
    assertEquals("student-a", c.getDeletedBy());
    assertNotNull(c.getDeletedAt());
    verify(campuses).saveAll(List.of(c));
    verify(tombstones).save(argThat(t ->
        "camp-a".equals(t.getId()) &&
        "campuses".equals(t.getCollectionName()) &&
        "student-a".equals(t.getOwnerId())
    ));
  }

  @Test
  void softDeletedAreaDoesNotModifyObservationAreaId() {
    Area area = new Area();
    area.setId("area-1");
    area.setCampusId("camp-1");
    when(areas.findActiveByIds(List.of("area-1"))).thenReturn(List.of(area));
    when(tombstones.findById("area-1")).thenReturn(Optional.empty());

    store.removeMany("areas", List.of("area-1"), "student-a");

    assertTrue(area.isDeleted());
    verify(observations, never()).save(any());
    verify(observations, never()).saveAll(any());
  }

  @Test
  void upsertDoesNotResurrectSoftDeletedRecord() {
    Observation deleted = new Observation();
    deleted.setId("obs-deleted");
    deleted.setDeleted(true);
    when(observations.findById("obs-deleted")).thenReturn(Optional.of(deleted));

    store.upsertMany("observations", List.of(Map.of("id", "obs-deleted", "count", 99)), "student-a");

    verify(observations, never()).save(any());
  }

  @Test
  void listAllCampusesWithStatsAggregatesSqlCountsWithoutMutatingCampus() {
    Campus c = new Campus();
    c.setId("camp-1");
    c.setCampusName("Main Campus");
    c.setOwnerId("student-a");
    when(campuses.findByDeletedFalse()).thenReturn(List.of(c));
    when(areas.countActiveByCampus()).thenReturn(List.<Object[]>of(new Object[]{"camp-1", 3L}));
    when(observations.aggregateActiveByCampus()).thenReturn(List.<Object[]>of(new Object[]{"camp-1", 5L, 42L}));

    List<Map<String, Object>> result = store.listAllCampusesWithStats();

    assertEquals(1, result.size());
    assertEquals(3, result.get(0).get("areaCount"));
    assertEquals(5, result.get(0).get("observationCount"));
    assertEquals(42L, result.get(0).get("totalPlantCount"));
    assertTrue(c.getExtraData().isEmpty());
  }

  @Test
  void claimLegacyCampusUpdatesActiveCampusAndRelatedRecordsOnly() {
    Campus legacy = new Campus();
    legacy.setId("legacy-1");
    when(campuses.findUnassignedActiveById("legacy-1")).thenReturn(Optional.of(legacy));
    when(campuses.existsByIdAndDeletedFalse("legacy-1")).thenReturn(true);

    boolean ok = store.claimLegacyCampus("legacy-1", "student-a");

    assertTrue(ok);
    verify(campuses).updateOwnerForActiveCampus("legacy-1", "student-a");
    verify(areas).updateOwnerByCampusId("legacy-1", "student-a");
    verify(observations).updateOwnerByCampusId("legacy-1", "student-a");
    verify(auditLogs).updateOwnerByCampusId("legacy-1", "student-a");
  }
}
