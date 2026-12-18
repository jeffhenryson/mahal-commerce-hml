-- Contatos com clientes e o retorno deles (PROMPT_BACKEND_CRM_OPORTUNIDADES, fatia D).

ALTER TABLE customers ADD COLUMN aceita_mensagens BOOLEAN NOT NULL DEFAULT TRUE;
COMMENT ON COLUMN customers.aceita_mensagens IS
    'FALSE: fora dos contatos do CRM e das automações de marketing. Mensagem de pedido e cobrança continua.';

-- Uma linha por POST /crm/contatos: repetir a chave devolve a resposta guardada.
CREATE TABLE customer_contact_envio (
    chave       VARCHAR(64)  PRIMARY KEY,
    enviado_por VARCHAR(120) NOT NULL,
    criado_em   TIMESTAMPTZ  NOT NULL,
    resposta    TEXT
);

CREATE TABLE customer_contact (
    id                BIGSERIAL   PRIMARY KEY,
    customer_id       BIGINT      NOT NULL REFERENCES customers (id),
    oportunidade      VARCHAR(30),
    canal             VARCHAR(20) NOT NULL,
    enviado_por       VARCHAR(120),
    enviado_em        TIMESTAMPTZ NOT NULL,
    retorno_ate       TIMESTAMPTZ NOT NULL,
    desfeito_em       TIMESTAMPTZ,
    voltou_em         TIMESTAMPTZ,
    pedido_retorno_id BIGINT      REFERENCES sales_order (id),
    valor_retorno     NUMERIC(14, 2),
    CONSTRAINT ck_customer_contact_canal
        CHECK (canal IN ('WHATSAPP_LINK', 'WHATSAPP_API', 'COPIADO', 'AUTOMACAO')),
    CONSTRAINT ck_customer_contact_origem
        CHECK (canal = 'AUTOMACAO' OR (oportunidade IS NOT NULL AND enviado_por IS NOT NULL)),
    CONSTRAINT ck_customer_contact_retorno CHECK ((voltou_em IS NULL) = (valor_retorno IS NULL))
);
COMMENT ON COLUMN customer_contact.retorno_ate IS
    'Prazo do retorno, fixado no envio: mudar crm.oportunidades.retorno-dias não reescreve o passado.';
CREATE INDEX ix_customer_contact_cliente ON customer_contact (customer_id, enviado_em);
CREATE INDEX ix_customer_contact_enviado ON customer_contact (enviado_em) WHERE desfeito_em IS NULL;

-- ROLE_GERENTE não é criado pelo sistema: só recebe se a loja tiver um com este nome (como na V231).
INSERT INTO permissions (name) VALUES ('CRM_CONTACT_SEND') ON CONFLICT (name) DO NOTHING;
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r, permissions p
WHERE r.name IN ('ROLE_ADMIN', 'ROLE_DEV', 'ROLE_GERENTE')
  AND p.name = 'CRM_CONTACT_SEND'
ON CONFLICT DO NOTHING;
