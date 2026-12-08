package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.pedido.InvalidReportPeriodException;
import com.cernecommerce.core.domain.model.loja.HorarioLoja;
import com.cernecommerce.core.domain.model.pedido.SalesAnalytics;
import com.cernecommerce.core.domain.model.pedido.SalesAnalytics.PaidOrder;
import com.cernecommerce.core.domain.model.pedido.SalesGoal;
import com.cernecommerce.core.ports.out.crm.CustomerRepository;
import com.cernecommerce.core.ports.out.loja.HorarioLojaRepository;
import com.cernecommerce.core.ports.out.pedido.SalesAnalyticsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Agregados que dependem do horário da loja (V215) e o agrupamento de pagamentos por maquininha. */
@ExtendWith(MockitoExtension.class)
class SalesAnalyticsLojaTest {

    @Mock SalesAnalyticsRepository repository;
    @Mock CustomerRepository customerRepository;
    @Mock HorarioLojaRepository horarioLojaRepository;

    SalesAnalyticsService service;

    @BeforeEach
    void setUp() {
        // 2026-11-25 (quarta) 18:00 em São Paulo.
        service = new SalesAnalyticsService(repository, customerRepository, horarioLojaRepository,
                Clock.fixed(Instant.parse("2026-11-25T21:00:00Z"), ZoneOffset.UTC));
    }

    private static PaidOrder venda(long id, String soldAtUtc, String valor) {
        return new PaidOrder(id, Instant.parse(soldAtUtc), new BigDecimal(valor), null, null);
    }

    @Test
    void hourly_mediaDoMesmoDiaDaSemanaIgnoraDiaFechado() {
        when(horarioLojaRepository.carregar()).thenReturn(new HorarioLoja(List.of(), List.of(
                new HorarioLoja.DiaFechado(LocalDate.parse("2026-11-18"), "Reforma", "dono", Instant.now()))));
        when(repository.paidOrders(isNull(), isNull(), any(), any())).thenReturn(List.of(
                venda(1, "2026-11-25T17:00:00Z", "100.00"),   // hoje, 14h
                venda(2, "2026-11-25T17:40:00Z", "20.00"),    // hoje, 14h
                venda(3, "2026-11-18T17:00:00Z", "999.00"),   // quarta fechada: fora da média
                venda(4, "2026-11-11T17:00:00Z", "60.00"),
                venda(5, "2026-11-04T17:00:00Z", "30.00")));

        SalesAnalytics.HourlyReport r = service.hourly(null, null);

        assertThat(r.date()).isEqualTo(LocalDate.parse("2026-11-25"));
        assertThat(r.storeOpen()).isTrue();
        assertThat(r.comparableDays()).isEqualTo(3); // 11/11, 04/11 e 28/10 (sem venda); 18/11 fechado
        assertThat(r.hours()).hasSize(24);
        SalesAnalytics.HourlyPoint h14 = r.hours().get(14);
        assertThat(h14.revenue()).isEqualByComparingTo("120.00");
        assertThat(h14.orders()).isEqualTo(2);
        assertThat(h14.averageRevenue()).isEqualByComparingTo("30.00");
        assertThat(r.hours().get(3).averageRevenue()).isEqualByComparingTo("0.00");
    }

    @Test
    void hourly_semDiaComparavelNaoTemMedia() {
        when(horarioLojaRepository.carregar()).thenReturn(new HorarioLoja(
                List.of(new HorarioLoja.DiaSemana(3, false, null, null)), List.of()));
        when(repository.paidOrders(isNull(), isNull(), any(), any())).thenReturn(List.of());

        SalesAnalytics.HourlyReport r = service.hourly(null, LocalDate.parse("2026-11-25"));

        assertThat(r.storeOpen()).isFalse();
        assertThat(r.closedReason()).isEqualTo("Fechado às quartas");
        assertThat(r.comparableDays()).isZero();
        assertThat(r.hours().get(14).averageRevenue()).isNull();
    }

    @Test
    void daily_preencheDiasSemVendaEMarcaFechados() {
        when(horarioLojaRepository.carregar()).thenReturn(new HorarioLoja(List.of(
                new HorarioLoja.DiaSemana(1, false, null, null),
                new HorarioLoja.DiaSemana(2, true, LocalTime.of(14, 0), LocalTime.of(2, 0))), List.of()));
        when(repository.paidOrders(isNull(), isNull(), any(), any())).thenReturn(List.of(
                venda(1, "2026-11-25T01:30:00Z", "50.00"))); // terça 22h30 em São Paulo

        List<SalesAnalytics.DailyPoint> dias = service.daily(null, null, LocalDate.parse("2026-11-23"),
                LocalDate.parse("2026-11-25"));

        assertThat(dias).extracting(SalesAnalytics.DailyPoint::date, SalesAnalytics.DailyPoint::orders,
                SalesAnalytics.DailyPoint::storeOpen, SalesAnalytics.DailyPoint::closedReason)
                .containsExactly(
                        tuple(LocalDate.parse("2026-11-23"), 0L, false, "Fechado às segundas"),
                        tuple(LocalDate.parse("2026-11-24"), 1L, true, null),
                        tuple(LocalDate.parse("2026-11-25"), 0L, true, null));
        assertThat(dias.get(1).revenue()).isEqualByComparingTo("50.00");
    }

