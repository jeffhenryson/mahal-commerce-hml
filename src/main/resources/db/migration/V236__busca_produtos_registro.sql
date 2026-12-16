-- Busca de produtos unificada (PROMPT_BACKEND_BUSCA_PRODUTOS, fatia E): registro das buscas sem resultado e dos
-- cliques em resultado aproximado, para o relatório "o que procuram e não acham". Sem dado de cliente: termo com cara
-- de telefone/CPF é descartado na aplicação. Retenção de 180 dias (BuscaRetencaoJob).

CREATE TABLE search_log (
    id           BIGSERIAL     PRIMARY KEY,
    termo        VARCHAR(100)  NOT NULL,
    termo_norm   VARCHAR(100)  NOT NULL,
    tela         VARCHAR(40)   NOT NULL,
    tipo         VARCHAR(30)   NOT NULL,
    resultados   INTEGER       NOT NULL DEFAULT 0,
    sku_clicado  VARCHAR(50),
    usuario_id   BIGINT,
    created_at   TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX idx_search_log_termo_norm ON search_log (termo_norm, created_at DESC);
CREATE INDEX idx_search_log_created_at ON search_log (created_at);
