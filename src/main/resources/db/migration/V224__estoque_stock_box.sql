-- Caixas (PROMPT_BACKEND_CAIXAS_CONTAGEM §1.2). Subdivisão ADITIVA do saldo, como stock_lot (V74):
-- stock_balance.quantity continua sendo o total e não muda de significado. Para cada (sku, depósito):
--   saldo = soltas + Σ remaining_units (ABERTA) + Σ initial_units (FECHADA)
-- As soltas NÃO são guardadas: saem da conta. Assim um movimento que não conhece caixas (devolução,
-- transferência, ajuste antigo) não quebra a soma. A escrita em caixa acontece na mesma transação de
-- EstoqueService.adjustStock, protegida pelo @Version de stock_balance.
--
-- code: 'CX-' + id com pelo menos 4 dígitos, gravado logo depois do INSERT, na mesma transação. O id do bigserial
-- nunca volta, então o código é único por loja e nunca é reutilizado (o papel da stock_box_code_seq do prompt).
CREATE TABLE stock_box (
    id               BIGSERIAL PRIMARY KEY,
    sku              VARCHAR(50) NOT NULL,
    warehouse_id     BIGINT NOT NULL REFERENCES warehouse (id),
    code             VARCHAR(20),
    initial_units    INT NOT NULL,
    remaining_units  INT NOT NULL,
    status           VARCHAR(10) NOT NULL,
    entry_movement_id BIGINT,
    goods_receipt_id BIGINT,
    stock_count_id   BIGINT,
    received_at      TIMESTAMPTZ NOT NULL,
    opened_at        TIMESTAMPTZ,
    opened_by        VARCHAR(80),
    open_reason      VARCHAR(10),
    open_order_id    BIGINT,
    open_movement_id BIGINT,                 -- a SAIDA que abriu: o pedido do PDV chega por ela (numerado depois)
    emptied_at       TIMESTAMPTZ,
    lost_at          TIMESTAMPTZ,
    lost_count_id    BIGINT,
    close_reason     VARCHAR(30),
    version          BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT ck_stock_box_status CHECK (status IN ('FECHADA', 'ABERTA', 'VAZIA', 'PERDIDA')),
    CONSTRAINT ck_stock_box_open_reason CHECK (open_reason IS NULL OR open_reason IN ('VENDA', 'MANUAL', 'CONTAGEM')),
    CONSTRAINT ck_stock_box_units CHECK (initial_units > 0 AND remaining_units >= 0
                                         AND remaining_units <= initial_units),
    CONSTRAINT ck_stock_box_fechada_cheia CHECK (status <> 'FECHADA' OR remaining_units = initial_units),
    CONSTRAINT ck_stock_box_vazia_zerada CHECK (status <> 'VAZIA' OR remaining_units = 0)
);

CREATE UNIQUE INDEX ux_stock_box_code ON stock_box (code);
CREATE INDEX ix_stock_box_sku_wh_status ON stock_box (sku, warehouse_id, status, received_at);
CREATE INDEX ix_stock_box_open_order ON stock_box (open_order_id) WHERE open_order_id IS NOT NULL;
CREATE INDEX ix_stock_box_open_movement ON stock_box (open_movement_id) WHERE open_movement_id IS NOT NULL;
CREATE INDEX ix_stock_box_goods_receipt ON stock_box (goods_receipt_id) WHERE goods_receipt_id IS NOT NULL;
CREATE INDEX ix_stock_box_entry_movement ON stock_box (entry_movement_id) WHERE entry_movement_id IS NOT NULL;

-- Alerta "caixa aberta parada" (§1.7): sem venda do SKU há mais destes dias. Editável em /estoque/config (boxIdleDays).
ALTER TABLE estoque_config ADD COLUMN caixa_parada_dias INT NOT NULL DEFAULT 7;
ALTER TABLE estoque_config ADD CONSTRAINT ck_estoque_config_caixa_parada CHECK (caixa_parada_dias >= 1);
