-- Segmentos salvos da base de clientes (PROMPT_BACKEND_CRM_FICHAS, fatia E). Não confundir com customers.segmento
-- (Novo, Recorrente, VIP, Em Risco, Inativo), que não muda.

CREATE TABLE customer_segment (
    id         BIGSERIAL    PRIMARY KEY,
    nome       VARCHAR(100) NOT NULL,
    descricao  VARCHAR(300),
    criterios  TEXT         NOT NULL,
    created_by VARCHAR(120) NOT NULL,
    created_at TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ  NOT NULL DEFAULT now()
);
COMMENT ON COLUMN customer_segment.criterios IS
    'JSON com os nomes e valores dos filtros de GET /crm/customers. Janela relativa fica em dias (semComprarDias).';
CREATE UNIQUE INDEX ux_customer_segment_nome ON customer_segment (LOWER(nome));

-- Público alternativo a segmento_alvo (que é o estágio). Sem cascata: segmento em uso não se apaga.
ALTER TABLE campaign_automations ADD COLUMN segmento_salvo_id BIGINT REFERENCES customer_segment(id);
ALTER TABLE campaign_automations ADD CONSTRAINT ck_campaign_automations_um_publico
    CHECK (segmento_alvo IS NULL OR segmento_salvo_id IS NULL);
CREATE INDEX ix_campaign_automations_segmento_salvo ON campaign_automations (segmento_salvo_id);

-- ROLE_GERENTE não é criado pelo sistema: só recebe se a loja tiver um com este nome (como na V231).
INSERT INTO permissions (name) VALUES ('CRM_SEGMENT_MANAGE') ON CONFLICT (name) DO NOTHING;
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r, permissions p
WHERE r.name IN ('ROLE_ADMIN', 'ROLE_DEV', 'ROLE_GERENTE')
  AND p.name = 'CRM_SEGMENT_MANAGE'
ON CONFLICT DO NOTHING;
