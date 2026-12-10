package com.cernecommerce.core.domain.model.estoque.contagem;

import com.cernecommerce.core.domain.model.loja.DiaComercial;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/** §2.7: agregação das perdas. Horários em UTC; a loja está em UTC−3. */
class PerdasTest {

    private static final Instant DESDE = Instant.parse("2026-12-01T03:00:00Z");
    private static final Instant ATE = Instant.parse("2026-12-05T03:00:00Z");

    private static Perdas.Perda perda(String sku, Long categoria, String custo, Instant at, Instant desde) {
        return perda(sku, categoria, custo, false, at, desde);
    }

    private static Perdas.Perda perda(String sku, Long categoria, String custo, boolean semCusto, Instant at,
            Instant desde) {
        return new Perdas.Perda(1L, sku, "Produto " + sku, categoria, categoria == null ? "Sem categoria" : "Cat",
                new BigDecimal("10"), new BigDecimal(custo), new BigDecimal(custo).multiply(BigDecimal.TWO), semCusto,
                at, desde, ATE);
    }

    private static Perdas.Sessao sessao(Long deposito, String operador, String inicio, String fim) {
        return new Perdas.Sessao(deposito, operador, Instant.parse(inicio), fim == null ? null : Instant.parse(fim));
    }

    private static Perdas apurar(List<Perdas.Perda> perdas, Perdas.Sessao... sessoes) {
        return Perdas.apurar(perdas, List.of(sessoes), List.of(), DiaComercial.ZONA_LOJA);
    }

    @Test
    void semPerdas_tudoZeradoEVazio() {
        Perdas p = apurar(List.of());
        assertThat(p.totalCost()).isEqualByComparingTo("0");
        assertThat(p.byPeriod()).isEmpty();
        assertThat(p.byShift()).isEmpty();
    }

    @Test
    void sessaoQueViraAMeiaNoite_divideEntreNoiteEMadrugada() {
        // 20h às 2h locais: 4h de noite e 2h de madrugada.
        Perdas p = apurar(List.of(perda("A", 1L, "90.00", ATE, DESDE)),
                sessao(1L, "ana", "2026-12-02T23:00:00Z", "2026-12-03T05:00:00Z"));
        assertThat(p.byShift()).extracting(Perdas.PorTurno::shift, Perdas.PorTurno::cost)
                .containsExactly(tuple(Turno.NOITE, new BigDecimal("60.00")),
                        tuple(Turno.MADRUGADA, new BigDecimal("30.00")));
        assertThat(p.byOperator()).singleElement().satisfies(o -> {
            assertThat(o.username()).isEqualTo("ana");
            assertThat(o.cost()).isEqualByComparingTo("90");
            assertThat(o.units()).isEqualByComparingTo("10");
        });
    }

    @Test
    void operadores_dividemPeloTempo_eSoOTrechoDentroDoIntervaloConta() {
        Perdas p = apurar(List.of(perda("A", 1L, "100.00", ATE, DESDE)),
                // Começou antes do intervalo: só 3h contam.
                sessao(1L, "ana", "2026-12-01T00:00:00Z", "2026-12-01T06:00:00Z"),
                sessao(1L, "bob", "2026-12-02T15:00:00Z", "2026-12-02T16:00:00Z"),
                sessao(2L, "outraLoja", "2026-12-02T15:00:00Z", "2026-12-02T20:00:00Z"));
        assertThat(p.byOperator()).extracting(Perdas.PorOperador::username, Perdas.PorOperador::cost)
                .containsExactly(tuple("ana", new BigDecimal("75.00")), tuple("bob", new BigDecimal("25.00")));
    }

