package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.model.estoque.StockMovementOriginContext;
import com.cernecommerce.core.domain.model.estoque.StockMovementOrigin;
import com.cernecommerce.core.ports.in.PdvUseCase.PromotionCheck;
import com.cernecommerce.core.ports.in.QuantityPromotionUseCase;
import com.cernecommerce.core.domain.exception.pagamento.ChangeNotSupportedException;
import com.cernecommerce.core.domain.exception.pagamento.InsufficientPaymentException;
import com.cernecommerce.core.domain.exception.pagamento.PaymentExceedsOrderTotalException;
import com.cernecommerce.core.domain.exception.pdv.CashRegisterSessionAlreadyOpenException;
import com.cernecommerce.core.domain.exception.pdv.CashRegisterSessionClosedException;
import com.cernecommerce.core.domain.exception.pdv.CashRegisterSessionHasOpenComandasException;
import com.cernecommerce.core.domain.exception.pdv.CashWithdrawalExceedsDrawerException;
import com.cernecommerce.core.domain.exception.pdv.SessionHasPendingOfflineSalesException;
import com.cernecommerce.core.ports.out.pdv.OfflineSaleRejectionRepository;
import com.cernecommerce.core.domain.exception.ecommerce.AtendimentoTransicaoInvalidaException;
import com.cernecommerce.core.domain.exception.ecommerce.PedidoAppOutroCaixaException;
import com.cernecommerce.core.domain.model.ecommerce.AtendimentoPedidoApp;
import com.cernecommerce.core.domain.model.ecommerce.EmailEtapaPedido;
import com.cernecommerce.core.domain.model.ecommerce.MensagemCliente;
import com.cernecommerce.core.ports.out.ecommerce.AtendimentoPedidoAppRepository;
import com.cernecommerce.core.domain.exception.pdv.CashRegisterSessionNotFoundException;
import com.cernecommerce.core.domain.exception.pdv.CashRegisterSessionNotOwnedException;
import com.cernecommerce.core.domain.exception.pdv.LeftInDrawerExceedsCountedException;
import com.cernecommerce.core.domain.exception.pdv.NoOpenCashRegisterSessionException;
import com.cernecommerce.core.domain.exception.pedido.BenefitConflictException;
import com.cernecommerce.core.domain.exception.pedido.DiscountLimitExceededException;
import com.cernecommerce.core.domain.model.pedido.BossDiscount;
import com.cernecommerce.core.domain.exception.pedido.OrderNotFoundException;
import com.cernecommerce.core.domain.model.Money;
import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.cashback.CashbackRate;
import com.cernecommerce.core.domain.model.estoque.KitChannel;
import com.cernecommerce.core.domain.model.estoque.KitQuote;
import com.cernecommerce.core.domain.model.estoque.KitSelection;
import com.cernecommerce.core.domain.model.estoque.MovementType;
import com.cernecommerce.core.ports.in.KitBuilderUseCase;
import com.cernecommerce.core.domain.model.pagamento.OrderPayment;
import com.cernecommerce.core.domain.model.pagamento.PaymentMethod;
import com.cernecommerce.core.domain.model.pagamento.PaymentStatus;
import com.cernecommerce.core.domain.model.pdv.CashMovement;
import com.cernecommerce.core.domain.model.pdv.CashMovementType;
import com.cernecommerce.core.domain.model.pdv.CashRegisterSession;
import com.cernecommerce.core.domain.model.pdv.CashRegisterSessionFilter;
import com.cernecommerce.core.domain.model.pedido.DeliveryType;
import com.cernecommerce.core.domain.model.pedido.Order;
import com.cernecommerce.core.domain.model.pedido.OrderDelivery;
import com.cernecommerce.core.domain.model.pedido.OrderItem;
import com.cernecommerce.core.domain.model.pedido.OrderStatus;
import com.cernecommerce.core.domain.model.pedido.SalesChannel;
import com.cernecommerce.core.domain.model.recebivel.OnAccountChannel;
import com.cernecommerce.core.ports.in.AvisoClientePedidoAppUseCase;
import com.cernecommerce.core.ports.in.CashbackUseCase;
import com.cernecommerce.core.ports.in.EstoqueUseCase;
import com.cernecommerce.core.ports.in.PdvUseCase;
import com.cernecommerce.core.ports.in.ReceivableUseCase;
import com.cernecommerce.core.ports.out.pagamento.OrderPaymentRepository;
import com.cernecommerce.core.ports.out.pdv.CashMovementRepository;
import com.cernecommerce.core.ports.out.pdv.CashRegisterRepository;
import com.cernecommerce.core.ports.out.pdv.ComandaRepository;
import com.cernecommerce.core.ports.out.pedido.OrderRepository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.HashMap;
import java.util.Map;

public class PdvService implements PdvUseCase {

    private final CashRegisterRepository cashRegisterRepository;
    private final CashMovementRepository cashMovementRepository;
    private final OrderRepository orderRepository;
    private final OrderPaymentRepository orderPaymentRepository;
    private final EstoqueUseCase estoqueUseCase;
    private final CashbackUseCase cashbackUseCase;
    /**
     * PDV-C005 — só para barrar o fechamento com mesa aberta. É o <b>port</b>, não o
     * {@code ComandaService}: este service já é dependência daquele, e inverter a seta criaria um
     * ciclo de beans.
     */
    private final ComandaRepository comandaRepository;
    /** PDV-F043 — nulo nos construtores antigos; ver o construtor completo. */
    private final OfflineSaleRejectionRepository offlineRejections;
    private final AtendimentoPedidoAppRepository pedidoAppAtendimentos;
    /** ECM-F013 — avisa o cliente do app que o pagamento foi confirmado; nulo nos testes antigos. */
    private final AvisoClientePedidoAppUseCase avisoCliente;

    /** Teto de desconto por pedido, em percentual sobre o bruto. */
    private final BigDecimal maxDiscountPercent;

    /** PDV-F022 — "hoje" para barrar venda em caixa de ontem; injetável para teste. */
    private final Clock clock;

    /** Fuso do dia de caixa: é a data da loja que conta, não a do servidor em UTC. */
    static final ZoneId ZONA_LOJA = ZoneId.of("America/Sao_Paulo");

    private final ReceivableUseCase receivableUseCase;

    /**
     * Promoção por quantidade ("leve 4 por R$ 10"). Nulo nos testes antigos: a venda segue sem promoção
     * e confere {@code expectedPromotionDiscount} contra zero.
     */
    private QuantityPromotionUseCase quantityPromotions;

    /**
     * Cotação do kit montável vendido no balcão. Nulo nos testes antigos: venda com {@code kits}
     * não vazio falha alto em vez de vender o kit sem desconto.
     */
    private KitBuilderUseCase kitBuilder;

    /** Ligado pelo {@code CoreBeanConfig}, pelo mesmo motivo de {@link #setQuantityPromotions}. */
    public void setKitBuilder(KitBuilderUseCase kitBuilder) {
        this.kitBuilder = kitBuilder;
    }

    /** Ligado pelo {@code CoreBeanConfig}. Setter para não multiplicar mais um construtor. */
    public void setQuantityPromotions(QuantityPromotionUseCase quantityPromotions) {
        this.quantityPromotions = quantityPromotions;
    }