    @Test
    void daily_periodoInvertidoEh400() {
        assertThatThrownBy(() -> service.daily(null, null, LocalDate.parse("2026-11-25"),
                LocalDate.parse("2026-11-23"))).isInstanceOf(InvalidReportPeriodException.class);
    }

    @Test
    void paymentGroups_agrupaPorMaquininhaComoOFechamento() {
        Instant from = Instant.parse("2026-11-01T03:00:00Z");
        Instant to = Instant.parse("2026-11-26T02:59:59Z");
        when(repository.paymentLines(null, null, from, to)).thenReturn(List.of(
                linha(1, "CREDITO", "INFINITYPAY", "CAPTURED", "100.00", "10.00"),
                linha(1, "DINHEIRO", null, "CAPTURED", "50.00", "10.00"),
                linha(2, "PIX", null, "CAPTURED", "30.00", null),
                linha(3, "GATEWAY_PIX", "INFINITYPAY", "CAPTURED", "20.00", null),
                linha(4, "DEBITO", "CIELO", "CAPTURED", "45.00", null),
                linha(5, "MARCADO", null, "ON_ACCOUNT", "25.00", null)));

        List<SalesAnalytics.PaymentGroup> grupos = service.paymentGroups(null, null, from, to);

        assertThat(grupos).extracting(SalesAnalytics.PaymentGroup::group, SalesAnalytics.PaymentGroup::label,
                        g -> g.amount().toPlainString(), SalesAnalytics.PaymentGroup::orders)
                .containsExactly(
                        tuple("MAQUININHA_INFINITYPAY", "Maquininha InfinitePay", "120.00", 2L),
                        tuple("MAQUININHA_CIELO", "Maquininha Cielo", "45.00", 1L),
                        tuple("DINHEIRO", "Dinheiro", "40.00", 1L), // 50 entregues − 10 de troco
                        tuple("PIX", "Pix", "30.00", 1L),
                        tuple("MARCADO", "Marcado", "25.00", 1L));
        assertThat(grupos.get(0).details()).extracting(SalesAnalytics.PaymentGroupDetail::label)
                .containsExactly("Crédito", "Pix online");
    }

    @Test
    void grupoDoPagamento_semOperadoraCartaoFicaAParte() {
        assertThat(SalesAnalyticsService.grupoDoPagamento("CREDITO", null)).isEqualTo("CARTAO_SEM_MAQUININHA");
        assertThat(SalesAnalyticsService.grupoDoPagamento("PIX", "CIELO")).isEqualTo("MAQUININHA_CIELO");
        assertThat(SalesAnalyticsService.grupoDoPagamento("MARCADO", "CIELO")).isEqualTo("MARCADO");
    }

    private static SalesAnalytics.PaymentLine linha(long orderId, String method, String provider, String status,
            String amount, String change) {
        return new SalesAnalytics.PaymentLine(orderId, method, provider, status, new BigDecimal(amount),
                change == null ? null : new BigDecimal(change));
    }

    @Test
    void goalProgress_somaOMesAteHojeEContaDiasAbertos() {
        // Fechado às segundas: novembro/2026 tem 5 segundas (2, 9, 16, 23, 30) → 25 dias abertos.
        when(horarioLojaRepository.carregar()).thenReturn(new HorarioLoja(
                List.of(new HorarioLoja.DiaSemana(1, false, null, null)), List.of()));
        when(repository.paidOrders(isNull(), isNull(), any(), any())).thenReturn(List.of(
                venda(1, "2026-11-03T15:00:00Z", "300.00"),
                venda(2, "2026-11-25T18:00:00Z", "200.50")));
        when(repository.findGoal(YearMonth.of(2026, 11))).thenReturn(Optional.of(new SalesGoal(
                YearMonth.of(2026, 11), new BigDecimal("5000"), new BigDecimal("6000"), "dono", Instant.now())));

        SalesAnalytics.GoalProgress p = service.goalProgress(YearMonth.of(2026, 11));

        assertThat(p.revenue()).isEqualByComparingTo("500.50");
        assertThat(p.orders()).isEqualTo(2);
        assertThat(p.goal()).isEqualByComparingTo("5000.00");
        assertThat(p.stretchGoal()).isEqualByComparingTo("6000.00");
        assertThat(p.openDays()).isEqualTo(25);
        // Antes de 25/11 (quarta): 24 dias, menos as segundas 2, 9, 16 e 23 → 20.
        assertThat(p.openDaysElapsed()).isEqualTo(20);
        assertThat(p.openDaysRemaining()).isEqualTo(5);
    }

