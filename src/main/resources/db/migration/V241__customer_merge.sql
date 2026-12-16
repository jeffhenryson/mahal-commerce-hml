-- Mesclar clientes (PROMPT_BACKEND_CRM_FICHAS, fatia F). A origem fica anonimizada (V206) e aponta para quem ficou.

ALTER TABLE customers ADD COLUMN merged_into_id BIGINT REFERENCES customers (id);
ALTER TABLE customers ADD CONSTRAINT ck_customers_merged
    CHECK (merged_into_id IS NULL OR (anonymized_at IS NOT NULL AND merged_into_id <> id));
CREATE INDEX ix_customers_merged_into ON customers (merged_into_id) WHERE merged_into_id IS NOT NULL;
COMMENT ON COLUMN customers.merged_into_id IS
    'Cliente que absorveu este cadastro. Sempre o atual: se ele também for mesclado, é reapontado.';

CREATE TABLE customer_merge (
    id         BIGSERIAL    PRIMARY KEY,
    origem_id  BIGINT       NOT NULL REFERENCES customers (id),
    destino_id BIGINT       NOT NULL REFERENCES customers (id),
    motivo     VARCHAR(300) NOT NULL,
    movidos    TEXT         NOT NULL,
    merged_by  VARCHAR(120) NOT NULL,
    merged_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
COMMENT ON COLUMN customer_merge.movidos IS 'JSON: tabela -> ids que trocaram de dono (ou saíram, no limite e no carrinho).';
CREATE INDEX ix_customer_merge_destino ON customer_merge (destino_id);
CREATE INDEX ix_customer_merge_origem ON customer_merge (origem_id);

INSERT INTO permissions (name) VALUES ('CRM_CUSTOMER_MERGE') ON CONFLICT (name) DO NOTHING;
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r, permissions p
WHERE r.name IN ('ROLE_ADMIN', 'ROLE_DEV') AND p.name = 'CRM_CUSTOMER_MERGE'
ON CONFLICT DO NOTHING;
