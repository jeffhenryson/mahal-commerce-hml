-- Ficha rápida do produto (PROMPT_BACKEND_CRM_FICHAS §D4): de que caixa saiu cada unidade de uma SAIDA.
-- Só SKU controlado por caixas (V223), gravado na transação da saída. A soma de units é a quantidade do movimento;
-- box_id nulo = avulsa. Sem backfill: a divisão das saídas antigas não foi guardada e não há como reconstruir.
CREATE TABLE stock_movement_box (
    id          BIGSERIAL     PRIMARY KEY,
    movement_id BIGINT        NOT NULL REFERENCES stock_movement (id),
    box_id      BIGINT        REFERENCES stock_box (id),
    units       NUMERIC(14,3) NOT NULL CHECK (units > 0)
);

CREATE INDEX ix_stock_movement_box_movement ON stock_movement_box (movement_id);
