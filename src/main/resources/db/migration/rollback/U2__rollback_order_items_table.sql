DROP INDEX IF EXISTS idx_order_items_order_id;
DROP TABLE IF EXISTS order_items;

DELETE FROM flyway_schema_history WHERE version = '2';
