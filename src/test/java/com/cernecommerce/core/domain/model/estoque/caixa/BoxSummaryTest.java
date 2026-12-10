package com.cernecommerce.core.domain.model.estoque.caixa;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class BoxSummaryTest {

    private static final Instant T = Instant.parse("2026-12-01T12:00:00Z");

    @Test
    void qa1_depoisDeVenderUm() {
        // 3 caixas (12, 12, 8), vendeu 1: a de 12 mais antiga está aberta com 11.
        StockBox aberta = StockBox.fechada("X", 1L, 12, null, null, T).withId(1L).withCode("CX-0001")
                .abrir(BoxOpenReason.VENDA, "ana", null, null, T).consumir(1, T);
        StockBox f2 = StockBox.fechada("X", 1L, 12, null, null, T).withId(2L).withCode("CX-0002");
        StockBox f3 = StockBox.fechada("X", 1L, 8, null, null, T).withId(3L).withCode("CX-0003");

        BoxSummary s = BoxSummary.de(new BigDecimal("31"), List.of(aberta, f2, f3));

        assertThat(s.closed()).isEqualTo(2);
        assertThat(s.closedUnits()).isEqualTo(20);
        assertThat(s.open()).containsExactly(new BoxSummary.Open("CX-0001", 11, 12));
        assertThat(s.loose()).isEqualByComparingTo("0");
    }

    @Test
    void semCaixas_tudoSolto_eIgnoraInativas() {
        StockBox vazia = StockBox.fechada("X", 1L, 12, null, null, T).desligarControle(T);
        BoxSummary s = BoxSummary.de(new BigDecimal("5"), List.of(vazia));
        assertThat(s.closed()).isZero();
        assertThat(s.open()).isEmpty();
        assertThat(s.loose()).isEqualByComparingTo("5");
    }

    @Test
    void saldoNulo_valeZero() {
        assertThat(BoxSummary.de(null, List.of()).loose()).isEqualByComparingTo("0");
    }
}
