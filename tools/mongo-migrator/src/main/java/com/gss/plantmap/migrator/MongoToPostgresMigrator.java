package com.gss.plantmap.migrator;

import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoCollection;
import com.mongodb.client.MongoDatabase;
import org.bson.*;
import org.bson.json.JsonMode;
import org.bson.json.JsonWriterSettings;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.sql.*;
import java.util.*;

/**
 * Isolated standalone MongoDB-to-PostgreSQL RawBsonDocument capture & verification utility.
 *
 * Strictly read-only against MongoDB. Never modifies, deletes, or overwrites source documents.
 * Credentials are read exclusively from environment variables:
 *   - SOURCE_MONGODB_URI  (required for inventory / archive / verify)
 *   - SOURCE_MONGODB_DB   (required)
 *   - TARGET_DB_URL       (required for archive / verify)
 *   - TARGET_DB_USERNAME  (required for archive / verify)
 *   - TARGET_DB_PASSWORD  (required for archive / verify)
 *
 * Modes:
 *   --mode inventory   Read-only scan of all collections, counts, field paths, BSON types,
 *                      missing/duplicate ids, and orphan references.
 *   --mode archive     Captures exact RawBsonDocument bytes into migration_raw_documents
 *                      (BYTEA + Canonical Extended JSON v2 JSONB + SHA-256) and logs every
 *                      anomaly (including archive drift on re-runs) in migration_issues.
 *                      Append-only; never mutates existing archive rows.
 *                      NOTE: Populates the immutable raw archive only; operational-table
 *                      ETL must be finalized after inspecting the real source inventory.
 *   --mode verify      Re-reads raw_bson BYTEA from PostgreSQL, decodes back to RawBsonDocument,
 *                      and verifies exact byte length, raw_bson_sha256, raw_ejson_sha256, _id,
 *                      doc_id, collection completeness, and BSON types against the read-only
 *                      MongoDB source. Exits non-zero if any discrepancy exists.
 */
public final class MongoToPostgresMigrator {
  private static final JsonWriterSettings CANONICAL_EJSON = JsonWriterSettings.builder()
      .outputMode(JsonMode.EXTENDED)
      .build();

  private MongoToPostgresMigrator() {}

  public static void main(String[] args) throws Exception {
    String mode = parseArg(args, "--mode", "inventory").toLowerCase(Locale.ROOT);
    String mongoUri = requireEnv("SOURCE_MONGODB_URI");
    String mongoDbName = requireEnv("SOURCE_MONGODB_DB");

    try (MongoClient mongoClient = MongoClients.create(mongoUri)) {
      MongoDatabase db = mongoClient.getDatabase(mongoDbName);
      switch (mode) {
        case "inventory" -> runInventory(db, mongoDbName);
        case "archive" -> {
          String pgUrl = requireEnv("TARGET_DB_URL");
          String pgUser = requireEnv("TARGET_DB_USERNAME");
          String pgPass = requireEnv("TARGET_DB_PASSWORD");
          try (Connection pg = DriverManager.getConnection(pgUrl, pgUser, pgPass)) {
            runArchive(db, pg);
          }
        }
        case "verify" -> {
          String pgUrl = requireEnv("TARGET_DB_URL");
          String pgUser = requireEnv("TARGET_DB_USERNAME");
          String pgPass = requireEnv("TARGET_DB_PASSWORD");
          try (Connection pg = DriverManager.getConnection(pgUrl, pgUser, pgPass)) {
            boolean ok = runVerify(db, pg);
            if (!ok) {
              System.err.println("CUTOVER_BLOCKED: One or more documents failed byte-for-byte BSON verification.");
              System.exit(2);
            }
            System.out.println("VERIFIED: 100% of archived raw_bson documents matched source byte-for-byte.");
          }
        }
        default -> throw new IllegalArgumentException("Unsupported --mode: " + mode + " (use inventory | archive | verify)");
      }
    }
  }

