package com.cernecommerce.core.domain.model.pedido;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * Agregados da Análise de Vendas (pendência 9). Todos contam os mesmos pedidos de
 * {@code totalRevenueNet} do summary (pagamento confirmado, sem CANCELADO/REEMBOLSADO), pelo
 * {@code netAmount}, e agrupam dia e hora em {@code America/Sao_Paulo}.
 */
public final class SalesAnalytics {

    private SalesAnalytics() {
    }

    /** @param weekday ISO, 1 = segunda … 7 = domingo; @param hour 0 a 23, no fuso local */
    public record HeatmapCell(int weekday, int hour, BigDecimal revenue, long orders) {
    }

    /** @param orders pedidos distintos que usaram o método */
    public record PaymentMethodTotal(String method, BigDecimal amount, long orders) {
    }

    /** @param operatorUserId nulo na linha dos pedidos sem caixa (pagos online) */
    public record OperatorTotal(Long operatorUserId, String operatorName, BigDecimal revenue, long orders,
            BigDecimal averageTicket) {
    }

    /**
     * @param phoneLast4 4 últimos dígitos do contato do cliente (só na página devolvida), para distinguir
     *                   homônimos na lista; nulo sem contato ou com menos de 4 dígitos
     */
    public record CustomerTotal(Long customerId, String customerName, long orders, BigDecimal revenue,
            BigDecimal averageTicket, Instant lastPurchaseAt, String phoneLast4) {

        public CustomerTotal(Long customerId, String customerName, long orders, BigDecimal revenue,
                BigDecimal averageTicket, Instant lastPurchaseAt) {
            this(customerId, customerName, orders, revenue, averageTicket, lastPurchaseAt, null);
        }

        /** Só os dígitos do contato; os 4 últimos, ou nulo se não houver 4. */
        public static String ultimos4(String contato) {
            if (contato == null) {
                return null;
            }
            String digitos = contato.replaceAll("\\D", "");
            return digitos.length() < 4 ? null : digitos.substring(digitos.length() - 4);
        }
    }

    public record AnonymousTotal(long orders, BigDecimal revenue) {
    }

    public record CustomerRanking(List<CustomerTotal> content, int page, int size, long totalElements,
            int totalPages, AnonymousTotal anonymous) {
    }

    /** @param lastSoldAt última venda em qualquer data (não só no período); nulo se nunca vendeu */
    public record SlowMover(String sku, String productName, BigDecimal stock, BigDecimal unitCost,
            BigDecimal quantitySold, Instant lastSoldAt) {

        public BigDecimal stockValue() {
            return stock.multiply(unitCost);
        }
    }

    /** Linha crua de pedido pago, para agrupar em Java no fuso da loja. */
    public record PaidOrder(Long id, Instant soldAt, BigDecimal netAmount, Long customerId, Long sessionId) {
    }

    public enum CustomerSort { REVENUE, ORDERS, LAST_PURCHASE }

    /**
     * Uma linha de pagamento CAPTURED/ON_ACCOUNT de pedido pago, crua, para agrupar por maquininha.
     * {@code orderChange}: troco do pedido (sai do dinheiro, uma vez por pedido).
     */
    public record PaymentLine(Long orderId, String method, String provider, String status, BigDecimal amount,
            BigDecimal orderChange) {
    }

    /**
     * Formas de pagamento como o fechamento do caixa confere: cada maquininha (InfinitePay, Cielo) junta
     * crédito, débito e Pix cobrados nela; depois Pix direto, Dinheiro (já sem troco) e Marcado.
     *
     * @param group  {@code MAQUININHA_INFINITYPAY}, {@code MAQUININHA_CIELO}, {@code CARTAO_SEM_MAQUININHA},
     *               {@code PIX}, {@code DINHEIRO} ou {@code MARCADO}
     * @param orders pedidos distintos que usaram o grupo
     */
    public record PaymentGroup(String group, String label, BigDecimal amount, long orders,
            List<PaymentGroupDetail> details) {
    }

    /** @param method {@code CREDITO}, {@code DEBITO}, {@code PIX}, {@code GATEWAY_PIX}… */
    public record PaymentGroupDetail(String method, String label, BigDecimal amount, long orders) {
    }

    /**
     * Faturamento de um dia, hora a hora, com a média do mesmo dia da semana nas últimas 4 semanas
     * (só os dias em que a loja abriu: ver {@code HorarioLoja}).
     *
     * @param comparableDays quantos dos 4 dias anteriores entraram na média (0 = sem média)
     */
    public record HourlyReport(LocalDate date, boolean storeOpen, String closedReason, int comparableDays,
            List<HourlyPoint> hours) {
    }

    /** @param averageRevenue média do mesmo dia da semana nessa hora; nula sem dia comparável */
    public record HourlyPoint(int hour, BigDecimal revenue, long orders, BigDecimal averageRevenue,
            BigDecimal averageOrders) {
    }

    /**
     * Um dia do período, com ou sem venda. {@code storeOpen = false}: loja fechada (semana padrão ou dia
     * fechado) — R$ 0,00 nesse dia não é alerta nem entra em média.
     */
    public record DailyPoint(LocalDate date, BigDecimal revenue, long orders, boolean storeOpen,
            String closedReason) {
    }

    /**
     * Progresso da meta do mês (fuso da loja).
     *
     * @param revenue           receita líquida do mês até agora, mesma regra do summary
     * @param goal              meta do mês; nula sem meta
     * @param stretchGoal       unicórnio gravado; nulo sem meta ou sem unicórnio
     * @param openDays          dias de funcionamento no mês inteiro
     * @param openDaysElapsed   dias de funcionamento antes de hoje
     * @param openDaysRemaining dias de funcionamento de hoje até o fim do mês (soma com o anterior dá openDays)
     */
    public record GoalProgress(YearMonth month, BigDecimal revenue, long orders, BigDecimal goal,
            BigDecimal stretchGoal, int openDays, int openDaysElapsed, int openDaysRemaining) {
    }

    /**
     * Meta gravada ou excluída: o valor de antes (nulo se não havia), o de agora (nulo na exclusão) e se o
     * mês já estava fechado — o controller audita a partir disto.
     */
    public record GoalChange(SalesGoal previous, SalesGoal current, boolean closedMonth) {
    }

    /**
     * Fechamento de um mês no histórico de metas (Indicadores). {@code goal}/{@code stretchGoal} nulos =
     * "sem meta" (nunca zero). A meta é a que valia naquele mês — cada mês tem a sua linha em
     * {@code sales_goal}. {@code partial} = mês corrente, ainda em andamento. {@code bestDay} nulo sem venda.
     */
    public record MonthResult(YearMonth month, BigDecimal goal, BigDecimal stretchGoal, String goalUpdatedBy,
            java.time.Instant goalUpdatedAt, BigDecimal revenue, long orders, BigDecimal averageTicket,
            java.time.LocalDate bestDay, BigDecimal bestDayRevenue, boolean partial) {
    }
}
