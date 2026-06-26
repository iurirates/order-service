DROP INDEX IF EXISTS idx_orders_created_at;
DROP INDEX IF EXISTS idx_orders_status;
DROP INDEX IF EXISTS idx_orders_external_id;
DROP TABLE IF EXISTS orders;

DELETE FROM flyway_schema_history WHERE version = '1';
