-- Busca de produtos unificada (PROMPT_BACKEND_BUSCA_PRODUTOS, fatia C): apelidos do produto, o "Também conhecido
-- como". Entram no documento de busca (V233) e contam como nome na nota de relevância.
--
-- alias_norm é BuscaTexto.normalizar(alias), gravado pela aplicação: a unicidade por produto é sobre a forma
-- normalizada ("Rosh" e "rosh" são o mesmo apelido). O mesmo apelido em dois produtos é permitido.

CREATE TABLE product_alias (
    id          BIGSERIAL    PRIMARY KEY,
    product_id  BIGINT       NOT NULL REFERENCES product(id) ON DELETE CASCADE,
    alias       VARCHAR(60)  NOT NULL,
    alias_norm  VARCHAR(60)  NOT NULL,
    CONSTRAINT uk_product_alias UNIQUE (product_id, alias_norm)
);
CREATE INDEX idx_product_alias_product_id ON product_alias (product_id);

-- O documento passa a levar os apelidos, no fim (mesma ordem de H2BuscaDocumentoTrigger.refresh).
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
                  FROM product_variant v WHERE v.product_id = p.id),
               (SELECT string_agg(pa.alias, ' ' ORDER BY pa.id) FROM product_alias pa WHERE pa.product_id = p.id)))
     WHERE p.id = pid;
END
$$;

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
    ELSIF TG_TABLE_NAME IN ('product_root_attribute', 'product_alias') THEN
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

CREATE TRIGGER trg_product_alias_busca
    AFTER INSERT OR UPDATE OR DELETE ON product_alias
    FOR EACH ROW EXECUTE FUNCTION trg_product_search_document();

-- Sem backfill: a tabela nasce vazia.
