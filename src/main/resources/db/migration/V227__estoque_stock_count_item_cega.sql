-- Itens da contagem cega (§2.1): criados pendentes no POST (counted_* nulos), um por SKU; a fila é esta tabela.
-- expected_*_at_count são gravados no PUT e nunca saem para quem conta.
ALTER TABLE stock_count_item ALTER COLUMN counted_quantity DROP NOT NULL;

ALTER TABLE stock_count_item ADD COLUMN kind VARCHAR(10) NOT NULL DEFAULT 'UNIDADES';
ALTER TABLE stock_count_item ADD COLUMN category_id BIGINT;
ALTER TABLE stock_count_item ADD COLUMN sort_key VARCHAR(400);
ALTER TABLE stock_count_item ADD COLUMN counted_closed_boxes INT;
ALTER TABLE stock_count_item ADD COLUMN counted_loose NUMERIC(14,3);
ALTER TABLE stock_count_item ADD COLUMN counted_packaging TEXT;
ALTER TABLE stock_count_item ADD COLUMN counted_at TIMESTAMPTZ;
ALTER TABLE stock_count_item ADD COLUMN counted_by VARCHAR(80);
ALTER TABLE stock_count_item ADD COLUMN recounted BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE stock_count_item ADD COLUMN first_attempt NUMERIC(14,3);
ALTER TABLE stock_count_item ADD COLUMN scanned_box_codes TEXT;
ALTER TABLE stock_count_item ADD COLUMN expected_at_count NUMERIC(14,3);
ALTER TABLE stock_count_item ADD COLUMN expected_closed_at_count INT;
ALTER TABLE stock_count_item ADD COLUMN expected_loose_at_count NUMERIC(14,3);
ALTER TABLE stock_count_item ADD COLUMN skipped BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE stock_count_item ADD COLUMN not_found BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE stock_count_item ADD COLUMN assigned_to VARCHAR(80);
-- Revisão e aprovação (fatia C).
ALTER TABLE stock_count_item ADD COLUMN reason VARCHAR(30);
ALTER TABLE stock_count_item ADD COLUMN reason_text VARCHAR(500);
ALTER TABLE stock_count_item ADD COLUMN decision VARCHAR(12);
ALTER TABLE stock_count_item ADD COLUMN decided_by VARCHAR(80);
ALTER TABLE stock_count_item ADD COLUMN decided_at TIMESTAMPTZ;
ALTER TABLE stock_count_item ADD COLUMN recount_requested_for VARCHAR(80);

ALTER TABLE stock_count_item ADD CONSTRAINT ck_stock_count_item_kind
    CHECK (kind IN ('UNIDADES', 'CAIXAS', 'CIGARRO'));
ALTER TABLE stock_count_item ADD CONSTRAINT ck_stock_count_item_decision
    CHECK (decision IS NULL OR decision IN ('APROVADO', 'IGNORADO', 'RECONTAGEM'));
