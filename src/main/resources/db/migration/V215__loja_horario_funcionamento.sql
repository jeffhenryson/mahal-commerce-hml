-- Horário de funcionamento da loja física (Dashboard/Indicadores UX). Dia fechado não é "dia sem venda":
-- não gera alerta de "vendeu R$ 0,00", não entra na média da projeção do mês nem na média por hora.
-- O app de pedidos segue com o próprio horário (central_pedidos_config.horarios): são coisas diferentes.

-- Semana padrão: uma linha por dia (1 = segunda … 7 = domingo, ISO). Sem linha = aberto (não configurado).
-- Fechamento depois da meia-noite (14:00–02:00) vale: o dia é o da abertura.
CREATE TABLE store_opening_hours (
    dia_semana  SMALLINT    PRIMARY KEY,
    aberto      BOOLEAN     NOT NULL,
    abre        TIME,
    fecha       TIME,
    updated_by  VARCHAR(80) NOT NULL,
    updated_at  TIMESTAMP   NOT NULL,
    CONSTRAINT ck_store_opening_hours_dia CHECK (dia_semana BETWEEN 1 AND 7),
    CONSTRAINT ck_store_opening_hours_horas CHECK (NOT aberto OR (abre IS NOT NULL AND fecha IS NOT NULL))
);

-- Dias fechados avulsos: feriado, reforma, folga. Valem por cima da semana padrão.
CREATE TABLE store_closed_day (
    dia         DATE         PRIMARY KEY,
    motivo      VARCHAR(120),
    created_by  VARCHAR(80)  NOT NULL,
    created_at  TIMESTAMP    NOT NULL
);

-- Leitura: ORDER_READ (os Indicadores precisam). Escrita: permissão própria, no admin e no dev.
INSERT INTO permissions (name) VALUES ('STORE_HOURS_MANAGE') ON CONFLICT (name) DO NOTHING;
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id FROM roles r, permissions p
WHERE r.name IN ('ROLE_ADMIN', 'ROLE_DEV') AND p.name = 'STORE_HOURS_MANAGE'
ON CONFLICT DO NOTHING;
