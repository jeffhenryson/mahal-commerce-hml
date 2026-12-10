-- Clientes "de olho" (PROMPT_BACKEND_CLIENTE_ATENCAO): marcação interna de quem exige atenção (furto, calote,
-- fraude, agressão). A descrição e as ocorrências são só de quem gerencia; o operador vê nível e orientação.
-- Nada daqui sai em rota do cliente.

CREATE TABLE cliente_atencao (
    id             BIGSERIAL    PRIMARY KEY,
    customer_id    BIGINT       NOT NULL REFERENCES customers(id),
    nivel          VARCHAR(20)  NOT NULL,
    motivo         VARCHAR(30)  NOT NULL,
    descricao      TEXT         NOT NULL,
    orientacao     VARCHAR(280),
    revisar_em     DATE,
    marcado_por    VARCHAR(120) NOT NULL,
    marcado_em     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    removido_em    TIMESTAMPTZ,
    removido_por   VARCHAR(120),
    motivo_remocao TEXT,
    CONSTRAINT ck_cliente_atencao_nivel CHECK (nivel IN ('OBSERVAR', 'SUSPEITO', 'CONFIRMADO')),
    CONSTRAINT ck_cliente_atencao_motivo CHECK (
        motivo IN ('FURTO', 'CALOTE', 'FRAUDE_PAGAMENTO', 'AGRESSAO', 'OUTRO'))
);
COMMENT ON COLUMN cliente_atencao.removido_em IS 'Nulo = marcação ativa.';

-- No máximo uma ativa por cliente.
CREATE UNIQUE INDEX ux_cliente_atencao_ativa ON cliente_atencao (customer_id) WHERE removido_em IS NULL;
CREATE INDEX ix_cliente_atencao_customer ON cliente_atencao (customer_id);
CREATE INDEX ix_cliente_atencao_revisar ON cliente_atencao (revisar_em) WHERE removido_em IS NULL;

CREATE TABLE cliente_ocorrencia (
    id             BIGSERIAL    PRIMARY KEY,
    customer_id    BIGINT       NOT NULL REFERENCES customers(id),
    atencao_id     BIGINT       REFERENCES cliente_atencao(id),
    ocorrido_em    TIMESTAMP    NOT NULL,
    descricao      TEXT         NOT NULL,
    produtos       VARCHAR(500),
    valor_estimado NUMERIC(12, 2),
    order_id       BIGINT       REFERENCES sales_order(id),
    registrado_por VARCHAR(120) NOT NULL,
    registrado_em  TIMESTAMPTZ  NOT NULL DEFAULT now()
);
COMMENT ON COLUMN cliente_ocorrencia.ocorrido_em IS 'Hora local da loja, como o operador digitou.';
CREATE INDEX ix_cliente_ocorrencia_customer ON cliente_ocorrencia (customer_id, ocorrido_em DESC);

INSERT INTO system_config (config_key, config_value, updated_at, updated_by) VALUES
    ('crm.atencao.bloquear-fiado-confirmado', 'true', CURRENT_TIMESTAMP, 'system'),
    ('crm.atencao.excluir-de-campanhas', 'true', CURRENT_TIMESTAMP, 'system')
ON CONFLICT (config_key) DO NOTHING;

-- Não existe ROLE_GERENTE criado pelo sistema: se a loja criou um com este nome, ele recebe aqui; com outro
-- nome, a concessão é pela tela de perfis.
INSERT INTO permissions (name) VALUES ('CRM_CUSTOMER_ATENCAO_READ'), ('CRM_CUSTOMER_ATENCAO_MANAGE')
ON CONFLICT (name) DO NOTHING;
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r, permissions p
WHERE r.name IN ('ROLE_ADMIN', 'ROLE_DEV', 'ROLE_GERENTE')
  AND p.name IN ('CRM_CUSTOMER_ATENCAO_READ', 'CRM_CUSTOMER_ATENCAO_MANAGE')
ON CONFLICT DO NOTHING;
