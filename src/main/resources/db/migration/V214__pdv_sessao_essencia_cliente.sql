-- PDV-F064 — sessão "Essência do cliente": o cliente traz o pacote de essência que comprou numa compra
-- anterior. A sessão sai com desconto sobre a faixa, não gasta lata nem estoque, e conta um uso do pacote.

-- 1. Desconto da modalidade e validade do pacote (NULL = sem validade).
ALTER TABLE session_settings
    ADD COLUMN essencia_cliente_desconto      NUMERIC(10,2) NOT NULL DEFAULT 5.00,
    ADD COLUMN essencia_cliente_validade_dias INTEGER;
ALTER TABLE session_settings ADD CONSTRAINT ck_session_settings_essencia_cliente_desconto
    CHECK (essencia_cliente_desconto >= 0);
ALTER TABLE session_settings ADD CONSTRAINT ck_session_settings_essencia_cliente_validade
    CHECK (essencia_cliente_validade_dias IS NULL OR essencia_cliente_validade_dias > 0);

-- 2. Cada sessão lançada com o pacote do cliente é um uso dele. O uso também é o vínculo da linha de
--    sessão com o item do pedido: comanda_item_id sem FK, porque a linha removida da mesa sai da tabela
--    e o uso fica, estornado. customer_id é o dono do pedido: NULL quando a compra foi anônima (quem tem
--    o cupom tem a essência).
CREATE TABLE essence_package_usage (
    id              BIGSERIAL    PRIMARY KEY,
    customer_id     BIGINT       REFERENCES customers (id),
    order_id        BIGINT       NOT NULL REFERENCES sales_order (id),
    order_item_id   BIGINT       NOT NULL REFERENCES order_item (id),
    comanda_item_id BIGINT       NOT NULL,
    table_label     VARCHAR(100),
    used_at         TIMESTAMPTZ  NOT NULL,
    operator_id     BIGINT,
    reversed_at     TIMESTAMPTZ
);

CREATE INDEX ix_essence_package_usage_item ON essence_package_usage (order_item_id, reversed_at);
CREATE INDEX ix_essence_package_usage_customer ON essence_package_usage (customer_id);
CREATE INDEX ix_essence_package_usage_comanda_item ON essence_package_usage (comanda_item_id);

-- 3. A modalidade nova na linha de sessão.
ALTER TABLE comanda_item DROP CONSTRAINT ck_comanda_item_session_modality;
ALTER TABLE comanda_item ADD CONSTRAINT ck_comanda_item_session_modality
    CHECK (session_modality IS NULL
        OR (session_modality IN ('PADRAO','COMPRA_ESSENCIA','ITENS_PESSOAIS','PROMO_ESSENCIA','ESSENCIA_CLIENTE')
            AND mode = 'SESSAO'));
