package com.cernecommerce.core.domain.model.estoque.contagem;

import com.cernecommerce.core.domain.exception.estoque.CategoryTakenException;
import com.cernecommerce.core.domain.exception.estoque.StockCountNotOpenException;
import com.cernecommerce.core.domain.model.estoque.StockCountStatus;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ContagemCegaTest {

    private static final Instant T = Instant.parse("2026-12-09T15:00:00Z");

    private static ContagemCega aberta(boolean split) {
        return new ContagemCega(7L, 12, 1L, StockCountStatus.ABERTA, true, "ana", T, T, EscopoContagem.TUDO,
                split, List.of(), null, null);
    }

    @Test
    void pausarRetomarEnviar() {
        ContagemCega c = aberta(false).pausar(T);
        assertThat(c.pausedAt()).isEqualTo(T);
        c = c.retomar();
        assertThat(c.pausedAt()).isNull();
        c = c.pausar(T).enviar(T);
        assertThat(c.status()).isEqualTo(StockCountStatus.EM_REVISAO);
        assertThat(c.submittedAt()).isEqualTo(T);
        assertThat(c.pausedAt()).isNull();
        ContagemCega enviada = c;
        assertThatThrownBy(() -> enviada.enviar(T)).isInstanceOf(StockCountNotOpenException.class);
        assertThatThrownBy(() -> enviada.pausar(T)).isInstanceOf(StockCountNotOpenException.class);
    }

    @Test
    void atribuir_somaAsCategoriasDaPessoa_eRecusaAsDeOutra() {
        ContagemCega c = aberta(true).atribuir("ana", List.of(1L, 2L)).atribuir("joao", List.of(3L))
                .atribuir("ana", List.of(2L, 4L));
        assertThat(c.categoriasDe("ana")).containsExactlyInAnyOrder(1L, 2L, 4L);
        assertThat(c.categoriasDosOutros("ana")).containsExactly(3L);
        assertThatThrownBy(() -> c.atribuir("joao", List.of(4L, 5L)))
                .isInstanceOf(CategoryTakenException.class)
                .satisfies(ex -> assertThat(((CategoryTakenException) ex).getCategories()).containsExactly(4L));
    }

    @Test
    void cancelar_quemIniciouOuGerente() {
        assertThat(aberta(false).podeCancelar("ana", false)).isTrue();
        assertThat(aberta(false).podeCancelar("joao", false)).isFalse();
        assertThat(aberta(false).podeCancelar("joao", true)).isTrue();
        assertThat(aberta(false).cancelar(T).status()).isEqualTo(StockCountStatus.CANCELADA);
    }

    // ── Fatia C ────────────────────────────────────────────────────────────────────────────────

    @Test
    void recontagemReabre_eVoltaParaRevisao_semPerderOPrimeiroEnvio() {
        Instant depois = T.plusSeconds(60);
        ContagemCega enviada = aberta(false).enviar(T);
        ContagemCega reaberta = enviada.reabrirParaRecontagem();
        assertThat(reaberta.status()).isEqualTo(StockCountStatus.ABERTA);
        assertThat(reaberta.emRevisao()).isTrue();
        assertThat(reaberta.enviar(depois).submittedAt()).isEqualTo(T);
        assertThat(reaberta.voltarParaRevisao().status()).isEqualTo(StockCountStatus.EM_REVISAO);
        // Aberta e nunca enviada não está em revisão.
        assertThat(aberta(false).emRevisao()).isFalse();
        assertThatThrownBy(() -> aberta(false).encerrar(false, "g", T))
                .isInstanceOf(StockCountNotOpenException.class);
    }

    @Test
    void encerrar_aprovadaOuParcial_comQuemAprovou() {
        ContagemCega aprovada = aberta(false).enviar(T).encerrar(false, "gerente", T);
        assertThat(aprovada.status()).isEqualTo(StockCountStatus.APROVADA);
        assertThat(aprovada.approvedBy()).isEqualTo("gerente");
        assertThat(aprovada.approvedAt()).isEqualTo(T);
        assertThat(aberta(false).enviar(T).encerrar(true, "gerente", T).status()).isEqualTo(StockCountStatus.PARCIAL);
        assertThatThrownBy(() -> aprovada.encerrar(false, "gerente", T))
                .isInstanceOf(StockCountNotOpenException.class);
    }
}
