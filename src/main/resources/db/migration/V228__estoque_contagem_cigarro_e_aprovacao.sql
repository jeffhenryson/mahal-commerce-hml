-- Contagem cega, fatia C (PROMPT_BACKEND_CAIXAS_CONTAGEM §2.2, §2.6): cigarro por modelo e aprovação.
--
-- Cigarro entra como um item por modelo (sku = o nível mais baixo da cadeia de embalagem, EST-F032). Os SKUs de
-- cada nível e quantas unidades do nível de baixo cada um tem ficam no item (packaging_levels), e o esperado por
-- nível no momento da contagem em expected_packaging; o contado por nível já tem coluna (counted_packaging, V227).
-- JSON em TEXT, como o resto da contagem cega. Tabela pequena: só ADD COLUMN e CHECK.

ALTER TABLE stock_count_item ADD COLUMN packaging_levels TEXT;
ALTER TABLE stock_count_item ADD COLUMN expected_packaging TEXT;

ALTER TABLE stock_count_item ADD CONSTRAINT ck_stock_count_item_reason
    CHECK (reason IS NULL OR reason IN ('SUMICO', 'QUEBRA', 'VENDA_NAO_REGISTRADA', 'ERRO_ENTRADA',
                                        'CONSUMO_INTERNO', 'ERRO_CONTAGEM', 'OUTRO'));
