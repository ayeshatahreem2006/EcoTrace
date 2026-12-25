-- Remove unused legacy mongo_id column from operational tables.
-- Keeps migration_raw_documents (mongo_id_key / mongo_id_ejson) and
-- migration_issues.mongo_id intact for the standalone RawBsonDocument migrator.

ALTER TABLE users        DROP COLUMN IF EXISTS mongo_id;
ALTER TABLE campuses     DROP COLUMN IF EXISTS mongo_id;
ALTER TABLE areas        DROP COLUMN IF EXISTS mongo_id;
ALTER TABLE plant_master DROP COLUMN IF EXISTS mongo_id;
ALTER TABLE observations DROP COLUMN IF EXISTS mongo_id;
ALTER TABLE audit_logs   DROP COLUMN IF EXISTS mongo_id;
ALTER TABLE tombstones   DROP COLUMN IF EXISTS mongo_id;