    public PdvService(CashRegisterRepository cashRegisterRepository,
            CashMovementRepository cashMovementRepository, OrderRepository orderRepository,
            OrderPaymentRepository orderPaymentRepository, EstoqueUseCase estoqueUseCase,
            CashbackUseCase cashbackUseCase, ComandaRepository comandaRepository,
            BigDecimal maxDiscountPercent, ReceivableUseCase receivableUseCase) {
        this(cashRegisterRepository, cashMovementRepository, orderRepository, orderPaymentRepository,
                estoqueUseCase, cashbackUseCase, comandaRepository, maxDiscountPercent, Clock.systemUTC(),
                receivableUseCase);
    }

    public PdvService(CashRegisterRepository cashRegisterRepository,
            CashMovementRepository cashMovementRepository, OrderRepository orderRepository,
            OrderPaymentRepository orderPaymentRepository, EstoqueUseCase estoqueUseCase,
            CashbackUseCase cashbackUseCase, ComandaRepository comandaRepository,
            BigDecimal maxDiscountPercent, Clock clock, ReceivableUseCase receivableUseCase) {
        this(cashRegisterRepository, cashMovementRepository, orderRepository, orderPaymentRepository,
                estoqueUseCase, cashbackUseCase, comandaRepository, maxDiscountPercent, clock, receivableUseCase,
                null);
    }

    /**
     * Forma completa, com as vendas offline recusadas (PDV-F043) — a que o {@code CoreBeanConfig} usa.
     * As anteriores passam {@code null} e o fechamento não consulta a revisão, o que mantém os testes
     * de caixa que não tratam de venda offline como estavam.
     */
    public PdvService(CashRegisterRepository cashRegisterRepository,
            CashMovementRepository cashMovementRepository, OrderRepository orderRepository,
            OrderPaymentRepository orderPaymentRepository, EstoqueUseCase estoqueUseCase,
            CashbackUseCase cashbackUseCase, ComandaRepository comandaRepository,
            BigDecimal maxDiscountPercent, Clock clock, ReceivableUseCase receivableUseCase,
            OfflineSaleRejectionRepository offlineRejections) {
        this(cashRegisterRepository, cashMovementRepository, orderRepository, orderPaymentRepository,
                estoqueUseCase, cashbackUseCase, comandaRepository, maxDiscountPercent, clock, receivableUseCase,
                offlineRejections, null);
    }

    /**
     * Com o atendimento dos pedidos do app (ECM-F010). Sem ele a liquidação não exige aceite, como
     * antes da V174.
     */
    public PdvService(CashRegisterRepository cashRegisterRepository,
            CashMovementRepository cashMovementRepository, OrderRepository orderRepository,
            OrderPaymentRepository orderPaymentRepository, EstoqueUseCase estoqueUseCase,
            CashbackUseCase cashbackUseCase, ComandaRepository comandaRepository,
            BigDecimal maxDiscountPercent, Clock clock, ReceivableUseCase receivableUseCase,
            OfflineSaleRejectionRepository offlineRejections, AtendimentoPedidoAppRepository pedidoAppAtendimentos) {
        this(cashRegisterRepository, cashMovementRepository, orderRepository, orderPaymentRepository,
                estoqueUseCase, cashbackUseCase, comandaRepository, maxDiscountPercent, clock, receivableUseCase,
                offlineRejections, pedidoAppAtendimentos, null);
    }

    /**
     * Com o aviso ao cliente do pedido do app (ECM-F013) — "pagamento confirmado" na liquidação. É a
     * que o {@code CoreBeanConfig} usa; sem ele a liquidação não avisa.
     */
    public PdvService(CashRegisterRepository cashRegisterRepository,
            CashMovementRepository cashMovementRepository, OrderRepository orderRepository,
            OrderPaymentRepository orderPaymentRepository, EstoqueUseCase estoqueUseCase,
            CashbackUseCase cashbackUseCase, ComandaRepository comandaRepository,
            BigDecimal maxDiscountPercent, Clock clock, ReceivableUseCase receivableUseCase,
            OfflineSaleRejectionRepository offlineRejections, AtendimentoPedidoAppRepository pedidoAppAtendimentos,
            AvisoClientePedidoAppUseCase avisoCliente) {
        this.avisoCliente = avisoCliente;
        this.pedidoAppAtendimentos = pedidoAppAtendimentos;
        this.offlineRejections = offlineRejections;
        this.clock = clock;
        this.receivableUseCase = receivableUseCase;
        this.cashRegisterRepository = cashRegisterRepository;
        this.cashMovementRepository = cashMovementRepository;
        this.orderRepository = orderRepository;
        this.orderPaymentRepository = orderPaymentRepository;
        this.estoqueUseCase = estoqueUseCase;
        this.cashbackUseCase = cashbackUseCase;
        this.comandaRepository = comandaRepository;
        this.maxDiscountPercent = maxDiscountPercent;
    }

