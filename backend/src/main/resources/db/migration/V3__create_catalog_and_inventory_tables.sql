-- Product catalog, warehouses, and inventory. Schema only this phase.

CREATE TABLE product_categories (
    id                  UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    name                VARCHAR(150) NOT NULL UNIQUE,
    parent_category_id  UUID REFERENCES product_categories(id),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by          UUID REFERENCES users(id),
    updated_by          UUID REFERENCES users(id)
);

CREATE TABLE products (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    sku               VARCHAR(100) NOT NULL UNIQUE,
    barcode           VARCHAR(100) UNIQUE,
    name              VARCHAR(200) NOT NULL,
    description       VARCHAR(1000),
    category_id       UUID REFERENCES product_categories(id),
    uom               VARCHAR(30) NOT NULL DEFAULT 'EACH',
    purchase_price    NUMERIC(19,4) NOT NULL DEFAULT 0,
    sale_price        NUMERIC(19,4) NOT NULL DEFAULT 0,
    tax_rate_percent  NUMERIC(5,2) NOT NULL DEFAULT 0,
    min_stock_level   NUMERIC(19,4) NOT NULL DEFAULT 0,
    status            VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
                          CHECK (status IN ('ACTIVE', 'DISCONTINUED')),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by        UUID REFERENCES users(id),
    updated_by        UUID REFERENCES users(id),
    version           BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX idx_products_category_id ON products(category_id);
CREATE INDEX idx_products_status ON products(status);

CREATE TABLE warehouses (
    id          UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    code        VARCHAR(30) NOT NULL UNIQUE,
    name        VARCHAR(150) NOT NULL,
    address     VARCHAR(500),
    is_default  BOOLEAN NOT NULL DEFAULT false,
    status      VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'
                    CHECK (status IN ('ACTIVE', 'INACTIVE')),
    created_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by  UUID REFERENCES users(id),
    updated_by  UUID REFERENCES users(id)
);

CREATE TABLE inventory (
    id                UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    product_id        UUID NOT NULL REFERENCES products(id),
    warehouse_id      UUID NOT NULL REFERENCES warehouses(id),
    quantity_on_hand  NUMERIC(19,4) NOT NULL DEFAULT 0,
    reserved_quantity NUMERIC(19,4) NOT NULL DEFAULT 0,
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by        UUID REFERENCES users(id),
    updated_by        UUID REFERENCES users(id),
    version           BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_inventory_product_warehouse UNIQUE (product_id, warehouse_id)
);

CREATE INDEX idx_inventory_product_id ON inventory(product_id);
CREATE INDEX idx_inventory_warehouse_id ON inventory(warehouse_id);

-- Append-only stock ledger; no optimistic-lock version column (never updated in place).
CREATE TABLE stock_movements (
    id             UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    product_id     UUID NOT NULL REFERENCES products(id),
    warehouse_id   UUID NOT NULL REFERENCES warehouses(id),
    movement_type  VARCHAR(30) NOT NULL
                       CHECK (movement_type IN ('SALE', 'RETURN', 'ADJUSTMENT',
                                                 'TRANSFER_IN', 'TRANSFER_OUT', 'OPENING')),
    quantity       NUMERIC(19,4) NOT NULL,
    reference_type VARCHAR(50),
    reference_id   UUID,
    occurred_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    notes          VARCHAR(500),
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_by     UUID REFERENCES users(id)
);

CREATE INDEX idx_stock_movements_product_warehouse ON stock_movements(product_id, warehouse_id);
CREATE INDEX idx_stock_movements_reference_id ON stock_movements(reference_id);
CREATE INDEX idx_stock_movements_occurred_at ON stock_movements(occurred_at);
