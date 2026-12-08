package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.pedido.InvalidReportPeriodException;
import com.cernecommerce.core.domain.model.pedido.MarginSummary;
import com.cernecommerce.core.domain.model.pedido.OrderSummary;
import com.cernecommerce.core.domain.model.pedido.TopSeller;
import com.cernecommerce.core.ports.in.OrderReportUseCase;
import com.cernecommerce.core.ports.out.pedido.OrderReportRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderReportServiceTest {

    private static final Instant NOW = Instant.parse("2026-08-12T12:00:00Z");

    @Mock OrderReportRepository orderReportRepository;

    OrderReportService orderReportService;

    @BeforeEach
    void setUp() {
        orderReportService = new OrderReportService(orderReportRepository);
    }

    private static OrderSummary emptySummary() {
        return new OrderSummary(0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                Map.of(), Map.of(), BigDecimal.ZERO, List.of(), List.of());
    }

    @Test
    void getSummary_throwsWhenFromIsAfterTo() {
        Instant from = NOW;
        Instant to = NOW.minusSeconds(3600);

        assertThatThrownBy(() -> orderReportService.getSummary(null, null, null, from, to))
                .isInstanceOf(InvalidReportPeriodException.class);
    }

    @Test
    void getSummary_throwsWhenRangeExceedsMax() {
        Instant from = NOW.minus(400, java.time.temporal.ChronoUnit.DAYS);

        assertThatThrownBy(() -> orderReportService.getSummary(null, null, null, from, NOW))
                .isInstanceOf(InvalidReportPeriodException.class);
    }

    @Test
    void getSummary_delegatesToRepositoryWithTopProductsLimit() {
        Instant from = NOW.minusSeconds(3600);
        when(orderReportRepository.summarize(null, null, null, null, from, NOW, 10)).thenReturn(emptySummary());

        OrderSummary result = orderReportService.getSummary(null, null, null, from, NOW);

        assertThat(result.totalOrders()).isZero();
        verify(orderReportRepository).summarize(eq(null), eq(null), eq(null), eq(null), eq(from), eq(NOW), eq(10));
    }

    @Test
    void getTopProducts_delegatesWithExplicitPeriodAndSort() {
        Instant from = NOW.minusSeconds(3600);
        when(orderReportRepository.findTopProducts(null, null, null, from, NOW, 5, true, null))
                .thenReturn(List.of());

        orderReportService.getTopProducts(null, null, null, from, NOW, 5, true);

        verify(orderReportRepository).findTopProducts(null, null, null, from, NOW, 5, true, null);
    }

    @Test
    void getTopProducts_throwsWhenExplicitPeriodExceedsMax() {
        Instant from = NOW.minus(400, java.time.temporal.ChronoUnit.DAYS);

        assertThatThrownBy(() -> orderReportService.getTopProducts(null, null, null, from, NOW, 10, false))
                .isInstanceOf(InvalidReportPeriodException.class);
    }

    @Test
    void getTopProducts_throwsWhenExplicitFromIsAfterTo() {
        Instant from = NOW;
        Instant to = NOW.minusSeconds(3600);

        assertThatThrownBy(() -> orderReportService.getTopProducts(null, null, null, from, to, 10, false))
                .isInstanceOf(InvalidReportPeriodException.class);
    }

    @Test
    void getTopProducts_defaultsToFullHistoryWhenBothOmitted_withoutMaxRangeCheck() {
        when(orderReportRepository.findTopProducts(any(), any(), any(), any(), any(), anyInt(), anyBoolean(), any()))
                .thenReturn(List.of());

        orderReportService.getTopProducts(null, null, null, null, null, 10, false);

        ArgumentCaptor<Instant> fromCaptor = ArgumentCaptor.forClass(Instant.class);
        ArgumentCaptor<Instant> toCaptor = ArgumentCaptor.forClass(Instant.class);
        verify(orderReportRepository).findTopProducts(eq(null), eq(null), eq(null), fromCaptor.capture(),
                toCaptor.capture(), eq(10), eq(false), eq(null));

        assertThat(fromCaptor.getValue()).isEqualTo(Instant.EPOCH);
        assertThat(toCaptor.getValue()).isCloseTo(Instant.now(), within(5, ChronoUnit.SECONDS));
    }

    @Test
    void getTopProducts_defaultsMissingSideWhenOnlyOneBoundInformed() {
        when(orderReportRepository.findTopProducts(any(), any(), any(), any(), any(), anyInt(), anyBoolean(), any()))
                .thenReturn(List.of());

        orderReportService.getTopProducts(null, null, null, NOW, null, 10, false);

        ArgumentCaptor<Instant> toCaptor = ArgumentCaptor.forClass(Instant.class);
        verify(orderReportRepository).findTopProducts(eq(null), eq(null), eq(null), eq(NOW),
                toCaptor.capture(), eq(10), eq(false), eq(null));
        assertThat(toCaptor.getValue()).isCloseTo(Instant.now(), within(5, ChronoUnit.SECONDS));
    }

    @Test
    void getMarginReport_throwsWhenFromIsAfterTo() {
        Instant from = NOW;
        Instant to = NOW.minusSeconds(3600);

        assertThatThrownBy(() -> orderReportService.getMarginReport(null, null, from, to))
                .isInstanceOf(InvalidReportPeriodException.class);
    }

    @Test
    void getMarginReport_throwsWhenRangeExceedsMax() {
        Instant from = NOW.minus(400, ChronoUnit.DAYS);

        assertThatThrownBy(() -> orderReportService.getMarginReport(null, null, from, NOW))
                .isInstanceOf(InvalidReportPeriodException.class);
    }

    @Test
    void getMarginReport_delegatesToRepositoryWithTopProductsLimit() {
        Instant from = NOW.minusSeconds(3600);
        MarginSummary summary = new MarginSummary(0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, List.of());
        when(orderReportRepository.summarizeMargin(null, "LOJA-01", from, NOW, 10)).thenReturn(summary);

        MarginSummary result = orderReportService.getMarginReport(null, "LOJA-01", from, NOW);

        assertThat(result.itemsConsidered()).isZero();
        verify(orderReportRepository).summarizeMargin(eq(null), eq("LOJA-01"), eq(from), eq(NOW), eq(10));
    }

    /** Pendência 9 — limit em topProductsByMargin, de 1 a 50. */
    @Test
    void getMarginReport_repassaLimitEValidaFaixa() {
        Instant from = NOW.minusSeconds(3600);
        MarginSummary summary = new MarginSummary(0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, List.of());
        when(orderReportRepository.summarizeMargin(null, null, from, NOW, 50)).thenReturn(summary);

        orderReportService.getMarginReport(null, null, from, NOW, 50);

        verify(orderReportRepository).summarizeMargin(null, null, from, NOW, 50);
        assertThatThrownBy(() -> orderReportService.getMarginReport(null, null, from, NOW, 51))
                .isInstanceOf(InvalidReportPeriodException.class);
    }

    @Test
    void getSummary_repassaDeposito() {
        Instant from = NOW.minusSeconds(3600);
        when(orderReportRepository.summarize(null, null, null, "LOJA-01", from, NOW, 10)).thenReturn(emptySummary());

        orderReportService.getSummary(null, null, null, "LOJA-01", from, NOW);

        verify(orderReportRepository).summarize(null, null, null, "LOJA-01", from, NOW, 10);
    }

    // ── Carrossel "Mais vendidos" (Dashboard) ──────────────────────────────────────────────────────

    @Test
    void getTopSellers_posicaoAnterior_faixaDaSessao_eEstoqueSoEmProduto() {
        Instant from = NOW.minusSeconds(3600);
        Instant prevFrom = NOW.minusSeconds(7200);
        Instant prevTo = NOW.minusSeconds(3601);
        when(orderReportRepository.findTopProducts(null, null, null, from, NOW, 15, true, null)).thenReturn(List.of(
                new OrderSummary.TopProduct("PIT-01", "Piteira", new BigDecimal("26"), new BigDecimal("317.20")),
                new OrderSummary.TopProduct("SESS-2", OrderSummary.TopProduct.NOME_SESSAO, new BigDecimal("10"),
                        new BigDecimal("500.00")),
                new OrderSummary.TopProduct("CARV-01", "Carvão", new BigDecimal("5"), new BigDecimal("50.00"))));
        when(orderReportRepository.findTopProducts(null, null, null, prevFrom, prevTo,
                OrderReportUseCase.PREVIOUS_RANKING_DEPTH, true, null)).thenReturn(List.of(
                new OrderSummary.TopProduct("CARV-01", "Carvão", new BigDecimal("9"), new BigDecimal("90.00")),
                new OrderSummary.TopProduct("X", "X", new BigDecimal("8"), new BigDecimal("80.00")),
                new OrderSummary.TopProduct("PIT-01", "Piteira", new BigDecimal("7"), new BigDecimal("70.00"))));
        when(orderReportRepository.catalogInfo(List.of("PIT-01", "CARV-01"))).thenReturn(Map.of(
                "PIT-01", new TopSeller.CatalogInfo("Piteira", "/img/pit.webp", "Gold", "Acessórios",
                        new BigDecimal("3"), new BigDecimal("5"), new BigDecimal("1"))));
        when(orderReportRepository.sessionTierNames(List.of(2L))).thenReturn(Map.of(2L, "Premium"));

        List<TopSeller> r = orderReportService.getTopSellers(null, null, from, NOW, 15, true, null, prevFrom, prevTo);

        assertThat(r).hasSize(3);
        assertThat(r.get(0).previousPosition()).isEqualTo(3);
        assertThat(r.get(0).type()).isEqualTo(TopSeller.Type.PRODUTO);
        assertThat(r.get(0).imageUrl()).isEqualTo("/img/pit.webp");
        assertThat(r.get(0).stock()).isEqualByComparingTo("3");
        assertThat(r.get(0).minStock()).isEqualByComparingTo("5");

        assertThat(r.get(1).product().productName()).isEqualTo("Sessão de narguilé · Premium");
        assertThat(r.get(1).type()).isEqualTo(TopSeller.Type.SESSAO);
        assertThat(r.get(1).stock()).isNull();
        assertThat(r.get(1).previousPosition()).isNull();

        assertThat(r.get(2).previousPosition()).isEqualTo(1);
        assertThat(r.get(2).imageUrl()).isNull();
    }

    @Test
    void getTopSellers_essencias_exigemPeriodoEUsamARankingDeSessoes() {
        Instant from = NOW.minusSeconds(3600);
        when(orderReportRepository.findTopEssences(null, null, from, NOW, 15, true)).thenReturn(List.of(
                new OrderSummary.TopProduct("ESS-MENTA", "Ziggy 50g · Menta", new BigDecimal("12"), null,
                        OrderSummary.TopProduct.Kind.ESSENCIA)));

        List<TopSeller> r = orderReportService.getTopSellers(null, null, from, NOW, 15, true,
                OrderSummary.TopProduct.Kind.ESSENCIA, null, null);

        assertThat(r).singleElement().satisfies(t -> {
            assertThat(t.type()).isEqualTo(TopSeller.Type.ESSENCIA);
            assertThat(t.product().revenue()).isNull();
            assertThat(t.stock()).isNull();
        });
        assertThatThrownBy(() -> orderReportService.getTopSellers(null, null, null, null, 15, true,
                OrderSummary.TopProduct.Kind.ESSENCIA, null, null)).isInstanceOf(InvalidReportPeriodException.class);
    }

    @Test
    void faixaId_soParaSkuDeSessaoNumerico() {
        assertThat(OrderReportService.faixaId("SESS-12")).isEqualTo(12L);
        assertThat(OrderReportService.faixaId("SESS-X")).isNull();
        assertThat(OrderReportService.faixaId("ADIC-1")).isNull();
        assertThat(OrderReportService.faixaId(null)).isNull();
    }
}
