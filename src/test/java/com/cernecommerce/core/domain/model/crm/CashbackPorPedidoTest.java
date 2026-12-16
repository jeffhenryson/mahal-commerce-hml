package com.cernecommerce.core.domain.model.crm;

import com.cernecommerce.core.domain.model.crm.CashbackPorPedido.Lancamento;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CashbackPorPedidoTest {

    private static final Instant T0 = Instant.parse("2026-12-01T20:00:00Z");

    private static Lancamento ganho(long id, Long orderId, String valor, Instant em, boolean anulado) {
        return new Lancamento(id, "EARNED", orderId, orderId == null ? null : "0000" + orderId, id + 100, "SESS-1",
                "Sessão Tradicional", new BigDecimal("1.000"), new BigDecimal(valor), em, em.plusSeconds(3600),
                em.plusSeconds(86400), null, anulado);
    }

    private static Lancamento estorno(long id, Long orderId, String valor, Instant em, String motivo) {
        return new Lancamento(id, "REVERSED", orderId, "0000" + orderId, null, null, null, null,
                new BigDecimal(valor), em, em, null, motivo, false);
    }

    @Test
    void duasSessoesNoMesmoPedido_umaLinhaComDoisItens() {
        List<CashbackPorPedido> linhas = CashbackPorPedido.agrupar(List.of(
                ganho(1, 3943L, "0.75", T0, false), ganho(2, 3943L, "0.75", T0.plusSeconds(5), false)));

        assertThat(linhas).singleElement().satisfies(l -> {
            assertThat(l.chave()).isEqualTo("3943:EARNED");
            assertThat(l.total()).isEqualByComparingTo("1.50");
            assertThat(l.em()).isEqualTo(T0);
            assertThat(l.revogavel()).isTrue();
            assertThat(l.itens()).hasSize(2);
            assertThat(l.itens().get(0).quantidade().toPlainString()).isEqualTo("1");
        });
    }

    @Test
    void ganhoTodoAnulado_naoRevogavel_eOEstornoTrazOMotivo() {
        List<CashbackPorPedido> linhas = CashbackPorPedido.agrupar(List.of(
                ganho(1, 3943L, "0.75", T0, true), ganho(2, 3943L, "0.75", T0, true),
                estorno(3, 3943L, "-0.75", T0.plusSeconds(60), "Venda cancelada"),
                estorno(4, 3943L, "-0.75", T0.plusSeconds(60), "Venda cancelada")));

        assertThat(linhas).extracting(CashbackPorPedido::chave).containsExactly("3943:REVERSED", "3943:EARNED");
        assertThat(linhas.get(0).total()).isEqualByComparingTo("-1.50");
        assertThat(linhas.get(0).motivo()).isEqualTo("Venda cancelada");
        assertThat(linhas.get(0).revogavel()).isFalse();
        assertThat(linhas.get(1).total()).isEqualByComparingTo("1.50");
        assertThat(linhas.get(1).revogavel()).isFalse();
    }

    @Test
    void umItemAnuladoEOutroNao_continuaRevogavel() {
        List<CashbackPorPedido> linhas = CashbackPorPedido.agrupar(List.of(
                ganho(1, 7L, "1.00", T0, true), ganho(2, 7L, "2.00", T0, false)));

        assertThat(linhas.get(0).revogavel()).isTrue();
        assertThat(linhas.get(0).itens()).extracting(CashbackPorPedido.ItemCashback::anulado)
                .containsExactly(true, false);
    }

    @Test
    void lancamentoSemPedido_ficaEmLinhaPropria() {
        List<CashbackPorPedido> linhas = CashbackPorPedido.agrupar(List.of(
                ganho(1, null, "1.00", T0, false), ganho(2, null, "1.00", T0, false)));

        assertThat(linhas).extracting(CashbackPorPedido::chave).containsExactly("E2:EARNED", "E1:EARNED");
    }

    @Test
    void doMaisRecenteAoMaisAntigo() {
        List<CashbackPorPedido> linhas = CashbackPorPedido.agrupar(List.of(
                ganho(1, 1L, "1.00", T0, false), ganho(2, 2L, "1.00", T0.plusSeconds(10), false)));

        assertThat(linhas).extracting(CashbackPorPedido::orderId).containsExactly(2L, 1L);
    }
}