    // ── Ciclo de caixa ───────────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public PageResult<CashRegisterSession> listSessions(int page, int size) {
        return cashRegisterRepository.findAll(page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<CashRegisterSession> listSessions(CashRegisterSessionFilter filter, int page, int size) {
        return cashRegisterRepository.findAll(filter, page, size);
    }

    @Override
    @Transactional
    public CashRegisterSession openSession(String operator, BigDecimal openingAmount, String warehouseCode) {
        // Um caixa por operador. O índice parcial único da V66 é quem garante isto sob concorrência;
        // esta checagem existe para devolver um erro legível em vez de uma violação de constraint.
        cashRegisterRepository.findOpenByOperator(operator).ifPresent(open -> {
            throw new CashRegisterSessionAlreadyOpenException(operator, open.id());
        });
        // Valida o depósito ANTES de carimbá-lo na sessão: descobrir que ele não existe na primeira
        // venda seria descobrir tarde demais, com o cliente no balcão.
        estoqueUseCase.getWarehouseByCode(warehouseCode);
        return cashRegisterRepository.save(
                CashRegisterSession.open(operator, openingAmount, warehouseCode));
    }

    @Override
    @Transactional(readOnly = true)
    public CashRegisterSession getCurrentSession(String operator) {
        return cashRegisterRepository.findOpenByOperator(operator)
                .orElseThrow(() -> new NoOpenCashRegisterSessionException(operator));
    }

    @Override
    @Transactional(readOnly = true)
    public CashRegisterSession getSession(Long sessionId) {
        return cashRegisterRepository.findById(sessionId)
                .orElseThrow(() -> new CashRegisterSessionNotFoundException(sessionId));
    }

    @Override
    @Transactional(readOnly = true)
    public CashRegisterSession getReadableSession(Long sessionId, String username, boolean canReadAny) {
        CashRegisterSession session = getSession(sessionId);
        if (!canReadAny && !session.belongsTo(username)) {
            throw new CashRegisterSessionNotOwnedException(sessionId, username);
        }
        return session;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, String> getSessionOperators(Collection<Long> sessionIds) {
        return cashRegisterRepository.findOperatorsByIds(sessionIds);
    }

    @Override
    @Transactional
    public CashMovement registerCashMovement(Long sessionId, CashMovementType type, BigDecimal amount,
            String reason, String username) {
        CashMovement movement = CashMovement.register(sessionId, type, amount, reason, username);
        if (type == CashMovementType.SANGRIA) {
            // PDV-C048 — trava EXCLUSIVA, não a compartilhada: duas sangrias simultâneas leriam o
            // mesmo disponível e passariam as duas. Sangria é rara; a venda espera milissegundos.
            cashRegisterRepository.lockForUpdate(sessionId);
        }
        CashRegisterSession session = requireOwnOpenSession(sessionId, username);
        if (type == CashMovementType.SANGRIA) {
            // PDV-C048 — sangria acima do dinheiro esperado na gaveta é erro de digitação ou de
            // conferência, e até aqui só aparecia no fechamento, como falta sem dono.
            BigDecimal available = expectedCash(session);
            if (movement.amount().compareTo(available) > 0) {
                throw new CashWithdrawalExceedsDrawerException(sessionId, movement.amount(), available);
            }
        }
        return cashMovementRepository.save(movement);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<CashMovement> listCashMovements(Long sessionId, int page, int size) {
        getSession(sessionId);
        return cashMovementRepository.findBySessionId(sessionId, page, size);
    }

    @Override
    @Transactional
    public CashRegisterSession closeSession(Long sessionId, BigDecimal countedAmount, String notes,
            String username, boolean canCloseAny) {
        return closeSession(sessionId, countedAmount, notes, username, canCloseAny, null);
    }

    @Override
    @Transactional
    public CashRegisterSession closeSession(Long sessionId, BigDecimal countedAmount, String notes,
            String username, boolean canCloseAny, BigDecimal leftInDrawerAmount) {
        // Contado e troco deixado são dinheiro digitado ou somado pelo cliente: 2 casas (ver Money#of).
        countedAmount = Money.of(countedAmount);
        leftInDrawerAmount = Money.of(leftInDrawerAmount);
        // PDV-F056 — o troco deixado sai do contado. Antes da trava: é erro do pedido, não do caixa.
        if (leftInDrawerAmount != null && countedAmount != null && leftInDrawerAmount.compareTo(countedAmount) > 0) {
            throw new LeftInDrawerExceedsCountedException(leftInDrawerAmount, countedAmount);
        }
        // PDV-C035 — trava exclusiva ANTES de ler. Sem ela o fechamento lia "OPEN", calculava o
        // esperado e gravava enquanto uma venda, um movimento ou uma mesa entravam na mesma sessão
        // (o pagamento ficava num caixa já fechado, fora do esperado), e dois fechamentos
        // simultâneos terminavam em last-writer-wins. Com a trava, quem escreve na sessão termina
        // antes, e quem chega depois relê CLOSED.
        cashRegisterRepository.lockForUpdate(sessionId);
        CashRegisterSession session = getSession(sessionId);
        if (!session.isOpen()) {
            throw new CashRegisterSessionClosedException(sessionId);
        }
        // Fechar o caixa de OUTRO operador é conferência de gerente (admin/dev), e é por isso que
        // PDV_SESSION_CLOSE existe separada de PDV_SESSION_MANAGE. O atendente também tem
        // PDV_SESSION_CLOSE (V86) para fechar o próprio turno, mas não o do colega: até aqui a API
        // aceitava, e um atendente podia encerrar a gaveta de outro pela rota.
        if (!canCloseAny && !session.belongsTo(username)) {
            throw new CashRegisterSessionNotOwnedException(sessionId, username);
        }
        //
        // PDV-C005: mas mesa aberta barra o fechamento, e esta é a única regra do ciclo de caixa
        // que BLOQUEIA em vez de apenas registrar. A assimetria é deliberada. Divergência de
        // contagem não bloqueia porque é um achado — o dinheiro já é o que é, e esconder a
        // diferença seria pior. Mesa aberta é o contrário: é uma porta que ainda dá para fechar
        // agora e não dará mais depois. ComandaService.addItem e cancelComanda exigem a sessão de
        // origem ABERTA, então uma comanda que sobreviva a este fechamento passa a responder 409
        // CASH_REGISTER_SESSION_CLOSED para sempre — a mesa congela, e o estoque já debitado item
        // a item fica sem nenhum caminho de devolução. Até 2026-08-28 a regra existia só no
        // cliente (frontend-admin-prod), e o servidor aceitava.
        List<Long> openComandaIds = comandaRepository.findOpenIdsBySessionId(sessionId);
        if (!openComandaIds.isEmpty()) {
            throw new CashRegisterSessionHasOpenComandasException(sessionId, openComandaIds);
        }
        // PDV-F043 — mesma natureza da mesa aberta: venda offline recusada esperando revisão só tem
        // como entrar enquanto o caixa existe, e o dinheiro dela já está na gaveta. Fechar agora
        // deixaria o esperado sem ela para sempre.
        if (offlineRejections != null) {
            List<Long> pendingOffline = offlineRejections.findPendingIdsBySessionId(sessionId);
            if (!pendingOffline.isEmpty()) {
                throw new SessionHasPendingOfflineSalesException(sessionId, pendingOffline);
            }
        }
        //
        // PDV-F006: só DINHEIRO entra na conferência da gaveta. Débito, crédito e PIX não passam
        // pela mão do operador — eles se conferem contra o extrato da adquirente, não contra o
        // contado aqui. Somar tudo (como antes de order_payment existir) faria o fechamento
        // acusar sobra sempre que houvesse venda no cartão.
        //
        // PDV-C017/C018: e o esperado tem que contar o que SAIU, não só o que entrou. Até aqui a
        // fórmula somava entradas e nada mais, e as duas saídas em espécie ficavam de fora:
        //
        //   • o TROCO (PDV-C017). `order_payment.amount` em DINHEIRO é o valor ENTREGUE pelo
        //     cliente, não o retido — é assim que validatePaymentsAndComputeChange deriva o troco,
        //     e é o valor inteiro que o cliente estendeu que vira a linha de pagamento. A cédula
        //     do troco volta para a mão dele na mesma hora. Sem subtrair, toda venda em dinheiro
        //     com troco inflava o esperado exatamente pelo troco, e o operador honesto fechava o
        //     turno acusando uma FALTA que era só aritmética — todo dia, em toda venda quebrada.
        //   • o ESTORNO (PDV-C018). O ledger é append-only de propósito: refundOrder grava uma
        //     linha REFUNDED nova e deixa a CAPTURED original de pé, que é o desenho certo para o
        //     histórico. A consequência é que a soma dos capturados descreve tudo que entrou e
        //     nada do que voltou; a cédula devolvida ao cliente continuava contada na gaveta.
        BigDecimal expected = expectedCash(session);

        // Divergência não bloqueia — é o achado do fechamento, como no balanço de inventário.
        return cashRegisterRepository.save(
                session.closedWith(expected, countedAmount, username, notes, leftInDrawerAmount));
    }

    @Override
    @Transactional(readOnly = true)
    public OperatorSessionStats getOperatorStats(String operator, int limit) {
        List<CashRegisterSession> closed = cashRegisterRepository.findAll(
                new CashRegisterSessionFilter(CashRegisterSession.Status.CLOSED, null, null, operator), 0, limit)
                .content();
        BigDecimal totalSold = BigDecimal.ZERO;
        BigDecimal totalDifference = BigDecimal.ZERO;
        int divergences = 0;
        for (CashRegisterSession session : closed) {
            totalSold = totalSold.add(getSessionSummary(session.id()).totalReceived());
            if (session.differenceAmount() != null) {
                totalDifference = totalDifference.add(session.differenceAmount());
            }
            if (session.diverges()) {
                divergences++;
            }
        }
        BigDecimal average = closed.isEmpty() ? BigDecimal.ZERO
                : totalSold.divide(BigDecimal.valueOf(closed.size()), Money.MONEY_SCALE, Money.ROUNDING);
        // A lista vem do mais recente para o mais antigo (openedAt DESC).
        BigDecimal lastLeftInDrawer = closed.isEmpty() ? null : closed.getFirst().leftInDrawerAmount();
        return new OperatorSessionStats(operator, closed.size(), totalSold, average, divergences,
                totalDifference, lastLeftInDrawer);
    }

    /**
     * O dinheiro que a gaveta deveria ter agora: fundo + dinheiro capturado − estornado − troco ±
     * sangrias/suprimentos + quitações de marcado em dinheiro. É o esperado do fechamento e, desde
     * PDV-C048, o teto da sangria — as duas leituras não podem divergir, por isso o método é um só.
     */
    private BigDecimal expectedCash(CashRegisterSession session) {
        Long sessionId = session.id();
        return session.openingAmount()
                .add(orderPaymentRepository.sumCapturedAmountBySessionIdAndMethod(sessionId, PaymentMethod.DINHEIRO))
                .subtract(orderPaymentRepository.sumRefundedAmountBySessionIdAndMethod(sessionId, PaymentMethod.DINHEIRO))
                .subtract(orderRepository.sumChangeAmountBySessionId(sessionId))
                .add(cashMovementRepository.sumSignedAmountBySessionId(sessionId))
                // CRM-F010 — quitação de marcado em dinheiro recebida neste caixa. receivable_payment
                // guarda o abatido, já líquido do troco devolvido. Lote estornado (V173) não conta. O
                // marcado em si (ON_ACCOUNT) nunca entra: sumCaptured só lê CAPTURED.
                .add(receivableUseCase.receivedInSession(sessionId, PaymentMethod.DINHEIRO));
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal getExpectedCash(Long sessionId) {
        return expectedCash(getSession(sessionId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PaymentTotal> getSessionPaymentTotals(Long sessionId) {
        getSession(sessionId);
        // PDV-C051 — três consultas agrupadas por método, no lugar de três por método (≈13 por chamada).
        Map<PaymentMethod, BigDecimal> capturedByMethod = orderPaymentRepository.sumCapturedBySessionIdGroupedByMethod(sessionId);
        Map<PaymentMethod, BigDecimal> refundedByMethod = orderPaymentRepository.sumRefundedBySessionIdGroupedByMethod(sessionId);
        Map<PaymentMethod, BigDecimal> receivedByMethod = receivableUseCase.receivedInSessionByMethod(sessionId);
        List<PaymentTotal> totals = new ArrayList<>();
        for (PaymentMethod method : PaymentMethod.values()) {
            // GATEWAY_PIX (ECM-F004) nunca é lançado pelo operador nem amarrado a uma sessão de
            // caixa — é capturado pelo webhook do gateway, fora do ciclo de caixa. Incluí-lo aqui
            // só poluiria o fechamento com uma linha sempre zerada.
            if (method == PaymentMethod.GATEWAY_PIX) {
                continue;
            }
            // CRM-F010 — MARCADO é dinheiro que NÃO entrou: nunca aparece no caixa. O que entra é
            // a quitação, somada abaixo no método em que foi recebida.
            if (method == PaymentMethod.MARCADO) {
                continue;
            }
            // PDV-F026 — além do bruto, o estorno e (em dinheiro) o troco, para a aba Caixas mostrar o
            // líquido sem abrir recibo nenhum. Mesmas somas do esperado de closeSession.
            BigDecimal captured = capturedByMethod.getOrDefault(method, BigDecimal.ZERO);
            BigDecimal refunded = refundedByMethod.getOrDefault(method, BigDecimal.ZERO);
            // CRM-F010 — quitação de marcado recebida NESTA sessão (o caixa de quem recebe). Já é o
            // valor abatido, líquido do troco: o troco da quitação não entra de novo na conta.
            BigDecimal receivable = receivedByMethod.getOrDefault(method, BigDecimal.ZERO);
            BigDecimal change = method == PaymentMethod.DINHEIRO
                    ? orderRepository.sumChangeAmountBySessionId(sessionId)
                    : BigDecimal.ZERO;
            totals.add(new PaymentTotal(method, captured, refunded, change,
                    captured.add(receivable).subtract(refunded).subtract(change), receivable));
        }
        return totals;
    }

    @Override
    @Transactional(readOnly = true)
    public SessionSummary getSessionSummary(Long sessionId) {
        List<PaymentTotal> totals = getSessionPaymentTotals(sessionId);
        BigDecimal received = totals.stream().map(PaymentTotal::netAmount).reduce(BigDecimal.ZERO, BigDecimal::add);
        // Caixa 62 — o operador vê de onde vem cada valor: a quitação em dinheiro (dentro do esperado)
        // separada do marcado vendido e do estornado (os dois fora).
        BigDecimal receivableCash = totals.stream().filter(t -> t.method() == PaymentMethod.DINHEIRO)
                .map(PaymentTotal::receivableReceived).findFirst().orElse(BigDecimal.ZERO);
        return new SessionSummary(totals, received, orderPaymentRepository.sumOnAccountAmountBySessionId(sessionId),
                receivableCash, receivableUseCase.reversedInSession(sessionId));
    }

    // ── Venda ────────────────────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public Order registerSale(Long sessionId, Long customerId, List<SaleItemCommand> items,
            List<PaymentCommand> payments, String username, boolean reserveForPickup, OrderDelivery delivery) {
        return registerSaleIdempotent(sessionId, customerId, items, payments, username, reserveForPickup, delivery,
                null, null).order();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Long> findOrderIdByClientSaleId(String clientSaleId) {
        return orderRepository.findIdByClientSaleId(clientSaleId);
    }

    /**
     * Sobrescrita só para levar o {@code @Transactional}: o default da interface chamaria a versão com
     * {@link PromotionCheck} por {@code this}, por fora do proxy, e a venda rodaria sem transação (a baixa
     * de estoque não reverteria na colisão da chave).
     */
    @Override
    @Transactional
    public SaleRegistration registerSaleIdempotent(Long sessionId, Long customerId, List<SaleItemCommand> items,
            List<PaymentCommand> payments, String username, boolean reserveForPickup, OrderDelivery delivery,
            String clientSaleId, Instant clientSoldAt) {
        return registerSaleIdempotent(sessionId, customerId, items, payments, username, reserveForPickup, delivery,
                clientSaleId, clientSoldAt, PromotionCheck.strict(null));
    }

    /** Mesmo motivo da sobrescrita acima: o default da interface perderia o {@code @Transactional}. */
    @Override
    @Transactional
    public SaleRegistration registerSaleIdempotent(Long sessionId, Long customerId, List<SaleItemCommand> items,
            List<PaymentCommand> payments, String username, boolean reserveForPickup, OrderDelivery delivery,
            String clientSaleId, Instant clientSoldAt, PromotionCheck promotionCheck) {
        return registerSaleIdempotent(sessionId, customerId, items, List.of(), payments, username, reserveForPickup,
                delivery, clientSaleId, clientSoldAt, promotionCheck);
    }

    /** Mesmo motivo da sobrescrita acima: o default da interface perderia o {@code @Transactional}. */
    @Override
    @Transactional
    public SaleRegistration registerSaleIdempotent(Long sessionId, Long customerId, List<SaleItemCommand> items,
            List<KitSelection> kits, List<PaymentCommand> payments, String username, boolean reserveForPickup,
            OrderDelivery delivery, String clientSaleId, Instant clientSoldAt, PromotionCheck promotionCheck) {
        return registerSaleIdempotent(sessionId, customerId, items, kits, payments, username, reserveForPickup,
                delivery, clientSaleId, clientSoldAt, promotionCheck, BigDecimal.ZERO);
    }

    /** Mesmo motivo da sobrescrita acima: o default da interface perderia o {@code @Transactional}. */
    @Override
    @Transactional
    public SaleRegistration registerSaleIdempotent(Long sessionId, Long customerId, List<SaleItemCommand> items,
            List<KitSelection> kits, List<PaymentCommand> payments, String username, boolean reserveForPickup,
            OrderDelivery delivery, String clientSaleId, Instant clientSoldAt, PromotionCheck promotionCheck,
            BigDecimal cashbackToRedeem) {
        return registerSaleIdempotent(sessionId, customerId, items, kits, payments, username, reserveForPickup,
                delivery, clientSaleId, clientSoldAt, promotionCheck, cashbackToRedeem, BossDiscountRequest.legacy());
    }

    @Override
    @Transactional
    public SaleRegistration registerSaleIdempotent(Long sessionId, Long customerId, List<SaleItemCommand> items,
            List<KitSelection> kits, List<PaymentCommand> payments, String username, boolean reserveForPickup,
            OrderDelivery delivery, String clientSaleId, Instant clientSoldAt, PromotionCheck promotionCheck,
            BigDecimal cashbackToRedeem, BossDiscountRequest bossDiscount) {
        BossDiscountRequest boss = bossDiscount == null ? BossDiscountRequest.legacy() : bossDiscount;
        // Exclusividade: na mesma venda é OU o desconto do chefe OU o resgate de cashback. Antes de tudo,
        // inclusive do estoque — é um conflito do pedido, não de estado.
        if (boss.percent() != null && cashbackToRedeem != null && cashbackToRedeem.signum() > 0) {
            throw new BenefitConflictException();
        }
        items = items == null ? List.of() : items;
        kits = kits == null ? List.of() : kits;
        if (items.isEmpty() && kits.isEmpty()) {
            throw new IllegalArgumentException("A venda precisa de ao menos um item ou kit");
        }
        // PDV-F043 — o reenvio da mesma venda devolve o pedido já gravado, ANTES de qualquer checagem
        // de caixa: o timeout pode ter acontecido no último segundo do turno, e o caixa já fechado não
        // pode transformar um reenvio inofensivo em erro. Nada é tocado — estoque, pedido, pagamento.
        if (clientSaleId != null) {
            Optional<Long> existing = orderRepository.findIdByClientSaleId(clientSaleId);
            if (existing.isPresent()) {
                return new SaleRegistration(getOrder(existing.get()), true);
            }
        }
        CashRegisterSession session = requireOwnOpenSession(sessionId, username);

        // PDV-F004: o preço e o custo vêm do catálogo. resolveSaleInfo já lança
        // ProductNotFoundException para SKU inexistente, e fromCatalog recusa produto sem preço —
        // as duas checagens acontecem ANTES de qualquer escrita de estoque.
        List<OrderItem> orderItems = new ArrayList<>(items.size());
        // Desconto concedido em linha de categoria fora dos benefícios: o desconto do chefe não incide nela.
        BigDecimal grantedOnExcluded = BigDecimal.ZERO;
        for (SaleItemCommand command : items) {
            EstoqueUseCase.CatalogSaleInfo saleInfo = estoqueUseCase.resolveSaleInfo(command.sku());
            OrderItem item = OrderItem.fromCatalog(command.sku(), command.quantity(),
                    saleInfo.pricing(), command.discountAmount(), saleInfo.productName())
                    .withNotes(command.note());
            // CRM-F003: a taxa é resolvida e carimbada aqui — mudar a taxa amanhã não pode
            // reescrever o cashback gerado por pedidos de ontem.
            // PDV-C052 — a categoria já veio com o produto: sem ela a taxa relia o produto inteiro.
            CashbackRate resolvedRate = saleInfo.category() != null
                    ? cashbackUseCase.resolveApplicableRate(command.sku(), saleInfo.category())
                    : cashbackUseCase.resolveApplicableRate(command.sku());
            if (resolvedRate != null) {
                item = item.withCashbackPercent(resolvedRate.percent());
            }
            // V198 — categoria fora dos benefícios: taxa zero e fora da base do resgate e do desconto do chefe.
            item = item.withBenefitsExcluded(saleInfo.benefitsExcluded());
            if (item.benefitsExcluded() && command.discountAmount() != null) {
                grantedOnExcluded = grantedOnExcluded.add(command.discountAmount());
            }
            orderItems.add(item);
        }

        // Kit montável no balcão: cotado aqui, como em ComandaService.addKit. Cada linha da cotação
        // vira um item de 1 unidade com o desconto do kit já rateado; a soma desses descontos é preço
        // de catálogo e sai do teto abaixo. Para a promoção por quantidade, essas unidades são
        // "presas a kit" (kitQuantity), e o servidor deriva isso sozinho, sem confiar no cliente.
        BigDecimal kitDiscountTotal = BigDecimal.ZERO;
        List<SaleItemCommand> promotionCommands = new ArrayList<>(items);
        if (!kits.isEmpty()) {
            if (kitBuilder == null) {
                throw new IllegalStateException("Venda com kit montável sem o montador de kits ligado");
            }
            for (KitSelection selection : kits) {
                KitQuote quote = kitBuilder.quote(selection, KitChannel.PDV);
                List<KitSelection.Pick> unmatchedPicks = new ArrayList<>(selection.picks());
                for (KitQuote.Line line : quote.lines()) {
                    EstoqueUseCase.CatalogSaleInfo saleInfo = estoqueUseCase.resolveSaleInfo(line.sku());
                    KitSelection.Pick pick = takePick(unmatchedPicks, line);
                    BigDecimal grantedDiscount = pick == null || pick.discountAmount() == null
                            ? BigDecimal.ZERO : pick.discountAmount();
                    OrderItem item = OrderItem.fromCatalog(line.sku(), BigDecimal.ONE, saleInfo.pricing(),
                            line.discountAmount().add(grantedDiscount), saleInfo.productName());
                    if (pick != null && pick.note() != null) {
                        item = item.withNotes(pick.note());
                    }
                    CashbackRate resolvedRate = saleInfo.category() != null
                            ? cashbackUseCase.resolveApplicableRate(line.sku(), saleInfo.category())
                            : cashbackUseCase.resolveApplicableRate(line.sku());
                    if (resolvedRate != null) {
                        item = item.withCashbackPercent(resolvedRate.percent());
                    }
                    item = item.withBenefitsExcluded(saleInfo.benefitsExcluded());
                    if (item.benefitsExcluded()) {
                        grantedOnExcluded = grantedOnExcluded.add(grantedDiscount);
                    }
                    orderItems.add(item);
                    // Só o desconto da cotação fica fora do teto. O concedido na linha conta, como o do item avulso.
                    kitDiscountTotal = kitDiscountTotal.add(line.discountAmount());
                    promotionCommands.add(new SaleItemCommand(line.sku(), BigDecimal.ONE, BigDecimal.ZERO, null,
                            1, null));
                }
            }
        }

        // PDV-C004: o depósito vem da SESSÃO, não do request. É o que impede o operador de baixar
        // estoque de um depósito que não é o do caixa dele.
        String warehouseCode = session.warehouseCode();
        // Promoção por quantidade: calculada aqui, nunca aceita do cliente (a não ser na venda offline
        // divergente, que já foi cobrada). É regra da loja, então fica fora do teto de desconto.
        PromotionCheck check = promotionCheck == null ? PromotionCheck.strict(null) : promotionCheck;
        QuantityPromotionUseCase.PromotedSale promoted = quantityPromotions == null
                ? QuantityPromotionUseCase.withoutPromotions(orderItems, check)
                : quantityPromotions.applyToSale(clientSoldAt == null ? clock.instant() : clientSoldAt, orderItems,
                        promotionCommands, check, clientSaleId);
        orderItems = promoted.items();
        Order order = Order.openBalcao(sessionId, warehouseCode, customerId, orderItems, delivery);
        requireBossDiscount(order, boss, promoted.total().add(kitDiscountTotal), grantedOnExcluded);
        order = order.withBossDiscountPercent(boss.percent());
        // V186 — resgate de cashback: depois do desconto e da promoção, antes de validar o pagamento (que
        // passa a ser contra o total já abatido). A base é só a dos itens elegíveis.
        if (cashbackToRedeem != null && cashbackToRedeem.signum() > 0) {
            cashbackUseCase.validateRedemption(customerId, order.eligibleMerchandiseNet(), cashbackToRedeem);
            order = order.withCashbackRedeemed(cashbackToRedeem);
        }

        // PDV-F006: pagamento é validado ANTES de tocar o estoque — um pagamento insuficiente não
        // deveria custar um adjustStock que só vai ser desfeito pelo rollback da transação.
        // PDV-F022: contra totalPayable(), que inclui a taxa de entrega — no balcão sem entrega é
        // igual ao líquido, como sempre foi.
        BigDecimal changeAmount = validatePaymentsAndComputeChange(payments, order.totalPayable());
        // CRM-F010 — o marcar é validado junto com o pagamento, antes do estoque.
        validateOnAccount(customerId, OnAccountChannel.BALCAO, payments);

        // V181 — o pedido ainda não tem id aqui (a baixa vem antes da numeração, para um estoque
        // insuficiente não queimar número). O escopo junta os ids das movimentações, e elas recebem
        // a origem ORDER logo depois do save, na mesma transação.
        List<Long> saleMovementIds;
        try (var origem = StockMovementOriginContext.open(StockMovementOrigin.order(null))) {
            for (OrderItem item : order.items()) {
                estoqueUseCase.adjustStock(item.sku(), warehouseCode, MovementType.SAIDA, item.quantity(),
                        "Venda balcão sessão #" + sessionId, username);
            }
            saleMovementIds = List.copyOf(origem.movementIds());
        }

        // No balcão a mercadoria sai e o dinheiro entra no mesmo instante: CRIADO → CONCLUIDO (ou,
        // com reserva para retirada depois — PDV-F008 —, CRIADO → RESERVADO) na mesma transação. A
        // numeração é consumida aqui, e não na criação, nos dois casos.
        // PDV-F022: ENTREGA reserva — a mercadoria ainda não saiu da loja. RETIRADA só reserva com
        // reserveForPickup (cliente volta depois); a retirada imediata é o caso comum e conclui.
        boolean reserve = reserveForPickup
                || (delivery != null && delivery.type() == DeliveryType.ENTREGA);
        Order saved = orderRepository.save(reserve
                ? order.reserved(orderRepository.nextOrderNumber(), changeAmount, Instant.now())
                : order.concluded(orderRepository.nextOrderNumber(), changeAmount, Instant.now()));

        if (!saleMovementIds.isEmpty()) {
            estoqueUseCase.assignMovementOrigin(saleMovementIds, StockMovementOrigin.order(saved.id()));
        }

        for (PaymentCommand payment : payments) {
            orderPaymentRepository.save(toPaymentLine(saved.id(), payment));
        }
        recordReceivableIfOnAccount(saved, null, payments, username);
        // V186 — o débito do resgate antes do ganho; o ganho já sai reduzido pela parte resgatada.
        cashbackUseCase.redeemForOrder(saved);
        // Depois das linhas: o cashback desconta a fração marcada (ver CashbackService).
        cashbackUseCase.recordEarnedForOrder(saved);
        // PDV-F043 — com flush: é o índice único da chave que barra dois envios simultâneos da mesma
        // venda, e a colisão tem que estourar aqui, revertendo esta venda inteira.
        if (clientSaleId != null) {
            orderRepository.stampClientSale(saved.id(), clientSaleId, clientSoldAt);
        }
        return new SaleRegistration(saved, false);
    }

    // ── CRM-F010: "Marcar" ───────────────────────────────────────────────────────────────────

    /**
     * Linha de pagamento da venda: MARCADO nasce ON_ACCOUNT (fora do caixa); as demais, CAPTURED.
     * Package-private — {@code ComandaService} grava as linhas do fechamento de mesa pelo mesmo molde.
     */
    static OrderPayment toPaymentLine(Long orderId, PaymentCommand payment) {
        return payment.isOnAccount()
                ? OrderPayment.onAccount(orderId, payment.amount(), payment.dueDate())
                : OrderPayment.captured(orderId, payment.method(), payment.amount(), payment.installments(),
                        payment.channel(), payment.provider());
    }

    /** Package-private — a mesa valida o marcar pela mesma regra do balcão, contra o limite de MESA. */
    void validateOnAccount(Long customerId, OnAccountChannel channel, List<PaymentCommand> payments) {
        receivableUseCase.validateOnAccount(customerId, channel, payments);
    }

    /** Package-private — cria o recebível do pedido, se a venda teve linha MARCADO. */
    void recordReceivableIfOnAccount(Order saved, Long comandaId, List<PaymentCommand> payments, String username) {
        payments.stream().filter(PaymentCommand::isOnAccount).findFirst()
                .ifPresent(line -> receivableUseCase.createFromOrder(saved, comandaId, line, username));
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrderPayment> getOrderPayments(Long orderId) {
        getOrder(orderId);
        return orderPaymentRepository.findByOrderId(orderId);
    }

    /**
     * Valida a lista de pagamentos contra o líquido do pedido e devolve o troco.
     *
     * <p>Regra: a soma do que <b>não</b> é {@code DINHEIRO} não pode passar do líquido — débito,
     * crédito e PIX são lançados pelo valor exato que o operador decide cobrar, e só dinheiro pode
     * ser tendido a mais. Isso garante que todo excedente é explicável por dinheiro, e o troco é
     * simplesmente {@code total pago − líquido}.</p>
     *
     * <p>Package-private — ver a nota em {@link #requireOwnOpenSession}: {@code ComandaService}
     * reaproveita esta mesma regra no fechamento da comanda, em vez de duplicar uma lógica que já
     * foi endurecida uma vez (a regra de troco em pagamento dividido é mais estrita que o desenho
     * original do plano).</p>
     */
    BigDecimal validatePaymentsAndComputeChange(List<PaymentCommand> payments, BigDecimal netAmount) {
        BigDecimal nonCashTotal = BigDecimal.ZERO;
        BigDecimal cashTotal = BigDecimal.ZERO;
        for (PaymentCommand payment : payments) {
            // PDV-C034 — guarda do domínio, além da do converter: GATEWAY_PIX só o webhook captura.
            // Lançado aqui, a venda saía paga e fora de payment-totals e do esperado do fechamento.
            if (payment.method() == PaymentMethod.GATEWAY_PIX) {
                throw new com.cernecommerce.core.domain.exception.pdv.InvalidPaymentMethodException(
                        payment.method().name());
            }
            if (payment.method() == PaymentMethod.DINHEIRO) {
                cashTotal = cashTotal.add(payment.amount());
            } else {
                nonCashTotal = nonCashTotal.add(payment.amount());
            }
        }
        if (nonCashTotal.compareTo(netAmount) > 0) {
            throw new PaymentExceedsOrderTotalException(nonCashTotal, netAmount);
        }
        BigDecimal totalPaid = cashTotal.add(nonCashTotal);
        if (totalPaid.compareTo(netAmount) < 0) {
            throw new InsufficientPaymentException(totalPaid, netAmount);
        }
        BigDecimal change = totalPaid.subtract(netAmount);
        return change.signum() > 0 ? change : null;
    }

    @Override
    @Transactional(readOnly = true)
    public Order getOrder(Long orderId) {
        return orderRepository.findById(orderId).orElseThrow(() -> new OrderNotFoundException(orderId));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<Order> listSessionOrders(Long sessionId, int page, int size) {
        getSession(sessionId);
        return orderRepository.findBySessionId(sessionId, page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<Order> listPendingOnlineOrders(int page, int size) {
        return orderRepository.findAll(SalesChannel.MARKETPLACE, OrderStatus.AGUARDANDO_PAGAMENTO,
                null, null, null, page, size);
    }

    @Override
    @Transactional
    public Order settleOnlineOrder(Long sessionId, Long orderId, List<PaymentCommand> payments,
            String username) {
        CashRegisterSession session = requireOwnOpenSession(sessionId, username);
        Order order = getOrder(orderId);

        // ECM-F010 — pedido do app pago no caixa: só depois do aceite, e no caixa que aceitou. É
        // o aceite que fixa a taxa de entrega; liquidar antes cobraria sem ela. Pedido sem
        // atendimento (o fluxo do gateway, ou anterior à V174) segue como sempre.
        AtendimentoPedidoApp atendimento = pedidoAppAtendimentos == null ? null
                : pedidoAppAtendimentos.findByOrderIdForUpdate(orderId).orElse(null);
        if (atendimento != null) {
            if (!atendimento.liquidavel()) {
                throw new AtendimentoTransicaoInvalidaException(orderId,
                        "pedido do app precisa ser aceito no caixa antes do pagamento (atual: "
                                + atendimento.status() + ")");
            }
            if (!session.id().equals(atendimento.sessionId())) {
                throw new PedidoAppOutroCaixaException(orderId, atendimento.sessionId());
            }
        }

        // PDV-C015 — o pagamento é validado ANTES de consumir a reserva, mesma ordem de
        // registerSale: um pagamento recusado não deveria custar uma reserva consumida que só o
        // rollback desfaz.
        //
        // Valor EXATO, sem troco: o canal continua MARKETPLACE e Order recusa changeAmount
        // positivo ali (ck_sales_order_change_amount_by_channel). Aceitar o excedente sem ter onde
        // gravá-lo faria a linha de pagamento afirmar que entrou na gaveta mais do que ficou — o
        // mesmo defeito que PDV-C017 acabou de tirar do fechamento, entrando de novo por outra
        // porta. Ver ChangeNotSupportedException.
        // ECM-F010 — contra totalPayable(), que inclui a taxa de entrega definida no aceite; sem
        // entrega é o próprio líquido, como antes.
        BigDecimal total = order.totalPayable();
        BigDecimal change = validatePaymentsAndComputeChange(payments, total);
        if (change != null && change.signum() > 0) {
            throw new ChangeNotSupportedException(total.add(change), total);
        }
        // Pendência 10 §4 — o pedido do app também pode ser recebido como Marcado (CRM-F010), com as
        // mesmas regras do balcão: cliente VIP, sem vencido, dentro do limite. Conta no limite do BALCÃO,
        // o caixa que recebe; o recebível não tem canal próprio (o canal sai de comandaId).
        validateOnAccount(order.customerId(), OnAccountChannel.BALCAO, payments);

        // A reserva já segurou a mercadoria desde o checkout: consumi-la converte o reservado em
        // saída real. Chamar adjustStock(SAIDA) aqui debitaria o estoque duas vezes.
        try (var origem = StockMovementOriginContext.open(StockMovementOrigin.order(orderId))) {
            estoqueUseCase.consumeReservationsByOwner(Order.reservationOwnerReference(orderId), username);
        }

        // O canal continua MARKETPLACE — quem muda é o sessionId, que passa a dizer qual caixa
        // recebeu o dinheiro. concluded() valida a transição e recusa pedido que não está
        // aguardando pagamento.
        Order saved = orderRepository.save(order
                .withSession(session.id())
                .concluded(orderRepository.nextOrderNumber(), null, Instant.now()));

        // PDV-C015 — o que faltava: até aqui a liquidação era o ÚNICO caminho de recebimento do
        // projeto que não gravava linha de pagamento. O dinheiro entrava na gaveta e o ledger não
        // sabia: closeSession soma order_payment, então o esperado não contava esta cédula e o
        // fechamento acusava SOBRA sem dono; /payment-totals não via o valor; e o comprovante saía
        // com a lista de pagamentos vazia.
        for (PaymentCommand payment : payments) {
            // MARCADO nasce ON_ACCOUNT (fora do caixa); o resto, CAPTURED — o mesmo molde do balcão.
            orderPaymentRepository.save(toPaymentLine(saved.id(), payment));
        }
        recordReceivableIfOnAccount(saved, null, payments, username);
        // E a cobrança de gateway aberta no checkout (ShopService grava uma PENDING/GATEWAY_PIX em
        // todo pedido de marketplace) é encerrada: pago no balcão, nenhum webhook vai confirmá-la,
        // e deixá-la PENDING para sempre descreveria uma cobrança em aberto que não existe.
        cancelPendingGatewayCharges(saved.id());

        cashbackUseCase.recordEarnedForOrder(saved);
        // A retirada termina aqui: pagou no balcão, levou. A entrega continua ACEITO até sair.
        if (atendimento != null && !atendimento.isEntrega()) {
            pedidoAppAtendimentos.save(atendimento.retirado(Instant.now(clock)));
        }
        if (atendimento != null && avisoCliente != null) {
            avisoCliente.etapa(saved, MensagemCliente.pagamentoConfirmado(atendimento),
                    EmailEtapaPedido.pagamentoConfirmado(atendimento, saved));
        }
        return saved;
    }

    /**
     * Encerra as cobranças ainda {@code PENDING} do pedido (PDV-C015).
     *
     * <p>Atualiza a própria linha em vez de acrescentar uma — ver o javadoc de
     * {@link OrderPayment#cancelled()}: uma linha nova ao lado deixaria a {@code PENDING} de pé,
     * que é o que este passo existe para não deixar. Só {@code PENDING} é tocada; captura e
     * estorno são eventos de dinheiro e continuam intocáveis.</p>
     */
    private void cancelPendingGatewayCharges(Long orderId) {
        for (OrderPayment payment : orderPaymentRepository.findByOrderId(orderId)) {
            if (payment.status() == PaymentStatus.PENDING) {
                orderPaymentRepository.save(payment.cancelled());
            }
        }
    }

    // ── Apoio ────────────────────────────────────────────────────────────────────────────────

    /**
     * Sessão aberta <b>e</b> do próprio operador. É a checagem que fecha o buraco de isolamento
     * documentado no README do módulo: antes, qualquer um com {@code PDV_SALE_MANAGE} vendia na
     * sessão de outro, e o fechamento daquele caixa acusava uma diferença sem dono.
     *
     * <p>Package-private (não {@code private}) de propósito: {@code ComandaService} (PDV-F009,
     * mesmo pacote) reaproveita esta checagem via injeção do bean concreto {@code PdvService}, em
     * vez de duplicar a regra de posse de sessão.</p>
     */
    CashRegisterSession requireOwnOpenSession(Long sessionId, String username) {
        // PDV-C035 — trava compartilhada: o fechamento espera esta escrita terminar.
        cashRegisterRepository.lockForShare(sessionId);
        CashRegisterSession session = getSession(sessionId);
        if (!session.isOpen()) {
            throw new CashRegisterSessionClosedException(sessionId);
        }
        if (!session.belongsTo(username)) {
            throw new CashRegisterSessionNotOwnedException(sessionId, username);
        }
        return session;
    }

    /**
     * Sessão aberta, <b>sem</b> exigir posse (PDV-F010).
     *
     * <p>Existe para a comanda de mesa, e só para ela. A decisão do dono é <b>caixa por atendente,
     * mesas compartilhadas</b>: quem assume o posto do colega precisa lançar, fechar e cancelar as
     * mesas do salão, mantendo cada um a sua gaveta.</p>
     *
     * <p><b>Não é regressão do isolamento de PDV-C004.</b> Aquele resolveu o buraco da <i>venda de
     * balcão</i>, onde vender no caixa alheio criava diferença sem dono — e continua valendo:
     * {@link #registerSale}, {@link #registerCashMovement} e a abertura de sessão seguem em
     * {@link #requireOwnOpenSession}. Mesa é outro caso: o consumo é do salão, não do operador. O
     * controle de acesso da mesa é a permissão {@code PDV_COMANDA_MANAGE}, não a posse da gaveta.
     * Precedente do mesmo espírito já aceito no projeto: a lista de reposição, por armazém e
     * compartilhada entre operadores.</p>
     */
    CashRegisterSession requireOpenSession(Long sessionId) {
        // PDV-C035 — mesma trava compartilhada de requireOwnOpenSession.
        cashRegisterRepository.lockForShare(sessionId);
        CashRegisterSession session = getSession(sessionId);
        if (!session.isOpen()) {
            throw new CashRegisterSessionClosedException(sessionId);
        }
        return session;
    }

    /** Package-private — ver a nota em {@link #requireOwnOpenSession}. */
    void requireDiscountWithinLimit(Order order) {
        requireDiscountWithinLimit(order, BigDecimal.ZERO);
    }

    /**
     * PDV-F019 — mesmo teto, descontando do total o que é desconto de kit montável. O desconto do
     * kit é preço de catálogo configurado pelo admin, não abatimento concedido pelo atendente, e é
     * este segundo que o teto existe para limitar: sem a isenção, um kit com 10% bloquearia
     * qualquer desconto de conta numa mesa com teto de 10%.
     */
    void requireDiscountWithinLimit(Order order, BigDecimal exemptDiscount) {
        BigDecimal granted = order.discountAmount().subtract(exemptDiscount == null ? BigDecimal.ZERO : exemptDiscount);
        if (granted.signum() <= 0 || order.grossAmount().signum() == 0) {
            return;
        }
        BigDecimal percent = granted
                .divide(order.grossAmount(), Money.INTERMEDIATE_SCALE, Money.ROUNDING)
                .multiply(Money.HUNDRED)
                .setScale(Money.PERCENT_SCALE, Money.ROUNDING);
        if (percent.compareTo(maxDiscountPercent) > 0) {
            throw new DiscountLimitExceededException(percent, maxDiscountPercent);
        }
    }

    /**
     * Desconto do chefe na venda do balcão: percentual inteiro sobre a <b>base elegível</b> (o líquido das
     * linhas de categoria dentro dos benefícios, depois de kit e promoção), rateado nas linhas.
     *
     * <ul>
     *   <li>desconto concedido em linha fora dos benefícios → 409;</li>
     *   <li>com percentual: acima do teto ({@code pdv.sale.max-discount-percent}) → 409; valor que não
     *       bate com {@code percent × base} (±1 centavo por linha) → 409;</li>
     *   <li>sem percentual: na venda online ({@code percentRequired}) qualquer desconto concedido → 409;
     *       no legado (offline), o teto sobre a base elegível.</li>
     * </ul>
     *
     * @param exemptDiscount desconto que não é concedido pelo operador (kit e promoção)
     * @param grantedOnExcluded desconto concedido em linhas fora dos benefícios
     */
    void requireBossDiscount(Order order, BossDiscountRequest boss, BigDecimal exemptDiscount,
            BigDecimal grantedOnExcluded) {
        if (grantedOnExcluded != null && grantedOnExcluded.signum() > 0) {
            throw new DiscountLimitExceededException(
                    "Desconto do chefe não incide sobre itens fora dos benefícios (cigarros, palheiros…).");
        }
        BigDecimal granted = order.discountAmount()
                .subtract(exemptDiscount == null ? BigDecimal.ZERO : exemptDiscount).max(BigDecimal.ZERO);
        // Base elegível ANTES do desconto do chefe: o líquido elegível já está abatido dele.
        BigDecimal eligibleBase = order.eligibleMerchandiseNet().add(granted);
        requireBossDiscount(boss, granted, eligibleBase, BossDiscount.eligibleLines(order.items()).size());
    }

    /**
     * O núcleo da regra, sem o pedido: também o fechamento de mesa usa (lá o desconto é sobre a conta e
     * o servidor rateia depois).
     *
     * @param granted desconto concedido pelo operador
     * @param eligibleBase líquido das linhas elegíveis antes do desconto do chefe
     * @param eligibleLines quantas linhas elegíveis dividem o rateio
     */
    void requireBossDiscount(BossDiscountRequest boss, BigDecimal granted, BigDecimal eligibleBase,
            int eligibleLines) {
        Integer percent = boss.percent();
        if (percent == null) {
            if (granted.signum() <= 0) {
                return;
            }
            if (boss.percentRequired()) {
                throw new DiscountLimitExceededException(
                        "Desconto só como desconto do chefe: informe bossDiscountPercent (1 a 5%).");
            }
            requireWithinCap(granted, eligibleBase);
            return;
        }
        if (percent < BossDiscount.MIN_PERCENT || BigDecimal.valueOf(percent).compareTo(maxDiscountPercent) > 0) {
            throw new DiscountLimitExceededException(BigDecimal.valueOf(percent), maxDiscountPercent);
        }
        BossDiscount.requireMatches(percent, granted, eligibleBase, eligibleLines);
    }

    /** Teto percentual do desconto concedido sobre a base elegível — o legado sem percentual. */
    private void requireWithinCap(BigDecimal granted, BigDecimal eligibleBase) {
        if (eligibleBase.signum() <= 0) {
            throw new DiscountLimitExceededException(
                    "Desconto do chefe não incide sobre itens fora dos benefícios (cigarros, palheiros…).");
        }
        BigDecimal percent = granted
                .divide(eligibleBase, Money.INTERMEDIATE_SCALE, Money.ROUNDING)
                .multiply(Money.HUNDRED)
                .setScale(Money.PERCENT_SCALE, Money.ROUNDING);
        if (percent.compareTo(maxDiscountPercent) > 0) {
            throw new DiscountLimitExceededException(percent, maxDiscountPercent);
        }
    }

    /** A escolha que originou a linha da cotação. Duas escolhas iguais casam na ordem em que vieram. */
    private static KitSelection.Pick takePick(List<KitSelection.Pick> picks, KitQuote.Line line) {
        for (int i = 0; i < picks.size(); i++) {
            KitSelection.Pick pick = picks.get(i);
            if (pick.stepId().equals(line.stepId()) && pick.sku().equals(line.sku())) {
                return picks.remove(i);
            }
        }
        return null;
    }
}
