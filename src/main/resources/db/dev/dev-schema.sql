-- Objetos de schema que o Hibernate não cria sozinho, para o perfil `dev` (H2, ddl-auto=create-drop,
-- Flyway desabilitado). Em `hml`/`prod` estes objetos vêm das migrations Flyway.
--
-- Mantenha este arquivo em paridade com as migrations: um objeto que existe só aqui é um objeto que
-- funciona em dev e quebra em produção.

-- V65 — numeração de pedido. Sequência dedicada, e não o BIGSERIAL do id, porque rollback de
-- transação deixa buraco no id, e buraco em numeração de documento fiscal é problema com o fisco.
CREATE SEQUENCE IF NOT EXISTS order_number_seq START WITH 1000;

-- V122 (EST-C020) — a busca do catálogo usa unaccent() nos dois lados da comparação. No Postgres
-- é a extensão homônima; aqui o H2 precisa do alias, senão a query quebra em todo teste. A função
-- HQL é registrada por UnaccentFunctionContributor e vale para os dois bancos.
CREATE ALIAS IF NOT EXISTS unaccent FOR "com.cernecommerce.infra.persistence.H2Unaccent.unaccent";

-- V168 + V170 — acesso do aparelho à mesa ocupada do QR do Salão. Sem entity (é um conjunto de
-- pares ocupação × aparelho, gravado por SQL nativo em SalaoMesaOcupacaoJpaRepository), então o
-- Hibernate não a cria. O upsert de addAcesso usa ON CONFLICT ... DO UPDATE, que o H2 pode não aceitar:
-- em dev a leitura funciona; a gravação, confira no Postgres.
CREATE TABLE IF NOT EXISTS salao_mesa_acesso (
    ocupacao_id  BIGINT                   NOT NULL REFERENCES salao_mesa_ocupacao (id) ON DELETE CASCADE,
    device_token VARCHAR(64)              NOT NULL,
    criado_em    TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    acompanhante BOOLEAN                  NOT NULL DEFAULT FALSE,
    PRIMARY KEY (ocupacao_id, device_token)
);

-- V233 (busca de produtos, fatia A) — documento de busca do produto. No Postgres a coluna, a montagem
-- (busca_documento) e os triggers vêm da migration; aqui a coluna entra depois do DDL do Hibernate (a entity não
-- a mapeia: só os triggers escrevem nela) e os triggers chamam H2BuscaDocumentoTrigger, que monta o documento com
-- BuscaTexto.documento, o espelho em Java da função do Postgres.
ALTER TABLE product ADD COLUMN IF NOT EXISTS search_document VARCHAR DEFAULT '' NOT NULL;
CREATE TRIGGER IF NOT EXISTS trg_product_busca AFTER INSERT, UPDATE ON product
    FOR EACH ROW CALL "com.cernecommerce.infra.persistence.H2BuscaDocumentoTrigger";
CREATE TRIGGER IF NOT EXISTS trg_product_variant_busca AFTER INSERT, UPDATE, DELETE ON product_variant
    FOR EACH ROW CALL "com.cernecommerce.infra.persistence.H2BuscaDocumentoTrigger";
CREATE TRIGGER IF NOT EXISTS trg_product_attribute_busca AFTER INSERT, UPDATE, DELETE ON product_attribute
    FOR EACH ROW CALL "com.cernecommerce.infra.persistence.H2BuscaDocumentoTrigger";
CREATE TRIGGER IF NOT EXISTS trg_product_root_attribute_busca AFTER INSERT, UPDATE, DELETE ON product_root_attribute
    FOR EACH ROW CALL "com.cernecommerce.infra.persistence.H2BuscaDocumentoTrigger";

-- V234 (busca de produtos, fatia C) — apelidos do produto. A tabela vem do ddl-auto (ProductAliasEntity); a
-- exclusão em cascata e o trigger do documento, daqui, como na migration.
ALTER TABLE product_alias ADD CONSTRAINT IF NOT EXISTS fk_product_alias_product
    FOREIGN KEY (product_id) REFERENCES product(id) ON DELETE CASCADE;
CREATE TRIGGER IF NOT EXISTS trg_product_alias_busca AFTER INSERT, UPDATE, DELETE ON product_alias
    FOR EACH ROW CALL "com.cernecommerce.infra.persistence.H2BuscaDocumentoTrigger";

-- V233 + pg_trgm (busca de produtos, fatia B) — nota de relevância e fallback aproximado. No Postgres,
-- busca_normalizar vem da migration e word_similarity da extensão pg_trgm.
CREATE ALIAS IF NOT EXISTS busca_normalizar FOR "com.cernecommerce.infra.persistence.H2Busca.buscaNormalizar";
CREATE ALIAS IF NOT EXISTS word_similarity FOR "com.cernecommerce.infra.persistence.H2Busca.wordSimilarity";
