# EcoTrace PostgreSQL Migration & Operations Guide

> **Data migration status:** **No historical MongoDB dataset has been migrated.**
> The read-only inspection of the local MongoDB service found no `campus_ecomap` database and no EcoTrace backup files.
> The schema, application, and standalone `RawBsonDocument` tooling below are ready so a real MongoDB source or backup can be archived and migrated losslessly whenever one is provided.

---

## 1. Architecture Summary

- **Database:** PostgreSQL (compatible with PostgreSQL 16 and 18; `docker-compose.yml` uses `postgres:18-alpine`).
- **ORM / Access:** Spring Data JPA + Hibernate ORM 6 + HikariCP JDBC (`spring.jpa.open-in-view=false`, `spring.jpa.hibernate.ddl-auto=validate`).
- **Schema Management:** Flyway (`src/main/resources/db/migration/V1__init_schema.sql`).
- **Relationships (Option B):** Indexed logical references on all operational tables (`areas.campus_id`, `observations.campus_id`, `observations.area_id`, `observations.plant_id`, `audit_logs.campus_id`, `audit_logs.record_id`, `*.owner_id`, `*.updated_by`, `*.deleted_by`).
  - **Zero `ON DELETE CASCADE`** and **zero `ON DELETE SET NULL`** anywhere.
  - Supports out-of-order offline sync, delayed writes, and legacy orphan records without failing transactions or discarding rows.
- **Lossless Field Preservation:**
  - Every operational table has `extra_data JSONB` and `raw_source_meta JSONB` (legacy `mongo_id` removed via `V2__drop_mongo_id.sql`).
  - Unknown/unused fields merge safely across partial `/api/sync` updates via `EntityMapCodec` and are reconstructed verbatim on reads.
  - `raw_source_meta.absentFields` preserves absent vs. explicit `null`.
  - `raw_source_meta.rawOverrides` preserves original uncoerced values when a legacy value does not match the typed SQL column.
- **Soft Deletes:** Normal app deletes mark `is_deleted = TRUE`, `deleted_at`, and `deleted_by` (no physical deletes). Tombstones are written **only** for records actually soft-deleted (fixes the unauthorized campus tombstone-poisoning bug).
- **Immutable Raw BSON Archive:** `migration_raw_documents` stores exact `raw_bson BYTEA` + SHA-256 + Canonical Extended JSON v2 (`raw_ejson JSONB`), protected by `BEFORE UPDATE/DELETE/TRUNCATE` triggers and optional DB role separation (`scripts/setup_db_roles.sql`).

---

## 2. Environment Variables

Configure via `.env` or shell environment (never commit real secrets):

| Variable | Purpose | Default |
|---|---|---|
| `DB_URL` | PostgreSQL JDBC URL | `jdbc:postgresql://localhost:5432/campus_ecomap` |
| `DB_USERNAME` | PostgreSQL user | `postgres` |
| `DB_PASSWORD` | PostgreSQL password | *(empty — must set)* |
| `TEST_DB_URL` | Dedicated test DB URL (must end with `_test`) | `jdbc:postgresql://localhost:5432/campus_ecomap_test` |
| `TEST_DB_USERNAME` | Test DB user | `postgres` |
| `TEST_DB_PASSWORD` | Test DB password (enables `StudentWorkflowIntegrationTest`) | *(unset — test skipped when absent)* |
| `PORT` | HTTP server port | `8082` |
| `APP_AUTH_REQUIRED` | Enforce JWT auth on protected APIs | `true` (`application.yml`) / `false` (`docker-compose.yml`) |
| `JWT_SECRET` | HMAC secret (>= 32 chars) | dev placeholder |

---

## 3. Running Locally (Fresh PostgreSQL)

1. Create empty database `campus_ecomap` (and separate `campus_ecomap_test` for integration tests).
2. Set `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `JWT_SECRET`.
3. Start the backend: `mvn spring-boot:run` — Flyway automatically applies `V1__init_schema.sql`.
4. (Recommended for production) Run `scripts/setup_db_roles.sql` as a PostgreSQL superuser to enforce append-only/no-write separation for `migration_raw_documents`.
5. Verify health endpoint: `GET http://localhost:8082/api/health` → `{"ok":true,"storage":"postgresql"}`.

