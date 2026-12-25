package com.gss.plantmap.service;

import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
public class DocumentStoreService {
  private final MongoTemplate mongo;
  public static final List<String> COLLECTIONS = List.of("campuses", "areas", "plantMaster", "observations", "auditLogs");
  public static final Set<String> SCOPED_COLLECTIONS = Set.of("campuses", "areas", "observations", "auditLogs");

  public DocumentStoreService(MongoTemplate mongo) {
    this.mongo = mongo;
  }

  public boolean isScoped(String collection) {
    return SCOPED_COLLECTIONS.contains(collection);
  }

  public List<Map<String, Object>> list(String collection, Map<String, Object> filter) {
    Query q = new Query();
    if (filter != null) {
      filter.forEach((k, v) -> {
        if (v != null) q.addCriteria(Criteria.where(k).is(v));
      });
    }
    return mongo.find(q, Document.class, collection).stream()
        .map(this::clean)
        .filter(m -> m.get("id") != null)
        .toList();
  }

  public List<Map<String, Object>> listForOwner(String collection, String ownerId, Map<String, Object> filter) {
    if (!isScoped(collection) || ownerId == null) {
      return list(collection, filter);
    }
    Query q = new Query();
    q.addCriteria(Criteria.where("ownerId").is(ownerId));
    if (filter != null) {
      filter.forEach((k, v) -> {
        if (v != null && !"ownerId".equals(k)) {
          q.addCriteria(Criteria.where(k).is(v));
        }
      });
    }
    return mongo.find(q, Document.class, collection).stream()
        .map(this::clean)
        .filter(m -> m.get("id") != null)
        .toList();
  }

  /**
   * Lists all valid campuses in the shared database with live summary counts
   * (areas, observations, total plant count) without mutating stored documents.
   */
  public List<Map<String, Object>> listAllCampusesWithStats() {
    List<Map<String, Object>> campuses = list("campuses", Map.of());
    List<Document> allAreas = mongo.find(new Query(), Document.class, "areas");
    List<Document> allObs = mongo.find(new Query(), Document.class, "observations");

    Map<String, Integer> areaCounts = new HashMap<>();
    for (Document a : allAreas) {
      String cid = a.getString("campusId");
      if (cid != null) areaCounts.merge(cid, 1, Integer::sum);
    }

    Map<String, Integer> obsCounts = new HashMap<>();
    Map<String, Long> plantCounts = new HashMap<>();
    for (Document o : allObs) {
      String cid = o.getString("campusId");
      if (cid != null) {
        obsCounts.merge(cid, 1, Integer::sum);
        Object rawCount = o.get("count");
        long c = 0;
        if (rawCount instanceof Number n) {
          c = n.longValue();
        } else if (rawCount != null) {
          try { c = Long.parseLong(String.valueOf(rawCount)); } catch (NumberFormatException ignored) {}
        }
        plantCounts.merge(cid, Math.max(0, c), Long::sum);
      }
    }

    List<Map<String, Object>> enriched = new ArrayList<>(campuses.size());
    for (Map<String, Object> camp : campuses) {
      Map<String, Object> copy = new LinkedHashMap<>(camp);
      String cid = String.valueOf(copy.get("id"));
      copy.put("areaCount", areaCounts.getOrDefault(cid, 0));
      copy.put("observationCount", obsCounts.getOrDefault(cid, 0));
      copy.put("totalPlantCount", plantCounts.getOrDefault(cid, 0L));
      enriched.add(copy);
    }
    return enriched;
  }

  public boolean campusExists(String campusId) {
    if (campusId == null || campusId.isBlank()) return false;
    return mongo.exists(Query.query(Criteria.where("id").is(campusId)), "campuses");
  }

  public boolean isCampusOwnedBy(String campusId, String ownerId) {
    if (campusId == null || ownerId == null) return false;
    Query q = Query.query(Criteria.where("id").is(campusId).and("ownerId").is(ownerId));
    return mongo.exists(q, "campuses");
  }

  public void upsertMany(String collection, List<Map<String, Object>> docs) {
    upsertMany(collection, docs, null);
  }

