package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.in.converter.CashRegisterDTOConverter;
import com.cernecommerce.adapter.in.converter.OrderDTOConverter;
import com.cernecommerce.adapter.in.dtos.request.CashMovementRequest;
import com.cernecommerce.adapter.in.dtos.request.CloseCashRegisterSessionRequest;
import com.cernecommerce.adapter.in.dtos.request.OpenCashRegisterSessionRequest;
import com.cernecommerce.adapter.in.dtos.request.SaleRequest;
import com.cernecommerce.adapter.in.dtos.request.SettleOnlineOrderRequest;
import com.cernecommerce.adapter.in.dtos.response.CashMovementResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.CashRegisterSessionResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.OperatorSessionStatsResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.OrderResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.PaymentTotalResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.ReceiptEmailResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.SessionSummaryResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.SaleReceiptResponseDTO;
import com.cernecommerce.core.domain.event.AuditEvent;
import com.cernecommerce.core.domain.event.AuditEvent.EventType;
import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.estoque.MovementType;
import com.cernecommerce.core.domain.model.pagamento.OrderPayment;
import com.cernecommerce.core.domain.model.pdv.CashMovement;
import com.cernecommerce.core.domain.model.pdv.CashRegisterSession;
import com.cernecommerce.core.domain.model.pdv.CashRegisterSessionFilter;
import com.cernecommerce.core.domain.model.pedido.Order;
import com.cernecommerce.core.domain.model.pedido.OrderDelivery;
import com.cernecommerce.core.domain.exception.pdv.SaleEmptyException;
import com.cernecommerce.core.domain.exception.pdv.CashRegisterSessionNotOwnedException;
import com.cernecommerce.core.ports.in.PdvUseCase;
import com.cernecommerce.core.ports.in.PdvUseCase.PaymentCommand;
import com.cernecommerce.core.ports.in.PdvUseCase.SaleItemCommand;
import com.cernecommerce.core.ports.in.ReceiptEmailUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.format.annotation.DateTimeFormat;

import java.net.URI;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.time.Instant;

/**
 * Controller do domínio <b>vendas-balcao (PDV)</b>.
 *
 * <p>Fluxo hexagonal Controller → {@link PdvUseCase} → service. Os {@code AuditEvent} são publicados
 * aqui, e não no service, porque {@code HexagonalArchitectureTest} barra
 * {@code ApplicationEventPublisher} em {@code core/service}.</p>
 */
@RestController
@RequestMapping("/pdv")
@Tag(name = "PDV (Vendas Balcão)", description = "Frente de caixa")
@SecurityRequirement(name = "bearerAuth")
@Validated
public class PdvController {

    private static final String DISCOUNT_AUTHORITY = "PDV_SALE_DISCOUNT";
    private static final String CLOSE_ANY_AUTHORITY = "PDV_SESSION_CLOSE_ANY";
    /** PDV-C047 — ler o caixa de outro operador (V163). */
    static final String READ_ANY_AUTHORITY = "PDV_SESSION_READ_ANY";

    private final PdvUseCase pdvUseCase;
    private final OrderDTOConverter orderConverter;
    private final CashRegisterDTOConverter cashRegisterConverter;
    private final ApplicationEventPublisher publisher;
    private final ReceiptEmailUseCase receiptEmailUseCase;
    private final com.cernecommerce.adapter.in.converter.AtencaoEnricher atencaoEnricher;

    public PdvController(PdvUseCase pdvUseCase, OrderDTOConverter orderConverter,
            CashRegisterDTOConverter cashRegisterConverter, ApplicationEventPublisher publisher,
            ReceiptEmailUseCase receiptEmailUseCase,
            com.cernecommerce.adapter.in.converter.AtencaoEnricher atencaoEnricher) {
        this.atencaoEnricher = atencaoEnricher;
        this.pdvUseCase = pdvUseCase;
        this.receiptEmailUseCase = receiptEmailUseCase;
        this.orderConverter = orderConverter;
        this.cashRegisterConverter = cashRegisterConverter;
        this.publisher = publisher;
    }

    // ── Ciclo de caixa ───────────────────────────────────────────────────────────────────────

