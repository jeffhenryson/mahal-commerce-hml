-- Produtos em teste (PROMPT_BACKEND_PRODUTOS_EM_TESTE): "Produto teste" (product.test_product, V219) passa a ser
-- produto em AVALIAÇÃO DE COMPRA — a loja compra pouco para ver se vende. As vendas dele são reais: a exclusão
-- dos indicadores da V219 foi retirada das consultas (era calculada na consulta, então não há dado a desfazer).
-- O teste mede quanto tempo o lote leva para vender (FIFO sobre stock_movement) e sugere um veredito.

CREATE TABLE produto_teste (
    id                         BIGSERIAL PRIMARY KEY,
    product_id                 BIGINT NOT NULL REFERENCES product (id),
    sku                        VARCHAR(50) NOT NULL,           -- SKU do produto pai
    inicio_em                  TIMESTAMPTZ NOT NULL,
    prazo_dias                 INT NOT NULL,
    estendido_dias             INT NOT NULL DEFAULT 0,
    fim_previsto_em            DATE NOT NULL,                  -- inicio::date + prazo + estendido (fuso da loja)
    lote_fechado_em            TIMESTAMPTZ,                    -- fim da janela do lote (1ª ida para PARA_DECIDIR)
    congelado_em               TIMESTAMPTZ,                    -- quando os números congelaram (snapshot)
    quantidade_lote            NUMERIC(14, 3),
    status                     VARCHAR(15) NOT NULL,           -- EM_TESTE | PARA_DECIDIR | ENCERRADO
    veredito_sugerido          VARCHAR(10),
    veredito                   VARCHAR(10),
    acao_reprovado             VARCHAR(20),
    decidido_por               VARCHAR(100),
    decidido_em                TIMESTAMPTZ,
    observacao                 TEXT,
    -- JSON das métricas (TesteMetricas). TEXT, e não JSONB, para o mesmo mapeamento rodar no H2 dos testes;
    -- ninguém consulta dentro dele.
    metricas_snapshot          TEXT,
    desativar_ao_zerar_pendente BOOLEAN NOT NULL DEFAULT FALSE,
    created_at                 TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_produto_teste_status CHECK (status IN ('EM_TESTE', 'PARA_DECIDIR', 'ENCERRADO')),
    CONSTRAINT ck_produto_teste_prazo CHECK (prazo_dias >= 1 AND estendido_dias >= 0)
);

-- Um teste aberto por produto.
CREATE UNIQUE INDEX ux_produto_teste_aberto ON produto_teste (product_id) WHERE status <> 'ENCERRADO';
CREATE INDEX ix_produto_teste_status ON produto_teste (status);
CREATE INDEX ix_produto_teste_product ON produto_teste (product_id);
CREATE INDEX ix_produto_teste_desativar ON produto_teste (product_id) WHERE desativar_ao_zerar_pendente;

-- Configuração do estoque da loja inteira, uma linha (padrão de session_settings).
CREATE TABLE estoque_config (
    id                     SMALLINT PRIMARY KEY,
    teste_prazo_dias       INT NOT NULL DEFAULT 30,
    teste_aprovar_percent  INT NOT NULL DEFAULT 60,
    teste_reprovar_percent INT NOT NULL DEFAULT 20,
    reposicao_semanas      INT NOT NULL DEFAULT 2,
    recompra_semanas       INT NOT NULL DEFAULT 4,
    updated_at             TIMESTAMPTZ,
    updated_by             VARCHAR(100),
    CONSTRAINT ck_estoque_config_singleton CHECK (id = 1)
);
INSERT INTO estoque_config (id) VALUES (1);

-- Backfill: um teste EM_TESTE para cada produto já marcado. Início = a primeira ENTRADA de lote do SKU ou de uma
-- variação (compra, ajuste de entrada, estoque inicial; devolução e transferência não contam); sem entrada, o
-- cadastro do produto. Prazo 30. O primeiro job (ou a primeira leitura) passa o que já venceu para PARA_DECIDIR.
WITH skus AS (
    SELECT p.id AS product_id, p.sku FROM product p WHERE p.test_product
    UNION ALL
    SELECT v.product_id, v.sku FROM product_variant v JOIN product p ON p.id = v.product_id WHERE p.test_product
),
entrada AS (
    SELECT s.product_id, MIN(m.created_at) AS em
    FROM skus s
    JOIN stock_movement m ON m.sku = s.sku
    WHERE m.counterpart_warehouse_id IS NULL
      AND COALESCE(m.origin_type, '') NOT IN ('ORDER', 'COMANDA', 'TRANSFER')
      AND (m.type = 'ENTRADA'
           OR (m.type = 'AJUSTE' AND m.balance_after IS NOT NULL AND m.balance_before IS NOT NULL
               AND m.balance_after > m.balance_before))
    GROUP BY s.product_id
),
inicio AS (
    SELECT p.id AS product_id, p.sku, COALESCE(e.em, p.created_at, now()) AS em
    FROM product p LEFT JOIN entrada e ON e.product_id = p.id
    WHERE p.test_product
)
INSERT INTO produto_teste (product_id, sku, inicio_em, prazo_dias, fim_previsto_em, status)
SELECT i.product_id, i.sku, i.em, 30, (i.em AT TIME ZONE 'America/Sao_Paulo')::date + 30, 'EM_TESTE'
FROM inicio i;