  public void upsertMany(String collection, List<Map<String, Object>> docs, String actorId) {
    if (docs == null || docs.isEmpty()) return;
    boolean scoped = isScoped(collection);

    for (Map<String, Object> src : docs) {
      if (src == null || src.get("id") == null) continue;
      Map<String, Object> copy = new LinkedHashMap<>(src);
      String id = String.valueOf(copy.get("id"));
      if (id.isBlank()) continue;

      // Never persist transient summary stats or client flags onto campus documents
      if ("campuses".equals(collection)) {
        copy.remove("areaCount");
        copy.remove("observationCount");
        copy.remove("totalPlantCount");
        copy.remove("isOwner");
        copy.remove("_dirty");
      }

      if (scoped && actorId != null) {
        Query checkQ = Query.query(Criteria.where("id").is(id));
        Document existing = mongo.findOne(checkQ, Document.class, collection);
        if (existing != null) {
          String existingOwner = existing.getString("ownerId");
          // Prevent non-owners from accidentally overwriting another student's campus metadata
          if ("campuses".equals(collection) && existingOwner != null && !existingOwner.isBlank() && !existingOwner.equals(actorId)) {
            continue;
          }
          // Preserve original ownerId on existing documents
          if (existingOwner != null && !existingOwner.isBlank()) {
            copy.put("ownerId", existingOwner);
          } else if (copy.get("ownerId") == null) {
            // Do not silently hijack legacy unowned campuses; only set updatedBy
            copy.remove("ownerId");
          }
          copy.put("updatedBy", actorId);
        } else {
          // Brand new document created by actorId
          copy.put("ownerId", actorId);
        }
      }

      Query q = Query.query(Criteria.where("id").is(id));
      Update u = new Update();
      copy.forEach((k, v) -> {
        if (!"_id".equals(k)) u.set(k, v);
      });
      mongo.upsert(q, u, collection);
    }
  }

  public void removeMany(String collection, List<String> ids) {
    removeMany(collection, ids, null);
  }

  public void removeMany(String collection, List<String> ids, String actorId) {
    if (ids == null || ids.isEmpty()) return;

    if ("campuses".equals(collection) && actorId != null) {
      // Only allow deleting a campus if the authenticated user owns it
      mongo.remove(Query.query(Criteria.where("id").in(ids).and("ownerId").is(actorId)), collection);
      List<Map<String, Object>> tombs = ids.stream()
          .map(id -> Map.<String, Object>of("id", id, "ownerId", actorId))
          .toList();
      upsertMany("tombstones", tombs, null);
    } else {
      mongo.remove(Query.query(Criteria.where("id").in(ids)), collection);
      List<Map<String, Object>> tombs = ids.stream()
          .map(id -> actorId != null
              ? Map.<String, Object>of("id", id, "deletedBy", actorId)
              : Map.<String, Object>of("id", id))
          .toList();
      upsertMany("tombstones", tombs, null);
    }
  }

  public Set<String> tombstones() {
    return new HashSet<>(list("tombstones", Map.of()).stream()
        .map(x -> String.valueOf(x.get("id")))
        .toList());
  }

  public Set<String> tombstones(String ownerId) {
    if (ownerId == null) {
      return tombstones();
    }
    return tombstones();
  }

  /* Legacy unowned data management */
  public List<Map<String, Object>> listUnassignedCampuses() {
    Query q = new Query(new Criteria().andOperator(
        Criteria.where("id").exists(true).ne(null),
        new Criteria().orOperator(
            Criteria.where("ownerId").exists(false),
            Criteria.where("ownerId").is(null),
            Criteria.where("ownerId").is("")
        )
    ));
    return mongo.find(q, Document.class, "campuses").stream()
        .map(this::clean)
        .filter(m -> m.get("id") != null)
        .toList();
  }

  public boolean assignCampusOwner(String campusId, String newOwnerId) {
    if (campusId == null || newOwnerId == null) return false;
    Query qCampus = Query.query(Criteria.where("id").is(campusId));
    if (!mongo.exists(qCampus, "campuses")) return false;

    Update uOwner = Update.update("ownerId", newOwnerId);
    mongo.updateFirst(qCampus, uOwner, "campuses");

    Query qRelated = Query.query(Criteria.where("campusId").is(campusId));
    mongo.updateMulti(qRelated, uOwner, "areas");
    mongo.updateMulti(qRelated, uOwner, "observations");
    mongo.updateMulti(qRelated, uOwner, "auditLogs");
    return true;
  }

  public boolean claimLegacyCampus(String campusId, String studentOwnerId) {
    if (campusId == null || studentOwnerId == null) return false;
    Query q = Query.query(Criteria.where("id").is(campusId).orOperator(
        Criteria.where("ownerId").exists(false),
        Criteria.where("ownerId").is(null),
        Criteria.where("ownerId").is("")
    ));
    Document doc = mongo.findOne(q, Document.class, "campuses");
    if (doc == null) {
      return false;
    }
    return assignCampusOwner(campusId, studentOwnerId);
  }

  private Map<String, Object> clean(Document d) {
    Map<String, Object> out = new LinkedHashMap<>();
    d.forEach((k, v) -> {
      if (!"_id".equals(k)) out.put(k, v);
    });
    return out;
  }
}
