-- Dia comercial (Indicadores UX): a loja fecha depois da meia-noite (até ~2h), então a venda da madrugada
-- é da noite anterior. Antes, quarta aparecia com pico à 0h — era a noite de terça. Com a virada às 06:00,
-- tudo entre 00:00 e 05:59 conta no dia anterior: série diária, mapa de calor, hoje por hora e progresso da meta.
-- Uma linha só (id = 1), como session_settings (V128). Escrita: STORE_HOURS_MANAGE (V215).
CREATE TABLE store_day_settings (
    id          SMALLINT    PRIMARY KEY,
    virada_dia  TIME        NOT NULL,
    updated_by  VARCHAR(80),
    updated_at  TIMESTAMP,
    CONSTRAINT ck_store_day_settings_unica CHECK (id = 1)
);

INSERT INTO store_day_settings (id, virada_dia) VALUES (1, '06:00');
