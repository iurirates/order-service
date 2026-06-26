CREATE TABLE IF NOT EXISTS order_items (
    id           UUID           NOT NULL DEFAULT gen_random_uuid() PRIMARY KEY,
    order_id     UUID           NOT NULL REFERENCES orders (id) ON DELETE CASCADE,
    product_id   VARCHAR(100)   NOT NULL,
    product_name VARCHAR(255)   NOT NULL,
    quantity     INTEGER        NOT NULL,
    unit_price   NUMERIC(15, 2) NOT NULL,
    subtotal     NUMERIC(15, 2) NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_order_items_order_id ON order_items (order_id);