    @Operation(summary = "Lista sessões de caixa",
            description = "PDV-F026 — filtros opcionais: status (OPEN/CLOSED), operator (exato) e "
                    + "from/to sobre openedAt (ISO date-time, inclusivos). Ordenado por openedAt desc.")
    @GetMapping("/sessions")
    @PreAuthorize("hasAuthority('PDV_READ')")
    public ResponseEntity<PageResult<CashRegisterSessionResponseDTO>> listSessions(
            @RequestParam(required = false) CashRegisterSession.Status status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) String operator,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            Authentication authentication) {
        // PDV-C047 — sem PDV_SESSION_READ_ANY a lista é só dos caixas de quem pergunta: o filtro
        // operator é substituído, não recusado, para a tela do atendente continuar funcionando.
        String effectiveOperator = canReadAnySession(authentication) ? operator : authentication.getName();
        return ResponseEntity.ok(cashRegisterConverter.toResponse(pdvUseCase.listSessions(
                new CashRegisterSessionFilter(status, from, to, effectiveOperator), page, size)));
    }

    @Operation(summary = "Desempenho do operador nos últimos caixas fechados",
            description = "PDV-F056 — quantos caixas, o total vendido (soma do totalReceived do resumo de cada um), "
                    + "a média por caixa, as divergências e o troco deixado no último fechamento. `limit` caixas "
                    + "mais recentes (padrão 5, até 50). Sem PDV_SESSION_READ_ANY, só o próprio operador.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK", content = @Content(schema = @Schema(implementation = OperatorSessionStatsResponseDTO.class))),
            @ApiResponse(responseCode = "403", description = "Outro operador, sem PDV_SESSION_READ_ANY (SESSION_NOT_OWNED)", content = @Content)
    })
    @GetMapping("/sessions/operators/{username}/stats")
    @PreAuthorize("hasAuthority('PDV_READ')")
    public ResponseEntity<OperatorSessionStatsResponseDTO> operatorStats(@PathVariable("username") String username,
            @RequestParam(defaultValue = "5") @Min(1) @Max(50) int limit, Authentication authentication) {
        // PDV-C047 — mesma regra da lista e do resumo: o caixa dos colegas é do gerente.
        if (!canReadAnySession(authentication) && !username.equals(authentication.getName())) {
            throw CashRegisterSessionNotOwnedException.ofOperator(username, authentication.getName());
        }
        PdvUseCase.OperatorSessionStats stats = pdvUseCase.getOperatorStats(username, limit);
        OperatorSessionStatsResponseDTO dto = new OperatorSessionStatsResponseDTO();
        dto.setOperator(stats.operator());
        dto.setSessionCount(stats.sessionCount());
        dto.setTotalSold(stats.totalSold());
        dto.setAverageSold(stats.averageSold());
        dto.setDivergenceCount(stats.divergenceCount());
        dto.setTotalDifference(stats.totalDifference());
        dto.setLastLeftInDrawerAmount(stats.lastLeftInDrawerAmount());
        return ResponseEntity.ok(dto);
    }

    @Operation(summary = "Abre um caixa para o operador autenticado",
            description = "Uma sessão aberta por operador. O depósito informado aqui é o que todas "
                    + "as vendas deste caixa vão usar.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Aberto", content = @Content(schema = @Schema(implementation = CashRegisterSessionResponseDTO.class))),
            @ApiResponse(responseCode = "409", description = "O operador já tem caixa aberto", content = @Content),
            @ApiResponse(responseCode = "404", description = "Depósito não encontrado", content = @Content)
    })
    @PostMapping("/sessions")
    @PreAuthorize("hasAuthority('PDV_SESSION_MANAGE')")
    public ResponseEntity<CashRegisterSessionResponseDTO> openSession(
            @Valid @RequestBody OpenCashRegisterSessionRequest request, Authentication authentication) {
        CashRegisterSession session = pdvUseCase.openSession(authentication.getName(),
                request.getOpeningAmount(), request.getWarehouseCode());
        publisher.publishEvent(AuditEvent.of(EventType.CASH_SESSION_OPENED, authentication.getName(),
                Map.of("sessionId", session.id(),
                        "openingAmount", session.openingAmount(),
                        "warehouseCode", session.warehouseCode())));
        return ResponseEntity.created(URI.create("/pdv/sessions/" + session.id()))
                .body(cashRegisterConverter.toResponse(session));
    }

    @Operation(summary = "Caixa aberto do operador autenticado")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK", content = @Content(schema = @Schema(implementation = CashRegisterSessionResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "O operador não tem caixa aberto", content = @Content)
    })
    @GetMapping("/sessions/current")
    @PreAuthorize("hasAuthority('PDV_READ')")
    public ResponseEntity<CashRegisterSessionResponseDTO> getCurrentSession(Authentication authentication) {
        return ResponseEntity.ok(
                cashRegisterConverter.toResponse(pdvUseCase.getCurrentSession(authentication.getName())));
    }

    @Operation(summary = "Consulta uma sessão de caixa",
            description = "PDV-C047 — a de outro operador exige PDV_SESSION_READ_ANY (403 SESSION_NOT_OWNED).")
    @GetMapping("/sessions/{id}")
    @PreAuthorize("hasAuthority('PDV_READ')")
    public ResponseEntity<CashRegisterSessionResponseDTO> getSession(@PathVariable("id") Long sessionId,
            Authentication authentication) {
        return ResponseEntity.ok(cashRegisterConverter.toResponse(requireReadable(sessionId, authentication)));
    }

    @Operation(summary = "Registra sangria ou suprimento na sessão",
            description = "Exige que a sessão esteja aberta e pertença ao operador autenticado.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Registrado", content = @Content(schema = @Schema(implementation = CashMovementResponseDTO.class))),
            @ApiResponse(responseCode = "403", description = "A sessão é de outro operador", content = @Content),
            @ApiResponse(responseCode = "409", description = "Sessão já encerrada", content = @Content)
    })
    @PostMapping("/sessions/{id}/movements")
    @PreAuthorize("hasAuthority('PDV_SESSION_MANAGE')")
    public ResponseEntity<CashMovementResponseDTO> registerCashMovement(@PathVariable("id") Long sessionId,
            @Valid @RequestBody CashMovementRequest request, Authentication authentication) {
        CashMovement movement = pdvUseCase.registerCashMovement(sessionId, request.getType(),
                request.getAmount(), request.getReason(), authentication.getName());
        publisher.publishEvent(AuditEvent.of(EventType.CASH_MOVEMENT_REGISTERED, authentication.getName(),
                Map.of("sessionId", sessionId,
                        "type", movement.type().name(),
                        "amount", movement.amount(),
                        "reason", movement.reason())));
        return ResponseEntity.status(201).body(cashRegisterConverter.toResponse(movement));
    }

    @Operation(summary = "Lista os movimentos de caixa da sessão",
            description = "Paginado desde PDV-C012 — a rota devolvia a List inteira, sem teto, "
                    + "contra o resto do módulo. Ordem de lançamento (id crescente), que é a ordem "
                    + "em que os movimentos aconteceram.")
    @GetMapping("/sessions/{id}/movements")
    @PreAuthorize("hasAuthority('PDV_READ')")
    public ResponseEntity<PageResult<CashMovementResponseDTO>> listCashMovements(
            @PathVariable("id") Long sessionId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "50") @Min(1) @Max(100) int size,
            Authentication authentication) {
        requireReadable(sessionId, authentication);
        PageResult<CashMovement> result = pdvUseCase.listCashMovements(sessionId, page, size);
        return ResponseEntity.ok(new PageResult<>(
                cashRegisterConverter.toMovementResponses(result.content()),
                result.page(), result.size(), result.totalElements(), result.totalPages()));
    }

    @Operation(summary = "Fecha o caixa confrontando o contado com o esperado",
            description = "Divergência NÃO impede o fechamento — é registrada, como no fechamento de "
                    + "um balanço de inventário. Com PDV_SESSION_CLOSE_ANY fecha-se o caixa de qualquer "
                    + "operador (a conferência costuma ser do gerente); sem ela, só o próprio. `notes` registra o "
                    + "motivo do fechamento.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Fechado, com esperado × contado × diferença", content = @Content(schema = @Schema(implementation = CashRegisterSessionResponseDTO.class))),
            @ApiResponse(responseCode = "403", description = "Caixa de outro operador, sem PDV_SESSION_CLOSE_ANY", content = @Content),
            @ApiResponse(responseCode = "404", description = "Sessão não encontrada", content = @Content),
            @ApiResponse(responseCode = "409", description = "Sessão já encerrada ou com mesas abertas", content = @Content)
    })
    @PostMapping("/sessions/{id}/close")
    @PreAuthorize("hasAuthority('PDV_SESSION_CLOSE')")
    public ResponseEntity<CashRegisterSessionResponseDTO> closeSession(@PathVariable("id") Long sessionId,
            @Valid @RequestBody CloseCashRegisterSessionRequest request, Authentication authentication) {
        CashRegisterSession session = pdvUseCase.closeSession(sessionId, request.getCountedAmount(),
                request.getNotes(), authentication.getName(), canCloseAnySession(authentication),
                request.getLeftInDrawerAmount());
        Map<String, Object> details = new HashMap<>();
        details.put("sessionId", sessionId);
        details.put("expectedAmount", session.expectedAmount());
        details.put("countedAmount", session.countedAmount());
        details.put("differenceAmount", session.differenceAmount());
        details.put("diverges", session.diverges());
        details.put("operator", session.operator());
        if (session.closingNotes() != null) {
            details.put("notes", session.closingNotes());
        }
        if (session.leftInDrawerAmount() != null) {
            details.put("leftInDrawerAmount", session.leftInDrawerAmount());
        }
        publisher.publishEvent(
                AuditEvent.of(EventType.CASH_SESSION_CLOSED, authentication.getName(), details));
        return ResponseEntity.ok(cashRegisterConverter.toResponse(session));
    }

    // ── Venda ────────────────────────────────────────────────────────────────────────────────

    @Operation(summary = "Registra uma venda de balcão na sessão, captura o pagamento e dá baixa automática no estoque",
            description = "O preço e o custo de cada item são resolvidos pelo servidor a partir do "
                    + "catálogo, e o depósito vem da sessão de caixa — o request informa apenas SKU, "
                    + "quantidade e, opcionalmente, desconto e cliente. Desconto maior que zero exige "
                    + "a permissão PDV_SALE_DISCOUNT. `payments` exige pelo menos uma linha; a soma "
                    + "tem que cobrir o líquido, e só DINHEIRO pode ser tendido a mais para gerar troco. "
                    + "`reserveForPickup=true` (PDV-F008) grava RESERVADO em vez de CONCLUIDO — mercadoria "
                    + "já baixada e pagamento já capturado, só a retirada fica pendente; marcar como "
                    + "retirado depois é `POST /orders/{id}/status` com `CONCLUIDO`. `delivery` (PDV-F022) "
                    + "registra RETIRADA ou ENTREGA — RETIRADA grava CONCLUIDO (ou RESERVADO com "
                    + "`reserveForPickup=true`); ENTREGA grava RESERVADO e segue "
                    + "RESERVADO → SEPARADO → ENVIADO → ENTREGUE, e `delivery.fee` entra no total a "
                    + "pagar (fora do líquido). `items[].note` grava a observação da linha. PDV-F037: caixa "
                    + "aberto num dia anterior continua vendendo (sem corte de meia-noite). "
                    + "CRM-F010: uma linha `MARCADO` (com `dueDate`) deixa parte ou tudo para o cliente VIP "
                    + "pagar depois — exige PDV_SALE_ON_ACCOUNT (403 ON_ACCOUNT_NOT_ALLOWED), cliente "
                    + "(400 CUSTOMER_REQUIRED_FOR_ON_ACCOUNT), tag VIP (403 CUSTOMER_NOT_ELIGIBLE), "
                    + "nenhum vencido (409 CUSTOMER_HAS_OVERDUE) e limite (409 CREDIT_LIMIT_EXCEEDED). "
                    + "A linha fica ON_ACCOUNT, fora do caixa; o pedido conclui normalmente. "
                    + "PDV-F043: `clientSaleId` (UUID gerado no caixa, opcional) torna o reenvio seguro — a "
                    + "mesma chave devolve 200 com a venda já registrada; dois envios simultâneos, 409 "
                    + "DUPLICATE_CLIENT_SALE. "
                    + "Desconto do chefe: `bossDiscountPercent` (1–5, fora disso 400) com o valor rateado em "
                    + "`items[].discountAmount`; o concedido (Σ discountAmount − kit) tem que bater com "
                    + "percent × base elegível (líquido das linhas de categoria fora de `cashbackExcluded`, "
                    + "depois de kit e promoção), ±R$ 0,01 por linha — senão 409 DISCOUNT_LIMIT_EXCEEDED. "
                    + "Desconto concedido sem `bossDiscountPercent`, ou numa linha fora dos benefícios, também "
                    + "é 409 DISCOUNT_LIMIT_EXCEEDED. `bossDiscountPercent` com `cashbackToRedeem > 0`: 409 "
                    + "BENEFIT_CONFLICT. Venda com desconto do chefe não gera cashback.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Criada", content = @Content(schema = @Schema(implementation = OrderResponseDTO.class))),
            @ApiResponse(responseCode = "200", description = "PDV-F043 — reenvio com o mesmo clientSaleId: devolve a venda já registrada, sem registrar outra", content = @Content(schema = @Schema(implementation = OrderResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "Saldo ou pagamento insuficiente para a venda", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sessão de outro operador, ou desconto sem PDV_SALE_DISCOUNT", content = @Content),
            @ApiResponse(responseCode = "404", description = "Sessão de caixa ou SKU não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Sessão encerrada, produto sem preço, desconto do chefe fora da regra (DISCOUNT_LIMIT_EXCEEDED), desconto do chefe junto com resgate de cashback (BENEFIT_CONFLICT) ou pagamento não-dinheiro acima do total", content = @Content)
    })
    @PostMapping("/sessions/{id}/sales")
    @PreAuthorize("hasAuthority('PDV_SALE_MANAGE')")
    public ResponseEntity<OrderResponseDTO> registerSale(@PathVariable("id") Long sessionId,
            @Valid @RequestBody SaleRequest request, Authentication authentication) {
        if (request.isEmptySale()) {
            throw new SaleEmptyException();
        }
        List<SaleItemCommand> items = orderConverter.toCommands(request.getItems());
        // Kit montável: o desconto do kit é da cotação do servidor, não do atendente, e não pede permissão.
        // O que pede é o desconto que o atendente deu a mais numa linha do kit.
        List<com.cernecommerce.core.domain.model.estoque.KitSelection> kits =
                orderConverter.toKitSelections(request.getKits());
        List<PaymentCommand> payments = orderConverter.toPaymentCommands(request.getPayments());
        requireDiscountAuthority(items, authentication);
        requireDiscountAuthorityForKits(kits, authentication);
        // Desconto do chefe exige a permissão mesmo sem valor nas linhas. O resgate de cashback, não:
        // qualquer operador do PDV aplica.
        if (request.getBossDiscountPercent() != null) {
            requireDiscountPermission(authentication);
        }
        OnAccountGuard.requireAuthorityIfOnAccount(payments, authentication);

        OrderDelivery delivery = orderConverter.toDelivery(request.getDelivery());
        PdvUseCase.SaleRegistration registration = pdvUseCase.registerSaleIdempotent(sessionId,
                request.getCustomerId(), items, kits, payments, authentication.getName(),
                Boolean.TRUE.equals(request.getReserveForPickup()), delivery, request.getClientSaleId(), null,
                PdvUseCase.PromotionCheck.strict(request.getExpectedPromotionDiscount()),
                request.getCashbackToRedeem(),
                PdvUseCase.BossDiscountRequest.online(request.getBossDiscountPercent()));
        Order order = registration.order();
        // PDV-F043 — reenvio da mesma venda: nada aconteceu agora, então nenhum evento é publicado de
        // novo (estoque, cashback, automação de pós-venda). 200 com o pedido que já existia.
        if (registration.replayed()) {
            return ResponseEntity.ok(comCaixas(orderConverter.toResponse(order,
                    pdvUseCase.getOrderPayments(order.id())), order.id()));
        }

        // EST-C004: a venda é o caminho de maior volume de movimentação de estoque. É um evento por
        // operação (não por item) para não inundar a trilha numa venda com muitos itens.
        publisher.publishEvent(AuditEvent.of(EventType.STOCK_MOVEMENT_REGISTERED, authentication.getName(),
                Map.of("origin", "PDV_SALE",
                        "sessionId", sessionId,
                        "orderNumber", order.orderNumber(),
                        "warehouseCode", order.warehouseCode(),
                        "type", MovementType.SAIDA.name(),
                        "skus", order.items().stream().map(i -> i.sku()).distinct().toList(),
                        "itemCount", order.items().size(),
                        "kitCount", kits.size())));
        publishCashbackEarnedIfAny(order, authentication.getName());
        publishCashbackRedeemedIfAny(order, authentication.getName());
        OnAccountGuard.publishCreatedIfOnAccount(publisher, order, payments, authentication.getName());
        // Venda paga (concluída ou reservada para retirada): dispara as automações de VENDA_PDV_CONCLUIDA.
        Map<String, Object> saleDetails = new HashMap<>();
        // AuditEvent.of copia o mapa com Map.copyOf, que recusa valor nulo: um id ausente derrubava a
        // venda já gravada com 500 depois do commit.
        if (order.id() != null) {
            saleDetails.put("orderId", order.id());
        }
        saleDetails.put("orderNumber", String.valueOf(order.orderNumber()));
        saleDetails.put("status", order.status().name());
        if (order.customerId() != null) {
            saleDetails.put("customerId", order.customerId());
        }
        publisher.publishEvent(AuditEvent.of(EventType.PDV_SALE_COMPLETED, authentication.getName(), saleDetails));
        return ResponseEntity.status(201)
                .body(comCaixas(orderConverter.toResponse(order, pdvUseCase.getOrderPayments(order.id())),
                        order.id()));
    }

    /** V224 — caixas: as que esta venda abriu ("Caixa CX-0142 aberta (12 un.)"). */
    private com.cernecommerce.core.ports.in.CaixaUseCase caixaUseCase;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    public void setCaixaUseCase(com.cernecommerce.core.ports.in.CaixaUseCase caixaUseCase) {
        this.caixaUseCase = caixaUseCase;
    }

    private OrderResponseDTO comCaixas(OrderResponseDTO dto, Long orderId) {
        if (caixaUseCase != null && dto != null && orderId != null) {
            var abertas = caixaUseCase.abertasPeloPedido(orderId);
            if (!abertas.isEmpty()) {
                dto.setBoxesOpened(abertas.stream()
                        .map(com.cernecommerce.adapter.in.dtos.response.StockBoxResponses.Opened::from).toList());
            }
        }
        return dto;
    }

    @Operation(summary = "Consulta um pedido pelo id, com os pagamentos")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK", content = @Content(schema = @Schema(implementation = OrderResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado", content = @Content)
    })
    @GetMapping("/sales/{id}")
    @PreAuthorize("hasAuthority('PDV_READ')")
    public ResponseEntity<OrderResponseDTO> getOrder(@PathVariable("id") Long orderId) {
        Order order = pdvUseCase.getOrder(orderId);
        return ResponseEntity.ok(orderConverter.toResponse(order, pdvUseCase.getOrderPayments(orderId)));
    }

    @Operation(summary = "Envia o comprovante da compra para o e-mail do cliente vinculado",
            description = "Só quando o operador pede — balcão e mesa não mandam e-mail sozinhos. Vai "
                    + "para o e-mail do cliente vinculado ao pedido (não aceita endereço avulso). "
                    + "Envio assíncrono: 202 significa que saiu para o provedor, não que chegou.")
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "Enviado; `sentTo` traz o destinatário mascarado", content = @Content(schema = @Schema(implementation = ReceiptEmailResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado", content = @Content),
            @ApiResponse(responseCode = "422", description = "RECEIPT_EMAIL_UNAVAILABLE — pedido cancelado, sem cliente ou cliente sem e-mail", content = @Content)
    })
    @PostMapping("/sales/{id}/receipt/email")
    @PreAuthorize("hasAuthority('PDV_SALE_MANAGE')")
    public ResponseEntity<ReceiptEmailResponseDTO> emailSaleReceipt(@PathVariable("id") Long orderId) {
        return ResponseEntity.accepted().body(new ReceiptEmailResponseDTO(receiptEmailUseCase.sendPurchaseReceipt(orderId)));
    }

    @Operation(summary = "Comprovante interno da venda — não é documento fiscal",
            description = "Resumo para a loja imprimir/exportar (itens, valores, formas de "
                    + "pagamento). A NFC-e (Fatia 11) é quem substitui isto por um documento fiscal "
                    + "de verdade quando o emissor terceiro for integrado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK", content = @Content(schema = @Schema(implementation = SaleReceiptResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "Pedido não encontrado", content = @Content)
    })
    @GetMapping("/sales/{id}/receipt")
    @PreAuthorize("hasAuthority('PDV_READ')")
    public ResponseEntity<SaleReceiptResponseDTO> getSaleReceipt(@PathVariable("id") Long orderId) {
        Order order = pdvUseCase.getOrder(orderId);
        List<OrderPayment> payments = pdvUseCase.getOrderPayments(orderId);
        return ResponseEntity.ok(orderConverter.toReceipt(order, payments));
    }

    @Operation(summary = "Totais recebidos na sessão, por forma de pagamento",
            description = "Só pagamento CAPTURED conta. Devolve as quatro formas sempre, mesmo com "
                    + "total zero. Só DINHEIRO entra na conferência da gaveta no fechamento — "
                    + "débito, crédito e PIX se conferem contra a adquirente.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "404", description = "Sessão não encontrada", content = @Content)
    })
    @GetMapping("/sessions/{id}/payment-totals")
    @PreAuthorize("hasAuthority('PDV_READ')")
    public ResponseEntity<List<PaymentTotalResponseDTO>> getSessionPaymentTotals(
            @PathVariable("id") Long sessionId, Authentication authentication) {
        requireReadable(sessionId, authentication);
        return ResponseEntity.ok(
                orderConverter.toPaymentTotalResponse(pdvUseCase.getSessionPaymentTotals(sessionId)));
    }

    @Operation(summary = "Resumo do caixa: total vendido e totais por forma de pagamento (PDV-F038)",
            description = "totalReceived soma o líquido de todas as formas (dinheiro sem troco, estornos "
                    + "descontados, quitações de marcado incluídas). O marcado vendido vem em totalOnAccount, "
                    + "fora do total. Serve de prévia antes de fechar e de relatório depois.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "404", description = "Sessão não encontrada", content = @Content)
    })
    @GetMapping("/sessions/{id}/summary")
    @PreAuthorize("hasAuthority('PDV_READ')")
    public ResponseEntity<SessionSummaryResponseDTO> getSessionSummary(@PathVariable("id") Long sessionId,
            Authentication authentication) {
        requireReadable(sessionId, authentication);
        return ResponseEntity.ok(orderConverter.toSessionSummaryResponse(pdvUseCase.getSessionSummary(sessionId)));
    }

    @Operation(summary = "Lista os pedidos de uma sessão de caixa, do mais recente para o mais antigo")
    @GetMapping("/sessions/{id}/sales")
    @PreAuthorize("hasAuthority('PDV_READ')")
    public ResponseEntity<PageResult<OrderResponseDTO>> listSessionOrders(
            @PathVariable("id") Long sessionId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size,
            Authentication authentication) {
        requireReadable(sessionId, authentication);
        return ResponseEntity.ok(orderConverter.toResponse(pdvUseCase.listSessionOrders(sessionId, page, size)));
    }

    @Operation(summary = "Pedidos do aplicativo aguardando pagamento",
            description = "A lista que o caixa consulta quando o cliente chega à loja para retirar e "
                    + "pagar um pedido montado no app.")
    @GetMapping("/pending-online-orders")
    @PreAuthorize("hasAuthority('PDV_READ')")
    public ResponseEntity<PageResult<OrderResponseDTO>> listPendingOnlineOrders(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        PageResult<OrderResponseDTO> pedidos = orderConverter.toResponse(pdvUseCase.listPendingOnlineOrders(page, size));
        atencaoEnricher.pedidos(pedidos.content());
        return ResponseEntity.ok(pedidos);
    }

    @Operation(summary = "Liquida no balcão um pedido feito no aplicativo",
            description = "Recebe o pagamento, consome a reserva de estoque e conclui. O canal "
                    + "continua MARKETPLACE — o que muda é a sessão de caixa que passa a responder "
                    + "pelo dinheiro recebido. **PDV-C015: a rota passou a exigir corpo** — o "
                    + "pagamento recebido é registrado como em qualquer outra venda, e a cobrança "
                    + "de gateway aberta no checkout é encerrada. `payments` tem que somar "
                    + "EXATAMENTE o líquido: pedido de marketplace não tem onde guardar troco. Pendência 10 §4: "
                    + "aceita MARCADO (com dueDate), também misto, com as regras do balcão (CRM-F010): "
                    + "PDV_SALE_ON_ACCOUNT (403 ON_ACCOUNT_NOT_ALLOWED), cliente no pedido (400 "
                    + "CUSTOMER_REQUIRED_FOR_ON_ACCOUNT), VIP (403 CUSTOMER_NOT_ELIGIBLE), sem vencido (409 "
                    + "CUSTOMER_HAS_OVERDUE) e limite (409 CREDIT_LIMIT_EXCEEDED, contra o limite do BALCÃO). A parte "
                    + "marcada vira recebível ligado ao pedido e não entra no caixa.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liquidado", content = @Content(schema = @Schema(implementation = OrderResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "Pagamento insuficiente, ou acima do líquido (aqui não há troco)", content = @Content),
            @ApiResponse(responseCode = "403", description = "A sessão é de outro operador", content = @Content),
            @ApiResponse(responseCode = "404", description = "Sessão ou pedido não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Sessão encerrada, pedido que não está aguardando pagamento, ou pagamento não-dinheiro acima do total", content = @Content)
    })
    @PostMapping("/sessions/{id}/orders/{orderId}/settle")
    @PreAuthorize("hasAuthority('PDV_SALE_MANAGE')")
    public ResponseEntity<OrderResponseDTO> settleOnlineOrder(@PathVariable("id") Long sessionId,
            @PathVariable("orderId") Long orderId,
            @Valid @RequestBody SettleOnlineOrderRequest request, Authentication authentication) {
        List<PaymentCommand> payments = orderConverter.toPaymentCommands(request.getPayments());
        // Pendência 10 §4 — Marcado no pedido do app: a mesma permissão do balcão.
        OnAccountGuard.requireAuthorityIfOnAccount(payments, authentication);
        Order order = pdvUseCase.settleOnlineOrder(sessionId, orderId, payments, authentication.getName());
        OnAccountGuard.publishCreatedIfOnAccount(publisher, order, payments, authentication.getName());
        publisher.publishEvent(AuditEvent.of(EventType.STOCK_MOVEMENT_REGISTERED, authentication.getName(),
                Map.of("origin", "PDV_SETTLE_ONLINE",
                        "sessionId", sessionId,
                        "orderId", orderId,
                        "orderNumber", order.orderNumber(),
                        "warehouseCode", order.warehouseCode(),
                        "type", MovementType.SAIDA.name())));
        publishCashbackEarnedIfAny(order, authentication.getName());
        return ResponseEntity.ok(orderConverter.toResponse(order, pdvUseCase.getOrderPayments(order.id())));
    }

    /**
     * CRM-F003: um evento à parte do {@code STOCK_MOVEMENT_REGISTERED} da venda, e só quando há
     * ganho de verdade — venda anônima ou cliente sem CPF não gera nada, e não vale poluir a
     * trilha de auditoria com um evento de valor zero.
     */
    private void publishCashbackEarnedIfAny(Order order, String username) {
        if (order.totalCashbackEarned().signum() > 0) {
            publisher.publishEvent(AuditEvent.of(EventType.CASHBACK_EARNED, username,
                    Map.of("orderId", order.id(),
                            "orderNumber", order.orderNumber(),
                            "amount", order.totalCashbackEarned())));
        }
    }

    /** V186 — resgate de cashback na venda: evento próprio, só quando houve resgate. */
    private void publishCashbackRedeemedIfAny(Order order, String username) {
        if (order.cashbackRedeemed() != null && order.cashbackRedeemed().signum() > 0) {
            publisher.publishEvent(AuditEvent.of(EventType.CASHBACK_REDEEMED, username,
                    Map.of("orderId", order.id(),
                            "orderNumber", order.orderNumber(),
                            "customerId", order.customerId(),
                            "amount", order.cashbackRedeemed())));
        }
    }

    /**
     * Desconto exige permissão própria, e a checagem é programática porque depende do <b>corpo</b>
     * da requisição — {@code @PreAuthorize} decide antes de olhar o payload. Vender e abater não
     * são a mesma autorização: registrar venda é operação de caixa, conceder desconto é decisão
     * comercial.
     */
    private void requireDiscountAuthority(List<SaleItemCommand> items, Authentication authentication) {
        boolean hasDiscount = items.stream()
                .map(SaleItemCommand::discountAmount)
                .anyMatch(discount -> discount != null && discount.compareTo(BigDecimal.ZERO) > 0);
        if (hasDiscount) {
            requireDiscountPermission(authentication);
        }
    }

    private void requireDiscountAuthorityForKits(List<com.cernecommerce.core.domain.model.estoque.KitSelection> kits,
            Authentication authentication) {
        boolean hasDiscount = kits.stream()
                .flatMap(kit -> kit.picks().stream())
                .map(com.cernecommerce.core.domain.model.estoque.KitSelection.Pick::discountAmount)
                .anyMatch(discount -> discount != null && discount.compareTo(BigDecimal.ZERO) > 0);
        if (hasDiscount) {
            requireDiscountPermission(authentication);
        }
    }

    private void requireDiscountPermission(Authentication authentication) {
        boolean allowed = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(DISCOUNT_AUTHORITY::equals);
        if (!allowed) {
            throw new AccessDeniedException(
                    "Conceder desconto exige a permissão " + DISCOUNT_AUTHORITY + ".");
        }
    }

    /**
     * PDV-C037 — quem tem {@code PDV_SESSION_CLOSE_ANY} encerra o caixa de qualquer operador; os
     * demais, só o próprio. Era {@code ROLE_ADMIN}/{@code ROLE_DEV} fixo aqui, a única alçada do
     * módulo que não era permissão: um gerente não podia receber a conferência sem virar admin. A
     * V145 concede a permissão às duas roles, então o comportamento delas não mudou.
     */
    /**
     * PDV-C047 — quem tem {@code PDV_SESSION_READ_ANY} lê o caixa de qualquer operador; os demais,
     * só o próprio. Antes bastava {@code PDV_READ}, que o atendente tem (V86).
     */
    static boolean canReadAnySession(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> READ_ANY_AUTHORITY.equals(a.getAuthority()));
    }

    /** PDV-C047 — 404 se a sessão não existe; 403 {@code SESSION_NOT_OWNED} se é de outro sem a permissão. */
    private CashRegisterSession requireReadable(Long sessionId, Authentication authentication) {
        return pdvUseCase.getReadableSession(sessionId, authentication.getName(),
                canReadAnySession(authentication));
    }

    private static boolean canCloseAnySession(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(a -> CLOSE_ANY_AUTHORITY.equals(a.getAuthority()));
    }
}
