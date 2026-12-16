package com.cernecommerce.core.domain.model.estoque.busca;

import com.cernecommerce.core.domain.exception.estoque.SinonimoInvalidoException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Regras do cadastro de sinônimo (PROMPT_BACKEND_BUSCA_PRODUTOS §5, fatia D). */
class SinonimoBuscaTest {

    private static final Instant AGORA = Instant.parse("2026-12-15T12:00:00Z");

    @Test
    void normalizaTermoEExpansoes_guardaADigitada_eJuntaRepetidas() {
        SinonimoBusca s = SinonimoBusca.novo("  Narga ", List.of("Narguilé", "NARGUILE", "Narguilé Egípcio"),
                "gerente", AGORA);
        assertThat(s.termo()).isEqualTo("Narga");
        assertThat(s.termoNorm()).isEqualTo("narga");
        assertThat(s.expandePara()).containsExactly("narguile", "narguile egipcio");
        assertThat(s.criadoPor()).isEqualTo("gerente");
        assertThat(s.criadoEm()).isEqualTo(AGORA);
    }

    @Test
    void recusa_termoVazio_comEspaco_ouLongo() {
        assertThatThrownBy(() -> SinonimoBusca.novo(" ", List.of("x"), null, AGORA))
                .isInstanceOf(SinonimoInvalidoException.class).hasMessageContaining("termo");
        assertThatThrownBy(() -> SinonimoBusca.novo("narga grande", List.of("x"), null, AGORA))
                .isInstanceOf(SinonimoInvalidoException.class).hasMessageContaining("uma palavra");
        assertThatThrownBy(() -> SinonimoBusca.novo("a".repeat(61), List.of("x"), null, AGORA))
                .isInstanceOf(SinonimoInvalidoException.class).hasMessageContaining("60");
    }

    @Test
    void recusa_semExpansao_expansaoVazia_igualAoTermo_ouMaisDe10() {
        assertThatThrownBy(() -> SinonimoBusca.novo("narga", List.of(), null, AGORA))
                .isInstanceOf(SinonimoInvalidoException.class);
        assertThatThrownBy(() -> SinonimoBusca.novo("narga", null, null, AGORA))
                .isInstanceOf(SinonimoInvalidoException.class);
        assertThatThrownBy(() -> SinonimoBusca.novo("narga", Arrays.asList("narguile", null), null, AGORA))
                .isInstanceOf(SinonimoInvalidoException.class).hasMessageContaining("expandePara[1]");
        assertThatThrownBy(() -> SinonimoBusca.novo("narga", List.of("NARGA"), null, AGORA))
                .isInstanceOf(SinonimoInvalidoException.class).hasMessageContaining("igual ao próprio termo");
        assertThatThrownBy(() -> SinonimoBusca.novo("narga", List.of("b".repeat(61)), null, AGORA))
                .isInstanceOf(SinonimoInvalidoException.class).hasMessageContaining("60");
        List<String> onze = new ArrayList<>();
        for (int i = 0; i < 11; i++) {
            onze.add("expansao" + i);
        }
        assertThatThrownBy(() -> SinonimoBusca.novo("narga", onze, null, AGORA))
                .isInstanceOf(SinonimoInvalidoException.class).hasMessageContaining("10");
    }

    @Test
    void editado_mantemIdQuemCriouEQuando() {
        SinonimoBusca original = new SinonimoBusca(5L, "narga", "narga", List.of("narguile"), "ana",
                Instant.parse("2026-12-01T00:00:00Z"), Instant.parse("2026-12-01T00:00:00Z"));
        SinonimoBusca e = original.editado("Narguinho", List.of("narguilé"), AGORA);
        assertThat(e.id()).isEqualTo(5L);
        assertThat(e.termoNorm()).isEqualTo("narguinho");
        assertThat(e.criadoPor()).isEqualTo("ana");
        assertThat(e.criadoEm()).isEqualTo(Instant.parse("2026-12-01T00:00:00Z"));
        assertThat(e.atualizadoEm()).isEqualTo(AGORA);
    }
}
