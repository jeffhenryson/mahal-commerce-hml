package com.cernecommerce.core.domain.model.crm;

import com.cernecommerce.core.domain.model.crm.CalculadoraRfm.Compra;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CalculadoraRfmTest {

    /** 16/12/2026, meio-dia na loja. */
    private static final Instant AGORA = Instant.parse("2026-12-16T15:00:00Z");

    private static List<Compra> compras(String valor, int... diasAtras) {
        return Arrays.stream(diasAtras).mapToObj(d -> new Compra(1L, AGORA.minus(Duration.ofDays(d)),
                new BigDecimal(valor))).toList();
    }

    private static MetricasCliente calcular(List<Compra> compras, CortesRfm cortes) {
        return CalculadoraRfm.calcular(1L, compras, cortes, AGORA);
    }

    /** Cortes em que a nota é fácil de prever: 10/20/30/40 dias, 1/2/3/4 pedidos, 100/200/300/400 reais. */
    private static CortesRfm cortes() {
        return new CortesRfm(numeros(10, 20, 30, 40), numeros(1, 2, 3, 4), numeros(100, 200, 300, 400),
                BigDecimal.TEN, AGORA);
    }

    private static List<BigDecimal> numeros(long... n) {
        return Arrays.stream(n).mapToObj(BigDecimal::valueOf).toList();
    }

    @Test
    void mesmoNumeroDePedidos_mesmoF_aindaQueQuaseTodosEmpatem() {
        List<List<Compra>> base = new ArrayList<>();
        for (int i = 0; i < 9; i++) {
            base.add(compras("50.00", 40 + i));
        }
        base.add(compras("50.00", 5, 45, 90));
        CortesRfm cortes = CalculadoraRfm.cortes(base, AGORA);

        assertThat(base.subList(0, 9)).extracting(c -> calcular(c, cortes).f()).containsOnly(1);
        assertThat(calcular(base.get(9), cortes).f()).isEqualTo(5);
        // Mesmo gasto, mesma nota; e quem comprou há menos tempo tem o maior R.
        assertThat(base.subList(0, 9)).extracting(c -> calcular(c, cortes).m()).containsOnly(1);
        assertThat(calcular(base.get(9), cortes).r()).isEqualTo(5);
        assertThat(cortes.ticketMedioLoja()).isEqualByComparingTo("50.00");
    }

    @Test
    void as25Combinacoes_caemEmUmSegmentoSo() {
        EnumSet<SegmentoRfm> vistos = EnumSet.noneOf(SegmentoRfm.class);
        for (int r = 1; r <= 5; r++) {
            for (int f = 1; f <= 5; f++) {
                vistos.add(SegmentoRfm.dasNotas(r, f));
            }
        }
        assertThat(vistos).containsExactlyInAnyOrder(SegmentoRfm.CAMPEOES, SegmentoRfm.FIEIS, SegmentoRfm.PROMISSORES,
                SegmentoRfm.PRECISAM_ATENCAO, SegmentoRfm.EM_RISCO, SegmentoRfm.HIBERNANDO);
        assertThat(SegmentoRfm.dasNotas(4, 4)).isEqualTo(SegmentoRfm.CAMPEOES);
        assertThat(SegmentoRfm.dasNotas(5, 3)).isEqualTo(SegmentoRfm.FIEIS);
        assertThat(SegmentoRfm.dasNotas(3, 5)).isEqualTo(SegmentoRfm.FIEIS);
        assertThat(SegmentoRfm.dasNotas(4, 2)).isEqualTo(SegmentoRfm.PROMISSORES);
        assertThat(SegmentoRfm.dasNotas(3, 2)).isEqualTo(SegmentoRfm.PRECISAM_ATENCAO);
        assertThat(SegmentoRfm.dasNotas(2, 3)).isEqualTo(SegmentoRfm.EM_RISCO);
        assertThat(SegmentoRfm.dasNotas(2, 2)).isEqualTo(SegmentoRfm.HIBERNANDO);
    }

    @Test
    void semCompras_perdidoENovo() {
        MetricasCliente nunca = calcular(List.of(), cortes());
        assertThat(nunca.segmento()).isEqualTo(SegmentoRfm.SEM_COMPRAS);
        assertThat(nunca.r()).isNull();

        // 365 dias ainda está na janela, com notas; 366 é PERDIDOS, sem notas.
        assertThat(calcular(compras("10", 365), cortes()).segmento()).isEqualTo(SegmentoRfm.HIBERNANDO);
        MetricasCliente perdido = calcular(compras("10", 366, 400), cortes());
        assertThat(perdido.segmento()).isEqualTo(SegmentoRfm.PERDIDOS);
        assertThat(perdido.r()).isNull();
        assertThat(perdido.f()).isNull();
        assertThat(perdido.m()).isNull();
        assertThat(perdido.pedidos12m()).isZero();
        assertThat(perdido.ticketMedio()).isEqualByComparingTo("10");

        MetricasCliente novo = calcular(compras("10", 30, 2, 1, 0, 0, 0), cortes());
        assertThat(novo.segmento()).isEqualTo(SegmentoRfm.NOVOS);
        assertThat(novo.f()).isEqualTo(5);
        assertThat(calcular(compras("10", 31, 2, 1, 0, 0, 0), cortes()).segmento()).isEqualTo(SegmentoRfm.CAMPEOES);
    }

    @Test
    void ritmo_medianaEntreDiasDistintos() {
        // Dias 0, 10, 20 e 80 atrás: intervalos 10, 10 e 60.
        MetricasCliente m = calcular(compras("10", 0, 0, 10, 20, 80), cortes());
        assertThat(m.intervaloMedianoDias()).isEqualTo(10);
        assertThat(m.proximaCompraEsperada()).isEqualTo(LocalDate.parse("2026-12-26"));

        // Número par de intervalos (7 e 10): a média deles, arredondada.
        assertThat(calcular(compras("10", 0, 7, 17), cortes()).intervaloMedianoDias()).isEqualTo(9);
        // Três pedidos em dois dias não formam ritmo.
        assertThat(calcular(compras("10", 0, 0, 10), cortes()).intervaloMedianoDias()).isNull();
    }

    @Test
    void valores_porJanela() {
        List<Compra> compras = new ArrayList<>(compras("100.00", 400));
        compras.addAll(compras("30.00", 91));
        compras.addAll(compras("20.00", 90, 1));
        MetricasCliente m = calcular(compras, cortes());

        assertThat(m.primeiroPedidoValor()).isEqualByComparingTo("100");
        assertThat(m.pedidos12m()).isEqualTo(3);
        assertThat(m.gasto12m()).isEqualByComparingTo("70");
        assertThat(m.gasto90d()).isEqualByComparingTo("40");
        assertThat(m.ticketMedio()).isEqualByComparingTo("42.50");
    }

    @Test
    void baseVazia_naoQuebra() {
        CortesRfm cortes = CalculadoraRfm.cortes(List.of(), AGORA);
        assertThat(cortes.recencia()).isEmpty();
        assertThat(cortes.ticketMedioLoja()).isEqualByComparingTo("0");
        assertThat(calcular(compras("10", 1), cortes).segmento()).isEqualTo(SegmentoRfm.NOVOS);
    }
}
