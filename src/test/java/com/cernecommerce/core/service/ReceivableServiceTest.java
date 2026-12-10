package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.pdv.CashRegisterSessionClosedException;
import com.cernecommerce.core.domain.exception.pdv.CashRegisterSessionNotOwnedException;
import com.cernecommerce.core.domain.exception.recebivel.CreditLimitAboveCapException;
import com.cernecommerce.core.domain.exception.recebivel.CreditLimitExceededException;
import com.cernecommerce.core.domain.exception.recebivel.CustomerHasOverdueException;
import com.cernecommerce.core.domain.exception.recebivel.CustomerNotEligibleForOnAccountException;
import com.cernecommerce.core.domain.exception.recebivel.CustomerRequiredForOnAccountException;
import com.cernecommerce.core.domain.exception.recebivel.DuplicateOnAccountPaymentException;
import com.cernecommerce.core.domain.exception.recebivel.InvalidDueDateException;
import com.cernecommerce.core.domain.exception.recebivel.PaymentExceedsBalanceException;
import com.cernecommerce.core.domain.exception.recebivel.ReceivableNotOpenException;
import com.cernecommerce.core.domain.exception.recebivel.ReceivablePaymentBatchAlreadyReversedException;
import com.cernecommerce.core.domain.exception.recebivel.ReceivablePaymentBatchNotFoundException;
import com.cernecommerce.core.domain.model.config.SystemConfig;
import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.crm.CustomerStage;
import com.cernecommerce.core.domain.model.crm.Tag;
import com.cernecommerce.core.domain.model.pagamento.PaymentMethod;
import com.cernecommerce.core.domain.model.pdv.CashRegisterSession;
import com.cernecommerce.core.domain.model.pedido.Order;
import com.cernecommerce.core.domain.model.recebivel.CreditLimits;
import com.cernecommerce.core.domain.model.recebivel.CustomerReceivable;
import com.cernecommerce.core.domain.model.recebivel.OnAccountEligibility;
import com.cernecommerce.core.domain.model.recebivel.ReceivablePayment;
import com.cernecommerce.core.domain.model.recebivel.ReceivablePaymentBatch;
import com.cernecommerce.core.domain.model.recebivel.ReceivablePaymentBatchReversal;
import com.cernecommerce.core.domain.model.recebivel.ReceivableStatus;
import com.cernecommerce.core.ports.in.CashbackUseCase;
import com.cernecommerce.core.ports.in.PdvUseCase.PaymentCommand;
import com.cernecommerce.core.ports.in.ReceivableUseCase;
import com.cernecommerce.core.ports.out.SystemConfigPort;
import com.cernecommerce.core.ports.out.crm.CustomerRepository;
import com.cernecommerce.core.ports.out.crm.CustomerTagRepository;
import com.cernecommerce.core.ports.out.pdv.CashRegisterRepository;
import com.cernecommerce.core.ports.out.pedido.OrderRepository;
import com.cernecommerce.core.ports.out.recebivel.CustomerCreditLimitRepository;
import com.cernecommerce.core.ports.out.recebivel.CustomerReceivableRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static com.cernecommerce.core.domain.model.recebivel.OnAccountChannel.BALCAO;
import static com.cernecommerce.core.domain.model.recebivel.OnAccountChannel.MESA;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReceivableServiceTest {

    /** 30/09/2026 12:00 em São Paulo. */
    private static final Instant NOW = Instant.parse("2026-09-30T15:00:00Z");
    private static final LocalDate TODAY = LocalDate.of(2026, 9, 30);
    private static final Long CUSTOMER = 123L;

    @Mock CustomerReceivableRepository receivableRepository;
    @Mock CustomerCreditLimitRepository creditLimitRepository;
    @Mock CustomerRepository customerRepository;
    @Mock CustomerTagRepository customerTagRepository;
    @Mock OrderRepository orderRepository;
    @Mock CashRegisterRepository cashRegisterRepository;
    @Mock CashbackUseCase cashbackUseCase;
    @Mock SystemConfigPort systemConfigPort;
    @Mock com.cernecommerce.core.ports.in.ClienteAtencaoUseCase clienteAtencao;

    ReceivableService service;

    @BeforeEach
    void setUp() {
        service = new ReceivableService(receivableRepository, creditLimitRepository, customerRepository,
                customerTagRepository, orderRepository, cashRegisterRepository, cashbackUseCase, systemConfigPort,
                clienteAtencao, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private void givenCustomer(boolean vip) {
        lenient().when(customerRepository.findById(CUSTOMER)).thenReturn(Optional.of(Customer.of(CUSTOMER, "Ana",
                "83999990000", null, "12345678901", "PDV", NOW, CustomerStage.NOVO_LEAD)));
        lenient().when(customerTagRepository.findTagsByCustomerId(CUSTOMER))
                .thenReturn(vip ? List.of(new Tag(1L, " vip ")) : List.of(new Tag(2L, "Frequente")));
    }

    /** Só o balcão: {@code limit} é a linha BALCAO do cliente, {@code open} o aberto no balcão. */
    private void givenBalances(String limit, String open, String overdue) {
        givenLimits(new CreditLimits(null, dec(limit), null));
        givenDefaults("0", null, null);
        givenOpen(open, "0");
        lenient().when(receivableRepository.sumOverdueBalance(CUSTOMER, TODAY)).thenReturn(new BigDecimal(overdue));
    }

    private void givenLimits(CreditLimits limits) {
        lenient().when(creditLimitRepository.findByCustomerId(CUSTOMER)).thenReturn(limits);
    }

    /** Chave nula = ausente no system_config: o adapter devolve o default recebido. */
    private void givenDefaults(String general, String balcao, String mesa) {
        stubConfig(ReceivableService.DEFAULT_CREDIT_LIMIT_KEY, general);
        stubConfig(ReceivableService.DEFAULT_CREDIT_LIMIT_BALCAO_KEY, balcao);
        stubConfig(ReceivableService.DEFAULT_CREDIT_LIMIT_MESA_KEY, mesa);
    }

    private void stubConfig(String key, String value) {
        if (value == null) {
            lenient().when(systemConfigPort.getDecimal(eq(key), any())).thenAnswer(inv -> inv.getArgument(1));
        } else {
            lenient().when(systemConfigPort.getDecimal(eq(key), any())).thenReturn(new BigDecimal(value));
        }
    }

    private void givenOpen(String balcao, String mesa) {
        lenient().when(receivableRepository.sumOpenBalance(CUSTOMER, BALCAO)).thenReturn(new BigDecimal(balcao));
        lenient().when(receivableRepository.sumOpenBalance(CUSTOMER, MESA)).thenReturn(new BigDecimal(mesa));
        lenient().when(receivableRepository.sumOverdueBalance(CUSTOMER, TODAY)).thenReturn(BigDecimal.ZERO);
    }

    private static BigDecimal dec(String value) {
        return value == null ? null : new BigDecimal(value);
    }

    private static List<PaymentCommand> marked(String amount, LocalDate dueDate) {
        return List.of(new PaymentCommand(PaymentMethod.PIX, new BigDecimal("20.00"), null),
                PaymentCommand.onAccount(new BigDecimal(amount), dueDate));
    }

    // ── validateOnAccount ────────────────────────────────────────────────────────────────────

    @Test
    void validate_withoutOnAccountLine_doesNothing() {
        service.validateOnAccount(null, BALCAO, List.of(new PaymentCommand(PaymentMethod.PIX, BigDecimal.TEN, null)));

        verifyNoInteractions(customerRepository, receivableRepository);
    }

    @Test
    void validate_acceptsVipWithinLimit() {
        givenCustomer(true);
        givenBalances("100.00", "50.00", "0");

        service.validateOnAccount(CUSTOMER, BALCAO, marked("50.00", TODAY));
    }

    @Test
    void validate_refusesTwoOnAccountLines() {
        assertThatThrownBy(() -> service.validateOnAccount(CUSTOMER, BALCAO, List.of(
                PaymentCommand.onAccount(BigDecimal.ONE, TODAY), PaymentCommand.onAccount(BigDecimal.ONE, TODAY))))
                .isInstanceOf(DuplicateOnAccountPaymentException.class);
    }

    @Test
    void validate_refusesMissingOrPastDueDate() {
        assertThatThrownBy(() -> service.validateOnAccount(CUSTOMER, BALCAO, marked("10.00", null)))
                .isInstanceOf(InvalidDueDateException.class);
        assertThatThrownBy(() -> service.validateOnAccount(CUSTOMER, BALCAO, marked("10.00", TODAY.minusDays(1))))
                .isInstanceOf(InvalidDueDateException.class);
    }

    @Test
    void validate_refusesAnonymousSale() {
        assertThatThrownBy(() -> service.validateOnAccount(null, BALCAO, marked("10.00", TODAY)))
                .isInstanceOf(CustomerRequiredForOnAccountException.class);
    }

    @Test
    void validate_refusesNonVip() {
        givenCustomer(false);

        assertThatThrownBy(() -> service.validateOnAccount(CUSTOMER, BALCAO, marked("10.00", TODAY)))
                .isInstanceOf(CustomerNotEligibleForOnAccountException.class);
    }

    @Test
    void validate_refusesCustomerWithOverdue() {
        givenCustomer(true);
        givenBalances("500.00", "40.00", "40.00");

        assertThatThrownBy(() -> service.validateOnAccount(CUSTOMER, BALCAO, marked("10.00", TODAY)))
                .isInstanceOf(CustomerHasOverdueException.class)
                .satisfies(e -> assertThat(((CustomerHasOverdueException) e).getOverdueBalance())
                        .isEqualByComparingTo("40.00"));
    }

    @Test
    void validate_refusesAboveLimit_withTheNumbersForTheScreen() {
        givenCustomer(true);
        givenBalances("100.00", "80.00", "0");

        assertThatThrownBy(() -> service.validateOnAccount(CUSTOMER, BALCAO, marked("30.00", TODAY)))
                .isInstanceOf(CreditLimitExceededException.class)
                .satisfies(e -> {
                    CreditLimitExceededException ex = (CreditLimitExceededException) e;
                    assertThat(ex.getChannel()).isEqualTo(BALCAO);
                    assertThat(ex.getMessage()).startsWith("Limite de balcão: cabem R$ 20,00");
                    assertThat(ex.getLimit()).isEqualByComparingTo("100.00");
                    assertThat(ex.getOpenBalance()).isEqualByComparingTo("80.00");
                    assertThat(ex.getAvailable()).isEqualByComparingTo("20.00");
                });
    }

    @Test
    void validate_defaultLimitZero_requiresAnIndividualLimit() {
        givenCustomer(true);
        givenBalances(null, "0", "0");

        assertThatThrownBy(() -> service.validateOnAccount(CUSTOMER, BALCAO, marked("1.00", TODAY)))
                .isInstanceOf(CreditLimitExceededException.class);
    }

    // ── limite por canal ─────────────────────────────────────────────────────────────────────

    @Test
    void validate_balcaoBlockedByItsLimit_evenWithRoomOnMesa_andViceVersa() {
        givenCustomer(true);
        givenLimits(new CreditLimits(null, new BigDecimal("200.00"), new BigDecimal("100.00")));
        givenDefaults("0", null, null);
        givenOpen("190.00", "95.00");

        assertThatThrownBy(() -> service.validateOnAccount(CUSTOMER, BALCAO, marked("20.00", TODAY)))
                .isInstanceOfSatisfying(CreditLimitExceededException.class, ex -> {
                    assertThat(ex.getChannel()).isEqualTo(BALCAO);
                    assertThat(ex.getAvailable()).isEqualByComparingTo("10.00");
                });
        assertThatThrownBy(() -> service.validateOnAccount(CUSTOMER, MESA, marked("10.00", TODAY)))
                .isInstanceOfSatisfying(CreditLimitExceededException.class, ex -> {
                    assertThat(ex.getChannel()).isEqualTo(MESA);
                    assertThat(ex.getMessage()).startsWith("Limite de mesa: cabem R$ 5,00");
                });
        service.validateOnAccount(CUSTOMER, BALCAO, marked("10.00", TODAY));
        service.validateOnAccount(CUSTOMER, MESA, marked("5.00", TODAY));
    }

    @Test
    void channelWithoutOwnRow_usesTheChannelDefault_thenTheGeneralDefault() {
        givenCustomer(true);
        givenLimits(CreditLimits.none());
        givenDefaults("50.00", "80.00", null);
        givenOpen("0", "0");

        OnAccountEligibility e = service.eligibility(CUSTOMER, null, true);

        assertThat(e.limitsByChannel())
                .extracting(OnAccountEligibility.ChannelLimit::channel, OnAccountEligibility.ChannelLimit::creditLimit,
                        c -> c.available().setScale(2))
                .containsExactly(tuple(BALCAO, null, new BigDecimal("80.00")),
                        tuple(MESA, null, new BigDecimal("50.00")));
        assertThatThrownBy(() -> service.validateOnAccount(CUSTOMER, MESA, marked("50.01", TODAY)))
                .isInstanceOf(CreditLimitExceededException.class);
        service.validateOnAccount(CUSTOMER, BALCAO, marked("80.00", TODAY));
    }

    @Test
    void totalCap_blocksTheSumOfBothChannels() {
        givenCustomer(true);
        givenLimits(new CreditLimits(new BigDecimal("100.00"), new BigDecimal("80.00"), new BigDecimal("80.00")));
        givenDefaults("0", null, null);
        givenOpen("60.00", "30.00");

        // Cabe na mesa (30 + 20 ≤ 80), mas não no teto (90 + 20 > 100).
        assertThatThrownBy(() -> service.validateOnAccount(CUSTOMER, MESA, marked("20.00", TODAY)))
                .isInstanceOfSatisfying(CreditLimitExceededException.class, ex -> {
                    assertThat(ex.getChannel()).isNull();
                    assertThat(ex.getLimit()).isEqualByComparingTo("100.00");
                    assertThat(ex.getOpenBalance()).isEqualByComparingTo("90.00");
                    assertThat(ex.getAvailable()).isEqualByComparingTo("10.00");
                    assertThat(ex.getMessage()).startsWith("Limite total: cabem R$ 10,00");
                });
        assertThat(service.eligibility(CUSTOMER, MESA, true).available()).isEqualByComparingTo("10.00");
    }

    @Test
    void legacyTotalOnly_givesNoChannelLimit_theChannelDefaultApplies() {
        // Risco aceito da V142: a linha de antes vira teto, e o canal cai no padrão (aqui, 0).
        givenCustomer(true);
        givenLimits(new CreditLimits(new BigDecimal("300.00"), null, null));
        givenDefaults("0", "0", "0");
        givenOpen("0", "0");

        assertThatThrownBy(() -> service.validateOnAccount(CUSTOMER, BALCAO, marked("1.00", TODAY)))
                .isInstanceOfSatisfying(CreditLimitExceededException.class,
                        ex -> assertThat(ex.getChannel()).isEqualTo(BALCAO));
    }

    @Test
    void eligibility_alwaysListsBothChannels_evenForWhoNeverMarked() {
        givenCustomer(true);
        givenLimits(CreditLimits.none());
        givenDefaults("0", null, null);
        givenOpen("0", "0");

        OnAccountEligibility e = service.eligibility(CUSTOMER, BALCAO, true);

        assertThat(e.limitsByChannel()).extracting(OnAccountEligibility.ChannelLimit::channel)
                .containsExactly(BALCAO, MESA);
        assertThat(e.reasons()).containsExactly("CREDIT_LIMIT_EXCEEDED");
    }

    @Test
    void eligibilityWithoutChannel_andBalance_addUpBothChannels() {
        givenCustomer(true);
        givenLimits(new CreditLimits(null, new BigDecimal("200.00"), new BigDecimal("100.00")));
        givenDefaults("0", null, null);
        givenOpen("50.00", "100.00");

        OnAccountEligibility e = service.eligibility(CUSTOMER, null, true);

        assertThat(e.creditLimit()).isEqualByComparingTo("300.00");
        assertThat(e.openBalance()).isEqualByComparingTo("150.00");
        assertThat(e.available()).isEqualByComparingTo("150.00");
        assertThat(e.limitsByChannel()).extracting(c -> c.available().setScale(2))
                .containsExactly(new BigDecimal("150.00"), new BigDecimal("0.00"));
        assertThat(service.balance(CUSTOMER).creditLimit()).isEqualByComparingTo("300.00");
    }

    // ── eligibility ──────────────────────────────────────────────────────────────────────────

    @Test
    void eligibility_listsEveryBlockingReason() {
        givenCustomer(false);
        givenBalances("50.00", "50.00", "10.00");
        when(systemConfigPort.getInt(eq(ReceivableService.DEFAULT_DUE_DAYS_KEY), anyInt())).thenReturn(30);

        OnAccountEligibility e = service.eligibility(CUSTOMER, BALCAO, false);

        assertThat(e.eligible()).isFalse();
        assertThat(e.reasons()).containsExactly("CUSTOMER_NOT_ELIGIBLE", "ON_ACCOUNT_NOT_ALLOWED",
                "CUSTOMER_HAS_OVERDUE", "CREDIT_LIMIT_EXCEEDED");
        assertThat(e.available()).isEqualByComparingTo("0");
        assertThat(e.defaultDueDate()).isEqualTo(TODAY.plusDays(30));
    }

    @Test
    void eligibility_vipWithRoom_isEligible() {
        givenCustomer(true);
        givenBalances("300.00", "120.00", "0");
        when(systemConfigPort.getInt(eq(ReceivableService.DEFAULT_DUE_DAYS_KEY), anyInt())).thenReturn(15);

        OnAccountEligibility e = service.eligibility(CUSTOMER, BALCAO, true);

        assertThat(e.eligible()).isTrue();
        assertThat(e.reasons()).isEmpty();
        assertThat(e.available()).isEqualByComparingTo("180.00");
        assertThat(e.creditLimit()).isEqualByComparingTo("300.00");
    }

    // ── pay ──────────────────────────────────────────────────────────────────────────────────

    private static CustomerReceivable receivable(long id, String amount, String paid, LocalDate due) {
        return new CustomerReceivable(id, CUSTOMER, 900L + id, null, 1L, new BigDecimal(amount),
                new BigDecimal(paid), due, new BigDecimal(paid).signum() > 0 ? ReceivableStatus.PARCIAL
                        : ReceivableStatus.ABERTO, NOW, "ana", null, null, null, null, 0L, List.of());
    }

    private void givenReceivingSession() {
        lenient().when(cashRegisterRepository.findById(45L)).thenReturn(Optional.of(CashRegisterSession.of(45L, "bia",
                NOW.minusSeconds(3600), BigDecimal.ZERO, "LOJA-01", null, null, null, null, null,
                CashRegisterSession.Status.OPEN)));
        givenCustomer(true);
        lenient().when(receivableRepository.saveBatch(any())).thenAnswer(inv -> {
            ReceivablePaymentBatch b = inv.getArgument(0);
            return new ReceivablePaymentBatch(77L, b.customerId(), b.cashSessionId(), b.changeAmount(),
                    b.receivedBy(), b.receivedAt());
        });
        lenient().when(receivableRepository.savePayment(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(receivableRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(orderRepository.findById(any())).thenReturn(Optional.empty());
    }

    @Test
    void pay_withoutIds_appliesFifoAndLeavesThePartialOnTheLastOne() {
        givenReceivingSession();
        when(receivableRepository.findOpenByCustomerIdForUpdate(CUSTOMER)).thenReturn(List.of(
                receivable(9L, "30.00", "0", TODAY.plusDays(2)),
                receivable(12L, "50.00", "0", TODAY.plusDays(10))));
        when(receivableRepository.sumOpenBalance(CUSTOMER)).thenReturn(new BigDecimal("30.00"));

        ReceivableUseCase.SettlementResult result = service.pay(45L, "bia", CUSTOMER,
                List.of(new PaymentCommand(PaymentMethod.PIX, new BigDecimal("50.00"), null)), null);

        assertThat(result.batchId()).isEqualTo(77L);
        assertThat(result.changeAmount()).isEqualByComparingTo("0");
        assertThat(result.applied())
                .extracting(ReceivableUseCase.AppliedPayment::receivableId, a -> a.amount().setScale(2),
                        ReceivableUseCase.AppliedPayment::statusAfter)
                .containsExactly(
                        tuple(9L, new BigDecimal("30.00"), ReceivableStatus.QUITADO),
                        tuple(12L, new BigDecimal("20.00"), ReceivableStatus.PARCIAL));
        assertThat(result.openBalanceAfter()).isEqualByComparingTo("30.00");
    }

    @Test
    void pay_cashAboveTheBalance_givesChange() {
        givenReceivingSession();
        when(receivableRepository.findOpenByCustomerIdForUpdate(CUSTOMER)).thenReturn(List.of(
                receivable(9L, "28.00", "0", TODAY)));
        when(receivableRepository.sumOpenBalance(CUSTOMER)).thenReturn(BigDecimal.ZERO);

        ReceivableUseCase.SettlementResult result = service.pay(45L, "bia", CUSTOMER,
                List.of(new PaymentCommand(PaymentMethod.DINHEIRO, new BigDecimal("50.00"), null)), null);

        assertThat(result.changeAmount()).isEqualByComparingTo("22.00");
        ArgumentCaptor<ReceivablePaymentBatch> batch = ArgumentCaptor.forClass(ReceivablePaymentBatch.class);
        verify(receivableRepository).saveBatch(batch.capture());
        assertThat(batch.getValue().changeAmount()).isEqualByComparingTo("22.00");
        assertThat(batch.getValue().cashSessionId()).isEqualTo(45L);
        ArgumentCaptor<ReceivablePayment> line = ArgumentCaptor.forClass(ReceivablePayment.class);
        verify(receivableRepository).savePayment(line.capture());
        assertThat(line.getValue().amount()).isEqualByComparingTo("28.00");
    }

    /**
     * Cru, 27,99999999999999 em dinheiro abatia menos que o saldo e o recebível ficava PARCIAL —
     * enquanto o NUMERIC(14,2) gravava amount_paid = 28,00: PARCIAL com saldo zero, para sempre.
     */
    @Test
    void pay_cashWithFloatingPointNoise_settlesTheReceivable() {
        givenReceivingSession();
        when(receivableRepository.findOpenByCustomerIdForUpdate(CUSTOMER)).thenReturn(List.of(
                receivable(9L, "28.00", "0", TODAY)));
        when(receivableRepository.sumOpenBalance(CUSTOMER)).thenReturn(BigDecimal.ZERO);

        ReceivableUseCase.SettlementResult result = service.pay(45L, "bia", CUSTOMER,
                List.of(new PaymentCommand(PaymentMethod.DINHEIRO, new BigDecimal("27.99999999999999"), null)),
                null);

        assertThat(result.changeAmount()).isEqualByComparingTo("0");
        assertThat(result.applied()).singleElement()
                .satisfies(a -> assertThat(a.statusAfter()).isEqualTo(ReceivableStatus.QUITADO));
    }

    /** Ruído para cima num não-dinheiro não é "acima do saldo". */
    @Test
    void pay_nonCashNoiseAboveTheBalance_isNotRefused() {
        givenReceivingSession();
        when(receivableRepository.findOpenByCustomerIdForUpdate(CUSTOMER)).thenReturn(List.of(
                receivable(9L, "28.00", "0", TODAY)));
        when(receivableRepository.sumOpenBalance(CUSTOMER)).thenReturn(BigDecimal.ZERO);

        ReceivableUseCase.SettlementResult result = service.pay(45L, "bia", CUSTOMER,
                List.of(new PaymentCommand(PaymentMethod.PIX, new BigDecimal("28.00000000000001"), null)), null);

        assertThat(result.applied()).singleElement()
                .satisfies(a -> assertThat(a.statusAfter()).isEqualTo(ReceivableStatus.QUITADO));
    }

    @Test
    void pay_nonCashAboveTheBalance_isRefused() {
        givenReceivingSession();
        when(receivableRepository.findOpenByCustomerIdForUpdate(CUSTOMER)).thenReturn(List.of(
                receivable(9L, "28.00", "0", TODAY)));

        assertThatThrownBy(() -> service.pay(45L, "bia", CUSTOMER,
                List.of(new PaymentCommand(PaymentMethod.DEBITO, new BigDecimal("30.00"), null)), null))
                .isInstanceOf(PaymentExceedsBalanceException.class);
        verify(receivableRepository, never()).saveBatch(any());
    }

    /** CRM-F013 — com o atendente recebendo, a regra do caixa continua: só o próprio, aberto. */
    @Test
    void pay_inAnotherOperatorsDrawer_isRefused() {
        givenReceivingSession();

        assertThatThrownBy(() -> service.pay(45L, "atendente2", CUSTOMER,
                List.of(new PaymentCommand(PaymentMethod.PIX, new BigDecimal("10.00"), null)), null))
                .isInstanceOf(CashRegisterSessionNotOwnedException.class);
        verify(receivableRepository, never()).saveBatch(any());
    }

    @Test
    void pay_inAClosedDrawer_isRefused() {
        when(cashRegisterRepository.findById(45L)).thenReturn(Optional.of(CashRegisterSession.of(45L, "bia",
                NOW.minusSeconds(7200), BigDecimal.ZERO, "LOJA-01", NOW.minusSeconds(60), "bia", BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, CashRegisterSession.Status.CLOSED)));

        assertThatThrownBy(() -> service.pay(45L, "bia", CUSTOMER,
                List.of(new PaymentCommand(PaymentMethod.PIX, new BigDecimal("10.00"), null)), null))
                .isInstanceOf(CashRegisterSessionClosedException.class);
        verify(receivableRepository, never()).saveBatch(any());
    }

    @Test
    void pay_withIds_appliesOnlyThoseInTheGivenOrder() {
        givenReceivingSession();
        when(receivableRepository.findOpenByCustomerIdForUpdate(CUSTOMER)).thenReturn(List.of(
                receivable(9L, "30.00", "0", TODAY.plusDays(2)),
                receivable(12L, "50.00", "10.00", TODAY.plusDays(10))));
        when(receivableRepository.sumOpenBalance(CUSTOMER)).thenReturn(new BigDecimal("30.00"));

        ReceivableUseCase.SettlementResult result = service.pay(45L, "bia", CUSTOMER,
                List.of(new PaymentCommand(PaymentMethod.PIX, new BigDecimal("40.00"), null)), List.of(12L));

        assertThat(result.applied()).singleElement().satisfies(a -> {
            assertThat(a.receivableId()).isEqualTo(12L);
            assertThat(a.statusAfter()).isEqualTo(ReceivableStatus.QUITADO);
        });
    }

    @Test
    void pay_settledReceivableInTheIds_isRefused() {
        givenReceivingSession();
        when(receivableRepository.findOpenByCustomerIdForUpdate(CUSTOMER)).thenReturn(List.of());
        CustomerReceivable settled = receivable(9L, "30.00", "30.00", TODAY);
        when(receivableRepository.findById(9L)).thenReturn(Optional.of(new CustomerReceivable(9L, CUSTOMER, 909L,
                null, 1L, settled.amount(), settled.amountPaid(), TODAY, ReceivableStatus.QUITADO, NOW, "ana", NOW,
                null, null, null, 0L, List.of())));

        assertThatThrownBy(() -> service.pay(45L, "bia", CUSTOMER,
                List.of(new PaymentCommand(PaymentMethod.PIX, BigDecimal.TEN, null)), List.of(9L)))
                .isInstanceOf(ReceivableNotOpenException.class);
    }

    // ── manutenção ───────────────────────────────────────────────────────────────────────────

    @Test
    void changeDueDate_reopensAnOverdueReceivable() {
        CustomerReceivable overdue = new CustomerReceivable(9L, CUSTOMER, 909L, null, 1L, new BigDecimal("30.00"),
                new BigDecimal("10.00"), TODAY.minusDays(3), ReceivableStatus.VENCIDO, NOW, "ana", null, null, null,
                null, 0L, List.of());
        when(receivableRepository.findById(9L)).thenReturn(Optional.of(overdue));
        when(receivableRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CustomerReceivable updated = service.changeDueDate(9L, TODAY.plusDays(15), "gerente");

        assertThat(updated.status()).isEqualTo(ReceivableStatus.PARCIAL);
        assertThat(updated.dueDate()).isEqualTo(TODAY.plusDays(15));
    }

    @Test
    void cancelOpenForOrder_cancelsOnlyWhenOpen() {
        when(receivableRepository.findByOrderId(909L)).thenReturn(Optional.of(receivable(9L, "30.00", "0", TODAY)));
        when(receivableRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        service.cancelOpenForOrder(909L, "Pedido reembolsado", "gerente");

        ArgumentCaptor<CustomerReceivable> saved = ArgumentCaptor.forClass(CustomerReceivable.class);
        verify(receivableRepository).save(saved.capture());
        assertThat(saved.getValue().status()).isEqualTo(ReceivableStatus.CANCELADO);
        assertThat(saved.getValue().cancelledBy()).isEqualTo("gerente");
    }

    @Test
    void setCreditLimit_nullOnAChannel_returnsItToTheDefault() {
        givenCustomer(true);
        when(creditLimitRepository.findByCustomerId(CUSTOMER))
                .thenReturn(new CreditLimits(null, null, new BigDecimal("300.00")), CreditLimits.none());
        givenDefaults("50.00", null, null);

        ReceivableUseCase.CreditLimitChange change = service.setCreditLimit(CUSTOMER, MESA, null, "gerente");

        verify(creditLimitRepository).delete(CUSTOMER, MESA);
        assertThat(change.before()).isEqualByComparingTo("300.00");
        assertThat(change.after()).isEqualByComparingTo("50.00");
    }

    @Test
    void setCreditLimit_onAChannel_touchesOnlyThatRow() {
        givenCustomer(true);
        when(creditLimitRepository.findByCustomerId(CUSTOMER)).thenReturn(
                new CreditLimits(new BigDecimal("300.00"), null, new BigDecimal("40.00")),
                new CreditLimits(new BigDecimal("300.00"), new BigDecimal("200.00"), new BigDecimal("40.00")));
        givenDefaults("0", "10.00", null);

        ReceivableUseCase.CreditLimitChange change = service.setCreditLimit(CUSTOMER, BALCAO,
                new BigDecimal("200.00"), "gerente");

        verify(creditLimitRepository).save(eq(CUSTOMER), eq(BALCAO), eq(new BigDecimal("200.00")), eq("gerente"),
                any());
        verify(creditLimitRepository, never()).delete(any(), any());
        verifyNoMoreInteractions(ignoreStubs(creditLimitRepository));
        assertThat(change.before()).isEqualByComparingTo("10.00");
        assertThat(change.after()).isEqualByComparingTo("200.00");
    }

    @Test
    void setCreditLimit_nullWithoutChannel_removesOnlyTheTotalCap() {
        givenCustomer(true);
        when(creditLimitRepository.findByCustomerId(CUSTOMER)).thenReturn(
                new CreditLimits(new BigDecimal("300.00"), new BigDecimal("200.00"), null),
                new CreditLimits(null, new BigDecimal("200.00"), null));

        ReceivableUseCase.CreditLimitChange change = service.setCreditLimit(CUSTOMER, null, null, "gerente");

        verify(creditLimitRepository).delete(CUSTOMER, null);
        assertThat(change.before()).isEqualByComparingTo("300.00");
        assertThat(change.after()).isNull();
    }

    // ── PDV-F046: teto do vendedor ───────────────────────────────────────────────────────────

    @Test
    void setCreditLimit_capped_dentroDoTeto_grava() {
        givenCustomer(true);
        when(creditLimitRepository.findByCustomerId(CUSTOMER)).thenReturn(CreditLimits.none());
        givenDefaults("0", null, null);
        stubConfig(ReceivableService.ATTENDANT_MAX_CREDIT_LIMIT_KEY, null);

        service.setCreditLimit(CUSTOMER, BALCAO, new BigDecimal("80.00"), "vendedor", true);

        verify(creditLimitRepository).save(eq(CUSTOMER), eq(BALCAO), eq(new BigDecimal("80.00")), eq("vendedor"),
                any());
    }

    @Test
    void setCreditLimit_capped_acimaDoTeto_recusaSemGravar() {
        givenCustomer(true);
        stubConfig(ReceivableService.ATTENDANT_MAX_CREDIT_LIMIT_KEY, null);

        assertThatThrownBy(() -> service.setCreditLimit(CUSTOMER, MESA, new BigDecimal("150.00"), "vendedor", true))
                .isInstanceOf(CreditLimitAboveCapException.class)
                .hasMessageContaining("R$ 100,00");
        verify(creditLimitRepository, never()).save(any(), any(), any(), any(), any());
    }

    @Test
    void setCreditLimit_capped_valeTambemParaOTotal() {
        givenCustomer(true);
        stubConfig(ReceivableService.ATTENDANT_MAX_CREDIT_LIMIT_KEY, "120.00");

        assertThatThrownBy(() -> service.setCreditLimit(CUSTOMER, null, new BigDecimal("120.01"), "vendedor", true))
                .isInstanceOf(CreditLimitAboveCapException.class);
    }

    @Test
    void setCreditLimit_capped_nuloVoltaAoPadraoSempre() {
        givenCustomer(true);
        when(creditLimitRepository.findByCustomerId(CUSTOMER)).thenReturn(CreditLimits.none());
        givenDefaults("0", null, null);

        service.setCreditLimit(CUSTOMER, BALCAO, null, "vendedor", true);

        verify(creditLimitRepository).delete(CUSTOMER, BALCAO);
    }

    @Test
    void setCreditLimit_gerente_semTeto() {
        givenCustomer(true);
        when(creditLimitRepository.findByCustomerId(CUSTOMER)).thenReturn(CreditLimits.none());
        givenDefaults("0", null, null);

        service.setCreditLimit(CUSTOMER, BALCAO, new BigDecimal("150.00"), "gerente", false);

        verify(creditLimitRepository).save(eq(CUSTOMER), eq(BALCAO), eq(new BigDecimal("150.00")), eq("gerente"),
                any());
    }

    @Test
    void setAttendantCreditLimitCap_gravaNoSystemConfig() {
        stubConfig(ReceivableService.ATTENDANT_MAX_CREDIT_LIMIT_KEY, null);

        BigDecimal before = service.setAttendantCreditLimitCap(new BigDecimal("150.00"), "gerente");

        assertThat(before).isEqualByComparingTo("100.00");
        ArgumentCaptor<SystemConfig> saved = ArgumentCaptor.forClass(SystemConfig.class);
        verify(systemConfigPort).save(saved.capture());
        assertThat(saved.getValue().key()).isEqualTo(ReceivableService.ATTENDANT_MAX_CREDIT_LIMIT_KEY);
        assertThat(saved.getValue().value()).isEqualTo("150.00");
        assertThat(saved.getValue().updatedBy()).isEqualTo("gerente");
    }

    @Test
    void markOverdue_usesTheStoreDate() {
        when(receivableRepository.markOverdue(TODAY)).thenReturn(3);

        assertThat(service.markOverdue()).isEqualTo(3);
    }

    // ── V173: reverseBatch ───────────────────────────────────────────────────────────────────

    private static final Instant RECEIVED_AT = NOW.minusSeconds(600);

    private static CustomerReceivable settled(long id, String amount) {
        return new CustomerReceivable(id, CUSTOMER, 900L + id, null, 1L, new BigDecimal(amount),
                new BigDecimal(amount), TODAY.plusDays(5), ReceivableStatus.QUITADO, NOW, "ana", RECEIVED_AT,
                null, null, null, 0L, List.of());
    }

    private static ReceivablePayment line(long receivableId, String amount, PaymentMethod method) {
        return new ReceivablePayment(null, receivableId, 4L, CUSTOMER, new BigDecimal(amount), method, null, null,
                null, 62L, "bia", RECEIVED_AT);
    }

    /** O lote 4 do caixa 62: R$ 103,00 em DINHEIRO abatidos de dois marcados. */
    private void givenBatch4(CashRegisterSession.Status sessionStatus) {
        when(receivableRepository.findBatchById(4L)).thenReturn(Optional.of(
                new ReceivablePaymentBatch(4L, CUSTOMER, 62L, BigDecimal.ZERO, "bia", RECEIVED_AT)));
        // Fechado como o caixa 62 real: esperado 176,95, contado 73,95, falta de 103,00.
        boolean closed = sessionStatus == CashRegisterSession.Status.CLOSED;
        CashRegisterSession session = closed
                ? CashRegisterSession.of(62L, "bia", NOW.minusSeconds(7200), new BigDecimal("56.95"), "LOJA-01",
                        NOW.minusSeconds(60), "bia", new BigDecimal("176.95"), new BigDecimal("73.95"),
                        new BigDecimal("-103.00"), sessionStatus)
                : CashRegisterSession.of(62L, "bia", NOW.minusSeconds(7200), new BigDecimal("56.95"), "LOJA-01",
                        null, null, null, null, null, sessionStatus);
        when(cashRegisterRepository.findById(62L)).thenReturn(Optional.of(session));
        when(receivableRepository.findPaymentsByBatchId(4L)).thenReturn(List.of(
                line(23L, "60.00", PaymentMethod.DINHEIRO), line(9L, "43.00", PaymentMethod.DINHEIRO)));
        lenient().when(receivableRepository.findByIdsForUpdate(any())).thenReturn(List.of(
                settled(9L, "43.00"), settled(23L, "60.00")));
        lenient().when(receivableRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        lenient().when(receivableRepository.sumOpenBalance(CUSTOMER)).thenReturn(new BigDecimal("203.00"));
    }

    @Test
    void reverseBatch_devolveOSaldoAosMarcados_revertCashback_eAnotaComCaixaAberto() {
        givenBatch4(CashRegisterSession.Status.OPEN);
        Order order23 = mock(Order.class);
        when(orderRepository.findById(923L)).thenReturn(Optional.of(order23));
        when(orderRepository.findById(909L)).thenReturn(Optional.empty());

        ReceivableUseCase.ReversalResult result = service.reverseBatch(4L, " lançado por engano ", "admin");

        assertThat(result.sessionOpenAtReversal()).isTrue();
        assertThat(result.sessionId()).isEqualTo(62L);
        assertThat(result.openBalanceAfter()).isEqualByComparingTo("203.00");
        assertThat(result.amountsByMethod().get(PaymentMethod.DINHEIRO)).isEqualByComparingTo("103.00");
        assertThat(result.reverted())
                .extracting(ReceivableUseCase.RevertedPayment::receivableId, r -> r.amount().setScale(2),
                        ReceivableUseCase.RevertedPayment::statusAfter)
                .containsExactly(
                        tuple(9L, new BigDecimal("43.00"), ReceivableStatus.ABERTO),
                        tuple(23L, new BigDecimal("60.00"), ReceivableStatus.ABERTO));
        verify(cashRegisterRepository).lockForShare(62L);
        verify(cashbackUseCase).reverseEarnedForReceivablePayment(order23, new BigDecimal("60.00"), RECEIVED_AT);
        ArgumentCaptor<ReceivablePaymentBatchReversal> reversal =
                ArgumentCaptor.forClass(ReceivablePaymentBatchReversal.class);
        verify(receivableRepository).saveBatchReversal(reversal.capture());
        assertThat(reversal.getValue().batchId()).isEqualTo(4L);
        assertThat(reversal.getValue().reason()).isEqualTo("lançado por engano");
        assertThat(reversal.getValue().reversedBy()).isEqualTo("admin");
        assertThat(reversal.getValue().sessionOpenAtReversal()).isTrue();
        // Append-only: nenhuma linha de quitação nova nem regravada.
        verify(receivableRepository, never()).savePayment(any());
    }

    @Test
    void reverseBatch_caixaJaFechado_soAnota() {
        givenBatch4(CashRegisterSession.Status.CLOSED);
        when(orderRepository.findById(any())).thenReturn(Optional.empty());

        ReceivableUseCase.ReversalResult result = service.reverseBatch(4L, "engano", "admin");

        assertThat(result.sessionOpenAtReversal()).isFalse();
        verify(cashRegisterRepository, never()).save(any());
    }

    @Test
    void reverseBatch_loteJaEstornado_recusa() {
        givenBatch4(CashRegisterSession.Status.CLOSED);
        when(receivableRepository.isBatchReversed(4L)).thenReturn(true);

        assertThatThrownBy(() -> service.reverseBatch(4L, "engano", "admin"))
                .isInstanceOf(ReceivablePaymentBatchAlreadyReversedException.class);
        verify(receivableRepository, never()).save(any());
        verify(receivableRepository, never()).saveBatchReversal(any());
    }

    @Test
    void reverseBatch_marcadoCanceladoDepois_recusa() {
        givenBatch4(CashRegisterSession.Status.OPEN);
        when(receivableRepository.findByIdsForUpdate(any())).thenReturn(List.of(
                settled(9L, "43.00"), new CustomerReceivable(23L, CUSTOMER, 923L, null, 1L, new BigDecimal("60.00"),
                        new BigDecimal("60.00"), TODAY, ReceivableStatus.CANCELADO, NOW, "ana", null, "perdão",
                        "gerente", NOW, 0L, List.of())));

        assertThatThrownBy(() -> service.reverseBatch(4L, "engano", "admin"))
                .isInstanceOf(ReceivableNotOpenException.class);
        verify(receivableRepository, never()).saveBatchReversal(any());
    }

    @Test
    void reverseBatch_loteInexistente_404() {
        when(receivableRepository.findBatchById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.reverseBatch(5L, "engano", "admin"))
                .isInstanceOf(ReceivablePaymentBatchNotFoundException.class);
    }

    @Test
    void reverseBatch_semMotivo_recusa() {
        assertThatThrownBy(() -> service.reverseBatch(4L, "  ", "admin"))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(receivableRepository);
    }

    // ── cliente "de olho" confirmado (V231) ──────────────────────────────────────────────────

    @Test
    void validate_refusesCustomerBlockedByAtencao() {
        givenCustomer(true);
        when(clienteAtencao.bloqueiaFiado(CUSTOMER)).thenReturn(true);

        assertThatThrownBy(() -> service.validateOnAccount(CUSTOMER, MESA, marked("10.00", TODAY)))
                .isInstanceOf(com.cernecommerce.core.domain.exception.recebivel.CustomerAtencaoBlockedException.class);
    }

    @Test
    void eligibility_reportsAtencaoBlocked() {
        givenCustomer(true);
        givenBalances("100.00", "0", "0");
        when(clienteAtencao.bloqueiaFiado(CUSTOMER)).thenReturn(true);

        var eligibility = service.eligibility(CUSTOMER, BALCAO, true);

        assertThat(eligibility.eligible()).isFalse();
        assertThat(eligibility.reasons()).containsExactly("CUSTOMER_ATENCAO_BLOCKED");
    }
}
