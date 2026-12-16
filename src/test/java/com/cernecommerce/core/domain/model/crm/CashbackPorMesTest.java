package com.cernecommerce.core.domain.model.crm;

import com.cernecommerce.core.domain.model.crm.CashbackPorPedido.Lancamento;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CashbackPorMesTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 12, 14);

    private static Lancamento l(String tipo, String valor, String em) {
        return new Lancamento(1L, tipo, 1L, "1", null, null, null, null, new BigDecimal(valor), Instant.parse(em),
                Instant.parse(em), null, null, false);
    }

    @Test
    void sempreOsMesesPedidos_doMaisAntigoAoAtual() {
        List<CashbackPorMes> meses = CashbackPorMes.agrupar(List.of(), HOJE, 12);

        assertThat(meses).hasSize(12);
        assertThat(meses.get(0).mes()).isEqualTo("2026-01");
        assertThat(meses.get(11).mes()).isEqualTo("2026-12");
        assertThat(meses.get(11).ganho()).isEqualByComparingTo("0");
    }

    @Test
    void somaPorTipo_comValoresPositivos_eSemOEstorno() {
        List<CashbackPorMes> meses = CashbackPorMes.agrupar(List.of(
                l("EARNED", "5.00", "2026-12-02T15:00:00Z"),
                l("REDEEMED", "-3.00", "2026-12-03T15:00:00Z"),
                l("REDEMPTION_REVERSED", "1.00", "2026-12-04T15:00:00Z"),
                l("EXPIRED", "-0.50", "2026-12-05T15:00:00Z"),
                l("REVERSED", "-5.00", "2026-12-06T15:00:00Z")), HOJE, 2);

        assertThat(meses.get(1).ganho()).isEqualByComparingTo("5.00");
        assertThat(meses.get(1).usado()).isEqualByComparingTo("2.00");
        assertThat(meses.get(1).expirado()).isEqualByComparingTo("0.50");
    }

    @Test
    void mesDaLoja_eNaoDoUtc() {
        // 1º de dezembro, 01:00 em UTC, ainda é 30 de novembro em São Paulo.
        List<CashbackPorMes> meses = CashbackPorMes.agrupar(List.of(l("EARNED", "1.00", "2026-12-01T01:00:00Z")),
                HOJE, 2);

        assertThat(meses.get(0).mes()).isEqualTo("2026-11");
        assertThat(meses.get(0).ganho()).isEqualByComparingTo("1.00");
        assertThat(meses.get(1).ganho()).isEqualByComparingTo("0");
    }

    @Test
    void inicioDaJanela() {
        assertThat(CashbackPorMes.inicio(HOJE, 12)).isEqualTo(LocalDate.of(2026, 1, 1));
        assertThat(CashbackPorMes.inicio(HOJE, 1)).isEqualTo(LocalDate.of(2026, 12, 1));
    }
}
