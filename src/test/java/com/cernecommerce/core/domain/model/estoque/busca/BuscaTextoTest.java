package com.cernecommerce.core.domain.model.estoque.busca;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** A normalização da busca (PROMPT_BACKEND_BUSCA_PRODUTOS §1), que tem de bater com o motor do navegador. */
class BuscaTextoTest {

    @Test
    void normalizar_tiraAcentoCaixaEEspacos() {
        assertThat(BuscaTexto.normalizar("  Essência ")).isEqualTo("essencia");
        assertThat(BuscaTexto.normalizar("LIMÃO   E MEL")).isEqualTo("limao e mel");
        assertThat(BuscaTexto.normalizar("Narguilé Coração")).isEqualTo("narguile coracao");
        assertThat(BuscaTexto.normalizar(null)).isEmpty();
    }

    @Test
    void palavras_separaPorEspaco_semRepetir() {
        assertThat(BuscaTexto.palavras(" Melancia  TANGIERS melancia ")).containsExactly("melancia", "tangiers");
        assertThat(BuscaTexto.palavras("   ")).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
            "carvoes, carvao",
            "paes, pao",
            "maos, mao",
            "naturais, natural",
            "papeis, papel",
            "bombons, bombom",
            "flores, flor",
            "luzes, luz",
            "essencias, essencia",
            "sedas, seda",
            "vidros, vidro",
            // sem regra: ss, palavra curta e a que não termina em s
            "vidross, vidross",
            "gas, gas",
            "uvas, uva",
            "laranja, laranja",
            // "ais"/"eis"/"res" só com 5+ letras; com 4 cai na regra do s
            "pais, pai",
            "reis, rei",
            "mares, mar"
    })
    void raiz_pluralViraSingular(String palavra, String raiz) {
        assertThat(BuscaTexto.raiz(palavra)).isEqualTo(raiz);
    }

    @Test
    void documento_juntaNormalizaETiraOHexDaCor() {
        assertThat(BuscaTexto.documento(Arrays.asList("CARV-01", "Carvão de Coco", null, "", "Preta #000000")))
                .isEqualTo("carv-01 carvao de coco preta");
    }

    @Test
    void documento_medidaNasDuasGrafias() {
        String doc = BuscaTexto.documento(List.of("Essência Zomo 50 g", "Garrafa 1,5l"));
        assertThat(doc).contains("50 g").contains("50g").contains("1,5 l").contains("1,5l");
        assertThat(BuscaTexto.documento(List.of("Seda 500ML"))).contains("500 ml").contains("500ml");
    }

    @Test
    void documento_naoInventaMedidaNoMeioDaPalavra() {
        assertThat(BuscaTexto.documento(List.of("Zigy Gold"))).isEqualTo("zigy gold");
        assertThat(BuscaTexto.documento(List.of("SKU-50GOLD"))).isEqualTo("sku-50gold");
    }
}
