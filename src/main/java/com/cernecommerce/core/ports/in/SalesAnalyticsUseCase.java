package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.pedido.SalesAnalytics;
import com.cernecommerce.core.domain.model.pedido.SalesChannel;
import com.cernecommerce.core.domain.model.pedido.SalesGoal;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Análise de Vendas (pendência 9). Período obrigatório, até 366 dias ({@code 400 INVALID_REPORT_PERIOD}),
 * como no summary.
 */
public interface SalesAnalyticsUseCase {

    List<SalesAnalytics.HeatmapCell> heatmap(SalesChannel channel, String warehouseCode, Instant from, Instant to);

    List<SalesAnalytics.PaymentMethodTotal> paymentMethods(SalesChannel channel, String warehouseCode, Instant from,
            Instant to);

    List<SalesAnalytics.OperatorTotal> operators(SalesChannel channel, String warehouseCode, Instant from,
            Instant to);

    SalesAnalytics.CustomerRanking customers(SalesChannel channel, Instant from, Instant to, int page, int size,
            SalesAnalytics.CustomerSort sort);

    List<SalesAnalytics.SlowMover> slowMovers(String warehouseCode, Instant from, Instant to, BigDecimal maxSold,
            int limit);

    /** Formas de pagamento por maquininha, como o fechamento do caixa confere. Maior valor primeiro. */
    List<SalesAnalytics.PaymentGroup> paymentGroups(SalesChannel channel, String warehouseCode, Instant from,
            Instant to);

    /** Faturamento hora a hora do dia ({@code null} = hoje), com a média do mesmo dia da semana. */
    SalesAnalytics.HourlyReport hourly(SalesChannel channel, LocalDate date);

    /** Todos os dias de {@code from} a {@code to} (inclusive), com venda ou não, marcando os fechados. */
    List<SalesAnalytics.DailyPoint> daily(SalesChannel channel, String warehouseCode, LocalDate from, LocalDate to);

    /** @throws com.cernecommerce.core.domain.exception.pedido.SalesGoalNotFoundException sem meta no mês */
    SalesGoal getGoal(YearMonth month);

    /**
     * Grava ou substitui a meta do mês (idempotente). {@code stretchAmount} (unicórnio) é opcional e, quando
     * vem, fica acima de {@code amount}; nulo apaga o unicórnio gravado antes. Mês corrente e futuros: livre. Mês já fechado (antes do mês do dia comercial de
     * hoje): só com {@code confirmClosedMonth}, senão
     * {@link com.cernecommerce.core.domain.exception.pedido.ClosedMonthGoalException} (409) — o fechamento
     * fica congelado e a alteração é auditada com os valores de antes.
     */
    SalesAnalytics.GoalChange saveGoal(YearMonth month, BigDecimal amount, BigDecimal stretchAmount, String username,
            boolean confirmClosedMonth);

    /**
     * Exclui a meta do mês, com a mesma trava de mês fechado de
     * {@link #saveGoal(YearMonth, BigDecimal, BigDecimal, String, boolean)}.
     *
     * @throws com.cernecommerce.core.domain.exception.pedido.SalesGoalNotFoundException sem meta para o mês
     */
    SalesAnalytics.GoalChange deleteGoal(YearMonth month, boolean confirmClosedMonth);

    /**
     * Histórico meta × alcançado, um item por mês de {@code from} a {@code to} (no máximo
     * {@code MAX_MESES_HISTORICO}), mesma regra de receita do progresso (dia comercial, sem vendas de teste).
     * Mês futuro vem com zero e {@code partial = false}; o corrente, {@code partial = true}.
     *
     * @throws com.cernecommerce.core.domain.exception.pedido.InvalidReportPeriodException {@code from > to} ou
     *         intervalo acima do teto
     */
    List<SalesAnalytics.MonthResult> goalHistory(YearMonth from, YearMonth to);

    /**
     * Faturamento do mês até agora junto da meta e dos dias de funcionamento. Leve, para o PDV conferir
     * depois de cada venda se a meta foi batida. Sem meta, {@code goal} e {@code stretchGoal} vêm nulos.
     */
    SalesAnalytics.GoalProgress goalProgress(YearMonth month);
}
