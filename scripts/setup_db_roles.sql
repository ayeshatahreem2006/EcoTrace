-- =============================================================================
-- EcoTrace PostgreSQL Role Separation Script
-- Run once as a PostgreSQL superuser after Flyway applies V1__init_schema.sql.
-- Replace placeholder passwords via secure secret management before running.
-- =============================================================================

-- 1. Application runtime role (zero write access to immutable raw archive)
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'ecotrace_app') THEN
        CREATE ROLE ecotrace_app LOGIN PASSWORD 'REPLACE_WITH_APP_PASSWORD';
    END IF;
END
$$;

GRANT USAGE ON SCHEMA public TO ecotrace_app;
GRANT SELECT, INSERT, UPDATE ON
    users, campuses, areas, plant_master, observations, audit_logs, tombstones
    TO ecotrace_app;
-- No DELETE / TRUNCATE granted to app role (app uses soft deletes only).
-- Explicitly revoke all write/read privileges on raw archive from app role.
REVOKE ALL ON migration_raw_documents, migration_audit_runs, migration_issues FROM ecotrace_app;

-- 2. One-time migration role (append-only on raw archive; never UPDATE/DELETE)
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'ecotrace_migrator') THEN
        CREATE ROLE ecotrace_migrator LOGIN PASSWORD 'REPLACE_WITH_MIGRATOR_PASSWORD';
    END IF;
END
$$;

GRANT USAGE ON SCHEMA public TO ecotrace_migrator;
GRANT SELECT, INSERT ON migration_raw_documents, migration_audit_runs, migration_issues TO ecotrace_migrator;
GRANT USAGE, SELECT ON SEQUENCE migration_issues_issue_id_seq TO ecotrace_migrator;
GRANT UPDATE (finished_at, status, summary) ON migration_audit_runs TO ecotrace_migrator;
GRANT SELECT, INSERT ON
    users, campuses, areas, plant_master, observations, audit_logs, tombstones
    TO ecotrace_migrator;
