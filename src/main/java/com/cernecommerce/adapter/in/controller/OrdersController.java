package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.in.converter.OrderDTOConverter;
import com.cernecommerce.adapter.in.dtos.request.OrderAcceptRequest;
import com.cernecommerce.adapter.in.dtos.request.OrderCancelRequest;
import com.cernecommerce.adapter.in.dtos.request.OrderCustomerLinkRequest;
import com.cernecommerce.adapter.in.dtos.request.PreviewChecks;
import com.cernecommerce.adapter.in.dtos.response.OperationPreviewResponseDTO;
import com.cernecommerce.adapter.in.dtos.request.OrderRejectRequest;
import com.cernecommerce.adapter.in.dtos.request.OrderRefundRequest;
import com.cernecommerce.adapter.in.dtos.request.OrderItemExchangeRequest;
import com.cernecommerce.adapter.in.dtos.request.DeliveryRequest;
import com.cernecommerce.adapter.in.dtos.request.OrderStatusRequest;
import com.cernecommerce.adapter.in.dtos.request.OrderBulkStatusRequest;
import com.cernecommerce.adapter.in.dtos.request.OrderPaymentCorrectionRequest;
import com.cernecommerce.adapter.in.dtos.request.RefundItemLotRequest;
import com.cernecommerce.adapter.in.dtos.response.OrderAdminResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.OrderBulkStatusResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.PaymentCorrectionHistoryDTO;
import com.cernecommerce.core.domain.exception.pedido.InvalidOrderStatusTransitionException;
import com.cernecommerce.core.domain.exception.pedido.OrderNotFoundException;
import com.cernecommerce.adapter.in.dtos.response.OrderSummaryResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.SaleReceiptResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.TopProductResponseDTO;
import com.cernecommerce.core.domain.event.AuditEvent;
import com.cernecommerce.core.domain.event.AuditEvent.EventType;
import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.pagamento.OrderPayment;
import com.cernecommerce.core.domain.model.pedido.Order;
import com.cernecommerce.core.domain.model.pedido.OrderStatus;
import com.cernecommerce.core.domain.model.pagamento.PaymentMethod;
import com.cernecommerce.core.domain.model.pedido.OrderFilter;
import com.cernecommerce.core.domain.model.pedido.OrderSummary;
import com.cernecommerce.core.domain.model.pedido.SalesChannel;
import com.cernecommerce.core.ports.in.CrmUseCase;
import com.cernecommerce.core.ports.in.OrderReportUseCase;
import com.cernecommerce.core.ports.in.OrderUseCase;
import com.cernecommerce.core.ports.in.PdvUseCase;
import com.cernecommerce.core.ports.in.PedidoAppUseCase;
import com.cernecommerce.core.domain.model.ecommerce.AtendimentoPedidoApp;
import com.cernecommerce.core.ports.in.ReceivableUseCase;
import com.cernecommerce.core.domain.model.crm.Customer;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Visão de <b>pedidos do administrador</b> — atravessa canais.
 *
 * <p>Separada de {@code PdvController} porque o recorte é outro: o PDV enxerga a operação de um
 * caixa, esta superfície enxerga o pedido independentemente de ele ter nascido no balcão ou no
 * site. Aqui também aparecem <b>custo e margem</b>, que o DTO do PDV omite de propósito —
 * {@code PDV_READ} é a permissão mais distribuída do módulo.</p>
 */
@RestController
@RequestMapping("/orders")
@Tag(name = "Pedidos", description = "Visão do administrador, de todos os canais")
@SecurityRequirement(name = "bearerAuth")
@Validated
public class OrdersController {

    private static final String REFUND_AUTHORITY = "ORDER_REFUND";
    /** ECM-F012 — quem só opera a Central de Pedidos vê e mexe em pedido do app e da mesa, não do balcão. */
    private static final String READ_AUTHORITY = "ORDER_READ";
    private static final String FULFILL_AUTHORITY = "ORDER_FULFILL";
    private static final Set<SalesChannel> CENTRAL_CHANNELS = EnumSet.of(SalesChannel.MARKETPLACE, SalesChannel.MESA);

    private final OrderUseCase orderUseCase;
    private final OrderReportUseCase orderReportUseCase;
    private final CrmUseCase crmUseCase;
    private final PdvUseCase pdvUseCase;
    private final OrderDTOConverter orderConverter;
    private final ApplicationEventPublisher publisher;
    private final ReceivableUseCase receivableUseCase;
    private final PedidoAppUseCase pedidoAppUseCase;

    public OrdersController(OrderUseCase orderUseCase, OrderReportUseCase orderReportUseCase,
            CrmUseCase crmUseCase, PdvUseCase pdvUseCase, OrderDTOConverter orderConverter,
            ApplicationEventPublisher publisher, ReceivableUseCase receivableUseCase,
            PedidoAppUseCase pedidoAppUseCase) {
        this.receivableUseCase = receivableUseCase;
        this.pedidoAppUseCase = pedidoAppUseCase;
        this.orderUseCase = orderUseCase;
        this.orderReportUseCase = orderReportUseCase;
        this.crmUseCase = crmUseCase;
        this.pdvUseCase = pdvUseCase;
        this.orderConverter = orderConverter;
        this.publisher = publisher;
    }