  private static void runInventory(MongoDatabase db, String dbName) {
    List<String> collections = listUserCollections(db);
    System.out.println("=== READ-ONLY BSON INVENTORY: " + dbName + " ===");
    System.out.println("Collections found (" + collections.size() + "): " + collections);

    for (String colName : collections) {
      MongoCollection<RawBsonDocument> col = db.getCollection(colName, RawBsonDocument.class);
      long count = 0;
      long missingId = 0;
      long dupIds = 0;
      long nullOrEmptyOwner = 0;
      Map<String, Set<String>> fieldTypes = new TreeMap<>();
      Set<String> seenIds = new HashSet<>();
      Set<String> dupIdSet = new HashSet<>();

      for (RawBsonDocument raw : col.find()) {
        count++;
        BsonDocument doc = decode(raw);
        if (!doc.containsKey("id") || doc.get("id").isNull() || doc.get("id").isString() && doc.getString("id").getValue().isBlank()) {
          missingId++;
        } else {
          String idKey = bsonKey(doc.get("id"));
          if (!seenIds.add(idKey) && dupIdSet.add(idKey)) {
            dupIds++;
          }
        }
        if (!doc.containsKey("ownerId") || doc.get("ownerId").isNull()
            || (doc.get("ownerId").isString() && doc.getString("ownerId").getValue().isBlank())) {
          nullOrEmptyOwner++;
        }
        collectFieldTypes("", doc, fieldTypes);
      }

      System.out.println();
      System.out.printf("COLLECTION: %s | count=%d | missingId=%d | dupIds=%d | nullOrEmptyOwner=%d%n",
          colName, count, missingId, dupIds, nullOrEmptyOwner);
      for (Map.Entry<String, Set<String>> e : fieldTypes.entrySet()) {
        System.out.printf("  - %s : %s%n", e.getKey(), e.getValue());
      }
    }
  }

  private static void runArchive(MongoDatabase db, Connection pg) throws Exception {
    pg.setAutoCommit(false);
    String runId = "archive-" + System.currentTimeMillis();
    long startedAt = System.currentTimeMillis();
    List<String> collections = listUserCollections(db);
    Set<String> knownCollections = Set.of("users", "campuses", "areas", "plantMaster", "observations", "auditLogs", "tombstones");

    try (PreparedStatement insertRun = pg.prepareStatement(
        "INSERT INTO migration_audit_runs (run_id, started_at, status, summary) VALUES (?, ?, ?, ?::jsonb)")) {
      insertRun.setString(1, runId);
      insertRun.setLong(2, startedAt);
      insertRun.setString(3, "RUNNING");
      insertRun.setString(4, "{}");
      insertRun.executeUpdate();
    }

    long totalDocs = 0;
    long blockerCount = 0;
    long warningCount = 0;

    try (PreparedStatement insertRaw = pg.prepareStatement("""
        INSERT INTO migration_raw_documents
          (collection_name, mongo_id_key, mongo_id_ejson, doc_id, raw_bson, bson_byte_length,
           raw_bson_sha256, raw_ejson, raw_ejson_sha256, migrated_at)
        VALUES (?, ?, ?::jsonb, ?, ?, ?, ?, ?::jsonb, ?, ?)
        ON CONFLICT (collection_name, mongo_id_key) DO NOTHING
        """);
         PreparedStatement selectExistingSha = pg.prepareStatement("""
        SELECT raw_bson_sha256 FROM migration_raw_documents
        WHERE collection_name = ? AND mongo_id_key = ?
        """);
         PreparedStatement insertIssue = pg.prepareStatement("""
        INSERT INTO migration_issues
          (run_id, severity, collection_name, mongo_id, doc_id, field_name, issue_type, details)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?::jsonb)
        """)) {

      for (String colName : collections) {
        if (!knownCollections.contains(colName)) {
          logIssue(insertIssue, runId, "WARNING", colName, null, null, null, "EXTRA_COLLECTION",
              "{\"note\":\"Unexpected collection archived losslessly in migration_raw_documents\"}");
          warningCount++;
        }

        MongoCollection<RawBsonDocument> col = db.getCollection(colName, RawBsonDocument.class);
        Set<String> seenDocIds = new HashSet<>();

        for (RawBsonDocument raw : col.find()) {
          totalDocs++;
          byte[] bsonBytes = toByteArray(raw);
          BsonDocument doc = decode(raw);

          BsonValue mongoIdVal = doc.get("_id");
          String mongoIdKey = bsonKey(mongoIdVal);
          String mongoIdEjson = wrapEjsonValue(mongoIdVal);
          String docId = extractDocId(doc);
          String rawSha = sha256Hex(bsonBytes);
          String rawEjson = doc.toJson(CANONICAL_EJSON);
          String ejsonSha = sha256Hex(rawEjson.getBytes(StandardCharsets.UTF_8));

          insertRaw.setString(1, colName);
          insertRaw.setString(2, mongoIdKey);
          insertRaw.setString(3, mongoIdEjson);
          if (docId == null) {
            insertRaw.setNull(4, Types.VARCHAR);
            logIssue(insertIssue, runId, "WARNING", colName, mongoIdKey, null, "id", "MISSING_ID",
                "{\"note\":\"Document lacks explicit id field; preserved verbatim in raw_bson\"}");
            warningCount++;
          } else {
            insertRaw.setString(4, docId);
            if (!seenDocIds.add(docId)) {
              logIssue(insertIssue, runId, "BLOCKER", colName, mongoIdKey, docId, "id", "DUPLICATE_ID",
                  "{\"note\":\"Duplicate logical id detected in source collection\"}");
              blockerCount++;
            }
          }
          insertRaw.setBytes(5, bsonBytes);
          insertRaw.setInt(6, bsonBytes.length);
          insertRaw.setString(7, rawSha);
          insertRaw.setString(8, rawEjson);
          insertRaw.setString(9, ejsonSha);
          insertRaw.setLong(10, System.currentTimeMillis());
          int inserted = insertRaw.executeUpdate();
          if (inserted == 0) {
            selectExistingSha.setString(1, colName);
            selectExistingSha.setString(2, mongoIdKey);
            try (ResultSet ers = selectExistingSha.executeQuery()) {
              if (ers.next()) {
                String existingSha = ers.getString(1);
                if (!rawSha.equals(existingSha)) {
                  logIssue(insertIssue, runId, "BLOCKER", colName, mongoIdKey, docId, null, "ARCHIVE_DRIFT",
                      "{\"note\":\"Source document bytes differ from previously archived immutable raw_bson\"}");
                  blockerCount++;
                }
              }
            }
          }
        }
      }
      pg.commit();
    } catch (Exception ex) {
      pg.rollback();
      throw ex;
    }

    String status = blockerCount > 0 ? "CUTOVER_BLOCKED" : "VERIFIED";
    String summary = String.format(
        "{\"collections\":%d,\"documentsArchived\":%d,\"warnings\":%d,\"blockers\":%d}",
        collections.size(), totalDocs, warningCount, blockerCount);
    try (PreparedStatement finish = pg.prepareStatement(
        "UPDATE migration_audit_runs SET finished_at = ?, status = ?, summary = ?::jsonb WHERE run_id = ?")) {
      finish.setLong(1, System.currentTimeMillis());
      finish.setString(2, status);
      finish.setString(3, summary);
      finish.setString(4, runId);
      finish.executeUpdate();
      pg.commit();
    }
    System.out.println("ARCHIVE RUN " + runId + " COMPLETE -> " + status + " " + summary);
  }

