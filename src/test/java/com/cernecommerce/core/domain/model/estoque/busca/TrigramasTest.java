package com.cernecommerce.core.domain.model.estoque.busca;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** O {@code word_similarity} do pg_trgm em Java, usado pelo H2 e pelos termos casados da busca aproximada. */
class TrigramasTest {

    @Test
    void trigramas_comOsEspacosDoPgTrgm() {
        assertThat(Trigramas.trigramas(List.of("gorila")))
                .containsExactlyInAnyOrder("  g", " go", "gor", "ori", "ril", "ila", "la ");
    }

    @Test
    void erroDeUmaLetra_ficaAcimaDoLimiar() {
        // "gorrila" tem 8 trigramas; 6 estão em "gorila".
        assertThat(Trigramas.wordSimilarity("gorrila", "piteira murano gorila")).isCloseTo(0.75, within(1e-9));
        assertThat(Trigramas.wordSimilarity("gorrila", "gorila"))
                .isGreaterThanOrEqualTo(CasamentoDaBusca.LIMIAR_APROXIMADA);
    }

    @Test
    void palavraInteira_valeUm_eNadaEmComum_valeZero() {
        assertThat(Trigramas.wordSimilarity("piteira", "piteira murano")).isEqualTo(1.0);
        assertThat(Trigramas.wordSimilarity("narguile", "carvao de coco")).isLessThan(0.4);
        assertThat(Trigramas.wordSimilarity("", "qualquer")).isZero();
        assertThat(Trigramas.wordSimilarity("abc", null)).isZero();
    }

    @Test
    void separaPorQualquerCoisaQueNaoSejaLetraOuDigito() {
        assertThat(Trigramas.palavras("carv-01 Piteira/Murano")).containsExactly("carv", "01", "piteira", "murano");
    }
}