    /**
     * Resolve {@code customerName} em lote para os pedidos já convertidos — evita uma consulta por
     * linha numa página de até 100 pedidos (EST-Vendas: nome do cliente denormalizado).
     */
    private List<OrderAdminResponseDTO> enrichCustomerNames(List<OrderAdminResponseDTO> content) {
        List<Long> customerIds = content.stream()
                .map(OrderAdminResponseDTO::getCustomerId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (customerIds.isEmpty()) {
            return content;
        }
        Map<Long, String> names = crmUseCase.findCustomerNames(customerIds);
        content.forEach(dto -> dto.setCustomerName(names.get(dto.getCustomerId())));
        return content;
    }

    /** Vazio = sem filtro; fora de 2 a 80 caracteres, 400 INVALID_FILTER. */
    static String produto(String produto) {
        if (produto == null || produto.isBlank()) {
            return null;
        }
        String termo = produto.trim();
        if (termo.length() < OrderFilter.PRODUTO_MIN || termo.length() > OrderFilter.PRODUTO_MAX) {
            throw new com.cernecommerce.core.domain.exception.crm.InvalidCustomerFilterException("produto",
                    "use de " + OrderFilter.PRODUTO_MIN + " a " + OrderFilter.PRODUTO_MAX + " caracteres");
        }
        return termo;
    }

    @Operation(summary = "Lista pedidos com filtros, do mais recente para o mais antigo",
            description = "Todo filtro é opcional. O período incide sobre a data de criação. PDV-F026: "
                    + "sessionId (caixa), comandaId (mesa) e orderNumber (exato); cada linha traz "
                    + "paymentMethods, os métodos CAPTURED do pedido. ECM-F012: com só ONLINE_ORDER_READ, "
                    + "channel é obrigatório e só MARKETPLACE ou MESA (403 no resto). CRM fichas (fatia B): "
                    + "`produto` (2 a 80 caracteres) acha o pedido com algum item que casa, sem acento, no nome do "
                    + "item, no SKU, no nome atual do produto ou no nome da faixa da sessão; fora do tamanho, 400 "
                    + "INVALID_FILTER.")
    @GetMapping
    @PreAuthorize("hasAnyAuthority('ORDER_READ','ONLINE_ORDER_READ')")
    public ResponseEntity<PageResult<OrderAdminResponseDTO>> listOrders(
            @RequestParam(required = false) SalesChannel channel,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) Long sessionId,
            @RequestParam(required = false) Long comandaId,
            @RequestParam(required = false) String orderNumber,
            @RequestParam(required = false) String produto,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            Authentication authentication) {
        if (!AuthUtils.hasAuthority(authentication, READ_AUTHORITY)
                && (channel == null || !CENTRAL_CHANNELS.contains(channel))) {
            throw new AccessDeniedException("Com ONLINE_ORDER_READ, filtre channel por MARKETPLACE ou MESA");
        }
        PageResult<OrderAdminResponseDTO> result = orderConverter.toAdminResponse(orderUseCase.listOrders(
                new OrderFilter(channel, status, customerId, from, to, sessionId, comandaId, orderNumber,
                        produto(produto)), page, size));
        enrichCustomerNames(result.content());
        enrichPaymentMethods(result.content());
        enrichOperatorNames(result.content());
        enrichAtendimentos(result.content());
        return ResponseEntity.ok(result);
    }

    /** ECM-F012 — a etapa do atendimento dos pedidos do app da página; uma consulta só. */
    private void enrichAtendimentos(List<OrderAdminResponseDTO> content) {
        List<Long> ids = content.stream()
                .filter(dto -> SalesChannel.MARKETPLACE.name().equals(dto.getChannel()))
                .map(OrderAdminResponseDTO::getId)
                .toList();
        if (ids.isEmpty()) {
            return;
        }
        Map<Long, AtendimentoPedidoApp> atendimentos = pedidoAppUseCase.atendimentosDe(ids).stream()
                .collect(Collectors.toMap(AtendimentoPedidoApp::orderId, Function.identity()));
        content.forEach(dto -> OrderDTOConverter.applyAtendimento(dto, atendimentos.get(dto.getId())));
    }

    /**
     * ECM-F012 — sem a permissão ampla ({@code ORDER_READ}/{@code ORDER_FULFILL}), só os canais da
     * Central de Pedidos. O {@code @PreAuthorize} já garantiu uma das duas.
     */
    private static void requireCentralChannel(Authentication authentication, String broadAuthority, Order order,
            Set<SalesChannel> allowed) {
        if (!AuthUtils.hasAuthority(authentication, broadAuthority) && !allowed.contains(order.channel())) {
            throw new AccessDeniedException("Pedido " + order.id() + " não é da Central de Pedidos");
        }
    }

    /** PED-F003 — o operador vem do caixa que liquidou o pedido; uma consulta por página. */
    private void enrichOperatorNames(List<OrderAdminResponseDTO> content) {
        List<Long> sessionIds = content.stream()
                .map(OrderAdminResponseDTO::getSessionId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (sessionIds.isEmpty()) {
            return;
        }
        Map<Long, String> operators = pdvUseCase.getSessionOperators(sessionIds);
        content.stream().filter(dto -> dto.getSessionId() != null)
                .forEach(dto -> dto.setOperatorName(operators.get(dto.getSessionId())));
    }

    /** PDV-F026 — uma consulta por página, não um recibo por pedido. */
    private void enrichPaymentMethods(List<OrderAdminResponseDTO> content) {
        List<Long> ids = content.stream().map(OrderAdminResponseDTO::getId).toList();
        if (ids.isEmpty()) {
            return;
        }
        Map<Long, List<PaymentMethod>> methods = orderUseCase.getCapturedPaymentMethods(ids);
        content.forEach(dto -> dto.setPaymentMethods(methods.getOrDefault(dto.getId(), List.of())));
    }

    @Operation(summary = "Resumo agregado de vendas do período",
            description = "from e to são obrigatórios (máx. 366 dias). Totais de receita e produtos "
                    + "mais vendidos só contam pedidos com pagamento confirmado (PAGO em diante, "
                    + "exceto REEMBOLSADO); ordersByStatus mostra a distribuição completa, incluindo "
                    + "CRIADO/AGUARDANDO_PAGAMENTO/CANCELADO. Pendência 9: dailyRevenue agrupado no dia de "
                    + "America/Sao_Paulo; warehouseCode opcional, como em /financeiro/margem.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK", content = @Content(schema = @Schema(implementation = OrderSummaryResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "from/to ausentes, from depois de to, ou intervalo maior que o teto permitido", content = @Content)
    })
    @GetMapping("/summary")
    @PreAuthorize("hasAuthority('ORDER_READ')")
    public ResponseEntity<OrderSummaryResponseDTO> getSummary(
            @RequestParam(required = false) SalesChannel channel,
            @RequestParam(required = false) OrderStatus status,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) String warehouseCode,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return ResponseEntity.ok(orderConverter.toSummaryResponse(
                orderReportUseCase.getSummary(channel, status, customerId, warehouseCode, from, to)));
    }

