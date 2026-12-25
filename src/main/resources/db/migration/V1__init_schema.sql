-- =============================================================================
-- EcoTrace PostgreSQL Initial Schema (V1)
-- Design principles (all locked decisions applied):
--   1. Option B: indexed logical references only on operational tables.
--      Zero ON DELETE CASCADE and zero ON DELETE SET NULL anywhere.
--   2. TEXT columns prevent truncation or length-limit rejections.
--   3. Lossless raw archive (migration_raw_documents) stores exact BSON bytes
--      (BYTEA) + Canonical Extended JSON v2 (JSONB) + SHA-256 and is immutable
--      via PostgreSQL triggers.
--   4. Every operational table preserves mongo_id, extra_data (JSONB), and
--      raw_source_meta (JSONB) so unused/dynamic fields and type nuances survive
--      migration and application updates intact.
--   5. Soft-delete columns preserve historical records and original references.
-- =============================================================================

CREATE TABLE migration_raw_documents (
    collection_name  TEXT    NOT NULL,
    mongo_id_key     TEXT    NOT NULL,
    mongo_id_ejson   JSONB   NOT NULL,
    doc_id           TEXT,
    raw_bson         BYTEA   NOT NULL,
    bson_byte_length INTEGER NOT NULL,
    raw_bson_sha256  TEXT    NOT NULL,
    raw_ejson        JSONB   NOT NULL,
    raw_ejson_sha256 TEXT    NOT NULL,
    migrated_at      BIGINT  NOT NULL,
    PRIMARY KEY (collection_name, mongo_id_key)
);

CREATE INDEX idx_raw_docs_collection_doc_id
    ON migration_raw_documents (collection_name, doc_id);

CREATE OR REPLACE FUNCTION prevent_raw_archive_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'migration_raw_documents is immutable: % operations are forbidden', TG_OP;
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER trg_raw_docs_no_update_delete
    BEFORE UPDATE OR DELETE ON migration_raw_documents
    FOR EACH ROW EXECUTE FUNCTION prevent_raw_archive_mutation();

CREATE TRIGGER trg_raw_docs_no_truncate
    BEFORE TRUNCATE ON migration_raw_documents
    FOR EACH STATEMENT EXECUTE FUNCTION prevent_raw_archive_mutation();

CREATE TABLE migration_audit_runs (
    run_id      TEXT    PRIMARY KEY,
    started_at  BIGINT  NOT NULL,
    finished_at BIGINT,
    status      TEXT    NOT NULL,
    summary     JSONB   NOT NULL DEFAULT '{}'::jsonb
);

CREATE TABLE migration_issues (
    issue_id        BIGSERIAL PRIMARY KEY,
    run_id          TEXT      NOT NULL,
    severity        TEXT      NOT NULL,
    collection_name TEXT      NOT NULL,
    mongo_id        TEXT,
    doc_id          TEXT,
    field_name      TEXT,
    issue_type      TEXT      NOT NULL,
    details         JSONB     NOT NULL DEFAULT '{}'::jsonb,
    CONSTRAINT fk_migration_issues_run
        FOREIGN KEY (run_id) REFERENCES migration_audit_runs(run_id) ON DELETE RESTRICT
);

CREATE INDEX idx_migration_issues_run_severity
    ON migration_issues (run_id, severity);
CREATE INDEX idx_migration_issues_collection
    ON migration_issues (collection_name, issue_type);

CREATE TABLE users (
    id              TEXT    PRIMARY KEY,
    mongo_id        TEXT,
    full_name       TEXT    NOT NULL,
    email           TEXT    NOT NULL,
    usn             TEXT    NOT NULL,
    password_hash   TEXT    NOT NULL,
    role            TEXT    NOT NULL DEFAULT 'ROLE_STUDENT',
    created_at      BIGINT,
    extra_data      JSONB   NOT NULL DEFAULT '{}'::jsonb,
    raw_source_meta JSONB   NOT NULL DEFAULT '{}'::jsonb,
    is_deleted      BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at      BIGINT,
    deleted_by      TEXT
);

-- Exact original casing preserved on email/usn; functional partial unique indexes enforce case-insensitive uniqueness.
CREATE UNIQUE INDEX uq_users_email_lower
    ON users (LOWER(email)) WHERE is_deleted = FALSE;
CREATE UNIQUE INDEX uq_users_usn_lower
    ON users (LOWER(usn)) WHERE is_deleted = FALSE;

CREATE TABLE campuses (
    id              TEXT    PRIMARY KEY,
    mongo_id        TEXT,
    campus_name     TEXT,
    college_name    TEXT,
    city            TEXT,
    survey_name     TEXT,
    surveyor_name   TEXT,
    campus_map_url  TEXT,
    owner_id        TEXT,
    updated_by      TEXT,
    created_at      BIGINT,
    updated_at      BIGINT,
    extra_data      JSONB   NOT NULL DEFAULT '{}'::jsonb,
    raw_source_meta JSONB   NOT NULL DEFAULT '{}'::jsonb,
    is_deleted      BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at      BIGINT,
    deleted_by      TEXT
);

