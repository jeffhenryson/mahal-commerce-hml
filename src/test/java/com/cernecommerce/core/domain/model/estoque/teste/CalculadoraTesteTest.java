package com.cernecommerce.core.domain.model.estoque.teste;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * PROMPT_BACKEND_PRODUTOS_EM_TESTE §2 e §9: o caso de validação precisa bater (1ª venda em 2 dias, média 5,5,
 * 60% → Aprovar; com o reembolso de 1 un. de 04/12, média 5,0 e 50% → Observar).
 */
class CalculadoraTesteTest {

    private static final ZoneId SP = ZoneId.of("America/Sao_Paulo");
    private static final String SKU = "ESS-MENTA";

    private static Instant em(int mes, int dia) {
        return LocalDateTime.of(2026, mes, dia, 14, 0).atZone(SP).toInstant();
    }

    private static BigDecimal q(String v) {
        return new BigDecimal(v);
    }

    private static CalculadoraTeste.Parametros params(Instant ate) {
        return new CalculadoraTeste.Parametros(em(11, 26), null, ate, SP, q("4.00"), Map.of(SKU, q("4")));
    }

    /** 10 un. em 26/11; vendas de 1 em 28/11, 3 em 01/12 e 2 em 04/12, cada dia num pedido. */
    private static List<MovimentoTeste> casoDoPrompt() {
        List<MovimentoTeste> m = new ArrayList<>();
        m.add(MovimentoTeste.lote(SKU, em(11, 26), q("10"), q("4.00")));
        m.add(MovimentoTeste.venda(SKU, em(11, 28), q("1"), "ORDER:1", q("10.00"), 1L, q("10.00")));
        m.add(MovimentoTeste.venda(SKU, em(12, 1), q("3"), "ORDER:2", q("10.00"), 2L, q("50.00")));
        m.add(MovimentoTeste.venda(SKU, em(12, 4), q("2"), "ORDER:3", q("10.00"), 3L, q("20.00")));
        return m;
    }

    @Test
    void casoDeValidacao_primeiraVenda2Dias_media5e5_mediana5_60porcento() {
        TesteMetricas m = CalculadoraTeste.calcular(casoDoPrompt(), params(em(12, 8))).metricas();

        assertThat(m.loteQtd()).isEqualByComparingTo("10");
        assertThat(m.vendidos()).isEqualByComparingTo("6");
        assertThat(m.restantes()).isEqualByComparingTo("4");
        assertThat(m.horasAte1aVenda()).isEqualByComparingTo("48");
        assertThat(m.primeiraVendaEm()).isEqualTo(em(11, 28));
        assertThat(m.tempoMedioDias()).isEqualByComparingTo("5.5");
        assertThat(m.tempoMedianoDias()).isEqualByComparingTo("5");
        assertThat(m.maisLentaDias()).isEqualByComparingTo("8");
        assertThat(m.percentVendido()).isEqualByComparingTo("60");
        assertThat(m.metadeEm()).as("4 vendidas até 01/12; a 5ª saiu em 04/12").isEqualTo(em(12, 4));
        assertThat(m.esgotouEm()).isNull();
        assertThat(m.percent30d()).as("o teste ainda não fez 30 dias").isNull();
        assertThat(m.receita()).isEqualByComparingTo("60.00");
        assertThat(m.custo()).isEqualByComparingTo("24.00");
        assertThat(m.lucro()).isEqualByComparingTo("36.00");
        assertThat(m.margemPercent()).isEqualByComparingTo("60");
        assertThat(m.ticketMedio()).isCloseTo(q("26.6667"), within(q("0.0001")));
        // 6 vendidos em 12 dias → 3,5 por semana; 4 restantes a 0,5/dia → 8 dias.
        assertThat(m.ritmoSemanal()).isEqualByComparingTo("3.5");
        assertThat(m.projecaoEsgotarDias()).isEqualByComparingTo("8");

        Instant vence = em(11, 26).plusSeconds(30L * 86_400);
        assertThat(RegrasTeste.vereditoSugerido(m, EstoqueConfig.PADRAO, vence)).isEqualTo(TesteVeredito.APROVADO);
    }

