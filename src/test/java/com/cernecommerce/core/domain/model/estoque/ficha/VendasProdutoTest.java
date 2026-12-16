package com.cernecommerce.core.domain.model.estoque.ficha;

import com.cernecommerce.core.domain.model.estoque.ficha.VendasProduto.Granularidade;
import com.cernecommerce.core.domain.model.estoque.ficha.VendasProduto.Linha;
import com.cernecommerce.core.domain.model.loja.DiaComercial;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Contas das vendas da ficha do produto (PROMPT_BACKEND_CRM_FICHAS, fatia D2). */
class VendasProdutoTest {

    /** O dia vira às 6h, no fuso da loja (UTC-3). */
    private static final DiaComercial DIA = new DiaComercial(LocalTime.of(6, 0));

    private static Linha linha(long pedido, String em, Long cliente, String unidades, String receita, String custo) {
        return new Linha(pedido, Instant.parse(em), "BALCAO", cliente, cliente == null ? null : "Cliente " + cliente,
                new BigDecimal(unidades), new BigDecimal(receita), custo == null ? null : new BigDecimal(custo));
    }

    private static VendasProduto calcular(String de, String ate, Linha... linhas) {
        return VendasProduto.calcular(LocalDate.parse(de), LocalDate.parse(ate), DIA, List.of(linhas), List.of(),
                null);
    }

    @Test
    void madrugadaContaNoDiaAnterior_masOHorarioEODoRelogio() {
        // 01:30 de 11/12 na loja: ainda é o dia comercial 10.
        VendasProduto v = calcular("2026-12-10", "2026-12-12", linha(1, "2026-12-11T04:30:00Z", null, "2", "80", null));
        assertThat(v.serie().granularidade()).isEqualTo(Granularidade.DIA);
        assertThat(v.serie().pontos()).hasSize(3);
        assertThat(v.serie().pontos().get(0).unidades()).isEqualByComparingTo("2");
        assertThat(v.horarios().get(1).unidades()).isEqualByComparingTo("2");
        assertThat(v.horarios().get(22).unidades()).isEqualByComparingTo("0");
    }

    @Test
    void granularidade_porTamanhoDaJanela_comZeros() {
        // 31 dias: dia. 32 a 91: semana. Acima: mês.
        assertThat(calcular("2026-12-01", "2026-12-31").serie().granularidade()).isEqualTo(Granularidade.DIA);
        VendasProduto semanas = calcular("2026-10-07", "2026-12-15");
        assertThat(semanas.serie().granularidade()).isEqualTo(Granularidade.SEMANA);
        // 07/10/2026 é quarta: a primeira semana começa na segunda, dia 5.
        assertThat(semanas.serie().pontos().get(0).inicio()).isEqualTo(LocalDate.of(2026, 10, 5));
        assertThat(semanas.serie().pontos()).hasSize(11)
                .allSatisfy(p -> assertThat(p.unidades()).isEqualByComparingTo("0"));
        VendasProduto meses = calcular("2026-01-15", "2026-12-15");
        assertThat(meses.serie().granularidade()).isEqualTo(Granularidade.MES);
        assertThat(meses.serie().pontos()).hasSize(12);
    }

    @Test
    void lucroSoDoQueTemCusto_eJanelaAnteriorSeparada() {
        VendasProduto v = calcular("2026-12-10", "2026-12-12",
                linha(1, "2026-12-10T15:00:00Z", 7L, "2", "80", "10"),
                linha(1, "2026-12-10T15:00:00Z", 7L, "1", "20", null),
                linha(2, "2026-12-08T15:00:00Z", 7L, "5", "200", "10"));
        assertThat(v.totais().pedidos()).isEqualTo(1);
        assertThat(v.totais().faturamento()).isEqualByComparingTo("100");
        assertThat(v.totais().lucro()).isEqualByComparingTo("60");
        assertThat(v.totais().margemPercent()).isEqualByComparingTo("75");
        assertThat(v.totais().receitaSemCusto()).isEqualByComparingTo("20");
        assertThat(v.anterior().unidades()).isEqualByComparingTo("5");
    }

    @Test
    void semVenda_percentualELucroNulos() {
        VendasProduto v = calcular("2026-12-10", "2026-12-12");
        assertThat(v.semCadastroPercent()).isNull();
        assertThat(v.totais().lucro()).isNull();
        assertThat(v.totais().margemPercent()).isNull();
        assertThat(v.topClientes()).isEmpty();
    }

    @Test
    void topClientes_tresPorTotal_cadastroExcluidoNaoAparece_masConta() {
        Linha excluido = new Linha(9, Instant.parse("2026-12-10T15:00:00Z"), "BALCAO", 99L, null, BigDecimal.ONE,
                new BigDecimal("999"), null);
        VendasProduto v = calcular("2026-12-10", "2026-12-12", excluido,
                linha(1, "2026-12-10T15:00:00Z", 1L, "1", "10", null),
                linha(2, "2026-12-10T15:00:00Z", 2L, "1", "40", null),
                linha(3, "2026-12-10T15:00:00Z", 3L, "1", "30", null),
                linha(4, "2026-12-10T15:00:00Z", 4L, "1", "20", null));
        assertThat(v.topClientes()).extracting(VendasProduto.TopClienteProduto::customerId)
                .containsExactly(2L, 3L, 4L);
        assertThat(v.semCadastroPercent()).isEqualByComparingTo("0");
    }
}
