-- Catálogo UX (frontend-admin, PROMPT_BACKEND_CATALOGO_UX.md).

-- EST-F055 — tipo "item do salão": pinça, prato, filtro, carvão de uso interno. Tem estoque, não é
-- vendido. Os flags de canal ficam FALSE por regra do domínio (Product), não por constraint, para
-- que a reclassificação SIMPLES ↔ USO_SALAO não dependa da ordem das escritas.
ALTER TABLE product DROP CONSTRAINT ck_product_type;
ALTER TABLE product ADD CONSTRAINT ck_product_type CHECK (type IN ('SIMPLES', 'KIT', 'USO_SALAO'));

-- EST-F056 — foto por variante. Mesmo upload do produto (POST /estoque/products/images); nulo = o
-- canal usa a capa do produto.
ALTER TABLE product_variant ADD COLUMN image_url VARCHAR(2048);

-- EST-F060 — marcação de categoria de essência. Até aqui o frontend decidia pelo nome
-- ("essencia"), o que falha com qualquer grafia nova. Mesmo caminho do cigarette (V151).
ALTER TABLE product_category ADD COLUMN essencia BOOLEAN NOT NULL DEFAULT FALSE;

UPDATE product_category SET essencia = TRUE
 WHERE translate(lower(name), 'áàâãéêíóôõúç', 'aaaaeeiooouc') LIKE '%essenc%';
