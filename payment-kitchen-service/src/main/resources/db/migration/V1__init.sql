-- ============================================================
-- Payment-Kitchen Service schema (V1)
-- ============================================================

CREATE TABLE transactions (
    id              UUID PRIMARY KEY,
    booking_id      UUID,
    order_id        UUID,
    amount          BIGINT      NOT NULL,
    method          VARCHAR(20) NOT NULL,
    status          VARCHAR(20) NOT NULL,
    idempotency_key VARCHAR(128) UNIQUE,
    gateway_ref     VARCHAR(120),
    pay_url         TEXT,
    created_at      TIMESTAMPTZ NOT NULL,
    updated_at      TIMESTAMPTZ NOT NULL
);

CREATE INDEX idx_transactions_status ON transactions (status);
CREATE INDEX idx_transactions_gateway_ref ON transactions (gateway_ref);

CREATE TABLE invoices (
    id             UUID PRIMARY KEY,
    transaction_id UUID        NOT NULL REFERENCES transactions (id),
    customer_phone VARCHAR(30),
    items_json     TEXT,
    total          BIGINT      NOT NULL,
    tax            BIGINT      NOT NULL DEFAULT 0,
    discount       BIGINT      NOT NULL DEFAULT 0,
    status         VARCHAR(20) NOT NULL
);

CREATE INDEX idx_invoices_transaction ON invoices (transaction_id);

CREATE TABLE kitchen_orders (
    id           UUID PRIMARY KEY,
    order_id     UUID        NOT NULL,
    table_id     BIGINT,
    kitchen_id   VARCHAR(60) NOT NULL,
    status       VARCHAR(20) NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL,
    started_at   TIMESTAMPTZ,
    completed_at TIMESTAMPTZ
);

CREATE INDEX idx_kitchen_orders_order ON kitchen_orders (order_id);
CREATE INDEX idx_kitchen_orders_kitchen_status ON kitchen_orders (kitchen_id, status);

CREATE TABLE kitchen_order_items (
    id               UUID PRIMARY KEY,
    kitchen_order_id UUID         NOT NULL REFERENCES kitchen_orders (id) ON DELETE CASCADE,
    dish_id          VARCHAR(64)  NOT NULL,
    dish_name        VARCHAR(200) NOT NULL,
    quantity         INT          NOT NULL,
    status           VARCHAR(20)  NOT NULL DEFAULT 'NEW',
    note             VARCHAR(255)
);

CREATE INDEX idx_kitchen_order_items_ko ON kitchen_order_items (kitchen_order_id);