    @Operation(summary = "Produtos mais vendidos do período, por receita ou por quantidade",
            description = "from/to são opcionais: omitidos, considera o histórico completo (sem "
                    + "o teto de 366 dias de /summary — pedir o histórico inteiro é o próprio "
                    + "caso de uso). Mesma regra de pagamento confirmado de /summary: só conta "
                    + "pedidos PAGO em diante, exceto REEMBOLSADO. "
                    + "Empate desempata pelo outro critério (faturamento ↔ quantidade). "
                    + "Cada item traz também o card do carrossel do Dashboard: tipo, imageUrl, brand, "
                    + "categoryName, estoque/estoqueMinimo/estoqueCritico (aba Produtos) e posicaoAnterior "
                    + "(com prevFrom/prevTo). kind=ESSENCIA ranqueia os sabores mais usados nas sessões "
                    + "(exige from/to; revenue nulo).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "400", description = "from depois de to, intervalo maior que o teto (quando ambos informados), ou sortBy inválido", content = @Content)
    })
    @GetMapping("/analytics/top-products")
    @PreAuthorize("hasAuthority('ORDER_READ')")
    public ResponseEntity<List<TopProductResponseDTO>> getTopProducts(
            @RequestParam(required = false) SalesChannel channel,
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(defaultValue = "10") @Min(1) @Max(50) int limit,
            @RequestParam(defaultValue = "revenue") @Pattern(regexp = "revenue|quantity") String sortBy,
            @Parameter(description = "PRODUTO: só produtos do catálogo. SESSAO: sessões de narguilé e adicionais. "
                    + "ESSENCIA: sabores mais usados nas sessões. Omitido: tudo.")
            @RequestParam(required = false) OrderSummary.TopProduct.Kind kind,
            @Parameter(description = "Início do período anterior equivalente, para posicaoAnterior (tendência)")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant prevFrom,
            @Parameter(description = "Fim do período anterior equivalente")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant prevTo) {
        return ResponseEntity.ok(orderConverter.toTopSellersResponse(orderReportUseCase.getTopSellers(channel,
                customerId, from, to, limit, "quantity".equals(sortBy), kind, prevFrom, prevTo)));
    }

    @Operation(summary = "Detalha um pedido, com custo e margem por item")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK", content = @Content(schema = @Schema(implementation = OrderAdminResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado", content = @Content)
    })
    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ORDER_READ','ONLINE_ORDER_READ')")
    public ResponseEntity<OrderAdminResponseDTO> getOrder(@PathVariable("id") Long orderId,
            Authentication authentication) {
        Order order = orderUseCase.getOrder(orderId);
        requireCentralChannel(authentication, READ_AUTHORITY, order, CENTRAL_CHANNELS);
        OrderAdminResponseDTO dto = orderConverter.toAdminResponse(order);
        enrichCustomerNames(List.of(dto));
        enrichOperatorNames(List.of(dto));
        enrichAtendimentos(List.of(dto));
        // PDV-F026 — o detalhe deixa de precisar do recibo só para saber como o pedido foi pago.
        dto.setPayments(orderUseCase.getOrderPayments(orderId).stream().map(orderConverter::toResponse).toList());
        fillRefundedQuantities(dto, orderId);
        fillCustomerLink(dto, orderId);
        // CRM-F010 — situação do marcado, se houver.
        var receivable = receivableUseCase.findByOrderId(orderId).orElse(null);
        dto.setPaymentStatus(OrderDTOConverter.paymentStatus(receivable));
        dto.setReceivableId(receivable == null ? null : receivable.id());
        return ResponseEntity.ok(dto);
    }

    @Operation(summary = "Corrige a forma de pagamento do pedido, sem perder o registro do erro (PDV-F030)",
            description = "As linhas CAPTURED vigentes passam a CORRECTED (ficam no pedido como lastro e "
                    + "saem de payment-totals e da conferência do caixa); as informadas nascem CAPTURED. "
                    + "A soma tem que ser exatamente totalPayable — sem troco, nem em DINHEIRO; se o "
                    + "pedido tinha troco, changeAmount vai a zero. Com o caixa do pedido aberto basta "
                    + "ORDER_PAYMENT_CORRECT; depois do fechamento exige ORDER_PAYMENT_CORRECT_CLOSED e a "
                    + "divergência por método fica registrada no caixa fechado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Corrigido", content = @Content(schema = @Schema(implementation = OrderAdminResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "PAYMENT_TOTAL_MISMATCH, REASON_REQUIRED ou INVALID_PAYMENT_METHOD", content = @Content),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "CASH_SESSION_CLOSED, ORDER_NOT_CORRECTABLE ou GATEWAY_PAYMENT_NOT_CORRECTABLE", content = @Content)
    })
    @PostMapping("/{id}/payments/correction")
    @PreAuthorize("hasAnyAuthority('ORDER_PAYMENT_CORRECT', 'ORDER_PAYMENT_CORRECT_CLOSED')")
    public ResponseEntity<OrderAdminResponseDTO> correctPayments(@PathVariable("id") Long orderId,
            @Valid @RequestBody OrderPaymentCorrectionRequest request, Authentication authentication) {
        boolean canCorrectClosed = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch("ORDER_PAYMENT_CORRECT_CLOSED"::equals);
        OrderUseCase.PaymentCorrectionResult result = orderUseCase.correctPayments(orderId,
                orderConverter.toPaymentCommands(request.getPayments()), request.getReason(),
                authentication.getName(), canCorrectClosed);

        publisher.publishEvent(AuditEvent.of(EventType.ORDER_PAYMENT_CORRECTED, authentication.getName(),
                Map.of("orderId", orderId,
                        "orderNumber", String.valueOf(result.order().orderNumber()),
                        "correctionId", result.correction().id(),
                        "sessionWasClosed", result.correction().sessionWasClosed(),
                        "before", result.before().stream().map(OrdersController::auditLine).toList(),
                        "after", result.after().stream().map(OrdersController::auditLine).toList(),
                        "reason", result.correction().reason())));

        OrderAdminResponseDTO dto = orderConverter.toAdminResponse(result.order());
        enrichCustomerNames(List.of(dto));
        dto.setPayments(orderUseCase.getOrderPayments(orderId).stream().map(orderConverter::toResponse).toList());
        return ResponseEntity.ok(dto);
    }

    private static Map<String, Object> auditLine(OrderPayment payment) {
        return Map.of("method", payment.method().name(), "amount", payment.amount());
    }

    @Operation(summary = "Histórico de correções da forma de pagamento (PDV-F030)",
            description = "Da mais antiga para a mais recente. Pedido sem correção responde [].")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado", content = @Content)
    })
    @GetMapping("/{id}/payment-history")
    @PreAuthorize("hasAuthority('ORDER_READ')")
    public ResponseEntity<List<PaymentCorrectionHistoryDTO>> getPaymentHistory(@PathVariable("id") Long orderId) {
        return ResponseEntity.ok(orderUseCase.getPaymentHistory(orderId).stream()
                .map(entry -> new PaymentCorrectionHistoryDTO(entry.correction().id(),
                        entry.correction().correctedAt(), entry.correction().correctedBy(),
                        entry.correction().reason(),
                        entry.before().stream().map(orderConverter::toResponse).toList(),
                        entry.after().stream().map(orderConverter::toResponse).toList()))
                .toList());
    }

    @Operation(summary = "Recibo do pedido — funciona para BALCAO, MESA e MARKETPLACE",
            description = "Equivalente a GET /pdv/sales/{id}/receipt, mas sem exigir PDV_READ: "
                    + "pedido de marketplace nunca passa por um caixa, e pedido de MESA nasce de "
                    + "um fechamento de comanda, não de um sale — o endpoint do PDV responderia "
                    + "404 para ele. O endpoint do PDV continua existindo, sem mudança, para o "
                    + "fluxo de balcão; o admin já migrou para esta rota nos três canais.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK", content = @Content(schema = @Schema(implementation = SaleReceiptResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado", content = @Content)
    })
    @GetMapping("/{id}/receipt")
    @PreAuthorize("hasAuthority('ORDER_READ')")
    public ResponseEntity<SaleReceiptResponseDTO> getReceipt(@PathVariable("id") Long orderId) {
        Order order = orderUseCase.getOrder(orderId);
        List<OrderPayment> payments = orderUseCase.getOrderPayments(orderId);
        SaleReceiptResponseDTO receipt = orderConverter.toReceipt(order, payments);
        enrichReceipt(receipt);
        return ResponseEntity.ok(receipt);
    }

    /**
     * Cliente (nome, telefone, CPF) e operador do caixa para o cupom. São enfeites de impressão: se o
     * cliente foi removido do CRM ou a sessão não existe mais, o cupom sai sem eles em vez de falhar.
     */
    private void enrichReceipt(SaleReceiptResponseDTO receipt) {
        if (receipt.getCustomerId() != null) {
            try {
                // findCustomersByIds enxerga o cliente anonimizado (V206): o cupom reimpresso sai com
                // "Cliente excluído" e sem telefone/CPF, que já foram apagados.
                Customer customer = crmUseCase.findCustomersByIds(List.of(receipt.getCustomerId()))
                        .get(receipt.getCustomerId());
                if (customer != null) {
                    receipt.setCustomerName(customer.nome());
                    receipt.setCustomerPhone(customer.contato());
                    receipt.setCustomerDocument(customer.cpf());
                }
            } catch (RuntimeException e) {
                // cliente fora do CRM — o cupom sai só com o id
            }
        }
        if (receipt.getSessionId() != null) {
            try {
                receipt.setOperatorName(pdvUseCase.getSession(receipt.getSessionId()).operator());
            } catch (RuntimeException e) {
                // sessão ausente — o cupom sai sem operador
            }
        }
    }

    @Operation(summary = "Avança o pedido na esteira de fulfillment",
            description = "SEPARADO → ENVIADO → ENTREGUE. Pular etapas é recusado com 409. Também cobre "
                    + "a retirada de venda de balcão reservada (PDV-F008): RESERVADO → CONCLUIDO, "
                    + "disparada pelo operador quando o cliente volta para levar a mercadoria.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK", content = @Content(schema = @Schema(implementation = OrderAdminResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Transição não permitida", content = @Content)
    })
    @PostMapping("/{id}/status")
    @PreAuthorize("hasAnyAuthority('ORDER_FULFILL','ONLINE_ORDER_MANAGE')")
    public ResponseEntity<OrderAdminResponseDTO> changeStatus(@PathVariable("id") Long orderId,
            @Valid @RequestBody OrderStatusRequest request, Authentication authentication) {
        Order before = orderUseCase.getOrder(orderId);
        requireCentralChannel(authentication, FULFILL_AUTHORITY, before, Set.of(SalesChannel.MARKETPLACE));
        Order order = orderUseCase.changeStatus(orderId, request.getStatus(), authentication.getName());
        publisher.publishEvent(AuditEvent.of(EventType.ORDER_STATUS_CHANGED, authentication.getName(),
                Map.of("orderId", orderId,
                        "orderNumber", String.valueOf(order.orderNumber()),
                        "from", before.status().name(),
                        "to", order.status().name())));
        return ResponseEntity.ok(orderConverter.toAdminResponse(order));
    }

    @Operation(summary = "Move vários pedidos para o mesmo estado (\"Liberar selecionados/todos\")",
            description = "Equivale a chamar POST /orders/{id}/status para cada id, na ordem dada: cada "
                    + "pedido segue a máquina de estados e é gravado na própria transação, então um "
                    + "recusado não desfaz os outros. Os recusados voltam em `failed` com o mesmo "
                    + "errorCode do endpoint unitário (ORDER_NOT_FOUND, INVALID_STATUS_TRANSITION, "
                    + "CONCURRENT_UPDATE), mais INVALID_ORDER_STATE para invariante de domínio do pedido. "
                    + "Só aceita a esteira (SEPARADO/ENVIADO/ENTREGUE) e a retirada RESERVADO → CONCLUIDO. "
                    + "Máximo de 200 ids.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Processado — ver ok/failed",
                    content = @Content(schema = @Schema(implementation = OrderBulkStatusResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "Lista vazia, acima de 200 ou status ausente", content = @Content)
    })
    @PostMapping("/bulk-status")
    @PreAuthorize("hasAuthority('ORDER_FULFILL')")
    public ResponseEntity<OrderBulkStatusResponseDTO> changeStatusInBulk(
            @Valid @RequestBody OrderBulkStatusRequest request, Authentication authentication) {
        List<Long> ok = new ArrayList<>();
        List<OrderBulkStatusResponseDTO.Failure> failed = new ArrayList<>();
        for (Long orderId : request.getOrderIds().stream().distinct().toList()) {
            try {
                Order before = orderUseCase.getOrder(orderId);
                Order order = orderUseCase.changeStatus(orderId, request.getStatus(), authentication.getName());
                publisher.publishEvent(AuditEvent.of(EventType.ORDER_STATUS_CHANGED, authentication.getName(),
                        Map.of("orderId", orderId,
                                "orderNumber", String.valueOf(order.orderNumber()),
                                "from", before.status().name(),
                                "to", order.status().name(),
                                "bulk", true)));
                ok.add(orderId);
            } catch (OrderNotFoundException e) {
                failed.add(new OrderBulkStatusResponseDTO.Failure(orderId, "ORDER_NOT_FOUND", e.getMessage()));
            } catch (InvalidOrderStatusTransitionException e) {
                failed.add(new OrderBulkStatusResponseDTO.Failure(orderId, "INVALID_STATUS_TRANSITION", e.getMessage()));
            } catch (ObjectOptimisticLockingFailureException e) {
                failed.add(new OrderBulkStatusResponseDTO.Failure(orderId, "CONCURRENT_UPDATE",
                        "pedido alterado por outra operação, tente de novo"));
            } catch (IllegalArgumentException | IllegalStateException e) {
                // PED-C008 — invariante de domínio de UM pedido não pode parar o laço: os anteriores
                // já foram gravados e auditados, e o cliente ficaria sem saber quais. A mensagem do
                // domínio não sai (cita campo interno), como no handler global.
                failed.add(new OrderBulkStatusResponseDTO.Failure(orderId, "INVALID_ORDER_STATE",
                        "o pedido não está num estado que permita esta mudança"));
            }
        }
        return ResponseEntity.ok(new OrderBulkStatusResponseDTO(ok, failed));
    }

    @Operation(summary = "Edita a entrega do pedido depois da venda (PDV-F022)",
            description = "Mesmo corpo da entrega da venda, todos os campos opcionais: null mantém "
                    + "o valor atual, texto em branco apaga. Serve para preencher depois os códigos "
                    + "da 99 (pickupCode/dropoffCode), o rastreio dos Correios, o entregador ou "
                    + "corrigir o endereço. type e fee são congelados na venda — enviá-los com outro "
                    + "valor dá 400 INVALID_DELIVERY.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK", content = @Content(schema = @Schema(implementation = OrderAdminResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "INVALID_DELIVERY — fee/type alterados ou endereço incompleto", content = @Content),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "ORDER_HAS_NO_DELIVERY, ou ORDER_DELIVERY_NOT_EDITABLE (cancelado/reembolsado)", content = @Content)
    })
    @PatchMapping("/{id}/delivery")
    @PreAuthorize("hasAnyAuthority('ORDER_FULFILL','ONLINE_ORDER_MANAGE')")
    public ResponseEntity<OrderAdminResponseDTO> updateDelivery(@PathVariable("id") Long orderId,
            @Valid @RequestBody DeliveryRequest request, Authentication authentication) {
        requireCentralChannel(authentication, FULFILL_AUTHORITY, orderUseCase.getOrder(orderId),
                Set.of(SalesChannel.MARKETPLACE));
        Order order = orderUseCase.updateDelivery(orderId, orderConverter.toDeliveryPatch(request),
                authentication.getName());
        publisher.publishEvent(AuditEvent.of(EventType.ORDER_DELIVERY_UPDATED, authentication.getName(),
                Map.of("orderId", orderId, "orderNumber", String.valueOf(order.orderNumber()))));
        return ResponseEntity.ok(orderConverter.toAdminResponse(order));
    }

    @Operation(summary = "Aceita um pedido do app (Central de Pedidos, ECM-F012)",
            description = "Fachada do aceite no caixa (POST /pdv/app-orders/{id}/aceitar): o pedido passa a ser "
                    + "atendido pelo caixa aberto do operador — sessionId omitido usa o dele — e só esse caixa o "
                    + "liquida. Não muda o status (continua AGUARDANDO_PAGAMENTO até o pagamento); muda "
                    + "fulfillmentStatus para ACEITO. Na ENTREGA, deliveryFee é obrigatória (zero vale).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Aceito", content = @Content(schema = @Schema(implementation = OrderAdminResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "ORDER_NOT_MARKETPLACE, ou INVALID_DELIVERY (taxa ausente na entrega, presente na retirada)", content = @Content),
            @ApiResponse(responseCode = "403", description = "SESSION_NOT_OWNED — o caixa informado é de outro operador", content = @Content),
            @ApiResponse(responseCode = "404", description = "ORDER_NOT_FOUND, PEDIDO_APP_NOT_FOUND, ou NO_OPEN_SESSION sem sessionId e sem caixa aberto", content = @Content),
            @ApiResponse(responseCode = "409", description = "ORDER_ALREADY_ACCEPTED, ORDER_NOT_PENDING_ACCEPT, ou CASH_REGISTER_SESSION_CLOSED", content = @Content)
    })
    @PostMapping("/{id}/accept")
    @PreAuthorize("hasAnyAuthority('ONLINE_ORDER_MANAGE','PDV_SALE_MANAGE')")
    public ResponseEntity<OrderAdminResponseDTO> acceptOrder(@PathVariable("id") Long orderId,
            @Valid @RequestBody(required = false) OrderAcceptRequest request, Authentication authentication) {
        OrderAcceptRequest body = request == null ? new OrderAcceptRequest() : request;
        PedidoAppUseCase.PedidoApp aceito = pedidoAppUseCase.aceitarPedido(orderId, body.getSessionId(),
                body.getDeliveryFee(), authentication.getName());
        publisher.publishEvent(AuditEvent.of(EventType.ORDER_STATUS_CHANGED, authentication.getName(),
                Map.of("orderId", orderId,
                        "action", "ACCEPTED",
                        "sessionId", aceito.atendimento().sessionId())));
        return ResponseEntity.ok(toAdminResponse(aceito));
    }

    @Operation(summary = "Recusa um pedido do app com motivo padronizado (Central de Pedidos, ECM-F012)",
            description = "Fachada da recusa no caixa (POST /pdv/app-orders/{id}/recusar): cancela o pedido e "
                    + "devolve a reserva de estoque. O cliente recebe o motivo — o rótulo do reasonCode mais a "
                    + "note — no cancelReason. Vale enquanto o pedido não foi pago, inclusive depois de aceito.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Recusado", content = @Content(schema = @Schema(implementation = OrderAdminResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "ORDER_NOT_MARKETPLACE, ou INVALID_REJECTION (OUTRO sem note)", content = @Content),
            @ApiResponse(responseCode = "403", description = "SESSION_NOT_OWNED — já aceito no caixa de outro operador", content = @Content),
            @ApiResponse(responseCode = "404", description = "ORDER_NOT_FOUND ou PEDIDO_APP_NOT_FOUND", content = @Content),
            @ApiResponse(responseCode = "409", description = "ORDER_NOT_PENDING_ACCEPT, ou CASH_REGISTER_SESSION_CLOSED (o caixa que aceitou fechou: assuma antes)", content = @Content)
    })
    @PostMapping("/{id}/reject")
    @PreAuthorize("hasAnyAuthority('ONLINE_ORDER_MANAGE','PDV_SALE_MANAGE')")
    public ResponseEntity<OrderAdminResponseDTO> rejectOrder(@PathVariable("id") Long orderId,
            @Valid @RequestBody OrderRejectRequest request, Authentication authentication) {
        PedidoAppUseCase.PedidoApp recusado = pedidoAppUseCase.recusarPedido(orderId, request.getReasonCode(),
                request.getNote(), authentication.getName());
        // Mesmo evento de PedidoAppController.recusar: é ele que manda o e-mail ao cliente.
        Map<String, Object> details = new HashMap<>();
        details.put("orderId", orderId);
        details.put("origin", "PEDIDO_APP_RECUSADO");
        details.put("reason", recusado.atendimento().motivo());
        details.put("reasonCode", request.getReasonCode().name());
        publisher.publishEvent(AuditEvent.of(EventType.ORDER_CANCELLED, authentication.getName(), details));
        return ResponseEntity.ok(toAdminResponse(recusado));
    }

    private OrderAdminResponseDTO toAdminResponse(PedidoAppUseCase.PedidoApp pedido) {
        OrderAdminResponseDTO dto = orderConverter.toAdminResponse(pedido.order());
        enrichCustomerNames(List.of(dto));
        OrderDTOConverter.applyAtendimento(dto, pedido.atendimento());
        return dto;
    }

    @Operation(summary = "Cancela um pedido ANTES de pagamento confirmado e libera a reserva de estoque",
            description = "Só pedidos sem pagamento confirmado (CRIADO/AGUARDANDO_PAGAMENTO). Pedido "
                    + "com pagamento confirmado usa /refund — cancelar e reembolsar são eventos "
                    + "diferentes (PDV-F007).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Cancelado", content = @Content(schema = @Schema(implementation = OrderAdminResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Transição não permitida: pagamento já confirmado (use /refund), ou já CANCELADO", content = @Content)
    })
    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAuthority('ORDER_CANCEL')")
    public ResponseEntity<OrderAdminResponseDTO> cancelOrder(@PathVariable("id") Long orderId,
            @Valid @RequestBody OrderCancelRequest request, Authentication authentication) {
        Order before = orderUseCase.getOrder(orderId);
        Order order = orderUseCase.cancelOrder(orderId, request.getReason(), authentication.getName());
        Map<String, Object> details = new HashMap<>();
        details.put("orderId", orderId);
        details.put("orderNumber", String.valueOf(order.orderNumber()));
        details.put("statusBefore", before.status().name());
        details.put("reason", request.getReason());
        details.put("skus", order.items().stream().map(item -> item.sku()).toList());
        publisher.publishEvent(
                AuditEvent.of(EventType.ORDER_CANCELLED, authentication.getName(), details));
        return ResponseEntity.ok(orderConverter.toAdminResponse(order));
    }

    @Operation(summary = "Reembolsa um pedido DEPOIS de pagamento confirmado",
            description = "Devolve a mercadoria ao estoque, estorna cada pagamento CAPTURED com uma "
                    + "linha REFUNDED do mesmo método e valor, e reverte no ledger de cashback todo "
                    + "ganho EARNED do pedido — tudo na mesma transação. Só pedidos com pagamento "
                    + "confirmado (PAGO em diante); pedido pré-pagamento usa /cancel.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Reembolsado", content = @Content(schema = @Schema(implementation = OrderAdminResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado", content = @Content),
            @ApiResponse(responseCode = "403", description = "REFUND_NOT_OWN_SESSION — com só ORDER_REFUND_OWN_SESSION, "
                    + "o pedido não é da sessão de caixa aberta de quem estorna", content = @Content),
            @ApiResponse(responseCode = "409", description = "Transição não permitida: sem pagamento confirmado (use /cancel), ou já CANCELADO/REEMBOLSADO; "
                    + "CASH_REFUND_REQUIRES_OPEN_SESSION — devolve dinheiro e quem estorna não tem caixa aberto (PED-C009); "
                    + "CASH_REGISTER_SESSION_CLOSED — o caixa de quem estorna fechou no meio (PED-C013)", content = @Content),
            @ApiResponse(responseCode = "422", description = "REFUND_QUANTITY_EXCEEDED — mais unidades do que restam "
                    + "para estornar", content = @Content)
    })
    @PostMapping("/{id}/refund")
    @PreAuthorize("hasAnyAuthority('ORDER_REFUND', 'ORDER_REFUND_OWN_SESSION')")
    public ResponseEntity<OrderAdminResponseDTO> refundOrder(@PathVariable("id") Long orderId,
            @Valid @RequestBody OrderRefundRequest request, Authentication authentication) {
        Order before = orderUseCase.getOrder(orderId);
        List<OrderUseCase.RefundItemLot> itemLots = request.getItemLots() == null ? List.of()
                : request.getItemLots().stream()
                        .map(l -> new OrderUseCase.RefundItemLot(l.getSku(), l.getLotCode(), l.getExpiryDate()))
                        .toList();
        List<OrderUseCase.RefundItemCommand> items = request.getItems() == null ? List.of()
                : request.getItems().stream()
                        .map(i -> new OrderUseCase.RefundItemCommand(i.getSku(), i.getQuantity(), i.getDestination()))
                        .toList();
        boolean restock = request.getRestock() == null || request.getRestock();
        // PED-F004 — sem ORDER_REFUND, a rota só foi liberada por ORDER_REFUND_OWN_SESSION (o vendedor).
        boolean ownSessionOnly = !AuthUtils.hasAuthority(authentication, REFUND_AUTHORITY);
        OrderUseCase.RefundSnapshot refundedBefore = orderUseCase.getRefundSnapshot(orderId);
        Order order = orderUseCase.refundOrder(orderId,
                new OrderUseCase.RefundCommand(request.getReason(), restock, itemLots, items, request.getRefundMethod()),
                authentication.getName(), ownSessionOnly);
        OrderUseCase.RefundSnapshot refunded = orderUseCase.getRefundSnapshot(orderId).since(refundedBefore);
        Map<String, Object> details = new HashMap<>();
        details.put("orderId", orderId);
        details.put("orderNumber", String.valueOf(order.orderNumber()));
        details.put("statusBefore", before.status().name());
        details.put("statusAfter", order.status().name());
        details.put("reason", request.getReason());
        details.put("partial", !items.isEmpty() && order.status() != OrderStatus.REEMBOLSADO);
        details.put("restock", restock);
        if (request.getRefundMethod() != null) {
            details.put("refundMethod", request.getRefundMethod().name());
        }
        details.put("moneyRefunded", refunded.money());
        details.put("onAccount", refunded.onAccount());
        details.put("refundedItems", refunded.items().stream()
                .map(i -> Map.of("orderItemId", i.orderItemId(), "quantity", i.quantity(), "amount", i.amount()))
                .toList());
        details.put("skus", items.isEmpty()
                ? order.items().stream().map(item -> item.sku()).toList()
                : items.stream().map(i -> i.sku() + " x" + i.quantity().stripTrailingZeros().toPlainString()
                        + " " + i.destination()).toList());
        publisher.publishEvent(
                AuditEvent.of(EventType.ORDER_REFUNDED, authentication.getName(), details));
        OrderAdminResponseDTO dto = orderConverter.toAdminResponse(order);
        fillRefundedQuantities(dto, orderId);
        return ResponseEntity.ok(dto);
    }

    @Operation(summary = "Troca unidades de um item do pedido por outro produto",
            description = "PED-F006 — no mesmo pedido e com histórico. As unidades devolvidas voltam ao estoque "
                    + "(RESTOCK) ou viram perda (DISCARD, sem mexer no saldo); o novo SKU entra no pedido pelo "
                    + "preço efetivo atual, sem desconto, com baixa no depósito do pedido. Só a diferença "
                    + "(novo − devolvido) move dinheiro: > 0 vira linha CAPTURED no caixa aberto de quem troca; "
                    + "< 0, linha REFUNDED (em dinheiro, sai da gaveta). O devolvido é o líquido proporcional "
                    + "das unidades, o mesmo unitário do estorno por item.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Trocado, com o pedido atualizado", content = @Content(schema = @Schema(implementation = OrderAdminResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "Corpo inválido; SETTLEMENT_METHOD_REQUIRED — há diferença e "
                    + "não veio settlementMethod; INSUFFICIENT_STOCK — sem saldo do newSku no depósito; "
                    + "PARENT_NOT_SELLABLE — newSku é base não vendável", content = @Content),
            @ApiResponse(responseCode = "404", description = "Pedido ou newSku não encontrado; NO_OPEN_SESSION — diferença a "
                    + "pagar (ou a devolver em dinheiro) sem caixa aberto de quem troca", content = @Content),
            @ApiResponse(responseCode = "409", description = "ORDER_NOT_EXCHANGEABLE — pedido não pago, cancelado, "
                    + "totalmente reembolsado ou de mesa; CASH_REGISTER_SESSION_CLOSED — o caixa fechou no meio", content = @Content),
            @ApiResponse(responseCode = "422", description = "EXCHANGE_ITEM_INVALID — sku fora do pedido, quantidade acima "
                    + "do que resta, linha que não é de catálogo ou newSku vendido por sessão", content = @Content)
    })
    @PostMapping("/{id}/items/exchange")
    @PreAuthorize("hasAuthority('ORDER_REFUND')")
    public ResponseEntity<OrderAdminResponseDTO> exchangeItem(@PathVariable("id") Long orderId,
            @Valid @RequestBody OrderItemExchangeRequest request, Authentication authentication) {
        PaymentMethod method = request.getSettlementMethod() == null ? null
                : PaymentMethod.valueOf(request.getSettlementMethod());
        OrderUseCase.ExchangeResult result = orderUseCase.exchangeItem(orderId, new OrderUseCase.ExchangeCommand(
                request.getSku(), request.getQuantity(), request.getDestination(), request.getNewSku(),
                request.getNewQuantity(), request.getReason(), method), authentication.getName());
        Order order = result.order();
        Map<String, Object> details = new HashMap<>();
        details.put("orderId", orderId);
        details.put("orderNumber", String.valueOf(order.orderNumber()));
        details.put("sku", request.getSku());
        details.put("quantity", request.getQuantity());
        details.put("destination", request.getDestination().name());
        details.put("newSku", request.getNewSku());
        details.put("newQuantity", request.getNewQuantity());
        details.put("difference", result.exchange().difference());
        details.put("reason", request.getReason());
        if (method != null) {
            details.put("settlementMethod", method.name());
        }
        // PDV UX parte 4 — só registro: quanto o cliente entregou em dinheiro e o troco.
        if (request.getCashReceived() != null) {
            details.put("cashReceived", request.getCashReceived());
            java.math.BigDecimal difference = result.exchange().difference();
            if (difference != null && difference.signum() > 0) {
                details.put("change", request.getCashReceived().subtract(difference));
            }
        }
        publisher.publishEvent(
                AuditEvent.of(EventType.ORDER_ITEM_EXCHANGED, authentication.getName(), details));
        OrderAdminResponseDTO dto = orderConverter.toAdminResponse(order);
        fillRefundedQuantities(dto, orderId);
        return ResponseEntity.ok(dto);
    }

    @Operation(summary = "Prévia do reembolso: o mesmo cálculo, sem gravar nada (PDV UX parte 4)",
            description = "Mesmo corpo de /refund (reason opcional) e os mesmos erros. Devolve o que sai, por onde "
                    + "e o \"Esperado no caixa\" antes e depois, do caixa aberto de quem estorna.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Prévia",
                    content = @Content(schema = @Schema(implementation = OperationPreviewResponseDTO.class))),
            @ApiResponse(responseCode = "403", description = "REFUND_NOT_OWN_SESSION", content = @Content),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Os mesmos do /refund", content = @Content),
            @ApiResponse(responseCode = "422", description = "REFUND_QUANTITY_EXCEEDED", content = @Content)
    })
    @PostMapping("/{id}/refund/preview")
    @PreAuthorize("hasAnyAuthority('ORDER_REFUND', 'ORDER_REFUND_OWN_SESSION')")
    public ResponseEntity<OperationPreviewResponseDTO> previewRefund(@PathVariable("id") Long orderId,
            @Validated(PreviewChecks.class) @RequestBody OrderRefundRequest request, Authentication authentication) {
        List<OrderUseCase.RefundItemCommand> items = request.getItems() == null ? List.of()
                : request.getItems().stream()
                        .map(i -> new OrderUseCase.RefundItemCommand(i.getSku(), i.getQuantity(), i.getDestination()))
                        .toList();
        boolean restock = request.getRestock() == null || request.getRestock();
        boolean ownSessionOnly = !AuthUtils.hasAuthority(authentication, REFUND_AUTHORITY);
        OrderUseCase.OperationPreview preview = orderUseCase.previewRefund(orderId,
                new OrderUseCase.RefundCommand(request.getReason(), restock, List.of(), items,
                        request.getRefundMethod()),
                authentication.getName(), ownSessionOnly);
        return ResponseEntity.ok(toPreviewResponse(preview));
    }

    @Operation(summary = "Prévia da troca de item: o mesmo cálculo, sem gravar nada (PDV UX parte 4)",
            description = "Mesmo corpo de /items/exchange (reason opcional) e os mesmos erros, inclusive "
                    + "INSUFFICIENT_STOCK do novo SKU.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Prévia",
                    content = @Content(schema = @Schema(implementation = OperationPreviewResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "SETTLEMENT_METHOD_REQUIRED, INSUFFICIENT_STOCK, "
                    + "PARENT_NOT_SELLABLE", content = @Content),
            @ApiResponse(responseCode = "404", description = "Pedido ou newSku não encontrado; NO_OPEN_SESSION",
                    content = @Content),
            @ApiResponse(responseCode = "409", description = "ORDER_NOT_EXCHANGEABLE", content = @Content),
            @ApiResponse(responseCode = "422", description = "EXCHANGE_ITEM_INVALID", content = @Content)
    })
    @PostMapping("/{id}/items/exchange/preview")
    @PreAuthorize("hasAuthority('ORDER_REFUND')")
    public ResponseEntity<OperationPreviewResponseDTO> previewExchange(@PathVariable("id") Long orderId,
            @Validated(PreviewChecks.class) @RequestBody OrderItemExchangeRequest request,
            Authentication authentication) {
        PaymentMethod method = request.getSettlementMethod() == null ? null
                : PaymentMethod.valueOf(request.getSettlementMethod());
        OrderUseCase.OperationPreview preview = orderUseCase.previewExchange(orderId,
                new OrderUseCase.ExchangeCommand(request.getSku(), request.getQuantity(), request.getDestination(),
                        request.getNewSku(), request.getNewQuantity(), request.getReason(), method),
                authentication.getName());
        return ResponseEntity.ok(toPreviewResponse(preview));
    }

    /** O "Esperado no caixa" sai da mesma conta do fechamento ({@code PdvUseCase#getExpectedCash}). */
    private OperationPreviewResponseDTO toPreviewResponse(OrderUseCase.OperationPreview preview) {
        OperationPreviewResponseDTO dto = new OperationPreviewResponseDTO();
        dto.setItemsAmount(preview.itemsAmount());
        dto.setNewItemsAmount(preview.newItemsAmount());
        dto.setCashbackReversed(preview.cashbackReversed());
        dto.setAmountToCustomer(preview.amountToCustomer());
        dto.setAmountFromCustomer(preview.amountFromCustomer());
        dto.setAllocations(preview.allocations().stream().map(a -> {
            OperationPreviewResponseDTO.Allocation allocation = new OperationPreviewResponseDTO.Allocation();
            allocation.setMethod(a.method().name());
            allocation.setDestination(a.destination());
            allocation.setAmount(a.amount());
            return allocation;
        }).toList());
        if (!preview.allocations().isEmpty()) {
            dto.setMethod(preview.allocations().getFirst().method().name());
            dto.setDestination(preview.allocations().getFirst().destination());
        }
        if (preview.sessionId() != null) {
            java.math.BigDecimal before = pdvUseCase.getExpectedCash(preview.sessionId());
            dto.setExpectedCashBefore(before);
            dto.setExpectedCashAfter(before.add(preview.drawerDelta()));
        }
        return dto;
    }

    @Operation(summary = "Vincula ou troca o cliente do pedido (PDV UX parte 4)",
            description = "Qualquer pedido, sem limite de tempo nem de caixa — inclusive venda anônima do balcão. "
                    + "Pedido pago: o cashback que ele gerou é estornado do cliente anterior e creditado no novo "
                    + "(pelas regras da venda), na mesma transação; o crédito acontece uma vez por pedido. "
                    + "Mesmo cliente: 200 sem mudança.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Vinculado, com o pedido atualizado",
                    content = @Content(schema = @Schema(implementation = OrderAdminResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado; CUSTOMER_NOT_FOUND", content = @Content),
            @ApiResponse(responseCode = "409", description = "ORDER_NOT_ELIGIBLE — pedido cancelado ou reembolsado, com "
                    + "parte marcada, ou que usou cashback do cliente anterior; CASHBACK_ALREADY_USED — o cliente "
                    + "anterior já resgatou o cashback deste pedido (nada muda)", content = @Content)
    })
    @PatchMapping("/{id}/customer")
    @PreAuthorize("hasAnyAuthority('ORDER_REFUND', 'ORDER_REFUND_OWN_SESSION')")
    public ResponseEntity<OrderAdminResponseDTO> linkCustomer(@PathVariable("id") Long orderId,
            @Valid @RequestBody OrderCustomerLinkRequest request, Authentication authentication) {
        OrderUseCase.CustomerLinkResult result = orderUseCase.linkCustomer(orderId, request.getCustomerId(),
                authentication.getName());
        Order order = result.order();
        if (result.link() != null) {
            Map<String, Object> details = new HashMap<>();
            details.put("orderId", orderId);
            details.put("orderNumber", String.valueOf(order.orderNumber()));
            // AuditEvent.of copia com Map.copyOf, que recusa valor nulo: venda anônima vai sem "from".
            if (result.link().fromCustomerId() != null) {
                details.put("fromCustomerId", result.link().fromCustomerId());
            }
            details.put("toCustomerId", result.link().toCustomerId());
            publisher.publishEvent(
                    AuditEvent.of(EventType.ORDER_CUSTOMER_LINKED, authentication.getName(), details));
        }
        OrderAdminResponseDTO dto = orderConverter.toAdminResponse(order);
        enrichCustomerNames(List.of(dto));
        enrichOperatorNames(List.of(dto));
        dto.setPayments(orderUseCase.getOrderPayments(orderId).stream().map(orderConverter::toResponse).toList());
        fillRefundedQuantities(dto, orderId);
        fillCustomerLink(dto, orderId);
        return ResponseEntity.ok(dto);
    }

    /** PDV UX parte 4 — "Cliente vinculado por X em dd/MM hh:mm". */
    private void fillCustomerLink(OrderAdminResponseDTO dto, Long orderId) {
        orderUseCase.getLatestCustomerLink(orderId).ifPresent(link -> {
            dto.setCustomerLinkedAt(link.createdAt());
            dto.setCustomerLinkedBy(link.username());
        });
    }

    /** PED-F004 — unidades já estornadas por linha, para o front limitar o próximo estorno. */
    private void fillRefundedQuantities(OrderAdminResponseDTO dto, Long orderId) {
        if (dto == null || dto.getItems() == null) {
            return;
        }
        Map<Long, java.math.BigDecimal> refunded = orderUseCase.getRefundedQuantities(orderId);
        dto.getItems().forEach(item -> item.setRefundedQuantity(
                item.getId() == null ? null : refunded.getOrDefault(item.getId(), java.math.BigDecimal.ZERO)));
    }
}
