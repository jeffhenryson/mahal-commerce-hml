-- Catálogo › lista no servidor (PROMPT_BACKEND_CATALOGO_LISTA): cadastro e última alteração do produto.
-- Usados para ordenar por CREATED_AT/UPDATED_AT, pelos filtros cadastradoDe/Ate e pelo "sem venda há N
-- dias", que só conta produto cadastrado há mais de N dias.
--
-- Produto antigo não tem a data real de cadastro. A melhor aproximação é o primeiro rastro do SKU (ou de
-- uma variação dele) no sistema: o primeiro movimento de estoque, o primeiro recebimento de compra ou a
-- primeira venda. Sem rastro nenhum, a data desta migration.
ALTER TABLE product ADD COLUMN created_at TIMESTAMP WITH TIME ZONE;
ALTER TABLE product ADD COLUMN updated_at TIMESTAMP WITH TIME ZONE;

WITH skus AS (
    SELECT p.id AS product_id, p.sku FROM product p
    UNION ALL
    SELECT v.product_id, v.sku FROM product_variant v
),
rastro AS (
    SELECT s.product_id, MIN(m.created_at) AS em
    FROM skus s JOIN stock_movement m ON m.sku = s.sku
    GROUP BY s.product_id
    UNION ALL
    SELECT s.product_id, MIN(gr.received_at)
    FROM skus s
    JOIN goods_receipt_item gri ON gri.sku = s.sku
    JOIN goods_receipt gr ON gr.id = gri.goods_receipt_id
    GROUP BY s.product_id
    UNION ALL
    SELECT s.product_id, MIN(o.sold_at)
    FROM skus s
    JOIN order_item oi ON oi.sku = s.sku
    JOIN sales_order o ON o.id = oi.order_id
    GROUP BY s.product_id
),
primeiro AS (
    SELECT product_id, MIN(em) AS em FROM rastro GROUP BY product_id
)
UPDATE product p
SET created_at = COALESCE((SELECT f.em FROM primeiro f WHERE f.product_id = p.id), CURRENT_TIMESTAMP);

UPDATE product SET updated_at = created_at;

ALTER TABLE product ALTER COLUMN created_at SET DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE product ALTER COLUMN created_at SET NOT NULL;
ALTER TABLE product ALTER COLUMN updated_at SET DEFAULT CURRENT_TIMESTAMP;
ALTER TABLE product ALTER COLUMN updated_at SET NOT NULL;

CREATE INDEX ix_product_created_at ON product (created_at);
CREATE INDEX ix_product_updated_at ON product (updated_at);
