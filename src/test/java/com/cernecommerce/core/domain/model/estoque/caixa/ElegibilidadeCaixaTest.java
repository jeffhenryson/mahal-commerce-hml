package com.cernecommerce.core.domain.model.estoque.caixa;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ElegibilidadeCaixaTest {

    @Test
    void produtoComum_podeControlarPorCaixas() {
        assertThat(ElegibilidadeCaixa.bloqueio(false, false, false, false, false)).isEmpty();
    }

    @Test
    void cadaBloqueio() {
        assertThat(ElegibilidadeCaixa.bloqueio(true, false, false, false, false)).contains(BoxControlBlock.CIGARRO);
        assertThat(ElegibilidadeCaixa.bloqueio(false, true, false, false, false)).contains(BoxControlBlock.KIT);
        assertThat(ElegibilidadeCaixa.bloqueio(false, false, true, false, false))
                .contains(BoxControlBlock.SO_ESTRUTURA);
        assertThat(ElegibilidadeCaixa.bloqueio(false, false, false, true, false)).contains(BoxControlBlock.SESSAO);
        assertThat(ElegibilidadeCaixa.bloqueio(false, false, false, false, true)).contains(BoxControlBlock.LOTE);
    }

    @Test
    void cigarroVenceOsOutros() {
        assertThat(ElegibilidadeCaixa.bloqueio(true, true, true, true, true)).contains(BoxControlBlock.CIGARRO);
    }
}
