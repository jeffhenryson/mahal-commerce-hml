-- Busca de produtos unificada (PROMPT_BACKEND_BUSCA_PRODUTOS, fatia D): sinônimos globais da loja. Num sentido só:
-- "narga -> narguile" faz narga achar narguilé, não o contrário.
--
-- As expansões ficam numa tabela filha ordenada, e não num TEXT[] como no pedido: o H2 dos testes e do perfil dev
-- monta o schema pelas entities, e a lista ordenada (@ElementCollection + @OrderColumn) é o mesmo padrão de
-- product_image (V85). termo_norm e expansao são BuscaTexto.normalizar, gravados pela aplicação.

CREATE TABLE search_synonym (
    id          BIGSERIAL     PRIMARY KEY,
    termo       VARCHAR(60)   NOT NULL,
    termo_norm  VARCHAR(60)   NOT NULL,
    created_by  VARCHAR(100),
    created_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    updated_at  TIMESTAMPTZ   NOT NULL DEFAULT now(),
    CONSTRAINT uk_search_synonym_termo_norm UNIQUE (termo_norm)
);

CREATE TABLE search_synonym_expansion (
    synonym_id  BIGINT        NOT NULL,
    expansion_order INTEGER   NOT NULL,
    expansao    VARCHAR(60)   NOT NULL,
    CONSTRAINT pk_search_synonym_expansion PRIMARY KEY (synonym_id, expansion_order),
    CONSTRAINT fk_search_synonym_expansion_synonym FOREIGN KEY (synonym_id)
        REFERENCES search_synonym(id) ON DELETE CASCADE
);
