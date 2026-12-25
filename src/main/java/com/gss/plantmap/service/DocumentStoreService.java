package com.gss.plantmap.service;

import com.gss.plantmap.model.*;
import com.gss.plantmap.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class DocumentStoreService {
  public static final List<String> COLLECTIONS = List.of("campuses", "areas", "plantMaster", "observations", "auditLogs");
  public static final Set<String> SCOPED_COLLECTIONS = Set.of("campuses", "areas", "observations", "auditLogs");

  private final CampusRepository campuses;
  private final AreaRepository areas;
  private final PlantMasterRepository plantMaster;
  private final ObservationRepository observations;
  private final AuditLogRepository auditLogs;
  private final TombstoneRepository tombstones;

  public DocumentStoreService(
      CampusRepository campuses,
      AreaRepository areas,
      PlantMasterRepository plantMaster,
      ObservationRepository observations,
      AuditLogRepository auditLogs,
      TombstoneRepository tombstones) {
    this.campuses = campuses;
    this.areas = areas;
    this.plantMaster = plantMaster;
    this.observations = observations;
    this.auditLogs = auditLogs;
    this.tombstones = tombstones;
  }

  public boolean isScoped(String collection) {
    return SCOPED_COLLECTIONS.contains(collection);
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> list(String collection, Map<String, Object> filter) {
    Map<String, Object> safeFilter = filter == null ? Map.of() : filter;
    String campusId = asNonBlankString(safeFilter.get("campusId"));
    List<Map<String, Object>> rows = switch (collection) {
      case "campuses" -> campuses.findByDeletedFalse().stream().map(Campus::toMap).toList();
      case "areas" -> (campusId != null
          ? areas.findByDeletedFalseAndCampusId(campusId)
          : areas.findByDeletedFalse()).stream().map(Area::toMap).toList();
      case "plantMaster" -> plantMaster.findByDeletedFalse().stream().map(PlantMaster::toMap).toList();
      case "observations" -> (campusId != null
          ? observations.findByDeletedFalseAndCampusId(campusId)
          : observations.findByDeletedFalse()).stream().map(Observation::toMap).toList();
      case "auditLogs" -> (campusId != null
          ? auditLogs.findByDeletedFalseAndCampusId(campusId)
          : auditLogs.findByDeletedFalse()).stream().map(AuditLog::toMap).toList();
      case "tombstones" -> tombstones.findAll().stream().map(Tombstone::toMap).toList();
      default -> List.of();
    };
    return applyExtraFilters(rows, safeFilter);
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> listForOwner(String collection, String ownerId, Map<String, Object> filter) {
    if (!isScoped(collection) || ownerId == null) {
      return list(collection, filter);
    }
    Map<String, Object> safeFilter = filter == null ? Map.of() : filter;
    String campusId = asNonBlankString(safeFilter.get("campusId"));
    List<Map<String, Object>> rows = switch (collection) {
      case "campuses" -> campuses.findByDeletedFalseAndOwnerId(ownerId).stream().map(Campus::toMap).toList();
      case "areas" -> (campusId != null
          ? areas.findByDeletedFalseAndOwnerIdAndCampusId(ownerId, campusId)
          : areas.findByDeletedFalseAndOwnerId(ownerId)).stream().map(Area::toMap).toList();
      case "observations" -> (campusId != null
          ? observations.findByDeletedFalseAndOwnerIdAndCampusId(ownerId, campusId)
          : observations.findByDeletedFalseAndOwnerId(ownerId)).stream().map(Observation::toMap).toList();
      case "auditLogs" -> (campusId != null
          ? auditLogs.findByDeletedFalseAndOwnerIdAndCampusId(ownerId, campusId)
          : auditLogs.findByDeletedFalseAndOwnerId(ownerId)).stream().map(AuditLog::toMap).toList();
      default -> list(collection, filter);
    };
    return applyExtraFilters(rows, safeFilter);
  }

  /**
   * Lists all active campuses with SQL-aggregated summary counts
   * (areas, observations, total plant count) without mutating stored rows.
   */
  @Transactional(readOnly = true)
  public List<Map<String, Object>> listAllCampusesWithStats() {
    List<Map<String, Object>> campusMaps = campuses.findByDeletedFalse().stream()
        .map(Campus::toMap)
        .filter(m -> m.get("id") != null)
        .toList();

    Map<String, Integer> areaCounts = new HashMap<>();
    for (Object[] row : areas.countActiveByCampus()) {
      if (row[0] != null) {
        areaCounts.put(String.valueOf(row[0]), ((Number) row[1]).intValue());
      }
    }

    Map<String, Integer> obsCounts = new HashMap<>();
    Map<String, Long> plantCounts = new HashMap<>();
    for (Object[] row : observations.aggregateActiveByCampus()) {
      if (row[0] != null) {
        String cid = String.valueOf(row[0]);
        obsCounts.put(cid, ((Number) row[1]).intValue());
        plantCounts.put(cid, ((Number) row[2]).longValue());
      }
    }

    List<Map<String, Object>> enriched = new ArrayList<>(campusMaps.size());
    for (Map<String, Object> camp : campusMaps) {
      Map<String, Object> copy = new LinkedHashMap<>(camp);
      String cid = String.valueOf(copy.get("id"));
      copy.put("areaCount", areaCounts.getOrDefault(cid, 0));
      copy.put("observationCount", obsCounts.getOrDefault(cid, 0));
      copy.put("totalPlantCount", plantCounts.getOrDefault(cid, 0L));
      enriched.add(copy);
    }
    return enriched;
  }

  @Transactional(readOnly = true)
  public boolean campusExists(String campusId) {
    if (campusId == null || campusId.isBlank()) return false;
    return campuses.existsByIdAndDeletedFalse(campusId);
  }

  @Transactional(readOnly = true)
  public boolean isCampusOwnedBy(String campusId, String ownerId) {
    if (campusId == null || ownerId == null) return false;
    return campuses.existsByIdAndDeletedFalseAndOwnerId(campusId, ownerId);
  }

  @Transactional
  public void upsertMany(String collection, List<Map<String, Object>> docs) {
    upsertMany(collection, docs, null);
  }

  @Transactional
  public void upsertMany(String collection, List<Map<String, Object>> docs, String actorId) {
    if (docs == null || docs.isEmpty()) return;

    for (Map<String, Object> src : docs) {
      if (src == null || src.get("id") == null) continue;
      String id = String.valueOf(src.get("id"));
      if (id.isBlank()) continue;

      Map<String, Object> copy = EntityMapCodec.copyMap(src);
      copy.put("id", id);

      if ("campuses".equals(collection)) {
        Campus.TRANSIENT_KEYS.forEach(copy::remove);
      }

      switch (collection) {
        case "campuses" -> upsertCampus(id, copy, actorId);
        case "areas" -> upsertArea(id, copy, actorId);
        case "plantMaster" -> upsertPlantMaster(id, copy);
        case "observations" -> upsertObservation(id, copy, actorId);
        case "auditLogs" -> upsertAuditLog(id, copy, actorId);
        case "tombstones" -> upsertTombstone(id, copy);
        default -> { /* ignore unknown collection name */ }
      }
    }
  }

  private void upsertCampus(String id, Map<String, Object> copy, String actorId) {
    Optional<Campus> existingOpt = campuses.findById(id);
    if (existingOpt.isPresent()) {
      Campus existing = existingOpt.get();
      if (existing.isDeleted()) return;
      String existingOwner = existing.getOwnerId();
      if (actorId != null) {
        if (existingOwner != null && !existingOwner.isBlank() && !existingOwner.equals(actorId)) {
          return;
        }
        applyExistingOwnership(copy, existingOwner, actorId);
      }
      existing.applyMap(copy, false);
      campuses.save(existing);
    } else {
      if (actorId != null) {
        copy.put("ownerId", actorId);
      }
      Campus created = new Campus();
      created.applyMap(copy, true);
      campuses.save(created);
    }
  }

  private void upsertArea(String id, Map<String, Object> copy, String actorId) {
    Optional<Area> existingOpt = areas.findById(id);
    if (existingOpt.isPresent()) {
      Area existing = existingOpt.get();
      if (existing.isDeleted()) return;
      if (actorId != null) {
        applyExistingOwnership(copy, existing.getOwnerId(), actorId);
      }
      existing.applyMap(copy, false);
      areas.save(existing);
    } else {
      if (actorId != null) {
        copy.put("ownerId", actorId);
      }
      Area created = new Area();
      created.applyMap(copy, true);
      areas.save(created);
    }
  }

  private void upsertPlantMaster(String id, Map<String, Object> copy) {
    Optional<PlantMaster> existingOpt = plantMaster.findById(id);
    if (existingOpt.isPresent()) {
      PlantMaster existing = existingOpt.get();
      if (existing.isDeleted()) return;
      existing.applyMap(copy, false);
      plantMaster.save(existing);
    } else {
      PlantMaster created = new PlantMaster();
      created.applyMap(copy, true);
      plantMaster.save(created);
    }
  }

  private void upsertObservation(String id, Map<String, Object> copy, String actorId) {
    Optional<Observation> existingOpt = observations.findById(id);
    if (existingOpt.isPresent()) {
      Observation existing = existingOpt.get();
      if (existing.isDeleted()) return;
      if (actorId != null) {
        applyExistingOwnership(copy, existing.getOwnerId(), actorId);
      }
      existing.applyMap(copy, false);
      observations.save(existing);
    } else {
      if (actorId != null) {
        copy.put("ownerId", actorId);
      }
      Observation created = new Observation();
      created.applyMap(copy, true);
      observations.save(created);
    }
  }

  private void upsertAuditLog(String id, Map<String, Object> copy, String actorId) {
    Optional<AuditLog> existingOpt = auditLogs.findById(id);
    if (existingOpt.isPresent()) {
      AuditLog existing = existingOpt.get();
      if (existing.isDeleted()) return;
      if (actorId != null) {
        applyExistingOwnership(copy, existing.getOwnerId(), actorId);
      }
      existing.applyMap(copy, false);
      auditLogs.save(existing);
    } else {
      if (actorId != null) {
        copy.put("ownerId", actorId);
      }
      AuditLog created = new AuditLog();
      created.applyMap(copy, true);
      auditLogs.save(created);
    }
  }

  private void upsertTombstone(String id, Map<String, Object> copy) {
    Optional<Tombstone> existingOpt = tombstones.findById(id);
    if (existingOpt.isPresent()) {
      Tombstone existing = existingOpt.get();
      existing.applyMap(copy, false);
      tombstones.save(existing);
    } else {
      Tombstone created = new Tombstone();
      created.applyMap(copy, true);
      tombstones.save(created);
    }
  }

  private void applyExistingOwnership(Map<String, Object> copy, String existingOwner, String actorId) {
    if (existingOwner != null && !existingOwner.isBlank()) {
      copy.put("ownerId", existingOwner);
    } else if (copy.get("ownerId") == null) {
      copy.remove("ownerId");
    }
    copy.put("updatedBy", actorId);
  }

  @Transactional
  public void removeMany(String collection, List<String> ids) {
    removeMany(collection, ids, null);
  }

  /**
   * Non-destructive soft-delete: marks rows is_deleted = true and records
   * tombstones ONLY for records that were actually allowed to be deleted.
   * Zero physical deletes and zero cascading deletion of child records.
   */
  @Transactional
  public void removeMany(String collection, List<String> ids, String actorId) {
    if (ids == null || ids.isEmpty()) return;
    long now = System.currentTimeMillis();
    List<String> deletedIds = new ArrayList<>();

    switch (collection) {
      case "campuses" -> {
        List<Campus> targets = (actorId != null)
            ? campuses.findActiveOwnedByIds(ids, actorId)
            : campuses.findActiveByIds(ids);
        for (Campus c : targets) {
          c.setDeleted(true);
          c.setDeletedAt(now);
          c.setDeletedBy(actorId);
          deletedIds.add(c.getId());
        }
        if (!targets.isEmpty()) campuses.saveAll(targets);
      }
      case "areas" -> {
        List<Area> targets = areas.findActiveByIds(ids);
        for (Area a : targets) {
          a.setDeleted(true);
          a.setDeletedAt(now);
          a.setDeletedBy(actorId);
          deletedIds.add(a.getId());
        }
        if (!targets.isEmpty()) areas.saveAll(targets);
      }
      case "plantMaster" -> {
        List<PlantMaster> targets = plantMaster.findActiveByIds(ids);
        for (PlantMaster p : targets) {
          p.setDeleted(true);
          p.setDeletedAt(now);
          p.setDeletedBy(actorId);
          deletedIds.add(p.getId());
        }
        if (!targets.isEmpty()) plantMaster.saveAll(targets);
      }
      case "observations" -> {
        List<Observation> targets = observations.findActiveByIds(ids);
        for (Observation o : targets) {
          o.setDeleted(true);
          o.setDeletedAt(now);
          o.setDeletedBy(actorId);
          deletedIds.add(o.getId());
        }
        if (!targets.isEmpty()) observations.saveAll(targets);
      }
      case "auditLogs" -> {
        List<AuditLog> targets = auditLogs.findActiveByIds(ids);
        for (AuditLog l : targets) {
          l.setDeleted(true);
          l.setDeletedAt(now);
          l.setDeletedBy(actorId);
          deletedIds.add(l.getId());
        }
        if (!targets.isEmpty()) auditLogs.saveAll(targets);
      }
      default -> { return; }
    }

    for (String id : deletedIds) {
      Map<String, Object> tomb = new LinkedHashMap<>();
      tomb.put("id", id);
      tomb.put("collectionName", collection);
      tomb.put("deletedAt", now);
      if ("campuses".equals(collection) && actorId != null) {
        tomb.put("ownerId", actorId);
      } else if (actorId != null) {
        tomb.put("deletedBy", actorId);
      }
      upsertTombstone(id, tomb);
    }
  }

  @Transactional(readOnly = true)
  public Set<String> tombstones() {
    return new HashSet<>(tombstones.findAllIds());
  }

  @Transactional(readOnly = true)
  public Set<String> tombstones(String ownerId) {
    return tombstones();
  }

  /* Legacy unowned data management */
  @Transactional(readOnly = true)
  public List<Map<String, Object>> listUnassignedCampuses() {
    return campuses.findUnassignedActive().stream()
        .map(Campus::toMap)
        .filter(m -> m.get("id") != null)
        .toList();
  }

  @Transactional
  public boolean assignCampusOwner(String campusId, String newOwnerId) {
    if (campusId == null || newOwnerId == null) return false;
    if (!campuses.existsByIdAndDeletedFalse(campusId)) return false;

    campuses.updateOwnerForActiveCampus(campusId, newOwnerId);
    areas.updateOwnerByCampusId(campusId, newOwnerId);
    observations.updateOwnerByCampusId(campusId, newOwnerId);
    auditLogs.updateOwnerByCampusId(campusId, newOwnerId);
    return true;
  }

  @Transactional
  public boolean claimLegacyCampus(String campusId, String studentOwnerId) {
    if (campusId == null || studentOwnerId == null) return false;
    Optional<Campus> found = campuses.findUnassignedActiveById(campusId);
    if (found.isEmpty()) return false;
    return assignCampusOwner(campusId, studentOwnerId);
  }

  private List<Map<String, Object>> applyExtraFilters(List<Map<String, Object>> rows, Map<String, Object> filter) {
    if (filter == null || filter.isEmpty()) {
      return rows.stream().filter(m -> m.get("id") != null).toList();
    }
    return rows.stream()
        .filter(m -> m.get("id") != null)
        .filter(m -> {
          for (Map.Entry<String, Object> e : filter.entrySet()) {
            if (e.getValue() == null) continue;
            Object actual = m.get(e.getKey());
            if (!Objects.equals(String.valueOf(actual), String.valueOf(e.getValue()))) {
              return false;
            }
          }
          return true;
        })
        .toList();
  }

  private String asNonBlankString(Object value) {
    if (value == null) return null;
    String s = String.valueOf(value);
    return s.isBlank() ? null : s;
  }
}
