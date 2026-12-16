package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.cashback.CashbackRateAlreadyExistsException;
import com.cernecommerce.core.domain.exception.cashback.CashbackRateNotFoundException;
import com.cernecommerce.core.domain.exception.crm.CustomerNotFoundException;
import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.cashback.CashbackEntry;
import com.cernecommerce.core.domain.model.cashback.CashbackEntryType;
import com.cernecommerce.core.domain.model.cashback.CashbackMarginImpactItem;
import com.cernecommerce.core.domain.model.cashback.CashbackRate;
import com.cernecommerce.core.domain.model.cashback.CashbackScope;
import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.crm.CustomerStage;
import com.cernecommerce.core.domain.model.estoque.Pricing;
import com.cernecommerce.core.domain.model.estoque.Product;
import com.cernecommerce.core.domain.model.estoque.ProductType;
import com.cernecommerce.core.domain.model.pedido.Order;
import com.cernecommerce.core.domain.model.pedido.OrderItem;
import com.cernecommerce.core.domain.model.pedido.OrderStatus;
import com.cernecommerce.core.domain.model.pedido.SalesChannel;
import com.cernecommerce.core.ports.in.EstoqueUseCase;
import com.cernecommerce.core.ports.out.SystemConfigPort;
import com.cernecommerce.core.ports.out.cashback.CashbackEntryRepository;
import com.cernecommerce.core.ports.out.cashback.CashbackRateRepository;
import com.cernecommerce.core.ports.out.crm.CustomerRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CashbackServiceTest {

    @Mock CashbackRateRepository cashbackRateRepository;
    @Mock CashbackEntryRepository cashbackEntryRepository;
    @Mock EstoqueUseCase estoqueUseCase;
    @Mock CustomerRepository customerRepository;
    @Mock SystemConfigPort systemConfigPort;
    @Mock com.cernecommerce.core.ports.out.pagamento.OrderPaymentRepository orderPaymentRepository;

    CashbackService cashbackService;

    @BeforeEach
    void setUp() {
        cashbackService = new CashbackService(cashbackRateRepository, cashbackEntryRepository, estoqueUseCase,
                customerRepository, systemConfigPort, orderPaymentRepository);
    }

    // ── Taxas ────────────────────────────────────────────────────────────────────────────────

    @Test
    void createRate_refusesWhenAnActiveOpenEndedRateAlreadyExistsForTheSameScope() {
        when(cashbackRateRepository.existsActiveOpenEnded(CashbackScope.GLOBAL, null)).thenReturn(true);

        assertThatThrownBy(() -> cashbackService.createRate(CashbackScope.GLOBAL, null, BigDecimal.TEN, null, null))
                .isInstanceOf(CashbackRateAlreadyExistsException.class);
        verify(cashbackRateRepository, never()).save(any());
    }

    @Test
    void createRate_savesWhenNoConflict() {
        when(cashbackRateRepository.existsActiveOpenEnded(CashbackScope.SKU, "CARV-001")).thenReturn(false);
        when(cashbackRateRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CashbackRate created = cashbackService.createRate(CashbackScope.SKU, "CARV-001",
                new BigDecimal("2.5"), null, null);

        assertThat(created.scope()).isEqualTo(CashbackScope.SKU);
        assertThat(created.scopeRef()).isEqualTo("CARV-001");
        assertThat(created.percent()).isEqualByComparingTo("2.5");
    }

    @Test
    void patchRate_throwsWhenNotFound() {
        when(cashbackRateRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cashbackService.patchRate(1L, BigDecimal.TEN, null, null))
                .isInstanceOf(CashbackRateNotFoundException.class);
    }

    @Test
    void patchRate_keepsFieldsNotInformed() {
        CashbackRate current = CashbackRate.global(new BigDecimal("3.0"));
        when(cashbackRateRepository.findById(1L)).thenReturn(Optional.of(current));
        when(cashbackRateRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        CashbackRate updated = cashbackService.patchRate(1L, new BigDecimal("5.0"), null, null);

        assertThat(updated.percent()).isEqualByComparingTo("5.0");
        assertThat(updated.active()).isEqualTo(current.active());
    }

    @Test
    void resolveApplicableRate_asksTheCatalogForTheProductCategory() {
        Product product = Product.of(1L, "CARV-001", "Carvão", "carvao", true, List.of(), Pricing.empty());
        when(estoqueUseCase.findProductBySku("CARV-001")).thenReturn(product);
        CashbackRate rate = CashbackRate.forCategory("carvao", new BigDecimal("2.5"));
        when(cashbackRateRepository.findApplicable(eq("CARV-001"), eq("carvao"), any())).thenReturn(Optional.of(rate));

        CashbackRate resolved = cashbackService.resolveApplicableRate("CARV-001");

        assertThat(resolved).isEqualTo(rate);
    }

    @Test
    void resolveApplicableRate_returnsNullWhenNothingMatches() {
        Product product = Product.of(1L, "CARV-001", "Carvão", "carvao", true, List.of(), Pricing.empty());
        when(estoqueUseCase.findProductBySku("CARV-001")).thenReturn(product);
        when(cashbackRateRepository.findApplicable(eq("CARV-001"), eq("carvao"), any())).thenReturn(Optional.empty());

        assertThat(cashbackService.resolveApplicableRate("CARV-001")).isNull();
    }

    // ── Impacto na margem ───────────────────────────────────────────────────────────────────

    @Test
    void findMarginImpact_includesProductWhoseShareIsAboveTheMaxSharePercent() {
        Product product = Product.of(1L, "CARV-001", "Carvão", "carvao", true, List.of(), Pricing.empty());
        when(estoqueUseCase.listProducts(0, 200))
                .thenReturn(new PageResult<>(List.of(product), 0, 200, 1, 1));
        // custo 80 / venda 100 -> margem 20%.
        when(estoqueUseCase.findPricingBySku("CARV-001"))
                .thenReturn(Pricing.of(new BigDecimal("80.00"), null, new BigDecimal("100.00")));
        CashbackRate rate = CashbackRate.forSku("CARV-001", new BigDecimal("10"));
        when(cashbackRateRepository.findApplicable(eq("CARV-001"), eq("carvao"), any()))
                .thenReturn(Optional.of(rate));

        // share = 10 / 20 * 100 = 50%, acima do teto de 30%.
        List<CashbackMarginImpactItem> result = cashbackService.findMarginImpact(new BigDecimal("30"));

        assertThat(result).hasSize(1);
        CashbackMarginImpactItem item = result.get(0);
        assertThat(item.sku()).isEqualTo("CARV-001");
        assertThat(item.marginPercent()).isEqualByComparingTo("20.00");
        assertThat(item.cashbackPercent()).isEqualByComparingTo("10");
        assertThat(item.marginShareConsumed()).isEqualByComparingTo("50.00");
    }

    @Test
    void findMarginImpact_excludesProductWhoseShareIsBelowTheMaxSharePercent() {
        Product product = Product.of(2L, "ESSE-001", "Essência", "essencia", true, List.of(), Pricing.empty());
        when(estoqueUseCase.listProducts(0, 200))
                .thenReturn(new PageResult<>(List.of(product), 0, 200, 1, 1));
        // custo 50 / venda 100 -> margem 50%.
        when(estoqueUseCase.findPricingBySku("ESSE-001"))
                .thenReturn(Pricing.of(new BigDecimal("50.00"), null, new BigDecimal("100.00")));
        CashbackRate rate = CashbackRate.forSku("ESSE-001", new BigDecimal("5"));
        when(cashbackRateRepository.findApplicable(eq("ESSE-001"), eq("essencia"), any()))
                .thenReturn(Optional.of(rate));

        // share = 5 / 50 * 100 = 10%, abaixo do teto de 30%.
        List<CashbackMarginImpactItem> result = cashbackService.findMarginImpact(new BigDecimal("30"));

        assertThat(result).isEmpty();
    }

    @Test
    void findMarginImpact_forAKit_usesThePricingResolvedByFindPricingBySku_notTheProductsRawPricing() {
        // Product.pricing() de um kit vem sempre vazio (o costPrice cru é nulo — só é derivado na
        // leitura, ver comentário de CashbackService.findMarginImpact). Se o serviço usasse
        // product.pricing() direto em vez de estoqueUseCase.findPricingBySku(sku), marginPercent()
        // seria null e o item seria pulado (continue) — o resultado ficaria vazio. Ele não fica:
        // prova que o cálculo usa a Pricing resolvida via findPricingBySku.
        Product kit = Product.of(3L, "KIT-001", "Kit Carvão + Essência", "kits", true, List.of(),
                Pricing.empty(), ProductType.KIT);
        when(estoqueUseCase.listProducts(0, 200))
                .thenReturn(new PageResult<>(List.of(kit), 0, 200, 1, 1));
        // custo 60 / venda 100 -> margem 40%, só visível via findPricingBySku.
        when(estoqueUseCase.findPricingBySku("KIT-001"))
                .thenReturn(Pricing.of(new BigDecimal("60.00"), null, new BigDecimal("100.00")));
        CashbackRate rate = CashbackRate.forSku("KIT-001", new BigDecimal("20"));
        when(cashbackRateRepository.findApplicable(eq("KIT-001"), eq("kits"), any()))
                .thenReturn(Optional.of(rate));

        List<CashbackMarginImpactItem> result = cashbackService.findMarginImpact(new BigDecimal("10"));

        assertThat(result).hasSize(1);
        CashbackMarginImpactItem item = result.get(0);
        assertThat(item.sku()).isEqualTo("KIT-001");
        assertThat(item.marginPercent()).isEqualByComparingTo("40.00");
        assertThat(item.marginShareConsumed()).isEqualByComparingTo("50.00");
    }

    // ── Ganho ────────────────────────────────────────────────────────────────────────────────

    @Test
    void recordEarnedForOrder_doesNothingForAnonymousSale() {
        cashbackService.recordEarnedForOrder(orderWithCustomer(null));

        verifyNoInteractions(customerRepository, cashbackEntryRepository);
    }

    @Test
    void recordEarnedForOrder_throwsWhenCustomerDoesNotExist() {
        when(customerRepository.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cashbackService.recordEarnedForOrder(orderWithCustomer(42L)))
                .isInstanceOf(CustomerNotFoundException.class);
    }

    @Test
    void recordEarnedForOrder_doesNothingForCustomerWithoutCpf() {
        when(customerRepository.findById(42L)).thenReturn(Optional.of(lightCustomer()));

        cashbackService.recordEarnedForOrder(orderWithCustomer(42L));

        verifyNoInteractions(cashbackEntryRepository);
    }

    @Test
    void recordEarnedForOrder_writesEarnedEntryUsingConfiguredGraceAndExpiry() {
        Order order = orderWithCustomer(42L);
        when(customerRepository.findById(42L)).thenReturn(Optional.of(officialCustomer()));
        when(systemConfigPort.getInt("cashback.carencia.dias", 7)).thenReturn(7);
        when(systemConfigPort.getInt("cashback.expiracao.dias", 180)).thenReturn(180);

        cashbackService.recordEarnedForOrder(order);

        ArgumentCaptor<CashbackEntry> captor = ArgumentCaptor.forClass(CashbackEntry.class);
        verify(cashbackEntryRepository).save(captor.capture());
        CashbackEntry entry = captor.getValue();
        assertThat(entry.type()).isEqualTo(CashbackEntryType.EARNED);
        assertThat(entry.customerId()).isEqualTo(42L);
        assertThat(entry.orderId()).isEqualTo(order.id());
        assertThat(entry.amount()).isEqualByComparingTo("10.00");
        Instant expectedAvailableAt = order.paidAt().plus(7, ChronoUnit.DAYS);
        assertThat(entry.availableAt()).isEqualTo(expectedAvailableAt);
        assertThat(entry.expiresAt()).isEqualTo(expectedAvailableAt.plus(180, ChronoUnit.DAYS));
    }

    @Test
    void recordEarnedForOrder_isIdempotentWhenAnEarnedEntryAlreadyExistsForTheOrder() {
        // Guarda de idempotência (achado de CashbackLedgerConcurrencyIT): uma segunda chamada
        // para o MESMO pedido não pode duplicar o ganho, mesmo fora de qualquer cenário de
        // concorrência real — existsEarnedForOrder=true já basta para não escrever de novo.
        Order order = orderWithCustomer(42L);
        when(customerRepository.findById(42L)).thenReturn(Optional.of(officialCustomer()));
        when(cashbackEntryRepository.existsEarnedForOrder(order.id())).thenReturn(true);

        cashbackService.recordEarnedForOrder(order);

        verify(cashbackEntryRepository, never()).save(any());
    }

    @Test
    void recordEarnedForOrder_skipsItemsWithoutAStampedRate() {
        OrderItem noRate = OrderItem.of(9L, "SEM-TAXA", BigDecimal.ONE, new BigDecimal("50.00"),
                new BigDecimal("40.00"), BigDecimal.ZERO, null);
        Instant paidAt = Instant.parse("2026-07-29T12:00:00Z");
        Order order = Order.of(1L, "000000001", SalesChannel.BALCAO, OrderStatus.CONCLUIDO, 42L, 1L,
                "LOJA-01", List.of(noRate), new BigDecimal("50.00"), BigDecimal.ZERO, BigDecimal.ZERO,
                new BigDecimal("50.00"), null, null, paidAt, paidAt, paidAt, null, null, 0L);
        when(customerRepository.findById(42L)).thenReturn(Optional.of(officialCustomer()));
        when(systemConfigPort.getInt("cashback.carencia.dias", 7)).thenReturn(7);
        when(systemConfigPort.getInt("cashback.expiracao.dias", 180)).thenReturn(180);

        cashbackService.recordEarnedForOrder(order);

        // Não verifyNoInteractions: a guarda de idempotência (existsEarnedForOrder) roda antes do
        // loop de itens, então o repositório É consultado — só o save() é que não deve acontecer.
        verify(cashbackEntryRepository, never()).save(any());
    }

    @Test
    void recordEarnedForOrder_calledTwiceForTheSameOrder_duplicatesTheEarnedEntry() {
        // Versão sequencial e barata de CashbackLedgerConcurrencyIT (sem threads, determinística).
        // A proteção real de recordEarnedForOrder tem duas camadas: o lock em memória por
        // orderId (só vale dentro desta instância) e a checagem existsEarnedForOrder logo dentro
        // dele — que só barra a segunda chamada se o repositório já enxergar a gravação da
        // primeira (é o que recordEarnedForOrder_isIdempotentWhenAnEarnedEntryAlreadyExistsForTheOrder
        // já cobre, estipulando existsEarnedForOrder=true). Aqui, de propósito, NÃO estipulamos
        // existsEarnedForOrder: o mock não é um banco, não fica "true" sozinho depois do primeiro
        // save(), então a segunda chamada passa pelo mesmo caminho da primeira. Isso documenta a
        // lacuna que motivou a defesa em profundidade de
        // V80__cashback_entry_earned_idempotent.sql (índice único parcial em hml/prod): nada NESTE
        // método, sozinho, impede a duplicação além dessa consulta refletir a escrita anterior —
        // se ela não refletir (leitura stale, outra instância, ou aqui, uma consulta que não foi
        // configurada para "lembrar"), o ganho é lançado de novo.
        Order order = orderWithCustomer(42L);
        when(customerRepository.findById(42L)).thenReturn(Optional.of(officialCustomer()));
        when(systemConfigPort.getInt("cashback.carencia.dias", 7)).thenReturn(7);
        when(systemConfigPort.getInt("cashback.expiracao.dias", 180)).thenReturn(180);

        cashbackService.recordEarnedForOrder(order);
        cashbackService.recordEarnedForOrder(order);

        // orderWithCustomer() tem 1 item com taxa estampada -> 1 save por chamada; duas chamadas
        // para o MESMO pedido resultam em 2 saves, provando a duplicação do ganho.
        verify(cashbackEntryRepository, times(2)).save(any());
    }

    // ── Saldo e extrato ──────────────────────────────────────────────────────────────────────

    @Test
    void getCustomerBalance_throwsWhenCustomerDoesNotExist() {
        when(customerRepository.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> cashbackService.getCustomerBalance(1L))
                .isInstanceOf(CustomerNotFoundException.class);
    }

    @Test
    void getCustomerBalance_aggregatesAvailablePendingAndExpiringSoon() {
        when(customerRepository.findById(1L)).thenReturn(Optional.of(officialCustomer()));
        when(cashbackEntryRepository.sumAvailableByCustomerId(eq(1L), any())).thenReturn(new BigDecimal("30.00"));
        when(cashbackEntryRepository.sumPendingByCustomerId(eq(1L), any())).thenReturn(new BigDecimal("5.00"));
        when(cashbackEntryRepository.sumExpiringSoonByCustomerId(eq(1L), any(), any())).thenReturn(new BigDecimal("2.00"));

        var balance = cashbackService.getCustomerBalance(1L);

        assertThat(balance.available()).isEqualByComparingTo("30.00");
        assertThat(balance.pending()).isEqualByComparingTo("5.00");
        assertThat(balance.expiringSoon()).isEqualByComparingTo("2.00");
    }

    // ── Reversão por reembolso (PDV-F007) ───────────────────────────────────────────────────

    @Test
    void reverseEarningsForOrder_writesReversedEntryForEachEarnedEntryOfTheOrder() {
        Order order = orderWithCustomer(42L);
        CashbackEntry earnedA = CashbackEntry.of(5L, 42L, order.id(), 3L, CashbackEntryType.EARNED,
                new BigDecimal("10.00"), Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-07-01T00:00:00Z"), null, Instant.parse("2026-01-01T00:00:00Z"));
        CashbackEntry earnedB = CashbackEntry.of(6L, 42L, order.id(), 4L, CashbackEntryType.EARNED,
                new BigDecimal("3.00"), Instant.parse("2026-01-01T00:00:00Z"),
                Instant.parse("2026-07-01T00:00:00Z"), null, Instant.parse("2026-01-01T00:00:00Z"));
        when(cashbackEntryRepository.findEarnedByOrderId(order.id())).thenReturn(List.of(earnedA, earnedB));

        cashbackService.reverseEarningsForOrder(order);

        ArgumentCaptor<CashbackEntry> captor = ArgumentCaptor.forClass(CashbackEntry.class);
        verify(cashbackEntryRepository, times(2)).save(captor.capture());
        assertThat(captor.getAllValues())
                .allSatisfy(entry -> assertThat(entry.type()).isEqualTo(CashbackEntryType.REVERSED));
        assertThat(captor.getAllValues())
                .extracting(CashbackEntry::reversesEntryId, CashbackEntry::amount)
                .containsExactlyInAnyOrder(
                        tuple(5L, new BigDecimal("-10.00")),
                        tuple(6L, new BigDecimal("-3.00")));
    }

    @Test
    void reverseEarningsForOrder_isANoOpWhenTheOrderNeverEarnedCashback() {
        Order order = orderWithCustomer(42L);
        when(cashbackEntryRepository.findEarnedByOrderId(order.id())).thenReturn(List.of());

        cashbackService.reverseEarningsForOrder(order);

        verify(cashbackEntryRepository, never()).save(any());
    }

    // ── Expiração ────────────────────────────────────────────────────────────────────────────

    @Test
    void expireEntries_writesAnExpiredEntryPerPendingEarned() {
        CashbackEntry earned = CashbackEntry.of(5L, 1L, 2L, 3L, CashbackEntryType.EARNED, new BigDecimal("10.00"),
                Instant.parse("2026-01-01T00:00:00Z"), Instant.parse("2026-07-01T00:00:00Z"), null,
                Instant.parse("2026-01-01T00:00:00Z"));
        when(cashbackEntryRepository.findEarnedPendingExpiry(any(), eq(50))).thenReturn(List.of(earned));

        int expired = cashbackService.expireEntries(50);

        assertThat(expired).isEqualTo(1);
        ArgumentCaptor<CashbackEntry> captor = ArgumentCaptor.forClass(CashbackEntry.class);
        verify(cashbackEntryRepository).save(captor.capture());
        assertThat(captor.getValue().type()).isEqualTo(CashbackEntryType.EXPIRED);
        assertThat(captor.getValue().reversesEntryId()).isEqualTo(5L);
        assertThat(captor.getValue().amount()).isEqualByComparingTo("-10.00");
    }

    @Test
    void expireEntries_doesNothingWhenNoneArePending() {
        when(cashbackEntryRepository.findEarnedPendingExpiry(any(), eq(50))).thenReturn(List.of());

        assertThat(cashbackService.expireEntries(50)).isZero();
        verify(cashbackEntryRepository, never()).save(any());
    }

    // ── V206 — zerar o saldo do cliente excluído ─────────────────────────────────────────────

    @Test
    void forfeitAll_zeroesAvailableAndPendingByEntry_keepingTheLedger() {
        Instant past = Instant.parse("2026-01-01T00:00:00Z");
        Instant future = Instant.now().plus(java.time.Duration.ofDays(5));
        // Liberado e parcialmente resgatado (4 de 10 consumidos): expira só a sobra, 6.
        CashbackEntry disponivel = CashbackEntry.of(5L, 1L, 2L, 3L, CashbackEntryType.EARNED,
                new BigDecimal("10.00"), past, Instant.now().plus(java.time.Duration.ofDays(90)), null, past);
        // Em carência: reverte o valor cheio, mantendo a data de liberação.
        CashbackEntry carencia = CashbackEntry.of(6L, 1L, 4L, 7L, CashbackEntryType.EARNED,
                new BigDecimal("3.00"), future, future.plus(java.time.Duration.ofDays(90)), null, past);
        // Todo consumido: nada a zerar.
        CashbackEntry consumido = CashbackEntry.of(8L, 1L, 9L, 10L, CashbackEntryType.EARNED,
                new BigDecimal("2.00"), past, Instant.now().plus(java.time.Duration.ofDays(90)), null, past);
        when(cashbackEntryRepository.findEarnedNotReversedByCustomerId(1L))
                .thenReturn(List.of(disponivel, carencia, consumido));
        when(cashbackEntryRepository.sumConsumedByEarnedIds(List.of(5L, 6L, 8L)))
                .thenReturn(Map.of(5L, new BigDecimal("4.00"), 8L, new BigDecimal("2.00")));

        int written = cashbackService.forfeitAll(1L, CashbackEntry.REASON_CUSTOMER_DELETED);

        assertThat(written).isEqualTo(2);
        verify(cashbackEntryRepository).lockCustomer(1L);
        ArgumentCaptor<CashbackEntry> captor = ArgumentCaptor.forClass(CashbackEntry.class);
        verify(cashbackEntryRepository, times(2)).save(captor.capture());
        CashbackEntry expirado = captor.getAllValues().get(0);
        assertThat(expirado.type()).isEqualTo(CashbackEntryType.EXPIRED);
        assertThat(expirado.reversesEntryId()).isEqualTo(5L);
        assertThat(expirado.amount()).isEqualByComparingTo("-6.00");
        assertThat(expirado.reason()).isEqualTo("CUSTOMER_DELETED");
        CashbackEntry revertido = captor.getAllValues().get(1);
        assertThat(revertido.type()).isEqualTo(CashbackEntryType.REVERSED);
        assertThat(revertido.reversesEntryId()).isEqualTo(6L);
        assertThat(revertido.amount()).isEqualByComparingTo("-3.00");
        assertThat(revertido.availableAt()).isEqualTo(future);
        assertThat(revertido.reason()).isEqualTo("CUSTOMER_DELETED");
    }

    @Test
    void forfeitAll_withoutBalance_writesNothing() {
        when(cashbackEntryRepository.findEarnedNotReversedByCustomerId(1L)).thenReturn(List.of());

        assertThat(cashbackService.forfeitAll(1L, CashbackEntry.REASON_CUSTOMER_DELETED)).isZero();
        verify(cashbackEntryRepository, never()).save(any());
    }

    // ── Fixtures ─────────────────────────────────────────────────────────────────────────────

    // ── CRM-F010: cashback da parte marcada ─────────────────────────────────────────────────

    @Test
    void recordEarnedForOrder_creditsOnlyThePaidFractionWhenPartIsOnAccount() {
        Order order = orderWithCustomer(42L); // 100,00 com 10% → 10,00 de cashback
        when(customerRepository.findById(42L)).thenReturn(Optional.of(officialCustomer()));
        when(systemConfigPort.getInt("cashback.carencia.dias", 7)).thenReturn(7);
        when(systemConfigPort.getInt("cashback.expiracao.dias", 180)).thenReturn(180);
        when(orderPaymentRepository.findByOrderId(1L)).thenReturn(List.of(
                com.cernecommerce.core.domain.model.pagamento.OrderPayment.captured(1L,
                        com.cernecommerce.core.domain.model.pagamento.PaymentMethod.PIX, new BigDecimal("30.00"), null),
                com.cernecommerce.core.domain.model.pagamento.OrderPayment.onAccount(1L, new BigDecimal("70.00"),
                        java.time.LocalDate.of(2026, 10, 15))));

        cashbackService.recordEarnedForOrder(order);

        ArgumentCaptor<CashbackEntry> captor = ArgumentCaptor.forClass(CashbackEntry.class);
        verify(cashbackEntryRepository).save(captor.capture());
        assertThat(captor.getValue().amount()).isEqualByComparingTo("3.00");
    }

    @Test
    void recordEarnedForReceivablePayment_creditsTheSettledShareWithoutItem() {
        Order order = orderWithCustomer(42L);
        when(customerRepository.findById(42L)).thenReturn(Optional.of(officialCustomer()));
        when(systemConfigPort.getInt("cashback.carencia.dias", 7)).thenReturn(7);
        when(systemConfigPort.getInt("cashback.expiracao.dias", 180)).thenReturn(180);

        cashbackService.recordEarnedForReceivablePayment(order, new BigDecimal("35.00"));

        ArgumentCaptor<CashbackEntry> captor = ArgumentCaptor.forClass(CashbackEntry.class);
        verify(cashbackEntryRepository).save(captor.capture());
        assertThat(captor.getValue().amount()).isEqualByComparingTo("3.50");
        assertThat(captor.getValue().orderId()).isEqualTo(1L);
        assertThat(captor.getValue().orderItemId()).isNull();
    }

    @Test
    void recordEarnedForReceivablePayment_skipsCustomerWithoutCpf() {
        when(customerRepository.findById(42L)).thenReturn(Optional.of(lightCustomer()));

        cashbackService.recordEarnedForReceivablePayment(orderWithCustomer(42L), new BigDecimal("35.00"));

        verifyNoInteractions(cashbackEntryRepository);
    }

    private static Customer officialCustomer() {
        return Customer.of(42L, "Cliente Oficial", "11999999999", null, "12345678900", "balcao",
                Instant.now(), CustomerStage.NOVO_LEAD);
    }

    private static Customer lightCustomer() {
        return Customer.of(42L, "Cliente Leve", "11999999999", null, null, "balcao",
                Instant.now(), CustomerStage.NOVO_LEAD);
    }

    // ── PDV UX parte 4 — troca de cliente do pedido ─────────────────────────────────────────

    private static CashbackEntry activeEarning(Long id, Long customerId) {
        Instant paidAt = Instant.parse("2026-07-29T12:00:00Z");
        return CashbackEntry.of(id, customerId, 1L, 9L, CashbackEntryType.EARNED, new BigDecimal("10.00"),
                paidAt.plus(7, ChronoUnit.DAYS), paidAt.plus(187, ChronoUnit.DAYS), null, paidAt);
    }

    @Test
    void transferEarningsForOrder_estornaDoAnteriorECreditaNoNovo() {
        Order order = orderWithCustomer(42L);
        when(cashbackEntryRepository.findEarnedByOrderId(1L)).thenReturn(List.of(activeEarning(50L, 42L)));
        when(cashbackEntryRepository.sumConsumedByEarnedIds(List.of(50L))).thenReturn(Map.of());
        when(customerRepository.findById(77L)).thenReturn(Optional.of(officialCustomer()));
        when(systemConfigPort.getInt("cashback.carencia.dias", 7)).thenReturn(7);
        when(systemConfigPort.getInt("cashback.expiracao.dias", 180)).thenReturn(180);

        cashbackService.transferEarningsForOrder(order, 77L, List.of());

        ArgumentCaptor<CashbackEntry> captor = ArgumentCaptor.forClass(CashbackEntry.class);
        verify(cashbackEntryRepository, times(2)).save(captor.capture());
        CashbackEntry reversed = captor.getAllValues().get(0);
        CashbackEntry earned = captor.getAllValues().get(1);
        assertThat(reversed.type()).isEqualTo(CashbackEntryType.REVERSED);
        assertThat(reversed.customerId()).isEqualTo(42L);
        assertThat(earned.type()).isEqualTo(CashbackEntryType.EARNED);
        assertThat(earned.customerId()).isEqualTo(77L);
        assertThat(earned.amount()).isEqualByComparingTo("10.00");
        assertThat(earned.availableAt()).isEqualTo(order.paidAt().plus(7, ChronoUnit.DAYS));
    }

    @Test
    void transferEarningsForOrder_ganhoJaUsado_recusaSemAlterar() {
        Order order = orderWithCustomer(42L);
        when(cashbackEntryRepository.findEarnedByOrderId(1L)).thenReturn(List.of(activeEarning(50L, 42L)));
        when(cashbackEntryRepository.sumConsumedByEarnedIds(List.of(50L)))
                .thenReturn(Map.of(50L, new BigDecimal("3.00")));

        assertThatThrownBy(() -> cashbackService.transferEarningsForOrder(order, 77L, List.of()))
                .isInstanceOf(com.cernecommerce.core.domain.exception.cashback.CashbackAlreadyUsedException.class);
        verify(cashbackEntryRepository, never()).save(any());
    }

    @Test
    void transferEarningsForOrder_novoClienteSemCpf_soEstorna() {
        Order order = orderWithCustomer(42L);
        when(cashbackEntryRepository.findEarnedByOrderId(1L)).thenReturn(List.of(activeEarning(50L, 42L)));
        when(cashbackEntryRepository.sumConsumedByEarnedIds(List.of(50L))).thenReturn(Map.of());
        when(customerRepository.findById(77L)).thenReturn(Optional.of(lightCustomer()));

        cashbackService.transferEarningsForOrder(order, 77L, List.of());

        verify(cashbackEntryRepository, times(1)).save(argThat(e -> e.type() == CashbackEntryType.REVERSED));
    }

    @Test
    void transferEarningsForOrder_itemExcluido_naoCredita() {
        Order order = orderWithCustomer(null);
        when(cashbackEntryRepository.findEarnedByOrderId(1L)).thenReturn(List.of());
        when(customerRepository.findById(77L)).thenReturn(Optional.of(officialCustomer()));
        when(systemConfigPort.getInt("cashback.carencia.dias", 7)).thenReturn(7);
        when(systemConfigPort.getInt("cashback.expiracao.dias", 180)).thenReturn(180);

        cashbackService.transferEarningsForOrder(order, 77L, List.of(9L));

        verify(cashbackEntryRepository, never()).save(any());
    }

    private static Order orderWithCustomer(Long customerId) {
        OrderItem item = OrderItem.of(9L, "CARV-001", BigDecimal.ONE, new BigDecimal("100.00"),
                new BigDecimal("80.00"), BigDecimal.ZERO, new BigDecimal("10.0"));
        Instant paidAt = Instant.parse("2026-07-29T12:00:00Z");
        return Order.of(1L, "000000001", SalesChannel.BALCAO, OrderStatus.CONCLUIDO, customerId, 1L,
                "LOJA-01", List.of(item), new BigDecimal("100.00"), BigDecimal.ZERO, BigDecimal.ZERO,
                new BigDecimal("100.00"), null, null, paidAt, paidAt, paidAt, null, null, 0L);
    }

    // ── Pendência 8: revogar e liberar ──────────────────────────────────────────────────────

    private static com.cernecommerce.core.domain.model.cashback.CashbackEntry ganho(Long id, Long customerId) {
        return com.cernecommerce.core.domain.model.cashback.CashbackEntry.of(id, customerId, 77L, null,
                com.cernecommerce.core.domain.model.cashback.CashbackEntryType.EARNED, new java.math.BigDecimal("8.00"),
                java.time.Instant.now(), null, null, java.time.Instant.now());
    }

    @Test
    void revokeEntry_gravaEstornoApontandoParaOGanho() {
        org.mockito.Mockito.when(customerRepository.findById(1L)).thenReturn(java.util.Optional.of(
                com.cernecommerce.core.domain.model.crm.Customer.create("Ana", "11999990000", null, null, null)));
        org.mockito.Mockito.when(cashbackEntryRepository.findById(5L)).thenReturn(java.util.Optional.of(ganho(5L, 1L)));
        org.mockito.Mockito.when(cashbackEntryRepository.isReversed(5L)).thenReturn(false);
        org.mockito.Mockito.when(cashbackEntryRepository.save(org.mockito.ArgumentMatchers.any()))
                .thenAnswer(inv -> inv.getArgument(0));

        var estorno = cashbackService.revokeEntry(1L, 5L);

        org.assertj.core.api.Assertions.assertThat(estorno.type())
                .isEqualTo(com.cernecommerce.core.domain.model.cashback.CashbackEntryType.REVERSED);
        org.assertj.core.api.Assertions.assertThat(estorno.reversesEntryId()).isEqualTo(5L);
        org.assertj.core.api.Assertions.assertThat(estorno.amount()).isEqualByComparingTo("-8.00");
    }

    @Test
    void revokeEntry_deOutroCliente_e404() {
        org.mockito.Mockito.when(customerRepository.findById(1L)).thenReturn(java.util.Optional.of(
                com.cernecommerce.core.domain.model.crm.Customer.create("Ana", "11999990000", null, null, null)));
        org.mockito.Mockito.when(cashbackEntryRepository.findById(5L)).thenReturn(java.util.Optional.of(ganho(5L, 2L)));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> cashbackService.revokeEntry(1L, 5L))
                .isInstanceOf(com.cernecommerce.core.domain.exception.cashback.CashbackEntryNotFoundException.class);
    }

    @Test
    void revokeEntry_jaAnulado_e409() {
        org.mockito.Mockito.when(customerRepository.findById(1L)).thenReturn(java.util.Optional.of(
                com.cernecommerce.core.domain.model.crm.Customer.create("Ana", "11999990000", null, null, null)));
        org.mockito.Mockito.when(cashbackEntryRepository.findById(5L)).thenReturn(java.util.Optional.of(ganho(5L, 1L)));
        org.mockito.Mockito.when(cashbackEntryRepository.isReversed(5L)).thenReturn(true);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> cashbackService.revokeEntry(1L, 5L))
                .isInstanceOf(com.cernecommerce.core.domain.exception.cashback.CashbackEntryNotRevocableException.class);
        org.mockito.Mockito.verify(cashbackEntryRepository, org.mockito.Mockito.never())
                .save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void releasePending_liberaEDevolveSaldoNovo() {
        org.mockito.Mockito.when(customerRepository.findById(1L)).thenReturn(java.util.Optional.of(
                com.cernecommerce.core.domain.model.crm.Customer.create("Ana", "11999990000", null, null, null)));
        org.mockito.Mockito.when(cashbackEntryRepository.sumAvailableByCustomerId(org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.any())).thenReturn(new java.math.BigDecimal("20.00"));
        org.mockito.Mockito.when(cashbackEntryRepository.sumPendingByCustomerId(org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.any())).thenReturn(java.math.BigDecimal.ZERO);
        org.mockito.Mockito.when(cashbackEntryRepository.sumExpiringSoonByCustomerId(org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any())).thenReturn(java.math.BigDecimal.ZERO);

        var saldo = cashbackService.releasePending(1L);

        org.mockito.Mockito.verify(cashbackEntryRepository).releasePendingEarned(org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.any());
        org.assertj.core.api.Assertions.assertThat(saldo.available()).isEqualByComparingTo("20.00");
    }

    // ── Fatia C das fichas — revogação do pedido e próximo vencimento ───────────────────────

    private static com.cernecommerce.core.domain.model.cashback.CashbackEntry ganhoDoPedido(Long id, Long orderId,
            String valor) {
        return com.cernecommerce.core.domain.model.cashback.CashbackEntry.of(id, 1L, orderId, id + 100,
                com.cernecommerce.core.domain.model.cashback.CashbackEntryType.EARNED, new BigDecimal(valor),
                java.time.Instant.now(), null, null, java.time.Instant.now());
    }

    @Test
    void revokeOrder_revogaSoOsGanhosVivosDoPedido_comMotivo() {
        when(customerRepository.findById(1L)).thenReturn(java.util.Optional.of(
                com.cernecommerce.core.domain.model.crm.Customer.create("Ana", "11999990000", null, null, null)));
        when(cashbackEntryRepository.findEarnedNotReversedByCustomerId(1L)).thenReturn(List.of(
                ganhoDoPedido(1L, 77L, "0.75"), ganhoDoPedido(2L, 77L, "0.75"), ganhoDoPedido(3L, 78L, "5.00")));
        when(cashbackEntryRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));
        when(cashbackEntryRepository.sumAvailableByCustomerId(eq(1L), any())).thenReturn(new BigDecimal("5.00"));

        var resultado = cashbackService.revokeOrder(1L, 77L, "Venda cancelada");

        assertThat(resultado.total()).isEqualByComparingTo("1.50");
        assertThat(resultado.saldo()).isEqualByComparingTo("5.00");
        var gravados = org.mockito.ArgumentCaptor.forClass(
                com.cernecommerce.core.domain.model.cashback.CashbackEntry.class);
        verify(cashbackEntryRepository, times(2)).save(gravados.capture());
        assertThat(gravados.getAllValues()).extracting(
                        com.cernecommerce.core.domain.model.cashback.CashbackEntry::reversesEntryId,
                        com.cernecommerce.core.domain.model.cashback.CashbackEntry::revokeReason)
                .containsExactly(tuple(1L, "Venda cancelada"), tuple(2L, "Venda cancelada"));
        verify(cashbackEntryRepository).lockCustomer(1L);
    }

    @Test
    void revokeOrder_semGanhoVivo_e409_semGravarNada() {
        when(customerRepository.findById(1L)).thenReturn(java.util.Optional.of(
                com.cernecommerce.core.domain.model.crm.Customer.create("Ana", "11999990000", null, null, null)));
        when(cashbackEntryRepository.findEarnedNotReversedByCustomerId(1L))
                .thenReturn(List.of(ganhoDoPedido(3L, 78L, "5.00")));

        assertThatThrownBy(() -> cashbackService.revokeOrder(1L, 77L, "Venda cancelada"))
                .isInstanceOf(com.cernecommerce.core.domain.exception.cashback.CashbackEntryNotRevocableException.class);
        verify(cashbackEntryRepository, never()).save(any());
    }

    @Test
    void revokeEntry_comMotivo_guardaNoEstorno() {
        when(customerRepository.findById(1L)).thenReturn(java.util.Optional.of(
                com.cernecommerce.core.domain.model.crm.Customer.create("Ana", "11999990000", null, null, null)));
        when(cashbackEntryRepository.findById(5L)).thenReturn(java.util.Optional.of(ganho(5L, 1L)));
        when(cashbackEntryRepository.isReversed(5L)).thenReturn(false);
        when(cashbackEntryRepository.save(any())).thenAnswer(inv -> inv.getArgument(0));

        var estorno = cashbackService.revokeEntry(1L, 5L, "Lançado errado");

        assertThat(estorno.revokeReason()).isEqualTo("Lançado errado");
        assertThat(estorno.reason()).isNull();
    }

    @Test
    void getCustomerBalance_proximoVencimento_somaASobraDoMesmoDia() {
        java.time.Instant agora = java.time.Instant.now();
        java.time.Instant cedo = agora.plus(java.time.Duration.ofDays(3));
        java.time.Instant tarde = agora.plus(java.time.Duration.ofDays(40));
        when(customerRepository.findById(1L)).thenReturn(java.util.Optional.of(
                com.cernecommerce.core.domain.model.crm.Customer.create("Ana", "11999990000", null, null, null)));
        when(cashbackEntryRepository.sumAvailableByCustomerId(eq(1L), any())).thenReturn(new BigDecimal("9.00"));
        when(cashbackEntryRepository.sumPendingByCustomerId(eq(1L), any())).thenReturn(BigDecimal.ZERO);
        when(cashbackEntryRepository.sumExpiringSoonByCustomerId(eq(1L), any(), any())).thenReturn(BigDecimal.ZERO);
        java.time.Instant criado = agora.minus(java.time.Duration.ofDays(10));
        when(cashbackEntryRepository.findRedeemableEarned(eq(1L), any())).thenReturn(List.of(
                new com.cernecommerce.core.domain.model.cashback.RedeemableEarning(
                        com.cernecommerce.core.domain.model.cashback.CashbackEntry.earned(1L, 7L, 1L,
                                new BigDecimal("2.00"), criado, criado, tarde), new BigDecimal("2.00")),
                new com.cernecommerce.core.domain.model.cashback.RedeemableEarning(
                        com.cernecommerce.core.domain.model.cashback.CashbackEntry.earned(1L, 8L, 2L,
                                new BigDecimal("4.00"), criado, criado, cedo), new BigDecimal("3.00")),
                new com.cernecommerce.core.domain.model.cashback.RedeemableEarning(
                        com.cernecommerce.core.domain.model.cashback.CashbackEntry.earned(1L, 9L, 3L,
                                new BigDecimal("4.00"), criado, criado, cedo.plusSeconds(1)),
                        new BigDecimal("4.00"))));

        var saldo = cashbackService.getCustomerBalance(1L);

        assertThat(saldo.nextExpiryAt()).isEqualTo(cedo);
        // Os dois que vencem em "cedo" caem no mesmo dia da loja, salvo se cedo for 23:59:59 de lá.
        java.time.ZoneId loja = java.time.ZoneId.of("America/Sao_Paulo");
        boolean mesmoDia = cedo.atZone(loja).toLocalDate().equals(cedo.plusSeconds(1).atZone(loja).toLocalDate());
        assertThat(saldo.nextExpiryAmount()).isEqualByComparingTo(mesmoDia ? "7.00" : "3.00");
    }

    @Test
    void getCustomerBalance_semGanhoVivo_proximoVencimentoNulo() {
        when(customerRepository.findById(1L)).thenReturn(java.util.Optional.of(
                com.cernecommerce.core.domain.model.crm.Customer.create("Ana", "11999990000", null, null, null)));
        when(cashbackEntryRepository.findRedeemableEarned(eq(1L), any())).thenReturn(List.of());

        var saldo = cashbackService.getCustomerBalance(1L);

        assertThat(saldo.nextExpiryAt()).isNull();
        assertThat(saldo.nextExpiryAmount()).isNull();
    }
}