    @Test
    void sessaoEsquecidaAberta_contaNoMaximo16Horas() {
        Perdas p = apurar(List.of(perda("A", 1L, "100.00", ATE, DESDE)),
                sessao(1L, "esquecida", "2026-12-01T15:00:00Z", null),
                sessao(1L, "bob", "2026-12-03T15:00:00Z", "2026-12-03T19:00:00Z"));
        assertThat(p.byOperator()).extracting(Perdas.PorOperador::username, Perdas.PorOperador::cost)
                .containsExactly(tuple("esquecida", new BigDecimal("80.00")), tuple("bob", new BigDecimal("20.00")));
    }

    @Test
    void primeiraContagemDoSku_entraNoTotal_eNaoApontaNinguem() {
        Perdas p = apurar(List.of(perda("A", 1L, "100.00", ATE, null)),
                sessao(1L, "ana", "2026-12-02T15:00:00Z", "2026-12-02T16:00:00Z"));
        assertThat(p.totalCost()).isEqualByComparingTo("100");
        assertThat(p.totalSale()).isEqualByComparingTo("200");
        assertThat(p.byOperator()).isEmpty();
        assertThat(p.byShift()).isEmpty();
    }

    @Test
    void porDia_usaODiaDaLoja_eSomaOMesmoDia() {
        Perdas p = apurar(List.of(
                // 22h de 1/12 na loja.
                perda("A", 1L, "10.00", Instant.parse("2026-12-02T01:00:00Z"), null),
                perda("B", 1L, "5.00", Instant.parse("2026-12-01T15:00:00Z"), null),
                perda("C", 1L, "1.00", Instant.parse("2026-12-02T03:00:00Z"), null)));
        assertThat(p.byPeriod()).extracting(Perdas.PorDia::date, Perdas.PorDia::cost).containsExactly(
                tuple(LocalDate.of(2026, 12, 1), new BigDecimal("15.00")),
                tuple(LocalDate.of(2026, 12, 2), new BigDecimal("1.00")));
    }

    @Test
    void produtosECategorias_agrupam_comSemCategoria() {
        Perdas p = apurar(List.of(perda("A", 1L, "10.00", ATE, null), perda("A", 1L, "20.00", DESDE, null),
                perda("B", null, "50.00", ATE, null)));
        assertThat(p.topProducts()).extracting(Perdas.PorProduto::sku, Perdas.PorProduto::times)
                .containsExactly(tuple("B", 1), tuple("A", 2));
        assertThat(p.byCategory()).extracting(Perdas.PorCategoria::categoryId, Perdas.PorCategoria::cost)
                .containsExactly(tuple(null, new BigDecimal("50.00")), tuple(1L, new BigDecimal("30.00")));
    }

    @Test
    void semCusto_contaCadaProdutoUmaVez() {
        Perdas p = apurar(List.of(perda("A", 1L, "0.00", true, ATE, null), perda("A", 1L, "0.00", true, DESDE, null),
                perda("B", 1L, "0.00", true, ATE, null), perda("C", 1L, "10.00", ATE, null)));
        assertThat(p.productsWithoutCost()).isEqualTo(2);
        assertThat(p.totalCost()).isEqualByComparingTo("10");
    }

    @Test
    void topProdutos_soOsDezMaiores() {
        Perdas p = apurar(IntStream.rangeClosed(1, 12)
                .mapToObj(i -> perda("P" + i, 1L, i + ".00", ATE, null)).toList());
        assertThat(p.topProducts()).hasSize(10);
        assertThat(p.topProducts().getFirst().sku()).isEqualTo("P12");
    }

    @Test
    void turnos_seisHorasCada() {
        assertThat(Turno.de(LocalTime.of(0, 0))).isEqualTo(Turno.MADRUGADA);
        assertThat(Turno.de(LocalTime.of(5, 59))).isEqualTo(Turno.MADRUGADA);
        assertThat(Turno.de(LocalTime.of(6, 0))).isEqualTo(Turno.MANHA);
        assertThat(Turno.de(LocalTime.of(12, 0))).isEqualTo(Turno.TARDE);
        assertThat(Turno.de(LocalTime.of(23, 59))).isEqualTo(Turno.NOITE);
    }
}