    @Test
    void reembolsoDeUmaUnidadeDe04_12_desfazAVendaMaisRecenteDoPedido_media5_50porcento() {
        List<MovimentoTeste> movimentos = casoDoPrompt();
        movimentos.add(MovimentoTeste.devolucao(SKU, em(12, 5), q("1"), "ORDER:3"));

        TesteMetricas m = CalculadoraTeste.calcular(movimentos, params(em(12, 8))).metricas();

        assertThat(m.vendidos()).isEqualByComparingTo("5");
        assertThat(m.devolvidos()).isEqualByComparingTo("1");
        assertThat(m.restantes()).isEqualByComparingTo("5");
        assertThat(m.tempoMedioDias()).isEqualByComparingTo("5");
        assertThat(m.maisLentaDias()).isEqualByComparingTo("8");
        assertThat(m.percentVendido()).isEqualByComparingTo("50");

        Instant vence = em(11, 26).plusSeconds(30L * 86_400);
        assertThat(RegrasTeste.vereditoSugerido(m, EstoqueConfig.PADRAO, vence)).isEqualTo(TesteVeredito.OBSERVAR);
    }

    @Test
    void devolucaoDeVendaQueNaoEDoTeste_naoMexeEmNada() {
        List<MovimentoTeste> movimentos = casoDoPrompt();
        movimentos.add(MovimentoTeste.devolucao(SKU, em(12, 5), q("1"), "ORDER:99"));

        TesteMetricas m = CalculadoraTeste.calcular(movimentos, params(em(12, 8))).metricas();

        assertThat(m.vendidos()).isEqualByComparingTo("6");
        assertThat(m.devolvidos()).isEqualByComparingTo("0");
    }

    @Test
    void foraDeVenda_consomeAUnidadeMaisAntigaSemGerarTempo() {
        List<MovimentoTeste> movimentos = new ArrayList<>();
        movimentos.add(MovimentoTeste.lote(SKU, em(11, 26), q("2"), q("4.00")));
        movimentos.add(MovimentoTeste.lote(SKU, em(11, 28), q("2"), q("4.00")));
        movimentos.add(MovimentoTeste.foraDeVenda(SKU, em(11, 29), q("2")));
        movimentos.add(MovimentoTeste.venda(SKU, em(11, 30), q("1"), "ORDER:1", q("10.00"), 1L, q("10.00")));

        TesteMetricas m = CalculadoraTeste.calcular(movimentos, params(em(12, 1))).metricas();

        assertThat(m.foraDeVenda()).isEqualByComparingTo("2");
        assertThat(m.restantes()).isEqualByComparingTo("1");
        assertThat(m.tempoMedioDias()).as("casou com a entrada de 28/11, não com a de 26/11").isEqualByComparingTo("2");
        assertThat(m.percentVendido()).isEqualByComparingTo("25");
    }

    @Test
    void loteQueEsgota_marcaEsgotouEDias_ePercent30dSaiMesmoAntesDe30Dias() {
        List<MovimentoTeste> movimentos = new ArrayList<>();
        movimentos.add(MovimentoTeste.lote(SKU, em(11, 26), q("3"), q("4.00")));
        movimentos.add(MovimentoTeste.venda(SKU, em(11, 30), q("1"), "ORDER:1", q("10.00"), 1L, q("10.00")));
        movimentos.add(MovimentoTeste.venda(SKU, em(12, 5), q("2"), "ORDER:2", q("10.00"), 2L, q("20.00")));

        TesteMetricas m = CalculadoraTeste.calcular(movimentos, params(em(12, 6))).metricas();

        assertThat(m.esgotouEm()).isEqualTo(em(12, 5));
        assertThat(m.diasAteEsgotar()).isEqualByComparingTo("9");
        assertThat(m.restantes()).isEqualByComparingTo("0");
        assertThat(m.projecaoEsgotarDias()).isNull();
        assertThat(m.percent30d()).isEqualByComparingTo("100");

        Instant vence = em(11, 26).plusSeconds(30L * 86_400);
        assertThat(RegrasTeste.vereditoSugerido(m, EstoqueConfig.PADRAO, vence)).isEqualTo(TesteVeredito.APROVADO);
    }

