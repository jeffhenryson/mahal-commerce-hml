-- EST-C027: a foto da contagem gravava só o custo médio, e produto sem custo médio saía com perda de R$ 0,00 mesmo
-- tendo custo no cadastro. As fotos novas já caem para o cadastro; aqui são corrigidas as antigas.
--
-- Aproximação: usa o custo de cadastro do dia desta migration, porque o da época da contagem não foi guardado.
-- Mesma ordem do resto do sistema: custo da variação, senão o do produto pai dela, senão o do produto direto.
-- Custo já gravado não muda; sem custo nenhum, continua nulo. Um SKU é de produto ou de variação, nunca dos dois.
UPDATE stock_count_snapshot
SET unit_cost = COALESCE(
    (SELECT COALESCE(v.cost_price, vp.cost_price)
     FROM product_variant v JOIN product vp ON vp.id = v.product_id
     WHERE v.sku = stock_count_snapshot.sku),
    (SELECT p.cost_price FROM product p WHERE p.sku = stock_count_snapshot.sku))
WHERE unit_cost IS NULL;