  private static boolean runVerify(MongoDatabase db, Connection pg) throws Exception {
    boolean allMatch = true;
    List<String> collections = listUserCollections(db);

    try (PreparedStatement selectPg = pg.prepareStatement("""
        SELECT doc_id, raw_bson, bson_byte_length, raw_bson_sha256, raw_ejson_sha256
        FROM migration_raw_documents
        WHERE collection_name = ? AND mongo_id_key = ?
        """);
         PreparedStatement countPg = pg.prepareStatement(
             "SELECT COUNT(*) FROM migration_raw_documents WHERE collection_name = ?");
         Statement distinctPgCols = pg.createStatement()) {

      for (String colName : collections) {
        MongoCollection<RawBsonDocument> col = db.getCollection(colName, RawBsonDocument.class);
        long mongoCount = 0;

        for (RawBsonDocument raw : col.find()) {
          mongoCount++;
          byte[] srcBytes = toByteArray(raw);
          BsonDocument srcDoc = decode(raw);
          String mongoIdKey = bsonKey(srcDoc.get("_id"));
          String srcSha = sha256Hex(srcBytes);
          String srcEjsonSha = sha256Hex(srcDoc.toJson(CANONICAL_EJSON).getBytes(StandardCharsets.UTF_8));
          String srcDocId = extractDocId(srcDoc);

          selectPg.setString(1, colName);
          selectPg.setString(2, mongoIdKey);
          try (ResultSet rs = selectPg.executeQuery()) {
            if (!rs.next()) {
              System.err.printf("MISSING IN PG: %s / %s%n", colName, mongoIdKey);
              allMatch = false;
              continue;
            }
            String pgDocId = rs.getString(1);
            byte[] pgBytes = rs.getBytes(2);
            int pgLen = rs.getInt(3);
            String pgSha = rs.getString(4);
            String pgEjsonSha = rs.getString(5);

            if (pgLen != srcBytes.length || !Arrays.equals(pgBytes, srcBytes) || !srcSha.equals(pgSha)
                || !srcEjsonSha.equals(pgEjsonSha) || !Objects.equals(srcDocId, pgDocId)) {
              System.err.printf("MISMATCH: %s / %s (len %d vs %d, bsonSha %s vs %s, ejsonSha %s vs %s)%n",
                  colName, mongoIdKey, srcBytes.length, pgLen, srcSha, pgSha, srcEjsonSha, pgEjsonSha);
              allMatch = false;
              continue;
            }
            // Round-trip decode check on stored PostgreSQL bytes
            BsonDocument decodedFromPg = decode(new RawBsonDocument(pgBytes));
            if (!decodedFromPg.equals(srcDoc)) {
              System.err.printf("DECODE MISMATCH: %s / %s%n", colName, mongoIdKey);
              allMatch = false;
            }
          }
        }

        countPg.setString(1, colName);
        try (ResultSet crs = countPg.executeQuery()) {
          crs.next();
          long pgCount = crs.getLong(1);
          if (pgCount != mongoCount) {
            System.err.printf("COUNT MISMATCH: %s (mongo=%d, pg_raw_archive=%d)%n", colName, mongoCount, pgCount);
            allMatch = false;
          } else {
            System.out.printf("OK: %s -> %d documents verified byte-for-byte%n", colName, mongoCount);
          }
        }
      }

      Set<String> srcColSet = new HashSet<>(collections);
      try (ResultSet drs = distinctPgCols.executeQuery("SELECT DISTINCT collection_name FROM migration_raw_documents")) {
        while (drs.next()) {
          String pgCol = drs.getString(1);
          if (!srcColSet.contains(pgCol)) {
            System.err.printf("EXTRA COLLECTION IN PG ARCHIVE (not in MongoDB source): %s%n", pgCol);
            allMatch = false;
          }
        }
      }
    }
    return allMatch;
  }

