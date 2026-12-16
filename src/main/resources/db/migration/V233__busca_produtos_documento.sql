-- Busca de produtos unificada (PROMPT_BACKEND_BUSCA_PRODUTOS, fatia A): um documento de busca por produto,
-- com nome, SKU, marca, categoria, EAN, atributos e as variações, mantido por trigger e indexado por trigram.
--
-- A V122 já tinha deixado registrado o caminho: pg_trgm + GIN quando o LIKE sequencial não bastasse, com
-- unaccent() embrulhada numa função IMMUTABLE própria. O documento é montado aqui em SQL e, no H2 do perfil
-- dev, por BuscaTexto.documento (Java). As duas montagens mudam juntas.

-- trusted desde o PG13, como o unaccent (V122): não exige superusuário em banco gerenciado.
CREATE EXTENSION IF NOT EXISTS pg_trgm;

-- unaccent() é STABLE; índice e documento precisam de função IMMUTABLE. O dicionário vai explícito para o
-- resultado não depender do search_path.
CREATE OR REPLACE FUNCTION busca_normalizar(t text) RETURNS text
    LANGUAGE sql IMMUTABLE PARALLEL SAFE AS
$$ SELECT lower(public.unaccent('public.unaccent'::regdictionary, coalesce(t, ''))) $$;

-- Espelho de BuscaTexto.documento: normaliza, tira o hex de cor ("Preta #000000") e acrescenta as duas
-- grafias de cada medida ("50 g" leva "50 g 50g"). \M é o fim de palavra no regex do Postgres.
CREATE OR REPLACE FUNCTION busca_documento(t text) RETURNS text
    LANGUAGE plpgsql IMMUTABLE PARALLEL SAFE AS
$$
DECLARE
    base  text;
    extra text;
BEGIN
    base := btrim(regexp_replace(busca_normalizar(t), '\s+', ' ', 'g'));
    base := btrim(regexp_replace(regexp_replace(base, '#[0-9a-f]{3,8}\M', ' ', 'g'), '\s+', ' ', 'g'));
    SELECT string_agg(r.m[1] || ' ' || r.m[2] || ' ' || r.m[1] || r.m[2], ' ')
      INTO extra
      FROM regexp_matches(base, '(\d+(?:[.,]\d+)?)\s?(kg|mg|ml|g|l|un|cm|mm)\M', 'g') AS r(m);
    IF extra IS NULL THEN
        RETURN base;
    END IF;
    RETURN base || ' ' || extra;
END
$$;

ALTER TABLE product ADD COLUMN search_document text NOT NULL DEFAULT '';

-- Remonta o documento de um produto. Variações ativas e inativas entram: a busca com incluirInativos e o
-- leitor de código de barras precisam achar a variação desligada.
CREATE OR REPLACE FUNCTION product_search_document_refresh(pid bigint) RETURNS void
    LANGUAGE plpgsql AS
$$
BEGIN
    UPDATE product p
       SET search_document = busca_documento(concat_ws(' ',
               p.sku, p.name, p.brand, p.category, p.barcode,
               (SELECT string_agg(ra.attr_value, ' ') FROM product_root_attribute ra WHERE ra.product_id = p.id),
               (SELECT string_agg(concat_ws(' ', v.sku, v.barcode,
                        (SELECT string_agg(a.attr_value, ' ') FROM product_attribute a WHERE a.variant_id = v.id)),
                        ' ')
                  FROM product_variant v WHERE v.product_id = p.id)))
     WHERE p.id = pid;
END
$$;

-- Trigger e não "no save": há vários caminhos de escrita (cadastro, PATCH de variação, renomear SKU, NF-e,
-- duplicar), alguns em SQL nativo.
CREATE OR REPLACE FUNCTION trg_product_search_document() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    IF TG_TABLE_NAME = 'product' THEN
        PERFORM product_search_document_refresh(NEW.id);
    ELSIF TG_TABLE_NAME = 'product_variant' THEN
        IF TG_OP <> 'INSERT' THEN
            PERFORM product_search_document_refresh(OLD.product_id);
        END IF;
        IF TG_OP <> 'DELETE' AND (TG_OP = 'INSERT' OR NEW.product_id IS DISTINCT FROM OLD.product_id) THEN
            PERFORM product_search_document_refresh(NEW.product_id);
        END IF;
    ELSIF TG_TABLE_NAME = 'product_attribute' THEN
        IF TG_OP <> 'INSERT' THEN
            PERFORM product_search_document_refresh(
                (SELECT v.product_id FROM product_variant v WHERE v.id = OLD.variant_id));
        END IF;
        IF TG_OP <> 'DELETE' THEN
            PERFORM product_search_document_refresh(
                (SELECT v.product_id FROM product_variant v WHERE v.id = NEW.variant_id));
        END IF;
    ELSIF TG_TABLE_NAME = 'product_root_attribute' THEN
        IF TG_OP <> 'INSERT' THEN
            PERFORM product_search_document_refresh(OLD.product_id);
        END IF;
        IF TG_OP <> 'DELETE' THEN
            PERFORM product_search_document_refresh(NEW.product_id);
        END IF;
    END IF;
    RETURN NULL;
END
$$;

-- No product, só quando muda um campo que entra no documento: o próprio UPDATE do refresh não dispara de novo.
CREATE TRIGGER trg_product_busca_ins
    AFTER INSERT ON product
    FOR EACH ROW EXECUTE FUNCTION trg_product_search_document();

CREATE TRIGGER trg_product_busca_upd
    AFTER UPDATE ON product
    FOR EACH ROW
    WHEN (OLD.sku IS DISTINCT FROM NEW.sku OR OLD.name IS DISTINCT FROM NEW.name
          OR OLD.brand IS DISTINCT FROM NEW.brand OR OLD.category IS DISTINCT FROM NEW.category
          OR OLD.barcode IS DISTINCT FROM NEW.barcode)
    EXECUTE FUNCTION trg_product_search_document();

CREATE TRIGGER trg_product_variant_busca
    AFTER INSERT OR UPDATE OR DELETE ON product_variant
    FOR EACH ROW EXECUTE FUNCTION trg_product_search_document();

CREATE TRIGGER trg_product_attribute_busca
    AFTER INSERT OR UPDATE OR DELETE ON product_attribute
    FOR EACH ROW EXECUTE FUNCTION trg_product_search_document();

CREATE TRIGGER trg_product_root_attribute_busca
    AFTER INSERT OR UPDATE OR DELETE ON product_root_attribute
    FOR EACH ROW EXECUTE FUNCTION trg_product_search_document();

-- Backfill.
SELECT product_search_document_refresh(id) FROM product;

CREATE INDEX idx_product_search_document_trgm ON product USING gin (search_document gin_trgm_ops);
CREATE INDEX idx_product_sku_lower ON product (lower(sku));
CREATE INDEX idx_product_variant_sku_lower ON product_variant (lower(sku));
-- EAN: os índices únicos parciais uk_product_barcode e uk_product_variant_barcode (V91) já atendem a igualdade.