## 4. Running Automated Tests

- **Unit tests (no DB required):**
  ```bash
  mvn test
  ```
- **Full PostgreSQL integration tests (separate `_test` DB required):**
  ```powershell
  $env:TEST_DB_URL="jdbc:postgresql://localhost:5432/campus_ecomap_test"
  $env:TEST_DB_USERNAME="postgres"
  $env:TEST_DB_PASSWORD="<your-local-test-password>"
  mvn test
  ```
  `StudentWorkflowIntegrationTest` contains a hard safety guard rejecting any `TEST_DB_URL` whose database name does not end with `_test`.

---

## 5. Future Migration Runbook (When Real MongoDB Data Is Provided)

The standalone exporter lives under `tools/mongo-migrator/` (completely outside the Spring Boot runtime `pom.xml`).

1. **Read-only backup:** Dump/snapshot the source MongoDB database first. Never write to the source MongoDB database.
2. **Inventory (read-only):**
   ```powershell
   $env:SOURCE_MONGODB_URI="<read-only-mongodb-uri>"
   $env:SOURCE_MONGODB_DB="<source-db-name>"
   mvn -f tools/mongo-migrator/pom.xml exec:java -Dexec.args="--mode inventory"
   ```
3. **Immutable Raw BSON Archive (against staging PostgreSQL DB first):**
   ```powershell
   $env:TARGET_DB_URL="jdbc:postgresql://localhost:5432/campus_ecomap_migration_test"
   $env:TARGET_DB_USERNAME="ecotrace_migrator"
   $env:TARGET_DB_PASSWORD="<migrator-password>"
   mvn -f tools/mongo-migrator/pom.xml exec:java -Dexec.args="--mode archive"
   ```
4. **Byte-for-byte Verification Gate:**
   ```powershell
   mvn -f tools/mongo-migrator/pom.xml exec:java -Dexec.args="--mode verify"
   ```
   Exits non-zero (`CUTOVER_BLOCKED`) if any document count, byte length, SHA-256, `doc_id`, or decoded `RawBsonDocument` differs.
5. **Reconciliation SQL:** Run `scripts/verify_migration.sql` and confirm zero unexplained `BLOCKER` issues in `migration_issues`.

---

## 6. Known Limitations & Compatibility Notes

- **Flyway `11.7.2` + PostgreSQL `18.6`:** Spring Boot `3.5.5` manages Flyway `11.7.2`, which predates formal PostgreSQL 18 certification and may log a version compatibility warning on startup against PostgreSQL 18.6. `V1__init_schema.sql` uses standard PostgreSQL DDL and passed all 34/34 tests live on PostgreSQL 18.6. If strict Flyway certification is required, either use `postgres:17-alpine` in Docker or upgrade Flyway once moving past Spring Boot `3.5.5`'s BOM.
- **Maven metadata warning:** Flyway's transitive GitHub Packages repo (`flyway-community-db-support`) may log a harmless `HTTP 401` metadata warning; Maven falls back cleanly to Maven Central.
- **`EntityMapCodec` partial-update semantics:** Unmentioned top-level unknown keys in `extra_data` and unmentioned known SQL columns are preserved untouched. If a client *explicitly* sends an existing unknown nested object key, key-level replacement applies so removing sub-keys intentionally still works.
- **Operational-table ETL scope:** `tools/mongo-migrator` currently covers read-only inventory, immutable `migration_raw_documents` archival (including `ARCHIVE_DRIFT` detection on re-runs), and byte-for-byte `raw_bson_sha256` / `raw_ejson_sha256` / extra-collection verification. Operational-table ETL loading should be completed and verified against the real source inventory before migrating any production MongoDB database.
- **Production role setup:** Replace placeholder passwords in `scripts/setup_db_roles.sql` via secret management before running on any production database.

---

## 7. Rollback Plan

- Original MongoDB baseline remains untouched on Git branch **`master`** at commit **`e8e9a89`**.
- Backup folder `EcoTrace-main 2` remains untouched.
- If rolling back before cutover: stay on the `master` build and original MongoDB database.
- If rolling back after cutover (after pausing writes): redeploy `master` pointing to the untouched original MongoDB source (and export any post-cutover PostgreSQL writes first if they must be kept).
