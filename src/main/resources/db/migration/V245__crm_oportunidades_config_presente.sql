-- Configuração das oportunidades e presente de aniversário (PROMPT_BACKEND_CRM_OPORTUNIDADES, fatia E).
-- Os limites e o presente ficam em system_config (crm.oportunidades.*); sem a chave, vale o padrão do código.

-- Só os textos que a loja salvou.
CREATE TABLE crm_oportunidade_modelo (
    oportunidade    VARCHAR(30)   PRIMARY KEY,
    texto           VARCHAR(1000) NOT NULL,
    template_meta   VARCHAR(512),
    template_idioma VARCHAR(10)   NOT NULL DEFAULT 'pt_BR',
    atualizado_por  VARCHAR(120)  NOT NULL,
    atualizado_em   TIMESTAMPTZ   NOT NULL
);

-- O presente é um ganho sem pedido, e o estorno e a expiração dele também. COALESCE: com reason nulo a comparação daria
-- NULL, e um CHECK aceita NULL.
ALTER TABLE cashback_entry ALTER COLUMN order_id DROP NOT NULL;
ALTER TABLE cashback_entry ADD CONSTRAINT ck_cashback_entry_order
    CHECK (order_id IS NOT NULL
        OR (type = 'EARNED' AND COALESCE(reason, '') = 'BIRTHDAY_GIFT')
        OR type IN ('REVERSED', 'EXPIRED'));

CREATE TABLE customer_birthday_gift (
    id          BIGSERIAL   PRIMARY KEY,
    customer_id BIGINT      NOT NULL REFERENCES customers (id),
    ano         INTEGER     NOT NULL,
    entry_id    BIGINT      NOT NULL REFERENCES cashback_entry (id),
    criado_em   TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_customer_birthday_gift_ano UNIQUE (customer_id, ano)
);
COMMENT ON COLUMN customer_birthday_gift.ano IS
    'Ano do aniversário, não o do envio: mensagem de 28/12 para quem faz em 02/01 conta para o ano seguinte.';

ALTER TABLE customer_contact ADD COLUMN presente_entry_id BIGINT REFERENCES cashback_entry (id);

-- ROLE_GERENTE não é criado pelo sistema: só recebe se a loja tiver um com este nome (como na V231).
INSERT INTO permissions (name) VALUES ('CRM_OPORTUNIDADES_MANAGE') ON CONFLICT (name) DO NOTHING;
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r, permissions p
WHERE r.name IN ('ROLE_ADMIN', 'ROLE_DEV', 'ROLE_GERENTE')
  AND p.name = 'CRM_OPORTUNIDADES_MANAGE'
ON CONFLICT DO NOTHING;
