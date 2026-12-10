-- Catálogo › lista no servidor (PROMPT_BACKEND_CATALOGO_LISTA).

-- Limite do filtro "Margem baixa": margem percentual abaixo disto é a mesma que o admin pinta de
-- vermelho (MARGEM_LIMITES.baixa do front, 20%). Fica aqui para Configurações › Precificação editar.
INSERT INTO system_config (config_key, config_value, updated_at, updated_by)
VALUES ('precificacao.margem.baixa-percent', '20', CURRENT_TIMESTAMP, 'system')
ON CONFLICT (config_key) DO NOTHING;

-- Agregação de vendas por produto da lista: "última venda de sempre" lê order_item por SKU, sem janela.
-- sales_order (sold_at) já tem índice (V93).
CREATE INDEX IF NOT EXISTS ix_order_item_sku ON order_item (sku);

-- Fornecedor da última compra do produto.
CREATE INDEX IF NOT EXISTS ix_goods_receipt_item_sku ON goods_receipt_item (sku);
