package com.gss.plantmap.service;

import com.gss.plantmap.security.SecurityUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class SyncService {
  private final DocumentStoreService store;

  public SyncService(DocumentStoreService store) {
    this.store = store;
  }

  @Transactional
  public Map<String, Object> sync(Map<String, Object> body) {
    String actorId = SecurityUtils.getCurrentUserId();
    return sync(body, actorId);
  }

  @Transactional
  @SuppressWarnings("unchecked")
  public Map<String, Object> sync(Map<String, Object> body, String actorId) {
    String campusId = body.get("campusId") == null ? null : String.valueOf(body.get("campusId"));
    Map<String, Object> deleted = body.get("deleted") instanceof Map ? (Map<String, Object>) body.get("deleted")
        : Map.of();

    for (String col : DocumentStoreService.COLLECTIONS) {
      Object ids = deleted.get(col);
      if (ids instanceof List<?> list && !list.isEmpty()) {
        List<String> idStrings = list.stream().map(String::valueOf).toList();
        if (actorId != null) {
          store.removeMany(col, idStrings, actorId);
        } else {
          store.removeMany(col, idStrings);
        }
      }
    }

    Set<String> tombs = (actorId != null) ? store.tombstones(actorId) : store.tombstones();
    upsert("campuses", body.get("campuses"), tombs, null, actorId);
    upsert("plantMaster", body.get("plantMaster"), tombs, null, null);

    if (campusId != null && !campusId.isBlank()) {
      upsert("areas", body.get("areas"), tombs, campusId, actorId);
      upsert("observations", body.get("observations"), tombs, campusId, actorId);
      upsert("auditLogs", body.get("auditLogs"), tombs, campusId, actorId);
    }

    Map<String, Object> out = new LinkedHashMap<>();
    if (actorId != null) {
      List<Map<String, Object>> allCampuses = store.listAllCampusesWithStats();
      for (Map<String, Object> c : allCampuses) {
        c.put("isOwner", actorId.equals(c.get("ownerId")));
      }
      out.put("campuses", allCampuses);
      out.put("plantMaster", store.list("plantMaster", Map.of()));
      if (campusId == null || campusId.isBlank()) {
        out.put("areas", List.of());
        out.put("observations", List.of());
        out.put("auditLogs", List.of());
      } else {
        out.put("areas", store.list("areas", Map.of("campusId", campusId)));
        out.put("observations", store.list("observations", Map.of("campusId", campusId)));
        out.put("auditLogs", store.list("auditLogs", Map.of("campusId", campusId)));
      }
      out.put("tombstones", tombs);
    } else {
      out.put("campuses", store.list("campuses", Map.of()));
      out.put("plantMaster", store.list("plantMaster", Map.of()));
      out.put("areas", campusId == null ? List.of() : store.list("areas", Map.of("campusId", campusId)));
      out.put("observations", campusId == null ? List.of() : store.list("observations", Map.of("campusId", campusId)));
      out.put("auditLogs", campusId == null ? List.of() : store.list("auditLogs", Map.of("campusId", campusId)));
      out.put("tombstones", tombs);
    }
    out.put("syncedAt", System.currentTimeMillis());
    return out;
  }

  private void upsert(String collection, Object raw, Set<String> tombs, String campusId, String actorId) {
    if (!(raw instanceof List<?> list) || list.isEmpty())
      return;
    List<Map<String, Object>> docs = new ArrayList<>();
    for (Object item : list) {
      if (!(item instanceof Map<?, ?> m) || m.get("id") == null)
        continue;
      Map<String, Object> d = new LinkedHashMap<>();
      m.forEach((k, v) -> d.put(String.valueOf(k), v));
      String id = String.valueOf(d.get("id"));
      if (tombs != null && tombs.contains(id))
        continue;
      if (campusId != null)
        d.put("campusId", campusId);
      docs.add(d);
    }
    if (docs.isEmpty())
      return;
    if (actorId != null) {
      store.upsertMany(collection, docs, actorId);
    } else {
      store.upsertMany(collection, docs);
    }
  }
}
