-- Contagem cega (PROMPT_BACKEND_CAIXAS_CONTAGEM §2.1, fatia B). Estende o balanço de EST-F006 em vez de criar
-- outro sistema. blind = false é o balanço de antes (o POST sem blind continua igual e fecha com /close).
-- scope e assignments são JSON em TEXT, como a V222 (o H2 do dev não tem jsonb).
ALTER TABLE stock_count ADD COLUMN blind BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE stock_count ADD COLUMN scope TEXT;
ALTER TABLE stock_count ADD COLUMN snapshot_at TIMESTAMPTZ;
ALTER TABLE stock_count ADD COLUMN split BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE stock_count ADD COLUMN assignments TEXT;
ALTER TABLE stock_count ADD COLUMN paused_at TIMESTAMPTZ;
ALTER TABLE stock_count ADD COLUMN submitted_at TIMESTAMPTZ;
ALTER TABLE stock_count ADD COLUMN approved_by VARCHAR(80);
ALTER TABLE stock_count ADD COLUMN approved_at TIMESTAMPTZ;
-- O "#12" da loja: sequencial, nunca reutilizado. Gravado logo depois do insert (MAX + 1).
ALTER TABLE stock_count ADD COLUMN display_number INT;

-- Status ampliado: ABERTA, EM_REVISAO, APROVADA, PARCIAL, CANCELADA. FECHADA era o nome de APROVADA.
-- Tabela pequena (um balanço por vez): o UPDATE não segura lock relevante.
UPDATE stock_count SET status = 'APROVADA' WHERE status = 'FECHADA';

UPDATE stock_count c SET display_number = n.rn
FROM (SELECT id, ROW_NUMBER() OVER (ORDER BY id) AS rn FROM stock_count) n
WHERE n.id = c.id;

CREATE UNIQUE INDEX ux_stock_count_display_number ON stock_count (display_number);

-- Recontagem automática: item que diverge do esperado é pedido de novo uma vez. /estoque/config (countAutoRecount).
ALTER TABLE estoque_config ADD COLUMN count_auto_recount BOOLEAN NOT NULL DEFAULT TRUE;
