package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.estoque.MovementType;
import com.cernecommerce.core.domain.model.estoque.Pricing;
import com.cernecommerce.core.domain.model.estoque.WarehouseType;
import com.cernecommerce.core.domain.model.pagamento.PaymentMethod;
import com.cernecommerce.core.domain.model.pdv.CashRegisterSession;
import com.cernecommerce.core.domain.model.pdv.Comanda;
import com.cernecommerce.core.domain.model.pedido.Order;
import com.cernecommerce.core.domain.model.pedido.RefundDestination;
import com.cernecommerce.core.domain.model.recebivel.ReceivablePayment;
import com.cernecommerce.core.domain.model.recebivel.ReceivablePaymentBatch;
import com.cernecommerce.core.domain.model.recebivel.ReceivablePaymentBatchReversal;
import com.cernecommerce.core.ports.in.ComandaUseCase;
import com.cernecommerce.core.ports.in.EstoqueUseCase;
import com.cernecommerce.core.ports.in.OrderUseCase;
import com.cernecommerce.core.ports.in.PdvUseCase;
import com.cernecommerce.core.ports.in.PdvUseCase.PaymentCommand;
import com.cernecommerce.core.ports.in.PdvUseCase.SaleItemCommand;
import com.cernecommerce.core.ports.out.crm.CustomerRepository;
import com.cernecommerce.core.ports.out.crm.MetricasClienteGatilho;
import com.cernecommerce.core.ports.out.recebivel.CustomerReceivableRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.verify;

/** V242 — cada caminho que muda os pedidos de um cliente avisa o recálculo do RFM. */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class MetricasClienteGatilhoIT {

    @MockitoBean MetricasClienteGatilho gatilho;
    @Autowired OrderUseCase orderUseCase;
    @Autowired PdvUseCase pdvUseCase;
    @Autowired ComandaUseCase comandaUseCase;
    @Autowired EstoqueUseCase estoqueUseCase;
    @Autowired CustomerRepository customers;
    @Autowired CustomerReceivableRepository recebiveis;
    @PersistenceContext EntityManager em;

    private String operador;
    private String uva;
    private String menta;
    private CashRegisterSession caixa;
    private Long ana;

    @BeforeEach
    void cenario() {
        String sufixo = UUID.randomUUID().toString().substring(0, 8);
        operador = "caixa-" + sufixo;
        uva = "UVA-" + sufixo;
        menta = "MENTA-" + sufixo;
        String deposito = "LOJA-" + sufixo;
        estoqueUseCase.createWarehouse(deposito, "Loja " + sufixo, WarehouseType.LOJA_FISICA);
        for (String sku : List.of(uva, menta)) {
            estoqueUseCase.createProduct(sku, "Produto " + sku, "Essências", List.of(),
                    Pricing.of(new BigDecimal("10.00"), null, new BigDecimal("100.00")));
            estoqueUseCase.adjustStock(sku, deposito, MovementType.ENTRADA, new BigDecimal("10.000"), "carga", operador);
        }
        caixa = pdvUseCase.openSession(operador, new BigDecimal("500.00"), deposito);
        ana = cliente("Ana " + sufixo);
        limpar();
    }

    private Long cliente(String nome) {
        return customers.save(Customer.create(nome, null, UUID.randomUUID().toString().substring(0, 12)
                + "@teste.com", null, "Balcão")).id();
    }

    private void limpar() {
        em.flush();
        em.clear();
        clearInvocations(gatilho);
    }

    private static List<PaymentCommand> dinheiro(String valor) {
        return List.of(new PaymentCommand(PaymentMethod.DINHEIRO, new BigDecimal(valor), null));
    }

    private Order venda(Long cliente) {
        return pdvUseCase.registerSale(caixa.id(), cliente, List.of(new SaleItemCommand(uva, new BigDecimal("2"),
                null)), dinheiro("200.00"), operador);
    }

    private void avisou(Long cliente) {
        verify(gatilho, atLeastOnce()).mudou(cliente);
    }

    @Test
    void vendaNoBalcao() {
        venda(ana);
        avisou(ana);
    }

    @Test
    void reembolsoParcial_eTotal() {
        Order order = venda(ana);
        limpar();

        orderUseCase.refundOrder(order.id(), new OrderUseCase.RefundCommand("defeito", true, List.of(),
                List.of(new OrderUseCase.RefundItemCommand(uva, BigDecimal.ONE, RefundDestination.RESTOCK))),
                operador, false);
        avisou(ana);
        limpar();

        orderUseCase.refundOrder(order.id(), "desistiu do resto", operador);
        avisou(ana);
    }

    @Test
    void trocaDeItem() {
        Order order = venda(ana);
        limpar();

        orderUseCase.exchangeItem(order.id(), new OrderUseCase.ExchangeCommand(uva, BigDecimal.ONE,
                RefundDestination.RESTOCK, menta, BigDecimal.ONE, "sabor errado", PaymentMethod.DINHEIRO), operador);
        avisou(ana);
    }

    @Test
    void trocaDeCliente_avisaOsDois() {
        Order order = venda(ana);
        Long bia = cliente("Bia");
        limpar();

        orderUseCase.linkCustomer(order.id(), bia, operador);
        avisou(ana);
        avisou(bia);
    }

    /** O schema do perfil dev não tem as chaves estrangeiras: o marcado em si não precisa existir. */
    @Test
    void pagamentoDeMarcado_eEstorno() {
        Instant agora = Instant.now();
        Long lote = recebiveis.saveBatch(new ReceivablePaymentBatch(null, ana, caixa.id(), BigDecimal.ZERO, operador,
                agora)).id();
        recebiveis.savePayment(new ReceivablePayment(null, -1L, lote, ana, BigDecimal.TEN, PaymentMethod.PIX, null,
                null, null, caixa.id(), operador, agora));
        avisou(ana);
        limpar();

        recebiveis.saveBatchReversal(new ReceivablePaymentBatchReversal(null, lote, "engano", operador, agora, true));
        avisou(ana);
    }

    @Test
    void mesa() {
        Comanda comanda = comandaUseCase.openComanda(caixa.id(), "Mesa 1", ana, operador);
        comandaUseCase.addItem(comanda.id(), uva, BigDecimal.ONE, operador);
        limpar();

        comandaUseCase.closeComanda(comanda.id(), dinheiro("100.00"), null, false, operador);
        avisou(ana);
    }
}
