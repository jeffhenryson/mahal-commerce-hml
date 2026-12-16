package com.cernecommerce.infra.persistence;

import com.cernecommerce.core.domain.model.estoque.busca.Trigramas;

import java.util.Locale;

/**
 * Funções da busca de produtos para o H2 do perfil {@code dev} (PROMPT_BACKEND_BUSCA_PRODUTOS, fatia B). No
 * Postgres, {@code busca_normalizar} vem da V233 e {@code word_similarity} do {@code pg_trgm}. Os aliases são
 * criados em {@code src/main/resources/db/dev/dev-schema.sql}, para o mesmo SQL valer nos dois bancos.
 */
public final class H2Busca {

    private H2Busca() {
    }

    /** Como a função da V233: {@code lower(unaccent(coalesce(t, '')))}, sem mexer nos espaços. */
    public static String buscaNormalizar(String texto) {
        return H2Unaccent.unaccent(texto == null ? "" : texto).toLowerCase(Locale.ROOT);
    }

    /** O {@code word_similarity(a, b)} do {@code pg_trgm}. */
    public static double wordSimilarity(String a, String b) {
        return Trigramas.wordSimilarity(a, b);
    }
}
