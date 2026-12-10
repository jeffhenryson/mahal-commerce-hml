package com.cernecommerce.core.domain.model.estoque.contagem;

import com.cernecommerce.core.domain.exception.estoque.InvalidCountDecisionException;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DecisaoDoItemTest {

    private static final Instant T = Instant.parse("2026-12-09T15:00:00Z");

    @Test
    void aprovar_exigeMotivo_eOutroExigeTexto() {
        assertThatThrownBy(() -> DecisaoDoItem.pedida(DecisaoContagem.APROVADO, null, null, null, "g", T))
                .isInstanceOf(InvalidCountDecisionException.class);
        assertThatThrownBy(() -> DecisaoDoItem.pedida(DecisaoContagem.APROVADO, MotivoDiferenca.OUTRO, "  ", null,
                "g", T)).isInstanceOf(InvalidCountDecisionException.class);
        assertThat(DecisaoDoItem.pedida(DecisaoContagem.APROVADO, MotivoDiferenca.OUTRO, " caiu ", null, "g", T)
                .reasonText()).isEqualTo("caiu");
    }

    @Test
    void ignorar_naoExigeMotivo_eRecontagemGuardaSoAPessoa() {
        assertThat(DecisaoDoItem.pedida(DecisaoContagem.IGNORADO, null, null, null, "g", T).aprovado()).isFalse();
        DecisaoDoItem r = DecisaoDoItem.pedida(DecisaoContagem.RECONTAGEM, MotivoDiferenca.SUMICO, "x", "joao",
                "g", T);
        assertThat(r.reason()).isNull();
        assertThat(r.recountFor()).isEqualTo("joao");
        assertThat(DecisaoDoItem.pedida(DecisaoContagem.APROVADO, MotivoDiferenca.QUEBRA, null, "joao", "g", T)
                .recountFor()).isNull();
    }
}
