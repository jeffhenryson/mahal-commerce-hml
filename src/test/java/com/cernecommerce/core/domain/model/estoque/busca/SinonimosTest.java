package com.cernecommerce.core.domain.model.estoque.busca;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Expansão das palavras da busca pelos sinônimos (PROMPT_BACKEND_BUSCA_PRODUTOS §3.2, passo 2; fatia D). */
class SinonimosTest {

    private final Sinonimos s = new Sinonimos(Map.of(
            "narga", List.of("narguile"),
            "rosh", List.of("fornilho", "bowls de barro")));

    @Test
    void chavesDe_saoAsPalavrasEAsRaizes() {
        assertThat(Sinonimos.chavesDe("Nargas ROSH")).containsExactly("nargas", "narga", "rosh");
        assertThat(Sinonimos.chavesDe("  ")).isEmpty();
    }

    @Test
    void alternativas_palavraRaizExpansoesERaizDasExpansoesDeUmaPalavra() {
        assertThat(s.alternativas("narga")).containsExactly("narga", "narguile");
        // Pela raiz: nargas → narga → narguile.
        assertThat(s.alternativas("nargas")).containsExactly("nargas", "narga", "narguile");
        // Expansão com espaço entra como frase, sem raiz.
        assertThat(s.alternativas("rosh")).containsExactly("rosh", "fornilho", "bowls de barro");
        assertThat(s.alternativas("uvas")).containsExactly("uvas", "uva");
    }

    @Test
    void numSentidoSo() {
        assertThat(s.alternativas("narguile")).containsExactly("narguile");
    }

    @Test
    void aplicados_umaVezCada_naOrdemDasPalavras_comOTermoCadastrado() {
        assertThat(s.aplicados("rosh nargas narga uva")).containsExactly(
                new Sinonimos.Aplicado("rosh", List.of("fornilho", "bowls de barro")),
                new Sinonimos.Aplicado("narga", List.of("narguile")));
        assertThat(s.aplicados("uva")).isEmpty();
        assertThat(Sinonimos.NENHUM.alternativas("narga")).containsExactly("narga");
    }
}
