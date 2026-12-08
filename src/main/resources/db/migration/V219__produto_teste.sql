-- Produto teste (Indicadores/Dashboard): produto cadastrado só para testar o caixa, o app ou a impressora.
-- Um pedido com qualquer item de produto teste é "venda de teste" e sai de TODOS os números de
-- Indicadores e do Dashboard (faturamento, vendas, ticket, meta, rankings). A exclusão é calculada na
-- consulta, então é retroativa: marcar o produto derruba o mês na hora e desmarcar devolve.
-- Não confundir com sample_product (testador/amostra que a loja usa de fato).
-- O pedido em si continua existindo: lista de pedidos, caixa e financeiro do caixa não mudam.
ALTER TABLE product ADD COLUMN test_product BOOLEAN NOT NULL DEFAULT FALSE;

CREATE INDEX ix_product_test_product ON product (id) WHERE test_product;
