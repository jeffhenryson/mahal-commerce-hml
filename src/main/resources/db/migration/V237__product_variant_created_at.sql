-- Busca de produtos, fatia F (PROMPT_BACKEND_BUSCA_PRODUTOS §7): data de cadastro da variação, para a "ordem de
-- criação" da tabela de variações.
--
-- Variação antiga não tem a data real. O que se sabe é a ordem: o id cresce com o cadastro. E uma variação já
-- existia quando apareceu o primeiro rastro dela (movimento, recebimento ou venda), e também quando apareceu o
-- primeiro rastro de qualquer variação cadastrada depois dela. Então, dentro do produto:
--   1. o primeiro rastro dela ou das seguintes;
--   2. sem isso, o último "primeiro rastro" do produto, para não passar na frente das anteriores;
--   3. sem rastro nenhum, o cadastro do produto (V220).
-- Assim a data nunca contraria a ordem do id. Empate se resolve pelo id.
ALTER TABLE product_variant ADD COLUMN created_at TIMESTAMP WITH TIME ZONE;

-- A data não entra no documento de busca: sem isto, o trigger da V233 refaria o documento a cada linha.
ALTER TABLE product_variant DISABLE TRIGGER trg_product_variant_busca;

WITH rastro AS (
    SELECT m.sku, MIN(m.created_at) AS em FROM stock_movement m GROUP BY m.sku
    UNION ALL
    SELECT gri.sku, MIN(gr.received_at)
    FROM goods_receipt_item gri
    JOIN goods_receipt gr ON gr.id = gri.goods_receipt_id
    GROUP BY gri.sku
    UNION ALL
    SELECT oi.sku, MIN(o.sold_at)
    FROM order_item oi
    JOIN sales_order o ON o.id = oi.order_id
    GROUP BY oi.sku
),
primeiro AS (
    SELECT sku, MIN(em) AS em FROM rastro GROUP BY sku
),
estimada AS (
    SELECT v.id,
           COALESCE(
               MIN(f.em) OVER (PARTITION BY v.product_id ORDER BY v.id
                               ROWS BETWEEN CURRENT ROW AND UNBOUNDED FOLLOWING),
               MAX(f.em) OVER (PARTITION BY v.product_id),
               p.created_at) AS em
    FROM product_variant v
    JOIN product p ON p.id = v.product_id
    LEFT JOIN primeiro f ON f.sku = v.sku
)
UPDATE product_variant v
SET created_at = e.em
FROM estimada e
WHERE e.id = v.id;

ALTER TABLE product_variant ENABLE TRIGGER trg_product_variant_busca;

ALTER TABLE product_variant ALTER COLUMN created_at SET DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE product_variant ALTER COLUMN created_at SET NOT NULL;
