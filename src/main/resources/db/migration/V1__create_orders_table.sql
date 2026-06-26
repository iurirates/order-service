CREATE TABLE IF NOT EXISTS orders (
    id                UUID         NOT NULL DEFAULT gen_random_uuid() PRIMARY KEY,
    external_order_id VARCHAR(100) NOT NULL UNIQUE,
    status            VARCHAR(20)  NOT NULL DEFAULT 'RECEIVED',
    total_value       NUMERIC(15, 2),
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_orders_external_id ON orders (external_order_id);
CREATE INDEX IF NOT EXISTS idx_orders_status      ON orders (status);
CREATE INDEX IF NOT EXISTS idx_orders_created_at  ON orders (created_at);