CREATE INDEX idx_campuses_owner_id
    ON campuses (owner_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_campuses_unassigned
    ON campuses (id) WHERE is_deleted = FALSE AND (owner_id IS NULL OR owner_id = '');

CREATE TABLE areas (
    id              TEXT    PRIMARY KEY,
    mongo_id        TEXT,
    campus_id       TEXT,
    name            TEXT,
    status          TEXT    DEFAULT 'not_started',
    owner_id        TEXT,
    updated_by      TEXT,
    created_at      BIGINT,
    updated_at      BIGINT,
    extra_data      JSONB   NOT NULL DEFAULT '{}'::jsonb,
    raw_source_meta JSONB   NOT NULL DEFAULT '{}'::jsonb,
    is_deleted      BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at      BIGINT,
    deleted_by      TEXT
);

CREATE INDEX idx_areas_campus_id
    ON areas (campus_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_areas_owner_id
    ON areas (owner_id) WHERE is_deleted = FALSE;

CREATE TABLE plant_master (
    id              TEXT    PRIMARY KEY,
    mongo_id        TEXT,
    common_name     TEXT,
    scientific_name TEXT,
    family          TEXT,
    genus           TEXT,
    species         TEXT,
    plant_type      TEXT,
    native_status   TEXT,
    local_names     TEXT,
    description     TEXT,
    ecology         TEXT,
    flowering       TEXT,
    fruiting        TEXT,
    uses            TEXT,
    extra_data      JSONB   NOT NULL DEFAULT '{}'::jsonb,
    raw_source_meta JSONB   NOT NULL DEFAULT '{}'::jsonb,
    is_deleted      BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at      BIGINT,
    deleted_by      TEXT
);

CREATE INDEX idx_plant_master_common_lower
    ON plant_master (LOWER(common_name)) WHERE is_deleted = FALSE;
CREATE INDEX idx_plant_master_sci_lower
    ON plant_master (LOWER(scientific_name)) WHERE is_deleted = FALSE;

CREATE TABLE observations (
    id                       TEXT             PRIMARY KEY,
    mongo_id                 TEXT,
    campus_id                TEXT,
    area_id                  TEXT,
    plant_id                 TEXT,
    plant_source             TEXT,
    plant_name_snapshot      TEXT,
    scientific_name_snapshot TEXT,
    manual_scientific_name   TEXT,
    manual_plant_type        TEXT,
    manual_notes             TEXT,
    unknown_label            TEXT,
    identification_status    TEXT,
    count                    INTEGER,
    latitude                 DOUBLE PRECISION,
    longitude                DOUBLE PRECISION,
    gps_accuracy             DOUBLE PRECISION,
    height                   TEXT,
    girth                    TEXT,
    growth_form              TEXT,
    health                   TEXT,
    native_status            TEXT,
    flower_present           BOOLEAN,
    fruit_present            BOOLEAN,
    remarks                  TEXT,
    photos                   JSONB            NOT NULL DEFAULT '[]'::jsonb,
    custom_fields            JSONB            NOT NULL DEFAULT '[]'::jsonb,
    survey_date              BIGINT,
    surveyor                 TEXT,
    owner_id                 TEXT,
    updated_by               TEXT,
    updated_at               BIGINT,
    extra_data               JSONB            NOT NULL DEFAULT '{}'::jsonb,
    raw_source_meta          JSONB            NOT NULL DEFAULT '{}'::jsonb,
    is_deleted               BOOLEAN          NOT NULL DEFAULT FALSE,
    deleted_at               BIGINT,
    deleted_by               TEXT
);

CREATE INDEX idx_observations_campus_id
    ON observations (campus_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_observations_area_id
    ON observations (area_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_observations_plant_id
    ON observations (plant_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_observations_owner_id
    ON observations (owner_id) WHERE is_deleted = FALSE;
CREATE INDEX idx_observations_survey_dt
    ON observations (campus_id, survey_date DESC) WHERE is_deleted = FALSE;

CREATE TABLE audit_logs (
    id              TEXT    PRIMARY KEY,
    mongo_id        TEXT,
    campus_id       TEXT,
    action          TEXT,
    record_id       TEXT,
    details         JSONB   NOT NULL DEFAULT '{}'::jsonb,
    at_time         BIGINT,
    surveyor        TEXT,
    owner_id        TEXT,
    updated_by      TEXT,
    extra_data      JSONB   NOT NULL DEFAULT '{}'::jsonb,
    raw_source_meta JSONB   NOT NULL DEFAULT '{}'::jsonb,
    is_deleted      BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at      BIGINT,
    deleted_by      TEXT
);

CREATE INDEX idx_audit_logs_campus_at
    ON audit_logs (campus_id, at_time DESC) WHERE is_deleted = FALSE;
CREATE INDEX idx_audit_logs_record_id
    ON audit_logs (record_id) WHERE is_deleted = FALSE;

CREATE TABLE tombstones (
    id              TEXT    PRIMARY KEY,
    mongo_id        TEXT,
    collection_name TEXT,
    owner_id        TEXT,
    deleted_by      TEXT,
    deleted_at      BIGINT,
    extra_data      JSONB   NOT NULL DEFAULT '{}'::jsonb,
    raw_source_meta JSONB   NOT NULL DEFAULT '{}'::jsonb
);

CREATE INDEX idx_tombstones_owner_id
    ON tombstones (owner_id);
CREATE INDEX idx_tombstones_collection
    ON tombstones (collection_name);
