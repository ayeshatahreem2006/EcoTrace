-- =============================================================================
-- EcoTrace PostgreSQL Migration Verification & Reconciliation Queries
-- Read-only checks to confirm parity after archiving/migrating real MongoDB data.
-- =============================================================================

-- 1. Raw archive counts by collection
SELECT collection_name, COUNT(*) AS raw_doc_count, SUM(bson_byte_length) AS total_bson_bytes
FROM migration_raw_documents
GROUP BY collection_name
ORDER BY collection_name;

-- 2. Operational table counts (active vs soft-deleted)
SELECT 'users' AS tbl, COUNT(*) FILTER (WHERE NOT is_deleted) AS active, COUNT(*) FILTER (WHERE is_deleted) AS soft_deleted FROM users
UNION ALL SELECT 'campuses', COUNT(*) FILTER (WHERE NOT is_deleted), COUNT(*) FILTER (WHERE is_deleted) FROM campuses
UNION ALL SELECT 'areas', COUNT(*) FILTER (WHERE NOT is_deleted), COUNT(*) FILTER (WHERE is_deleted) FROM areas
UNION ALL SELECT 'plant_master', COUNT(*) FILTER (WHERE NOT is_deleted), COUNT(*) FILTER (WHERE is_deleted) FROM plant_master
UNION ALL SELECT 'observations', COUNT(*) FILTER (WHERE NOT is_deleted), COUNT(*) FILTER (WHERE is_deleted) FROM observations
UNION ALL SELECT 'audit_logs', COUNT(*) FILTER (WHERE NOT is_deleted), COUNT(*) FILTER (WHERE is_deleted) FROM audit_logs
UNION ALL SELECT 'tombstones', COUNT(*), 0 FROM tombstones;

-- 3. Per-campus aggregate stats parity
SELECT c.id,
       c.campus_name,
       c.owner_id,
       COALESCE(a.area_count, 0) AS area_count,
       COALESCE(o.obs_count, 0) AS observation_count,
       COALESCE(o.total_plants, 0) AS total_plant_count
FROM campuses c
LEFT JOIN (
    SELECT campus_id, COUNT(*) AS area_count
    FROM areas WHERE NOT is_deleted GROUP BY campus_id
) a ON a.campus_id = c.id
LEFT JOIN (
    SELECT campus_id, COUNT(*) AS obs_count,
           SUM(CASE WHEN count IS NOT NULL AND count > 0 THEN count ELSE 0 END) AS total_plants
    FROM observations WHERE NOT is_deleted GROUP BY campus_id
) o ON o.campus_id = c.id
WHERE NOT c.is_deleted
ORDER BY c.id;

-- 4. Legacy unassigned campuses (owner_id NULL or blank)
SELECT id, campus_name, college_name, surveyor_name
FROM campuses
WHERE NOT is_deleted AND (owner_id IS NULL OR owner_id = '');

-- 5. Logical orphan reference report (never deleted automatically)
SELECT 'areas.campus_id' AS ref_type, id, campus_id AS missing_ref
FROM areas a WHERE a.campus_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM campuses c WHERE c.id = a.campus_id)
UNION ALL
SELECT 'observations.campus_id', id, campus_id
FROM observations o WHERE o.campus_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM campuses c WHERE c.id = o.campus_id)
UNION ALL
SELECT 'observations.area_id', id, area_id
FROM observations o WHERE o.area_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM areas a WHERE a.id = o.area_id)
UNION ALL
SELECT 'observations.plant_id', id, plant_id
FROM observations o WHERE o.plant_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM plant_master p WHERE p.id = o.plant_id);

-- 6. Open migration issues (blockers must be 0 before cutover)
SELECT run_id, severity, collection_name, issue_type, COUNT(*) AS issue_count
FROM migration_issues
GROUP BY run_id, severity, collection_name, issue_type
ORDER BY run_id DESC, severity, collection_name;

-- 7. Latest migration audit run status
SELECT run_id, status, summary, started_at, finished_at
FROM migration_audit_runs
ORDER BY started_at DESC
LIMIT 10;
