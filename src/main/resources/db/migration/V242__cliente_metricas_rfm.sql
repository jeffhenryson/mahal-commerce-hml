-- RFM e ritmo de compra por cliente (PROMPT_BACKEND_CRM_OPORTUNIDADES, fatia A). Não confundir com
-- customers.segmento (Novo, Recorrente, VIP, Em Risco, Inativo), que não muda.
-- As linhas são preenchidas pela aplicação: na subida, se ainda não houver cortes, e todo dia às 03:00.

CREATE TABLE customer_metrics (
    customer_id            BIGINT        PRIMARY KEY REFERENCES customers (id),
    primeira_compra_em     TIMESTAMPTZ,
    primeiro_pedido_valor  NUMERIC(14,2),
    ultima_compra_em       TIMESTAMPTZ,
    pedidos_12m            INTEGER       NOT NULL DEFAULT 0,
    gasto_12m              NUMERIC(14,2) NOT NULL DEFAULT 0,
    gasto_90d              NUMERIC(14,2) NOT NULL DEFAULT 0,
    ticket_medio           NUMERIC(14,2) NOT NULL DEFAULT 0,
    intervalo_mediano_dias INTEGER,
    proxima_compra_esperada DATE,
    nota_r                 INTEGER,
    nota_f                 INTEGER,
    nota_m                 INTEGER,
    segmento_rfm           VARCHAR(20)   NOT NULL,
    segmento_desde         DATE          NOT NULL,
    updated_at             TIMESTAMPTZ   NOT NULL,
    CONSTRAINT ck_customer_metrics_notas CHECK (
        nota_r BETWEEN 1 AND 5 AND nota_f BETWEEN 1 AND 5 AND nota_m BETWEEN 1 AND 5),
    CONSTRAINT ck_customer_metrics_segmento CHECK (segmento_rfm IN ('SEM_COMPRAS', 'PERDIDOS', 'NOVOS', 'CAMPEOES',
        'FIEIS', 'PROMISSORES', 'PRECISAM_ATENCAO', 'EM_RISCO', 'HIBERNANDO'))
);
COMMENT ON TABLE customer_metrics IS
    'Derivada dos pedidos pagos; pode ser refeita a qualquer hora. Cliente sem linha conta como SEM_COMPRAS.';
CREATE INDEX ix_customer_metrics_segmento ON customer_metrics (segmento_rfm);

CREATE TABLE customer_segment_history (
    id          BIGSERIAL   PRIMARY KEY,
    -- Aponta para as métricas, não para customers: gravar o histórico travaria a linha do cliente na ordem contrária à
    -- da exclusão e da mescla, que travam o cliente primeiro (deadlock).
    customer_id BIGINT      NOT NULL REFERENCES customer_metrics (customer_id),
    mes         VARCHAR(7)  NOT NULL,
    segmento    VARCHAR(20) NOT NULL,
    CONSTRAINT ux_customer_segment_history UNIQUE (customer_id, mes)
);
COMMENT ON COLUMN customer_segment_history.mes IS
    'yyyy-MM na loja. Segmento do fim do mês; no mês corrente, o atual.';

-- Uma linha só: os cortes (percentis 20/40/60/80) da última rodada do job. Nulos com a base ativa vazia.
CREATE TABLE customer_rfm_cortes (
    id                INTEGER       PRIMARY KEY CHECK (id = 1),
    r1 NUMERIC(14,2), r2 NUMERIC(14,2), r3 NUMERIC(14,2), r4 NUMERIC(14,2),
    f1 NUMERIC(14,2), f2 NUMERIC(14,2), f3 NUMERIC(14,2), f4 NUMERIC(14,2),
    m1 NUMERIC(14,2), m2 NUMERIC(14,2), m3 NUMERIC(14,2), m4 NUMERIC(14,2),
    ticket_medio_loja NUMERIC(14,2) NOT NULL,
    calculado_em      TIMESTAMPTZ   NOT NULL
);
COMMENT ON COLUMN customer_rfm_cortes.r1 IS 'Dias desde a última compra.';