    @Test
    void goalProgress_semMetaEMesFuturo() {
        when(horarioLojaRepository.carregar()).thenReturn(HorarioLoja.semCadastro());
        when(repository.findGoal(YearMonth.of(2027, 1))).thenReturn(Optional.empty());

        SalesAnalytics.GoalProgress p = service.goalProgress(YearMonth.of(2027, 1));

        assertThat(p.revenue()).isEqualByComparingTo("0");
        assertThat(p.goal()).isNull();
        assertThat(p.stretchGoal()).isNull();
        assertThat(p.openDays()).isEqualTo(31);
        assertThat(p.openDaysElapsed()).isZero();
        assertThat(p.openDaysRemaining()).isEqualTo(31);
        verify(repository, never()).paidOrders(any(), any(), any(), any());
    }

    // --- Virada do dia comercial (V218) ---

    private static HorarioLoja viradaSeisHoras() {
        return new HorarioLoja(List.of(), List.of(), LocalTime.of(6, 0));
    }

    @Test
    void daily_vendaDaMadrugadaContaNoDiaAnteriorEJanelaVaiAteAVirada() {
        when(horarioLojaRepository.carregar()).thenReturn(viradaSeisHoras());
        Instant inicio = Instant.parse("2026-11-24T09:00:00Z");          // terça 06:00
        Instant fim = Instant.parse("2026-11-26T08:59:59.999Z");         // quinta 05:59:59.999
        when(repository.paidOrders(null, null, inicio, fim)).thenReturn(List.of(
                venda(1, "2026-11-25T04:30:00Z", "80.00"),   // quarta 01:30 → terça
                venda(2, "2026-11-25T15:00:00Z", "20.00"),   // quarta 12:00 → quarta
                venda(3, "2026-11-26T05:00:00Z", "10.00"))); // quinta 02:00 → quarta

        List<SalesAnalytics.DailyPoint> dias = service.daily(null, null, LocalDate.parse("2026-11-24"),
                LocalDate.parse("2026-11-25"));

        assertThat(dias).extracting(SalesAnalytics.DailyPoint::date, d -> d.revenue().toPlainString(),
                        SalesAnalytics.DailyPoint::orders)
                .containsExactly(
                        tuple(LocalDate.parse("2026-11-24"), "80.00", 1L),
                        tuple(LocalDate.parse("2026-11-25"), "30.00", 2L));
    }

    @Test
    void heatmap_madrugadaDeQuartaVaiParaATercaComAHoraDoRelogio() {
        when(horarioLojaRepository.carregar()).thenReturn(viradaSeisHoras());
        Instant from = Instant.parse("2026-11-24T03:00:00Z");
        Instant to = Instant.parse("2026-11-26T02:59:59Z");
        when(repository.paidOrders(null, null, from, to)).thenReturn(List.of(
                venda(1, "2026-11-25T04:30:00Z", "80.00"))); // quarta 01:30

        List<SalesAnalytics.HeatmapCell> celulas = service.heatmap(null, null, from, to);

        assertThat(celulas).extracting(SalesAnalytics.HeatmapCell::weekday, SalesAnalytics.HeatmapCell::hour)
                .containsExactly(tuple(2, 1)); // terça, 1h
    }

    @Test
    void goalProgress_hojeAntesDaViradaAindaEhOntem() {
        // 01/12/2026 01:00 em São Paulo: o dia comercial ainda é 30/11 — o mês corrente é novembro.
        service = new SalesAnalyticsService(repository, customerRepository, horarioLojaRepository,
                Clock.fixed(Instant.parse("2026-12-01T04:00:00Z"), ZoneOffset.UTC));
        when(horarioLojaRepository.carregar()).thenReturn(viradaSeisHoras());
        Instant inicio = Instant.parse("2026-11-01T09:00:00Z");
        Instant fim = Instant.parse("2026-12-01T08:59:59.999Z");
        when(repository.paidOrders(null, null, inicio, fim)).thenReturn(List.of(
                venda(1, "2026-12-01T03:30:00Z", "40.00"))); // 00:30 de 01/12 → novembro
        when(repository.findGoal(YearMonth.of(2026, 11))).thenReturn(Optional.empty());

        SalesAnalytics.GoalProgress p = service.goalProgress(YearMonth.of(2026, 11));

        assertThat(p.revenue()).isEqualByComparingTo("40.00");
        assertThat(p.openDaysRemaining()).isEqualTo(1); // 30/11 ainda conta
    }
}
