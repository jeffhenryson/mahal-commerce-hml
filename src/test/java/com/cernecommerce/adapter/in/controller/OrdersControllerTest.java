package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.core.domain.event.AuditEvent;
import com.cernecommerce.core.domain.model.pedido.OrderDelivery;
import com.cernecommerce.core.domain.exception.pedido.OrderHasNoDeliveryException;
import com.cernecommerce.core.domain.exception.pedido.InvalidDeliveryException;
import com.cernecommerce.core.domain.exception.pedido.InvalidOrderStatusTransitionException;
import com.cernecommerce.core.domain.exception.pedido.OrderNotFoundException;
import com.cernecommerce.core.domain.exception.pagamento.PaymentTotalMismatchException;
import com.cernecommerce.core.domain.model.pagamento.OrderPaymentCorrection;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import java.time.Instant;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.argThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.cernecommerce.adapter.in.converter.OrderDTOConverter;
import com.cernecommerce.adapter.in.dtos.response.OrderAdminResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.OrderSummaryResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.SaleReceiptResponseDTO;
import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.pdv.CashRegisterSession;
import com.cernecommerce.core.domain.model.pedido.OrderFilter;
import com.cernecommerce.core.domain.model.pagamento.PaymentMethod;
import com.cernecommerce.core.domain.exception.pedido.InvalidReportPeriodException;
import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.pedido.Order;
import com.cernecommerce.core.domain.model.pedido.OrderStatus;
import com.cernecommerce.core.domain.model.pedido.OrderSummary;
import com.cernecommerce.core.ports.in.CrmUseCase;
import com.cernecommerce.core.ports.in.PdvUseCase;
import com.cernecommerce.core.ports.in.OrderReportUseCase;
import com.cernecommerce.core.ports.in.OrderUseCase;
import com.cernecommerce.infra.handler.GlobalExceptionHandler;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public class OrdersControllerTest {

    private MockMvc mockMvc;
    private OrderUseCase orderUseCase;
    private OrderReportUseCase orderReportUseCase;
    private CrmUseCase crmUseCase;
    private PdvUseCase pdvUseCase;
    private OrderDTOConverter orderConverter;
    private ApplicationEventPublisher publisher;

    private com.cernecommerce.core.ports.in.ReceivableUseCase receivableUseCase;

    private com.cernecommerce.core.ports.in.PedidoAppUseCase pedidoAppUseCase;

    // ECM-F012 — com as permissões amplas: sem elas, /orders restringe aos canais da Central.
    private static final UsernamePasswordAuthenticationToken AUTH =
            new UsernamePasswordAuthenticationToken("admin", null, List.of(
                    new org.springframework.security.core.authority.SimpleGrantedAuthority("ORDER_READ"),
                    new org.springframework.security.core.authority.SimpleGrantedAuthority("ORDER_FULFILL")));

    @BeforeEach
    void setup() {
        orderUseCase = mock(OrderUseCase.class);
        orderReportUseCase = mock(OrderReportUseCase.class);
        crmUseCase = mock(CrmUseCase.class);
        pdvUseCase = mock(PdvUseCase.class);
        orderConverter = mock(OrderDTOConverter.class);
        publisher = mock(ApplicationEventPublisher.class);
        receivableUseCase = mock(com.cernecommerce.core.ports.in.ReceivableUseCase.class);
        when(receivableUseCase.findByOrderId(any())).thenReturn(java.util.Optional.empty());
        pedidoAppUseCase = mock(com.cernecommerce.core.ports.in.PedidoAppUseCase.class);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new OrdersController(orderUseCase, orderReportUseCase, crmUseCase, pdvUseCase, orderConverter,
                        publisher, receivableUseCase, pedidoAppUseCase))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void listOrders_returns_200() throws Exception {
        PageResult<Order> orderPage = new PageResult<>(List.of(), 0, 20, 0L, 0);
        when(orderUseCase.listOrders(any(OrderFilter.class), eq(0), eq(20)))
                .thenReturn(orderPage);
        
        PageResult<OrderAdminResponseDTO> dtoPage = new PageResult<>(List.of(), 0, 20, 0L, 0);
        when(orderConverter.toAdminResponse(orderPage)).thenReturn(dtoPage);

        mockMvc.perform(get("/orders")
                        .principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    /** PDV-F026 — filtros de caixa, comanda e número, e os métodos pagos de cada linha. */
    @Test
    void listOrders_bySession_passesTheFilters_andFillsPaymentMethodsInOneCall() throws Exception {
        PageResult<Order> orderPage = new PageResult<>(List.of(), 0, 20, 1L, 1);
        when(orderUseCase.listOrders(any(OrderFilter.class), eq(0), eq(20))).thenReturn(orderPage);
        OrderAdminResponseDTO linha = new OrderAdminResponseDTO();
        linha.setId(5L);
        when(orderConverter.toAdminResponse(orderPage)).thenReturn(new PageResult<>(List.of(linha), 0, 20, 1L, 1));
        when(orderUseCase.getCapturedPaymentMethods(List.of(5L)))
                .thenReturn(Map.of(5L, List.of(PaymentMethod.DINHEIRO, PaymentMethod.PIX)));

        mockMvc.perform(get("/orders").param("sessionId", "7").param("comandaId", "9")
                        .param("orderNumber", "000000123").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].paymentMethods[0]").value("DINHEIRO"))
                .andExpect(jsonPath("$.content[0].paymentMethods[1]").value("PIX"));

        verify(orderUseCase).listOrders(argThat((OrderFilter f) -> f.sessionId() == 7L && f.comandaId() == 9L
                && "000000123".equals(f.orderNumber())), eq(0), eq(20));
    }

    /** CRM fichas, fatia B — `produto` vai aparado para o filtro; fora de 2 a 80 caracteres, 400. */
    @Test
    void listOrders_byProduto_passaOTermo_eTamanhoInvalidoDa400() throws Exception {
        PageResult<Order> orderPage = new PageResult<>(List.of(), 0, 20, 0L, 0);
        when(orderUseCase.listOrders(any(OrderFilter.class), eq(0), eq(20))).thenReturn(orderPage);
        when(orderConverter.toAdminResponse(orderPage)).thenReturn(new PageResult<>(List.of(), 0, 20, 0L, 0));

        mockMvc.perform(get("/orders").param("produto", "  menta ").principal(AUTH))
                .andExpect(status().isOk());
        verify(orderUseCase).listOrders(argThat((OrderFilter f) -> "menta".equals(f.produto())), eq(0), eq(20));

        mockMvc.perform(get("/orders").param("produto", "m").principal(AUTH))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_FILTER"));
        mockMvc.perform(get("/orders").param("produto", "x".repeat(81)).principal(AUTH))
                .andExpect(status().isBadRequest());
    }

    /** PED-F003 — operador de cada linha pelo caixa, numa consulta só; sem caixa fica nulo. */
    @Test
    void listOrders_fillsOperatorNameFromTheSession_inOneCall() throws Exception {
        PageResult<Order> orderPage = new PageResult<>(List.of(), 0, 20, 3L, 1);
        when(orderUseCase.listOrders(any(OrderFilter.class), eq(0), eq(20))).thenReturn(orderPage);
        OrderAdminResponseDTO balcao = new OrderAdminResponseDTO();
        balcao.setId(1L);
        balcao.setSessionId(3L);
        OrderAdminResponseDTO mesmoCaixa = new OrderAdminResponseDTO();
        mesmoCaixa.setId(2L);
        mesmoCaixa.setSessionId(3L);
        OrderAdminResponseDTO app = new OrderAdminResponseDTO();
        app.setId(3L);
        when(orderConverter.toAdminResponse(orderPage))
                .thenReturn(new PageResult<>(List.of(balcao, mesmoCaixa, app), 0, 20, 3L, 1));
        when(pdvUseCase.getSessionOperators(List.of(3L))).thenReturn(Map.of(3L, "caixa1"));
        when(orderUseCase.getCapturedPaymentMethods(any())).thenReturn(Map.of());

        mockMvc.perform(get("/orders").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].operatorName").value("caixa1"))
                .andExpect(jsonPath("$.content[1].operatorName").value("caixa1"))
                .andExpect(jsonPath("$.content[2].operatorName").doesNotExist());

        verify(pdvUseCase).getSessionOperators(List.of(3L));
    }

    @Test
    void getOrder_fillsOperatorName() throws Exception {
        Order order = mock(Order.class);
        when(orderUseCase.getOrder(1L)).thenReturn(order);
        OrderAdminResponseDTO dto = new OrderAdminResponseDTO();
        dto.setId(1L);
        dto.setSessionId(3L);
        when(orderConverter.toAdminResponse(order)).thenReturn(dto);
        when(pdvUseCase.getSessionOperators(List.of(3L))).thenReturn(Map.of(3L, "caixa1"));

        mockMvc.perform(get("/orders/1").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.operatorName").value("caixa1"));
    }

    @Test
    void getOrder_returns_200() throws Exception {
        Order mockOrder = mock(Order.class);
        when(orderUseCase.getOrder(1L)).thenReturn(mockOrder);

        OrderAdminResponseDTO mockResponse = mock(OrderAdminResponseDTO.class);
        when(orderConverter.toAdminResponse(mockOrder)).thenReturn(mockResponse);

        mockMvc.perform(get("/orders/1")
                        .principal(AUTH))
                .andExpect(status().isOk());
    }

    @Test
    void changeStatus_returns_200() throws Exception {
        Order before = mock(Order.class);
        when(before.status()).thenReturn(OrderStatus.SEPARADO);
        when(orderUseCase.getOrder(1L)).thenReturn(before);
        
        Order after = mock(Order.class);
        when(after.status()).thenReturn(OrderStatus.ENVIADO);
        when(orderUseCase.changeStatus(1L, OrderStatus.ENVIADO, "admin")).thenReturn(after);

        OrderAdminResponseDTO mockResponse = mock(OrderAdminResponseDTO.class);
        when(orderConverter.toAdminResponse(after)).thenReturn(mockResponse);

        mockMvc.perform(post("/orders/1/status")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"ENVIADO\"}"))
                .andExpect(status().isOk());

        verify(publisher).publishEvent(any(Object.class));
    }

    @Test
    void changeStatusInBulk_cadaPedidoFalhaSozinho() throws Exception {
        Order reservado = mock(Order.class);
        when(reservado.status()).thenReturn(OrderStatus.RESERVADO);
        Order concluido = mock(Order.class);
        when(concluido.status()).thenReturn(OrderStatus.CONCLUIDO);
        when(orderUseCase.getOrder(1L)).thenReturn(reservado);
        when(orderUseCase.changeStatus(1L, OrderStatus.CONCLUIDO, "admin")).thenReturn(concluido);
        when(orderUseCase.getOrder(2L)).thenReturn(concluido);
        when(orderUseCase.changeStatus(2L, OrderStatus.CONCLUIDO, "admin"))
                .thenThrow(new InvalidOrderStatusTransitionException(2L, OrderStatus.CONCLUIDO, OrderStatus.CONCLUIDO));
        when(orderUseCase.getOrder(3L)).thenThrow(new OrderNotFoundException(3L));

        mockMvc.perform(post("/orders/bulk-status")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderIds\":[1,2,3],\"status\":\"CONCLUIDO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok[0]").value(1))
                .andExpect(jsonPath("$.failed[0].orderId").value(2))
                .andExpect(jsonPath("$.failed[0].code").value("INVALID_STATUS_TRANSITION"))
                .andExpect(jsonPath("$.failed[1].orderId").value(3))
                .andExpect(jsonPath("$.failed[1].code").value("ORDER_NOT_FOUND"));

        verify(publisher, times(1)).publishEvent(any(Object.class));
    }

    @Test
    void changeStatusInBulk_invarianteDeDominioNaoParaOLaco() throws Exception {
        // PED-C008 — antes, uma IllegalArgumentException do construtor de Order parava o laço: os
        // pedidos anteriores já estavam gravados e o cliente recebia 400 sem ok/failed.
        Order reservado = mock(Order.class);
        when(reservado.status()).thenReturn(OrderStatus.RESERVADO);
        Order concluido = mock(Order.class);
        when(concluido.status()).thenReturn(OrderStatus.CONCLUIDO);
        when(orderUseCase.getOrder(1L)).thenReturn(reservado);
        when(orderUseCase.changeStatus(1L, OrderStatus.CONCLUIDO, "admin"))
                .thenThrow(new IllegalArgumentException("invariante"));
        when(orderUseCase.getOrder(2L)).thenReturn(reservado);
        when(orderUseCase.changeStatus(2L, OrderStatus.CONCLUIDO, "admin")).thenReturn(concluido);

        mockMvc.perform(post("/orders/bulk-status")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderIds\":[1,2],\"status\":\"CONCLUIDO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ok[0]").value(2))
                .andExpect(jsonPath("$.failed[0].orderId").value(1))
                .andExpect(jsonPath("$.failed[0].code").value("INVALID_ORDER_STATE"));
    }

    @Test
    void changeStatusInBulk_listaVazia_retorna400() throws Exception {
        mockMvc.perform(post("/orders/bulk-status")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"orderIds\":[],\"status\":\"CONCLUIDO\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void correctPayments_gerentePassaCanCorrectClosed_eAudita() throws Exception {
        Order order = mock(Order.class);
        when(order.orderNumber()).thenReturn("000001000");
        OrderPaymentCorrection correction = new OrderPaymentCorrection(30L, 7L, "foi débito", "gerente",
                Instant.now(), 1L, true);
        when(orderUseCase.correctPayments(eq(7L), any(), eq("foi débito"), eq("gerente"), eq(true)))
                .thenReturn(new OrderUseCase.PaymentCorrectionResult(order, correction, List.of(), List.of()));
        when(orderConverter.toAdminResponse(order)).thenReturn(new OrderAdminResponseDTO());
        when(orderUseCase.getOrderPayments(7L)).thenReturn(List.of());

        mockMvc.perform(post("/orders/7/payments/correction")
                        .principal(new UsernamePasswordAuthenticationToken("gerente", null,
                                List.of(new SimpleGrantedAuthority("ORDER_PAYMENT_CORRECT_CLOSED"))))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"payments":[{"method":"DEBITO","amount":44.00}],"reason":"foi débito"}"""))
                .andExpect(status().isOk());

        verify(publisher).publishEvent(any(Object.class));
    }

    @Test
    void correctPayments_somaDiferente_retorna400PaymentTotalMismatch() throws Exception {
        when(orderUseCase.correctPayments(eq(7L), any(), any(), eq("admin"), eq(false)))
                .thenThrow(new PaymentTotalMismatchException(new BigDecimal("50.00"), new BigDecimal("44.00")));

        mockMvc.perform(post("/orders/7/payments/correction")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"payments":[{"method":"DINHEIRO","amount":50.00}],"reason":"x"}"""))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("PAYMENT_TOTAL_MISMATCH"));
    }

    /** PDV-F008 — o novo valor de enum precisa desserializar e passar pelo controller normalmente. */
    @Test
    void changeStatus_paraReservado_returns_200() throws Exception {
        Order before = mock(Order.class);
        when(before.status()).thenReturn(OrderStatus.CRIADO);
        when(orderUseCase.getOrder(1L)).thenReturn(before);

        Order after = mock(Order.class);
        when(after.status()).thenReturn(OrderStatus.RESERVADO);
        when(orderUseCase.changeStatus(1L, OrderStatus.RESERVADO, "admin")).thenReturn(after);

        OrderAdminResponseDTO mockResponse = mock(OrderAdminResponseDTO.class);
        when(orderConverter.toAdminResponse(after)).thenReturn(mockResponse);

        mockMvc.perform(post("/orders/1/status")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"RESERVADO\"}"))
                .andExpect(status().isOk());
    }

    /** Retirada de venda reservada: RESERVADO -> CONCLUIDO pelo mesmo endpoint genérico. */
    @Test
    void changeStatus_deReservadoParaConcluido_returns_200() throws Exception {
        Order before = mock(Order.class);
        when(before.status()).thenReturn(OrderStatus.RESERVADO);
        when(orderUseCase.getOrder(1L)).thenReturn(before);

        Order after = mock(Order.class);
        when(after.status()).thenReturn(OrderStatus.CONCLUIDO);
        when(orderUseCase.changeStatus(1L, OrderStatus.CONCLUIDO, "admin")).thenReturn(after);

        OrderAdminResponseDTO mockResponse = mock(OrderAdminResponseDTO.class);
        when(orderConverter.toAdminResponse(after)).thenReturn(mockResponse);

        mockMvc.perform(post("/orders/1/status")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"CONCLUIDO\"}"))
                .andExpect(status().isOk());
    }

    @Test
    void cancelOrder_returns_200() throws Exception {
        Order before = mock(Order.class);
        when(before.status()).thenReturn(OrderStatus.CRIADO);
        when(orderUseCase.getOrder(1L)).thenReturn(before);
        
        Order after = mock(Order.class);
        when(after.status()).thenReturn(OrderStatus.CANCELADO);
        when(orderUseCase.cancelOrder(1L, "Motivo", "admin")).thenReturn(after);

        OrderAdminResponseDTO mockResponse = mock(OrderAdminResponseDTO.class);
        when(orderConverter.toAdminResponse(after)).thenReturn(mockResponse);

        mockMvc.perform(post("/orders/1/cancel")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Motivo\"}"))
                .andExpect(status().isOk());

        verify(publisher).publishEvent(any(Object.class));
    }

    @Test
    void refundOrder_returns_200() throws Exception {
        Order before = mock(Order.class);
        when(before.status()).thenReturn(OrderStatus.PAGO);
        when(orderUseCase.getOrder(1L)).thenReturn(before);
        
        Order after = mock(Order.class);
        when(after.status()).thenReturn(OrderStatus.REEMBOLSADO);
        when(orderUseCase.refundOrder(eq(1L), any(OrderUseCase.RefundCommand.class), eq("admin"), anyBoolean()))
                .thenReturn(after);
        when(orderUseCase.getRefundSnapshot(1L)).thenReturn(
                new OrderUseCase.RefundSnapshot(new BigDecimal("20.00"), false, List.of()),
                new OrderUseCase.RefundSnapshot(new BigDecimal("50.00"), false, List.of()));

        OrderAdminResponseDTO mockResponse = mock(OrderAdminResponseDTO.class);
        when(orderConverter.toAdminResponse(after)).thenReturn(mockResponse);

        mockMvc.perform(post("/orders/1/refund")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Motivo\"}"))
                .andExpect(status().isOk());

        // Só o que este estorno devolveu, sem os R$ 20,00 de um estorno anterior.
        verify(publisher).publishEvent(argThat((Object e) -> e instanceof AuditEvent a
                && new BigDecimal("30.00").compareTo((BigDecimal) a.details().get("moneyRefunded")) == 0));
    }

    /** PED-F006 — a troca devolve o pedido atualizado e audita com a diferença. */
    @Test
    void exchangeItem_returns_200_andPublishesTheAudit() throws Exception {
        Order after = mock(Order.class);
        com.cernecommerce.core.domain.model.pedido.OrderItemExchange exchange =
                mock(com.cernecommerce.core.domain.model.pedido.OrderItemExchange.class);
        when(exchange.difference()).thenReturn(new BigDecimal("5.00"));
        when(orderUseCase.exchangeItem(eq(1L), argThat((OrderUseCase.ExchangeCommand c) ->
                c.settlementMethod() == com.cernecommerce.core.domain.model.pagamento.PaymentMethod.PIX
                        && c.newSku().equals("ZOMO-50-MENTA")), eq("admin")))
                .thenReturn(new OrderUseCase.ExchangeResult(after, exchange));
        when(orderConverter.toAdminResponse(after)).thenReturn(mock(OrderAdminResponseDTO.class));

        mockMvc.perform(post("/orders/1/items/exchange")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"ZOMO-50-UVA\",\"quantity\":1,\"destination\":\"RESTOCK\","
                                + "\"newSku\":\"ZOMO-50-MENTA\",\"newQuantity\":1,\"reason\":\"sabor errado\","
                                + "\"settlementMethod\":\"PIX\"}"))
                .andExpect(status().isOk());

        verify(publisher).publishEvent(any(Object.class));
    }

    @Test
    void exchangeItem_formaDeAcertoInvalida_returns400() throws Exception {
        mockMvc.perform(post("/orders/1/items/exchange")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"A\",\"quantity\":1,\"destination\":\"RESTOCK\","
                                + "\"newSku\":\"B\",\"newQuantity\":1,\"reason\":\"sabor errado\","
                                + "\"settlementMethod\":\"MARCADO\"}"))
                .andExpect(status().isBadRequest());
        verify(orderUseCase, never()).exchangeItem(any(), any(), any());
    }

    @Test
    void getSummary_returns_200_withMappedDto() throws Exception {
        OrderSummary summary = new OrderSummary(0, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO,
                Map.of(), Map.of(), BigDecimal.ZERO, List.of(), List.of());
        when(orderReportUseCase.getSummary(any(), any(), any(), any(), any(), any())).thenReturn(summary);

        OrderSummaryResponseDTO dto = new OrderSummaryResponseDTO();
        dto.setTotalOrders(0);
        when(orderConverter.toSummaryResponse(summary)).thenReturn(dto);

        mockMvc.perform(get("/orders/summary")
                        .principal(AUTH)
                        .param("from", "2026-01-01T00:00:00Z")
                        .param("to", "2026-01-31T23:59:59Z"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalOrders").value(0));
    }

    @Test
    void getSummary_returns_400_whenFromToMissing() throws Exception {
        mockMvc.perform(get("/orders/summary").principal(AUTH))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("MISSING_PARAMETER"));
    }

    @Test
    void getSummary_returns_400_whenPeriodInvalid() throws Exception {
        when(orderReportUseCase.getSummary(any(), any(), any(), any(), any(), any()))
                .thenThrow(new InvalidReportPeriodException("'from' não pode ser depois de 'to'"));

        mockMvc.perform(get("/orders/summary")
                        .principal(AUTH)
                        .param("from", "2026-02-01T00:00:00Z")
                        .param("to", "2026-01-01T00:00:00Z"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_REPORT_PERIOD"));
    }

    // PDV-F022 — edição da entrega

    @Test
    void updateDelivery_convertsPatchAndReturns200() throws Exception {
        OrderDelivery.Patch patch = new OrderDelivery.Patch(null, null, null, null, null, "1234", "5678", null, null);
        when(orderConverter.toDeliveryPatch(any())).thenReturn(patch);
        Order after = mock(Order.class);
        when(orderUseCase.updateDelivery(1L, patch, "admin")).thenReturn(after);
        when(orderConverter.toAdminResponse(after)).thenReturn(new OrderAdminResponseDTO());

        mockMvc.perform(patch("/orders/1/delivery")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pickupCode\":\"1234\",\"dropoffCode\":\"5678\"}"))
                .andExpect(status().isOk());

        verify(orderUseCase).updateDelivery(1L, patch, "admin");
        verify(publisher).publishEvent(any(Object.class));
    }

    @Test
    void updateDelivery_withFee_returns400InvalidDelivery() throws Exception {
        when(orderConverter.toDeliveryPatch(any())).thenReturn(
                new OrderDelivery.Patch(null, null, null, null, null, null, null, null, BigDecimal.ONE));
        when(orderUseCase.updateDelivery(eq(1L), any(), eq("admin")))
                .thenThrow(new InvalidDeliveryException("taxa de entrega não pode ser alterada depois da venda"));

        mockMvc.perform(patch("/orders/1/delivery")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fee\":1.00}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_DELIVERY"));
    }

    @Test
    void updateDelivery_orderWithoutDelivery_returns409() throws Exception {
        when(orderUseCase.updateDelivery(eq(1L), any(), eq("admin")))
                .thenThrow(new OrderHasNoDeliveryException(1L));

        mockMvc.perform(patch("/orders/1/delivery")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"trackingCode\":\"X\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("ORDER_HAS_NO_DELIVERY"));
    }

    private SaleReceiptResponseDTO receiptWith(Long customerId, Long sessionId) {
        SaleReceiptResponseDTO dto = new SaleReceiptResponseDTO();
        dto.setOrderId(1L);
        dto.setCustomerId(customerId);
        dto.setSessionId(sessionId);
        when(orderConverter.toReceipt(any(), any())).thenReturn(dto);
        return dto;
    }

    @Test
    void getReceipt_enrichesCustomerAndOperator() throws Exception {
        receiptWith(7L, 3L);
        Customer customer = mock(Customer.class);
        when(customer.nome()).thenReturn("Ana");
        when(customer.contato()).thenReturn("(21) 99999-0000");
        when(customer.cpf()).thenReturn("123.456.789-00");
        when(crmUseCase.findCustomersByIds(java.util.List.of(7L))).thenReturn(java.util.Map.of(7L, customer));
        CashRegisterSession session = mock(CashRegisterSession.class);
        when(session.operator()).thenReturn("caixa1");
        when(pdvUseCase.getSession(3L)).thenReturn(session);

        mockMvc.perform(get("/orders/1/receipt").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerName").value("Ana"))
                .andExpect(jsonPath("$.customerPhone").value("(21) 99999-0000"))
                .andExpect(jsonPath("$.customerDocument").value("123.456.789-00"))
                .andExpect(jsonPath("$.operatorName").value("caixa1"));
    }

    @Test
    void getReceipt_stillPrintsWhenCustomerOrSessionIsGone() throws Exception {
        receiptWith(7L, 3L);
        when(crmUseCase.findCustomersByIds(java.util.List.of(7L))).thenReturn(java.util.Map.of());
        when(pdvUseCase.getSession(3L)).thenThrow(new RuntimeException("sem sessão"));

        mockMvc.perform(get("/orders/1/receipt").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerId").value(7))
                .andExpect(jsonPath("$.customerName").doesNotExist())
                .andExpect(jsonPath("$.operatorName").doesNotExist());
    }

    /** V206 — o cupom de um cliente com o perfil excluído sai com o nome neutro e sem dados pessoais. */
    @Test
    void getReceipt_anonymizedCustomer_printsNeutralName() throws Exception {
        receiptWith(7L, null);
        Customer anon = Customer.of(7L, Customer.NOME_ANONIMIZADO, null, null, null, null,
                java.time.Instant.now(), com.cernecommerce.core.domain.model.crm.CustomerStage.NOVO_LEAD, null,
                null, null, "Novo", false, java.time.Instant.now());
        when(crmUseCase.findCustomersByIds(java.util.List.of(7L))).thenReturn(java.util.Map.of(7L, anon));

        mockMvc.perform(get("/orders/1/receipt").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.customerName").value("Cliente excluído"))
                .andExpect(jsonPath("$.customerPhone").doesNotExist())
                .andExpect(jsonPath("$.customerDocument").doesNotExist());
    }

    @Test
    void getReceipt_anonymousMarketplaceOrder_skipsLookups() throws Exception {
        receiptWith(null, null);

        mockMvc.perform(get("/orders/1/receipt").principal(AUTH)).andExpect(status().isOk());

        verifyNoInteractions(crmUseCase, pdvUseCase);
    }
}