    @Test
    void loteFechado_entradaDepoisDoFechamentoNaoEntra() {
        List<MovimentoTeste> movimentos = casoDoPrompt();
        movimentos.add(MovimentoTeste.lote(SKU, em(12, 6), q("20"), q("4.00")));

        CalculadoraTeste.Parametros fechado = new CalculadoraTeste.Parametros(em(11, 26), em(12, 5), em(12, 8), SP,
                q("4.00"), Map.of(SKU, q("24")));
        TesteMetricas m = CalculadoraTeste.calcular(movimentos, fechado).metricas();

        assertThat(m.loteQtd()).isEqualByComparingTo("10");
        assertThat(m.percentVendido()).isEqualByComparingTo("60");
    }

    @Test
    void semEntrada_usaOSaldoQueOProdutoTinhaNoInicio() {
        List<MovimentoTeste> movimentos = List.of(
                MovimentoTeste.venda(SKU, em(11, 28), q("2"), "ORDER:1", q("10.00"), 1L, q("20.00")));
        // Saldo de hoje 3 + 2 vendidos = 5 no início.
        CalculadoraTeste.Parametros p = new CalculadoraTeste.Parametros(em(11, 26), null, em(12, 1), SP, q("4.00"),
                Map.of(SKU, q("3")));

        TesteMetricas m = CalculadoraTeste.calcular(movimentos, p).metricas();

        assertThat(m.loteQtd()).isEqualByComparingTo("5");
        assertThat(m.restantes()).isEqualByComparingTo("3");
        assertThat(m.tempoMedioDias()).isEqualByComparingTo("2");
        assertThat(m.custo()).isEqualByComparingTo("8.00");
    }

    @Test
    void variantes_temFilasProprias_eOProdutoSomaAsDuas() {
        List<MovimentoTeste> movimentos = List.of(
                MovimentoTeste.lote("V-A", em(11, 26), q("2"), q("4.00")),
                MovimentoTeste.lote("V-B", em(11, 27), q("2"), q("4.00")),
                MovimentoTeste.venda("V-B", em(11, 29), q("1"), "ORDER:1", q("10.00"), 1L, q("10.00")));
        CalculadoraTeste.Parametros p = new CalculadoraTeste.Parametros(em(11, 26), null, em(12, 1), SP, q("4.00"),
                Map.of("V-A", q("2"), "V-B", q("1")));

        TesteMetricas m = CalculadoraTeste.calcular(movimentos, p).metricas();

        assertThat(m.loteQtd()).isEqualByComparingTo("4");
        assertThat(m.tempoMedioDias()).as("a venda da V-B casa com a entrada da V-B").isEqualByComparingTo("2");
    }

    @Test
    void serie_umPontoPorDia_comOFimDoDia() {
        List<TesteSerieDia> serie = CalculadoraTeste.calcular(casoDoPrompt(), params(em(12, 1))).serie();

        assertThat(serie).hasSize(6);
        assertThat(serie.get(0)).isEqualTo(new TesteSerieDia(LocalDate.of(2026, 11, 26), q("10"), q("0")));
        assertThat(serie.get(2).restantes()).isEqualByComparingTo("9");
        assertThat(serie.get(5).dia()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(serie.get(5).restantes()).isEqualByComparingTo("6");
        assertThat(serie.get(5).vendidos()).isEqualByComparingTo("4");
    }

    @Test
    void semVenda_temposNulos_ritmoZero_semProjecao() {
        List<MovimentoTeste> movimentos = List.of(MovimentoTeste.lote(SKU, em(11, 26), q("10"), q("4.00")));

        TesteMetricas m = CalculadoraTeste.calcular(movimentos, params(em(12, 1))).metricas();

        assertThat(m.tempoMedioDias()).isNull();
        assertThat(m.primeiraVendaEm()).isNull();
        assertThat(m.ritmoSemanal()).isEqualByComparingTo("0");
        assertThat(m.projecaoEsgotarDias()).isNull();
        assertThat(m.margemPercent()).isNull();
        assertThat(m.ticketMedio()).isNull();
        assertThat(RegrasTeste.vereditoSugerido(m, EstoqueConfig.PADRAO, em(12, 26)))
                .isEqualTo(TesteVeredito.REPROVADO);
    }
}
