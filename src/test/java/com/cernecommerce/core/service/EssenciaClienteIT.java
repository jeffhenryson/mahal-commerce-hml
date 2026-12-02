package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.pdv.CustomerPackageExpiredException;
import com.cernecommerce.core.domain.exception.pdv.CustomerPackageInvalidException;
import com.cernecommerce.core.domain.exception.pdv.CustomerPackageLimitException;
import com.cernecommerce.core.domain.exception.pdv.SessionCustomerRequiredException;
import com.cernecommerce.core.domain.exception.pedido.OrderNotFoundException;
import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.estoque.MovementType;
import com.cernecommerce.core.domain.model.estoque.Pricing;
import com.cernecommerce.core.domain.model.estoque.WarehouseType;
import com.cernecommerce.core.domain.model.pagamento.PaymentMethod;
import com.cernecommerce.core.domain.model.pdv.CashRegisterSession;
import com.cernecommerce.core.domain.model.pdv.Comanda;
import com.cernecommerce.core.domain.model.pdv.ComandaItem;
import com.cernecommerce.core.domain.model.pdv.SessionModality;
import com.cernecommerce.core.domain.model.pdv.SessionSettings;
import com.cernecommerce.core.domain.model.pdv.SessionStatus;
import com.cernecommerce.core.domain.model.pdv.SessionTier;
import com.cernecommerce.core.domain.model.pedido.Order;
import com.cernecommerce.core.domain.model.pedido.RefundDestination;
import com.cernecommerce.core.ports.in.ComandaUseCase;
import com.cernecommerce.core.ports.in.CrmUseCase;
import com.cernecommerce.core.ports.in.EssenciaClienteUseCase;
import com.cernecommerce.core.ports.in.EssenciaClienteUseCase.CompraEssencias;
import com.cernecommerce.core.ports.in.EssenciaClienteUseCase.EssenciaComprada;
import com.cernecommerce.core.ports.in.EstoqueUseCase;
import com.cernecommerce.core.ports.in.OrderUseCase;
import com.cernecommerce.core.ports.in.PdvUseCase;
import com.cernecommerce.core.ports.in.PdvUseCase.PaymentCommand;
import com.cernecommerce.core.ports.in.PdvUseCase.SaleItemCommand;
import com.cernecommerce.core.ports.in.SessionMenuUseCase;
import com.cernecommerce.core.ports.out.estoque.WarehouseRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * PDV-F064 contra banco real: a sessão "Essência do cliente" cobra a faixa menos o desconto, não toca em
 * estoque nem lata, conta um uso do pacote que o cliente comprou e o estorna quando a sessão sai.
 *
 * <p>Tudo numa transação desfeita no fim. Um Salão ativo no banco de dev é desligado dentro dela, para o
 * estoque ser o da loja do teste.</p>
 */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class EssenciaClienteIT {

    @Autowired EstoqueUseCase estoqueUseCase;
    @Autowired ComandaUseCase comandaUseCase;
    @Autowired PdvUseCase pdvUseCase;
    @Autowired OrderUseCase orderUseCase;
    @Autowired CrmUseCase crmUseCase;
    @Autowired SessionMenuUseCase sessionMenuUseCase;
    @Autowired EssenciaClienteUseCase essenciaClienteUseCase;
    @Autowired WarehouseRepository warehouseRepository;

    @PersistenceContext EntityManager em;

    private String suffix;
    private String operator;
    private String loja;
    private String vaso;
    private SessionTier faixa;
    private CashRegisterSession caixa;
    private Customer cliente;
    private String essencia;

    @BeforeEach
    void setUp() {
        suffix = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        operator = "caixa-" + suffix;
        loja = "LOJA-" + suffix;
        vaso = "VP" + suffix;
        warehouseRepository.findActiveByType(WarehouseType.SALAO)
                .ifPresent(existing -> estoqueUseCase.setWarehouseActive(existing.code(), false));
        sessionMenuUseCase.createAssetType(vaso, "Vaso pequeno " + suffix, 20, false);
        config(new BigDecimal("5.00"), null);
        faixa = sessionMenuUseCase.createTier("Tradicional " + suffix, new BigDecimal("30.00"), "", 1);
        estoqueUseCase.createWarehouse(loja, "Loja " + suffix, WarehouseType.LOJA_FISICA);
        caixa = pdvUseCase.openSession(operator, new BigDecimal("100.00"), loja);
        cliente = crmUseCase.createCustomer("Cliente " + suffix, celular("1199"), null, null, "balcao");
        essencia = essencia("UVA");
    }

    /** Celular único: o contato do cliente não se repete. */
    private static String celular(String prefixo) {
        return prefixo + String.format("%07d", Math.floorMod(System.nanoTime(), 10_000_000L));
    }

    private void config(BigDecimal desconto, Integer validadeDias) {
        sessionMenuUseCase.updateSettings(new SessionSettings(vaso, null, BigDecimal.ZERO, Set.of(), null, null,
                null, null, desconto, validadeDias));
    }

    private void flushAndClear() {
        em.flush();
        em.clear();
    }

    /** Essência de sessão que rende 5 sessões, na faixa do teste, com 5 pacotes na loja. */
    private String essencia(String nome) {
        String sku = "ESS-" + nome + "-" + suffix;
        estoqueUseCase.createProduct(sku, "Luky " + nome + " " + suffix, "Essências", List.of(),
                Pricing.of(new BigDecimal("20.00"), null, new BigDecimal("40.00")));
        estoqueUseCase.updateProduct(sku, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, null, null, null, null, null, null,
                new EstoqueUseCase.TableSessionCommand(true, true, 5, null, faixa.id(), false));
        estoqueUseCase.adjustStock(sku, loja, MovementType.ENTRADA, new BigDecimal("5"), "carga", operator);
        return sku;
    }

    /** O cliente compra no balcão: pedido CONCLUIDO. */
    private Order compra(Long customerId, String... skus) {
        List<SaleItemCommand> itens = java.util.Arrays.stream(skus)
                .map(sku -> new SaleItemCommand(sku, BigDecimal.ONE, null)).toList();
        BigDecimal total = new BigDecimal("40.00").multiply(BigDecimal.valueOf(skus.length));
        return pdvUseCase.registerSale(caixa.id(), customerId, itens,
                List.of(new PaymentCommand(PaymentMethod.DINHEIRO, total, null)), operator);
    }

    private Comanda mesaDoCliente() {
        return comandaUseCase.openComanda(caixa.id(), "Mesa " + suffix, cliente.id(), operator);
    }

    private EssenciaComprada comprada(String sku) {
        return essenciaClienteUseCase.listarCompradas(cliente.id()).stream()
                .filter(e -> e.sku().equals(sku)).findFirst().orElseThrow();
    }

    private ComandaUseCase.AddSessionCommand sessao(Long pedidoItemId, String sku, boolean acimaDoLimite,
            boolean pagarNoFinal) {
        return new ComandaUseCase.AddSessionCommand(null, null, false, null, List.of(), false, null, null,
                pagarNoFinal, sku, null, null, null, null, false, SessionModality.ESSENCIA_CLIENTE, List.of(),
                pedidoItemId, acimaDoLimite);
    }

    private ComandaItem lancar(Comanda mesa, Long pedidoItemId) {
        return ultimaSessao(comandaUseCase.addSession(mesa.id(), sessao(pedidoItemId, essencia, false, false),
                operator));
    }

    private static ComandaItem ultimaSessao(Comanda comanda) {
        return comanda.items().stream()
                .filter(i -> i.effectiveModality() == SessionModality.ESSENCIA_CLIENTE)
                .reduce((a, b) -> b).orElseThrow();
    }

    private Integer usoDe(ComandaItem linha) {
        return essenciaClienteUseCase.usosDasSessoes(List.of(linha.id())).get(linha.id()).ordem();
    }

    @Test
    void lanca_faixaMenosDesconto_semTocarEstoqueNemLata_eRegistraUmUso() {
        compra(cliente.id(), essencia);
        flushAndClear();
        BigDecimal saldoAntes = estoqueUseCase.getStockBalance(essencia, loja).quantity();
        EssenciaComprada pacote = comprada(essencia);
        assertThat(pacote.usos()).isZero();
        assertThat(pacote.limiteUsos()).isEqualTo(5L);
        assertThat(pacote.quantidade()).isEqualTo(1);
        assertThat(pacote.tierId()).isEqualTo(faixa.id());

        ComandaItem linha = lancar(mesaDoCliente(), pacote.orderItemId());
        flushAndClear();

        assertThat(linha.unitPrice()).isEqualByComparingTo("25.00");
        assertThat(linha.essenceSku()).isEqualTo(essencia);
        assertThat(estoqueUseCase.getStockBalance(essencia, loja).quantity()).isEqualByComparingTo(saldoAntes);
        assertThat(estoqueUseCase.hasOpenPackage(essencia, loja)).isFalse();
        EssenciaComprada depois = comprada(essencia);
        assertThat(depois.usos()).isEqualTo(1);
        assertThat(depois.ultimoUso()).isNotNull();
        assertThat(usoDe(linha)).isEqualTo(1);
        assertThat(essenciaClienteUseCase.usosDasSessoes(List.of(linha.id())).get(linha.id()).pedidoItemId())
                .isEqualTo(pacote.orderItemId());
    }

    @Test
    void mudarODescontoNaConfig_mudaOPrecoDaProximaSessao() {
        compra(cliente.id(), essencia);
        flushAndClear();
        Long item = comprada(essencia).orderItemId();
        Comanda mesa = mesaDoCliente();

        assertThat(lancar(mesa, item).unitPrice()).isEqualByComparingTo("25.00");
        config(new BigDecimal("8.00"), null);
        assertThat(lancar(mesa, item).unitPrice()).isEqualByComparingTo("22.00");
        // Desconto maior que a faixa não deixa a sessão negativa.
        config(new BigDecimal("50.00"), null);
        assertThat(lancar(mesa, item).unitPrice()).isEqualByComparingTo("0.00");
    }

    @Test
    void mesaSemCliente_recusa() {
        compra(cliente.id(), essencia);
        flushAndClear();
        Long item = comprada(essencia).orderItemId();
        Comanda semCliente = comandaUseCase.openComanda(caixa.id(), "Avulsa " + suffix, operator);

        assertThatThrownBy(() -> comandaUseCase.addSession(semCliente.id(), sessao(item, essencia, false, false),
                operator)).isInstanceOf(SessionCustomerRequiredException.class);
    }

    @Test
    void itemDeOutroCliente_pedidoReembolsado_ouItemTodoReembolsado_saoInvalidos_eSaemDaLista() {
        Customer outro = crmUseCase.createCustomer("Outro " + suffix, celular("1198"), null, null, "balcao");
        Order doOutro = compra(outro.id(), essencia);
        Order reembolsado = compra(cliente.id(), essencia);
        String menta = essencia("MENTA");
        Order parcial = compra(cliente.id(), essencia, menta);
        flushAndClear();
        orderUseCase.refundOrder(reembolsado.id(), "devolução", operator);
        orderUseCase.refundOrder(parcial.id(), new OrderUseCase.RefundCommand("devolução", true, List.of(),
                List.of(new OrderUseCase.RefundItemCommand(menta, BigDecimal.ONE, RefundDestination.RESTOCK))),
                operator, false);
        flushAndClear();

        // Na lista: só a uva do pedido parcial; a menta dele voltou inteira, e os outros dois não valem.
        List<EssenciaComprada> lista = essenciaClienteUseCase.listarCompradas(cliente.id());
        assertThat(lista).extracting(EssenciaComprada::orderId).containsExactly(parcial.id());
        assertThat(lista).extracting(EssenciaComprada::sku).containsExactly(essencia);

        Comanda mesa = mesaDoCliente();
        Long itemDoOutro = itemId(doOutro, essencia);
        Long itemReembolsado = itemId(reembolsado, essencia);
        Long mentaReembolsada = itemId(parcial, menta);
        assertThatThrownBy(() -> comandaUseCase.addSession(mesa.id(), sessao(itemDoOutro, essencia, false, false),
                operator)).isInstanceOf(CustomerPackageInvalidException.class);
        assertThatThrownBy(() -> comandaUseCase.addSession(mesa.id(),
                sessao(itemReembolsado, essencia, false, false), operator))
                .isInstanceOf(CustomerPackageInvalidException.class);
        assertThatThrownBy(() -> comandaUseCase.addSession(mesa.id(), sessao(mentaReembolsada, menta, false, false),
                operator)).isInstanceOf(CustomerPackageInvalidException.class);
        // O sabor da sessão tem de ser o do pacote.
        Long uvaValida = itemId(parcial, essencia);
        assertThatThrownBy(() -> comandaUseCase.addSession(mesa.id(), sessao(uvaValida, menta, false, false),
                operator)).isInstanceOf(CustomerPackageInvalidException.class);
    }

    private Long itemId(Order order, String sku) {
        return orderUseCase.getOrder(order.id()).items().stream()
                .filter(i -> i.sku().equals(sku)).findFirst().orElseThrow().id();
    }

    @Test
    void noLimite_recusaSemConfirmacao_eComConfirmacaoContaSeisDeCinco() {
        compra(cliente.id(), essencia);
        flushAndClear();
        Long item = comprada(essencia).orderItemId();
        Comanda mesa = mesaDoCliente();
        for (int i = 0; i < 5; i++) {
            lancar(mesa, item);
        }

        assertThatThrownBy(() -> comandaUseCase.addSession(mesa.id(), sessao(item, essencia, false, false),
                operator))
                .isInstanceOfSatisfying(CustomerPackageLimitException.class, e -> {
                    assertThat(e.usos()).isEqualTo(5);
                    assertThat(e.limite()).isEqualTo(5);
                });

        ComandaItem sexta = ultimaSessao(comandaUseCase.addSession(mesa.id(), sessao(item, essencia, true, false),
                operator));
        flushAndClear();
        EssenciaComprada pacote = comprada(essencia);
        assertThat(pacote.usos()).isEqualTo(6);
        assertThat(pacote.limiteUsos()).isEqualTo(5L);
        assertThat(usoDe(sexta)).isEqualTo(6);
    }

    @Test
    void remover_desistir_eCancelarAMesa_estornamOUso() {
        compra(cliente.id(), essencia);
        flushAndClear();
        Long item = comprada(essencia).orderItemId();

        // Remoção da sessão não servida.
        Comanda mesa = mesaDoCliente();
        ComandaItem removida = lancar(mesa, item);
        assertThat(comprada(essencia).usos()).isEqualTo(1);
        comandaUseCase.removeItem(mesa.id(), removida.id(), operator);
        flushAndClear();
        assertThat(comprada(essencia).usos()).isZero();

        // Desistência da sessão servida (paga no final, entregue e ainda em aberto).
        ComandaItem servida = ultimaSessao(comandaUseCase.addSession(mesa.id(), sessao(item, essencia, false, true),
                operator));
        comandaUseCase.updateSessionStatus(mesa.id(), servida.id(), SessionStatus.ENTREGUE, operator);
        assertThat(comprada(essencia).usos()).isEqualTo(1);
        comandaUseCase.removeItem(mesa.id(), servida.id(), operator, "cliente passou mal");
        flushAndClear();
        assertThat(comprada(essencia).usos()).isZero();

        // Mesa cancelada com a sessão em aberto.
        Comanda outra = comandaUseCase.openComanda(caixa.id(), "Mesa 2 " + suffix, cliente.id(), operator);
        lancar(outra, item);
        assertThat(comprada(essencia).usos()).isEqualTo(1);
        comandaUseCase.cancelComanda(outra.id(), operator);
        flushAndClear();
        assertThat(comprada(essencia).usos()).isZero();
    }

    @Test
    void validadeConfigurada_compraVencidaERecusada_eSaiDaLista() {
        Order order = compra(cliente.id(), essencia);
        flushAndClear();
        Long item = comprada(essencia).orderItemId();
        em.createNativeQuery("UPDATE sales_order SET concluded_at = ? WHERE id = ?")
                .setParameter(1, Timestamp.from(Instant.now().minus(Duration.ofDays(40))))
                .setParameter(2, order.id())
                .executeUpdate();
        config(new BigDecimal("5.00"), 30);
        flushAndClear();

        assertThat(essenciaClienteUseCase.listarCompradas(cliente.id())).isEmpty();
        Comanda mesa = mesaDoCliente();
        assertThatThrownBy(() -> comandaUseCase.addSession(mesa.id(), sessao(item, essencia, false, false),
                operator)).isInstanceOf(CustomerPackageExpiredException.class);

        // Validade maior que a idade da compra: volta a valer.
        config(new BigDecimal("5.00"), 60);
        assertThat(lancar(mesa, item).unitPrice()).isEqualByComparingTo("25.00");
    }

    @Test
    void repetir_registraNovoUsoDoMesmoPacote() {
        compra(cliente.id(), essencia);
        flushAndClear();
        Long item = comprada(essencia).orderItemId();
        Comanda mesa = mesaDoCliente();
        ComandaItem origem = lancar(mesa, item);

        ComandaItem repetida = ultimaSessao(comandaUseCase.repeatSession(mesa.id(), origem.id(),
                new ComandaUseCase.RepeatSessionCommand(null, false, null, null, false), operator));
        flushAndClear();

        assertThat(repetida.id()).isNotEqualTo(origem.id());
        assertThat(repetida.effectiveModality()).isEqualTo(SessionModality.ESSENCIA_CLIENTE);
        assertThat(repetida.unitPrice()).isEqualByComparingTo("25.00");
        assertThat(comprada(essencia).usos()).isEqualTo(2);
        assertThat(usoDe(repetida)).isEqualTo(2);
    }

    @Test
    void numeroDoUso_eUmNoPrimeiro_doisNoSegundo_eVoltaAUmSeOPrimeiroForEstornado() {
        compra(cliente.id(), essencia);
        flushAndClear();
        Long item = comprada(essencia).orderItemId();
        Comanda mesa = mesaDoCliente();
        ComandaItem primeira = lancar(mesa, item);
        ComandaItem segunda = lancar(mesa, item);
        flushAndClear();
        assertThat(usoDe(primeira)).isEqualTo(1);
        assertThat(usoDe(segunda)).isEqualTo(2);

        comandaUseCase.removeItem(mesa.id(), primeira.id(), operator);
        flushAndClear();
        assertThat(usoDe(segunda)).isEqualTo(1);
    }

    private String numero(Order order) {
        return orderUseCase.getOrder(order.id()).orderNumber();
    }

    @Test
    void buscarPelaCompra_comCliente_trazOClienteETodasAsEssenciasDele() {
        String menta = essencia("MENTA");
        Order primeira = compra(cliente.id(), essencia);
        compra(cliente.id(), menta);
        flushAndClear();

        CompraEssencias achada = essenciaClienteUseCase.buscarPelaCompra("#" + numero(primeira) + " ");

        assertThat(achada.orderId()).isEqualTo(primeira.id());
        assertThat(achada.status()).isEqualTo("CONCLUIDO");
        assertThat(achada.customerId()).isEqualTo(cliente.id());
        assertThat(achada.customerName()).isEqualTo("Cliente " + suffix);
        assertThat(achada.essencias()).extracting(EssenciaComprada::sku).containsExactlyInAnyOrder(essencia, menta);
    }

    @Test
    void buscarPelaCompra_anonima_soAsEssenciasDoPedido_eLancaNaMesaSemCliente() {
        compra(cliente.id(), essencia("MENTA"));
        Order anonima = compra(null, essencia);
        flushAndClear();

        CompraEssencias achada = essenciaClienteUseCase.buscarPelaCompra(numero(anonima));
        assertThat(achada.customerId()).isNull();
        assertThat(achada.customerName()).isNull();
        assertThat(achada.essencias()).extracting(EssenciaComprada::orderId).containsExactly(anonima.id());
        EssenciaComprada pacote = achada.essencias().getFirst();

        // Quem tem o cupom tem a essência: vale na mesa sem cliente e na mesa de um cliente.
        Comanda semCliente = comandaUseCase.openComanda(caixa.id(), "Avulsa " + suffix, operator);
        ComandaItem linha = lancar(semCliente, pacote.orderItemId());
        lancar(mesaDoCliente(), pacote.orderItemId());
        flushAndClear();

        assertThat(linha.unitPrice()).isEqualByComparingTo("25.00");
        assertThat(usoDe(linha)).isEqualTo(1);
        assertThat(essenciaClienteUseCase.buscarPelaCompra(numero(anonima)).essencias().getFirst().usos())
                .isEqualTo(2);
        Object dono = em.createNativeQuery(
                        "SELECT customer_id FROM essence_package_usage WHERE comanda_item_id = :id")
                .setParameter("id", linha.id()).getSingleResult();
        assertThat(dono).isNull();
    }

    @Test
    void pacoteComDono_naMesaSemCliente_continuaPedindoOCliente() {
        Order doCliente = compra(cliente.id(), essencia);
        flushAndClear();
        Long item = itemId(doCliente, essencia);
        Comanda semCliente = comandaUseCase.openComanda(caixa.id(), "Avulsa " + suffix, operator);

        assertThatThrownBy(() -> comandaUseCase.addSession(semCliente.id(), sessao(item, essencia, false, false),
                operator)).isInstanceOf(SessionCustomerRequiredException.class);
    }

    @Test
    void buscarPelaCompra_numeroInexistente_eReembolsadoVemSemEssencias() {
        assertThatThrownBy(() -> essenciaClienteUseCase.buscarPelaCompra("NAO-EXISTE-" + suffix))
                .isInstanceOf(OrderNotFoundException.class);

        Order reembolsado = compra(cliente.id(), essencia);
        flushAndClear();
        orderUseCase.refundOrder(reembolsado.id(), "devolução", operator);
        flushAndClear();

        CompraEssencias achada = essenciaClienteUseCase.buscarPelaCompra(numero(reembolsado));
        assertThat(achada.status()).isEqualTo("REEMBOLSADO");
        assertThat(achada.customerId()).isEqualTo(cliente.id());
        assertThat(achada.essencias()).isEmpty();
    }
}
