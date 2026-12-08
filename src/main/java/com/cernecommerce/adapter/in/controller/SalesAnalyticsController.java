package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.core.domain.event.AuditEvent;
import com.cernecommerce.core.domain.event.AuditEvent.EventType;
import com.cernecommerce.core.domain.model.pedido.SalesAnalytics;
import com.cernecommerce.core.domain.model.pedido.SalesChannel;
import com.cernecommerce.core.domain.model.pedido.SalesGoal;
import com.cernecommerce.core.ports.in.SalesAnalyticsUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.media.Content;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Análise de Vendas e meta mensal (pendência 9). Mesmos pedidos de {@code totalRevenueNet} do summary,
 * agrupados no fuso America/Sao_Paulo; período obrigatório de até 366 dias.
 */
@RestController
@Tag(name = "Análise de Vendas", description = "Agregados da aba Vendas › Análise e meta mensal")
@SecurityRequirement(name = "bearerAuth")
public class SalesAnalyticsController {

    private final SalesAnalyticsUseCase useCase;
    private final ApplicationEventPublisher publisher;

    public SalesAnalyticsController(SalesAnalyticsUseCase useCase, ApplicationEventPublisher publisher) {
        this.useCase = useCase;
        this.publisher = publisher;
    }

    @Operation(summary = "Mapa de calor: receita por dia da semana e hora",
            description = "weekday ISO (1 = segunda … 7 = domingo) e hour 0–23, no fuso America/Sao_Paulo. Só as "
                    + "células com venda.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "400", description = "INVALID_REPORT_PERIOD", content = @Content)
    @GetMapping("/orders/analytics/heatmap")
    @PreAuthorize("hasAuthority('ORDER_READ')")
    public List<SalesAnalytics.HeatmapCell> heatmap(@RequestParam(required = false) SalesChannel channel,
            @RequestParam(required = false) String warehouseCode,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return useCase.heatmap(channel, warehouseCode, from, to);
    }

    @Operation(summary = "Receita por forma de pagamento",
            description = "Linhas CAPTURED e Marcado (ON_ACCOUNT) por método, com o troco descontado do dinheiro; "
                    + "pedido pago com dois métodos entra em cada um pelo valor real. É o que o cliente pagou, "
                    + "então a soma é totalRevenueNet + deliveryFeeTotal + serviceFeeTotal de /orders/summary. "
                    + "`orders` conta pedidos distintos. Maior valor primeiro.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "400", description = "INVALID_REPORT_PERIOD", content = @Content)
    @GetMapping("/orders/analytics/payment-methods")
    @PreAuthorize("hasAuthority('ORDER_READ')")
    public List<SalesAnalytics.PaymentMethodTotal> paymentMethods(@RequestParam(required = false) SalesChannel channel,
            @RequestParam(required = false) String warehouseCode,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return useCase.paymentMethods(channel, warehouseCode, from, to);
    }

    @Operation(summary = "Formas de pagamento por maquininha",
            description = "Mesmas linhas de /payment-methods, agrupadas como o fechamento do caixa confere: cada "
                    + "maquininha (MAQUININHA_INFINITYPAY, MAQUININHA_CIELO) junta crédito, débito e Pix cobrados nela; "
                    + "depois CARTAO_SEM_MAQUININHA, PIX (direto e online), DINHEIRO (sem troco) e MARCADO. "
                    + "`details` abre por método. Maior valor primeiro.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "400", description = "INVALID_REPORT_PERIOD", content = @Content)
    @GetMapping("/orders/analytics/payment-groups")
    @PreAuthorize("hasAuthority('ORDER_READ')")
    public List<SalesAnalytics.PaymentGroup> paymentGroups(@RequestParam(required = false) SalesChannel channel,
            @RequestParam(required = false) String warehouseCode,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return useCase.paymentGroups(channel, warehouseCode, from, to);
    }

    @Operation(summary = "Faturamento do dia hora a hora",
            description = "24 posições (0–23, fuso da loja) com receita e pedidos do dia, e a média do mesmo dia da "
                    + "semana nas últimas 4 semanas, contando só os dias em que a loja abriu (horário da loja). "
                    + "Sem `date`, hoje.")
    @ApiResponse(responseCode = "200", description = "OK")
    @GetMapping("/orders/analytics/hourly")
    @PreAuthorize("hasAuthority('ORDER_READ')")
    public SalesAnalytics.HourlyReport hourly(@RequestParam(required = false) SalesChannel channel,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return useCase.hourly(channel, date);
    }

    @Operation(summary = "Faturamento por dia, com os dias sem venda e os fechados",
            description = "Todos os dias de `from` a `to` (yyyy-MM-dd, inclusive, até 366), com storeOpen = false "
                    + "nos dias em que a loja não abre: R$ 0,00 neles não é alerta nem entra em média.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "400", description = "INVALID_REPORT_PERIOD", content = @Content)
    @GetMapping("/orders/analytics/daily")
    @PreAuthorize("hasAuthority('ORDER_READ')")
    public List<SalesAnalytics.DailyPoint> daily(@RequestParam(required = false) SalesChannel channel,
            @RequestParam(required = false) String warehouseCode,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return useCase.daily(channel, warehouseCode, from, to);
    }

    @Operation(summary = "Receita por operador",
            description = "O operador é o do caixa que registrou/liquidou o pedido (o mesmo de "
                    + "OrderAdminResponseDto.operatorName). Pedidos sem caixa (pagos online) vêm numa linha com "
                    + "operatorUserId e operatorName nulos. Maior receita primeiro.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "400", description = "INVALID_REPORT_PERIOD", content = @Content)
    @GetMapping("/orders/analytics/operators")
    @PreAuthorize("hasAuthority('ORDER_READ')")
    public List<SalesAnalytics.OperatorTotal> operators(@RequestParam(required = false) SalesChannel channel,
            @RequestParam(required = false) String warehouseCode,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return useCase.operators(channel, warehouseCode, from, to);
    }

    @Operation(summary = "Clientes do período, paginado",
            description = "sortBy = revenue | orders | lastPurchase (desc). size até 100. `anonymous` soma as vendas "
                    + "sem cliente identificado.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "400", description = "INVALID_REPORT_PERIOD, sortBy ou size inválidos", content = @Content)
    @GetMapping("/orders/analytics/customers")
    @PreAuthorize("hasAuthority('ORDER_READ')")
    public SalesAnalytics.CustomerRanking customers(@RequestParam(required = false) SalesChannel channel,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size,
            @RequestParam(defaultValue = "revenue") String sortBy) {
        return useCase.customers(channel, from, to, page, size, customerSort(sortBy));
    }

    @Operation(summary = "Encalhados: produtos com saldo que não venderam no período",
            description = "Produtos ativos, publicados e não-kit com saldo > 0 em warehouseCode e quantitySold <= "
                    + "maxSold no período, por valor parado (stock × unitCost) desc. unitCost: custo médio, senão o "
                    + "cadastrado. lastSoldAt é a última venda em qualquer data, nulo se nunca vendeu.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "400", description = "warehouseCode ausente, limit fora de 1–100 ou período inválido",
            content = @Content)
    @GetMapping("/orders/analytics/slow-movers")
    @PreAuthorize("hasAuthority('ORDER_READ')")
    public List<SalesAnalytics.SlowMover> slowMovers(@RequestParam String warehouseCode,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "0") BigDecimal maxSold,
            @RequestParam(defaultValue = "20") int limit) {
        return useCase.slowMovers(warehouseCode, from, to, maxSold, limit);
    }

    @Operation(summary = "Meta de faturamento do mês")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "400", description = "Mês fora do formato yyyy-MM", content = @Content),
            @ApiResponse(responseCode = "404", description = "SALES_GOAL_NOT_FOUND — sem meta para o mês", content = @Content)
    })
    @GetMapping("/vendas/metas/{month}")
    @PreAuthorize("hasAuthority('ORDER_READ')")
    public GoalResponse getGoal(@PathVariable String month) {
        return GoalResponse.of(useCase.getGoal(month(month)));
    }

    @Operation(summary = "Histórico meta × alcançado por mês (Indicadores)",
            description = "Um item por mês de `de` a `ate` (yyyy-MM, inclusive, no máximo 24 meses). `goal` e "
                    + "`stretchGoal` são os que valiam **naquele** mês; nulos = \"sem meta\" (nunca zero). "
                    + "`revenue`, `orders`, `averageTicket` e `bestDay` seguem a regra do progresso: dia comercial "
                    + "(virada da V218), pedidos pagos, sem vendas de teste (V219). `partial` = mês corrente. "
                    + "Mês futuro vem zerado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "400", description = "INVALID_REPORT_PERIOD (de > ate ou acima de 24 "
                    + "meses) ou mês fora do formato yyyy-MM", content = @Content)
    })
    @GetMapping("/vendas/metas")
    @PreAuthorize("hasAuthority('ORDER_READ')")
    public List<MonthResultResponse> goalHistory(@RequestParam String de, @RequestParam String ate) {
        return useCase.goalHistory(month(de), month(ate)).stream().map(MonthResultResponse::of).toList();
    }

    @Operation(summary = "Define a meta de faturamento do mês (idempotente)",
            description = "amount > 0 com até 2 casas; senão 400 INVALID_AMOUNT. stretchAmount (unicórnio) é "
                    + "opcional e precisa ficar acima de amount; senão 400 INVALID_STRETCH_AMOUNT. Omitido ou nulo "
                    + "apaga o unicórnio. Cada mês tem a sua meta: gravar dezembro não mexe em novembro. "
                    + "**Mês já fechado** (antes do mês corrente, no dia comercial) é congelado: sem "
                    + "`confirmarMesFechado=true` volta 409 CLOSED_MONTH_GOAL; com ele grava e audita "
                    + "SALES_GOAL_CLOSED_MONTH_CHANGED com os valores de antes e depois. Exige SALES_GOAL_MANAGE. "
                    + "Auditado (SALES_GOAL_UPDATED, com os valores anteriores).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "400", description = "INVALID_AMOUNT, INVALID_STRETCH_AMOUNT ou mês inválido",
                    content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content),
            @ApiResponse(responseCode = "409", description = "CLOSED_MONTH_GOAL — mês fechado sem confirmação",
                    content = @Content)
    })
    @PutMapping("/vendas/metas/{month}")
    @PreAuthorize("hasAuthority('SALES_GOAL_MANAGE')")
    public GoalResponse saveGoal(@PathVariable String month, @Valid @RequestBody GoalRequest request,
            @RequestParam(defaultValue = "false") boolean confirmarMesFechado, Authentication authentication) {
        SalesAnalytics.GoalChange change = useCase.saveGoal(month(month), request.amount(), request.stretchAmount(),
                authentication.getName(), confirmarMesFechado);
        auditarMeta(change, authentication.getName());
        return GoalResponse.of(change.current());
    }

    /**
     * SALES_GOAL_UPDATED / SALES_GOAL_DELETED como antes, agora com os valores anteriores (a frase da
     * atividade recente usa); mês fechado ganha também SALES_GOAL_CLOSED_MONTH_CHANGED.
     */
    private void auditarMeta(SalesAnalytics.GoalChange change, String usuario) {
        SalesGoal ref = change.current() != null ? change.current() : change.previous();
        Map<String, Object> detalhes = new LinkedHashMap<>();
        detalhes.put("month", ref.month().toString());
        detalhes.put("closedMonth", change.closedMonth());
        if (change.current() != null) {
            detalhes.put("amount", change.current().amount().toPlainString());
            if (change.current().stretchAmount() != null) {
                detalhes.put("stretchAmount", change.current().stretchAmount().toPlainString());
            }
        }
        if (change.previous() != null) {
            detalhes.put("previousAmount", change.previous().amount().toPlainString());
            if (change.previous().stretchAmount() != null) {
                detalhes.put("previousStretchAmount", change.previous().stretchAmount().toPlainString());
            }
        }
        publisher.publishEvent(AuditEvent.of(change.current() != null ? EventType.SALES_GOAL_UPDATED
                : EventType.SALES_GOAL_DELETED, usuario, detalhes));
        if (change.closedMonth()) {
            Map<String, Object> fechado = new LinkedHashMap<>(detalhes);
            fechado.put("operation", change.current() != null ? "UPDATED" : "DELETED");
            publisher.publishEvent(AuditEvent.of(EventType.SALES_GOAL_CLOSED_MONTH_CHANGED, usuario, fechado));
        }
    }

    @Operation(summary = "Apaga a meta do mês", description = "Exige SALES_GOAL_MANAGE. Auditado. Mês já fechado: "
            + "mesma trava do PUT (`confirmarMesFechado=true`, senão 409 CLOSED_MONTH_GOAL).")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Apagada"),
            @ApiResponse(responseCode = "400", description = "Mês inválido", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content),
            @ApiResponse(responseCode = "404", description = "SALES_GOAL_NOT_FOUND — sem meta para o mês", content = @Content),
            @ApiResponse(responseCode = "409", description = "CLOSED_MONTH_GOAL — mês fechado sem confirmação",
                    content = @Content)
    })
    @DeleteMapping("/vendas/metas/{month}")
    @PreAuthorize("hasAuthority('SALES_GOAL_MANAGE')")
    public ResponseEntity<Void> deleteGoal(@PathVariable String month,
            @RequestParam(defaultValue = "false") boolean confirmarMesFechado, Authentication authentication) {
        auditarMeta(useCase.deleteGoal(month(month), confirmarMesFechado), authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Progresso da meta do mês",
            description = "Receita líquida do mês até agora (mesma regra do summary, fuso America/Sao_Paulo), a "
                    + "meta e o unicórnio (nulos sem meta) e os dias de funcionamento do mês. Leve: o PDV chama "
                    + "depois de cada venda para saber se a meta foi batida.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "400", description = "Mês fora do formato yyyy-MM", content = @Content)
    })
    @GetMapping("/vendas/metas/{month}/progresso")
    @PreAuthorize("hasAuthority('ORDER_READ')")
    public GoalProgressResponse goalProgress(@PathVariable String month) {
        return GoalProgressResponse.of(useCase.goalProgress(month(month)));
    }

    public record GoalRequest(@NotNull @Schema(example = "15000.00") BigDecimal amount,
            @Schema(example = "18000.00", description = "Unicórnio (opcional), acima de amount") BigDecimal stretchAmount) {
    }

    public record GoalResponse(@Schema(example = "2026-10") String month, BigDecimal amount, BigDecimal stretchAmount,
            String updatedBy, Instant updatedAt) {
        static GoalResponse of(SalesGoal goal) {
            return new GoalResponse(goal.month().toString(), goal.amount(), goal.stretchAmount(), goal.updatedBy(),
                    goal.updatedAt());
        }
    }

    public record MonthResultResponse(@Schema(example = "2026-11") String month,
            @Schema(description = "Meta que valia no mês; nulo = sem meta") BigDecimal goal,
            @Schema(description = "Unicórnio que valia no mês; nulo = sem unicórnio (o admin usa meta +10%)")
            BigDecimal stretchGoal, String goalUpdatedBy, Instant goalUpdatedAt,
            BigDecimal revenue, long orders, BigDecimal averageTicket,
            @Schema(example = "2026-11-14", description = "Dia comercial de maior faturamento; nulo sem venda")
            LocalDate bestDay, BigDecimal bestDayRevenue,
            @Schema(description = "Mês corrente, ainda em andamento") boolean partial) {
        static MonthResultResponse of(SalesAnalytics.MonthResult r) {
            return new MonthResultResponse(r.month().toString(), r.goal(), r.stretchGoal(), r.goalUpdatedBy(),
                    r.goalUpdatedAt(), r.revenue(), r.orders(), r.averageTicket(), r.bestDay(), r.bestDayRevenue(),
                    r.partial());
        }
    }

    public record GoalProgressResponse(@Schema(example = "2026-12") String month, BigDecimal revenue, long orders,
            BigDecimal goal, BigDecimal stretchGoal, int openDays, int openDaysElapsed, int openDaysRemaining) {
        static GoalProgressResponse of(SalesAnalytics.GoalProgress p) {
            return new GoalProgressResponse(p.month().toString(), p.revenue(), p.orders(), p.goal(), p.stretchGoal(),
                    p.openDays(), p.openDaysElapsed(), p.openDaysRemaining());
        }
    }

    private static YearMonth month(String raw) {
        try {
            return YearMonth.parse(raw);
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("Mês deve estar no formato yyyy-MM");
        }
    }

    private static SalesAnalytics.CustomerSort customerSort(String raw) {
        return switch (raw == null ? "revenue" : raw.toLowerCase(Locale.ROOT)) {
            case "revenue" -> SalesAnalytics.CustomerSort.REVENUE;
            case "orders" -> SalesAnalytics.CustomerSort.ORDERS;
            case "lastpurchase" -> SalesAnalytics.CustomerSort.LAST_PURCHASE;
            default -> throw new IllegalArgumentException("sortBy deve ser revenue, orders ou lastPurchase");
        };
    }
}