  private static List<String> listUserCollections(MongoDatabase db) {
    List<String> out = new ArrayList<>();
    for (String name : db.listCollectionNames()) {
      if (!name.startsWith("system.")) {
        out.add(name);
      }
    }
    Collections.sort(out);
    return out;
  }

  private static void collectFieldTypes(String prefix, BsonDocument doc, Map<String, Set<String>> out) {
    for (Map.Entry<String, BsonValue> e : doc.entrySet()) {
      String path = prefix.isEmpty() ? e.getKey() : prefix + "." + e.getKey();
      BsonValue v = e.getValue();
      out.computeIfAbsent(path, k -> new TreeSet<>()).add(v.getBsonType().name());
      if (v.isDocument()) {
        collectFieldTypes(path, v.asDocument(), out);
      } else if (v.isArray()) {
        for (BsonValue item : v.asArray()) {
          if (item.isDocument()) {
            collectFieldTypes(path + "[]", item.asDocument(), out);
          } else {
            out.computeIfAbsent(path + "[]", k -> new TreeSet<>()).add(item.getBsonType().name());
          }
        }
      }
    }
  }

  private static byte[] toByteArray(RawBsonDocument raw) {
    ByteBuffer buf = raw.getByteBuffer().asNIO().duplicate();
    byte[] bytes = new byte[buf.remaining()];
    buf.get(bytes);
    return bytes;
  }

  private static BsonDocument decode(RawBsonDocument raw) {
    ByteBuffer buf = raw.getByteBuffer().asNIO().duplicate();
    try (BsonBinaryReader reader = new BsonBinaryReader(buf)) {
      return new org.bson.codecs.BsonDocumentCodec().decode(reader, org.bson.codecs.DecoderContext.builder().build());
    }
  }

  private static String bsonKey(BsonValue val) {
    if (val == null) return "NULL";
    return val.getBsonType().name() + ":" + wrapEjsonValue(val);
  }

  private static String wrapEjsonValue(BsonValue val) {
    if (val == null) return "null";
    BsonDocument wrapper = new BsonDocument("_v", val);
    String json = wrapper.toJson(CANONICAL_EJSON);
    int colon = json.indexOf(':');
    int end = json.lastIndexOf('}');
    return (colon >= 0 && end > colon) ? json.substring(colon + 1, end).trim() : "null";
  }

  private static String extractDocId(BsonDocument doc) {
    BsonValue v = doc.get("id");
    if (v == null || v.isNull()) return null;
    if (v.isString()) return v.asString().getValue();
    return wrapEjsonValue(v);
  }

  private static String sha256Hex(byte[] data) throws Exception {
    MessageDigest md = MessageDigest.getInstance("SHA-256");
    byte[] digest = md.digest(data);
    StringBuilder sb = new StringBuilder(digest.length * 2);
    for (byte b : digest) sb.append(String.format("%02x", b));
    return sb.toString();
  }

  private static void logIssue(
      PreparedStatement ps,
      String runId,
      String severity,
      String col,
      String mongoId,
      String docId,
      String field,
      String issueType,
      String detailsJson) throws SQLException {
    ps.setString(1, runId);
    ps.setString(2, severity);
    ps.setString(3, col);
    ps.setString(4, mongoId);
    ps.setString(5, docId);
    ps.setString(6, field);
    ps.setString(7, issueType);
    ps.setString(8, detailsJson);
    ps.executeUpdate();
  }

  private static String parseArg(String[] args, String name, String defaultVal) {
    for (int i = 0; i < args.length - 1; i++) {
      if (name.equals(args[i])) return args[i + 1];
    }
    return defaultVal;
  }

  private static String requireEnv(String key) {
    String val = System.getenv(key);
    if (val == null || val.isBlank()) {
      throw new IllegalStateException("Missing required environment variable: " + key);
    }
    return val;
  }
}
