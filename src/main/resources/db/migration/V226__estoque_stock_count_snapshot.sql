-- Foto do estoque no início da contagem cega (§2.1), tirada no POST na mesma transação, um por SKU do escopo.
-- Base do "esperado" da revisão (fatia C) e do valor em R$ das diferenças (custo e preço daquele momento).
CREATE TABLE stock_count_snapshot (
    id             BIGSERIAL PRIMARY KEY,
    count_id       BIGINT NOT NULL REFERENCES stock_count (id) ON DELETE CASCADE,
    sku            VARCHAR(50) NOT NULL,
    quantity       NUMERIC(14,3) NOT NULL,
    closed_boxes   INT,
    closed_units   INT,
    open_units     INT,
    loose_units    NUMERIC(14,3),
    packaging      TEXT,                      -- cigarro por modelo (fatia C)
    unit_cost      NUMERIC(14,2),
    sale_price     NUMERIC(14,2),
    category_id    BIGINT,
    brand_id       BIGINT,
    sort_key       VARCHAR(400),
    CONSTRAINT uk_stock_count_snapshot_sku UNIQUE (count_id, sku)
);
