package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.pdv.SessionModalityDuploException;
import com.cernecommerce.core.domain.exception.pdv.CustomerPackageInvalidException;
import com.cernecommerce.core.domain.model.pdv.PurchasedEssenceItem;
import com.cernecommerce.core.domain.exception.pdv.SessionPromoExcludedException;
import com.cernecommerce.core.domain.exception.pdv.SessionPromoRequiresOpenPackageException;
import com.cernecommerce.core.domain.exception.pdv.SessionPackagesRequiredException;
import com.cernecommerce.core.domain.exception.pdv.SessionFlavorNotInPackagesException;
import com.cernecommerce.core.domain.exception.pdv.SessionEssenceNotAllowedException;
import com.cernecommerce.core.domain.exception.pdv.SessionCollectedException;
import com.cernecommerce.core.domain.exception.pdv.SessionAddonNotAfterDeliveryException;
import com.cernecommerce.core.domain.exception.pdv.SessionPackagePaidException;
import com.cernecommerce.core.domain.exception.pdv.SessionLinkedLineException;
import com.cernecommerce.core.domain.model.pdv.SessionModality;
import com.cernecommerce.core.domain.model.estoque.PromotionChannel;
import com.cernecommerce.core.domain.model.estoque.QuantityPromotionEngine;
import com.cernecommerce.core.ports.in.PdvUseCase;
import com.cernecommerce.core.ports.in.QuantityPromotionUseCase;
import com.cernecommerce.core.ports.in.ComandaUseCase.DuploUndone;
import com.cernecommerce.core.ports.in.ComandaUseCase.PorHora;
import com.cernecommerce.core.ports.in.ComandaUseCase.PorMesa;
import com.cernecommerce.core.ports.in.ComandaUseCase.PorAtendente;
import com.cernecommerce.core.ports.in.ComandaUseCase.SessoesNarguile;
import com.cernecommerce.core.ports.in.ComandaUseCase.CompraNaLoja;
import com.cernecommerce.core.domain.model.pdv.SessionTimeline;
import com.cernecommerce.core.domain.model.pdv.AnalyticsGroup;
import com.cernecommerce.core.domain.model.pdv.MinutesAverage;
import com.cernecommerce.core.ports.in.ComandaUseCase.ComandaAnalytics;
import com.cernecommerce.core.ports.in.ComandaUseCase.ComandaHistoryEntry;
import java.util.TreeMap;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Comparator;
import java.time.Duration;
import com.cernecommerce.core.domain.model.pedido.OrderStatus;
import com.cernecommerce.core.domain.exception.pedido.InvalidReportPeriodException;
import com.cernecommerce.core.domain.exception.pedido.OrderNotFoundException;
import com.cernecommerce.core.domain.model.pdv.ComandaHistoryFilter;
import com.cernecommerce.core.domain.model.pdv.ClosedComanda;
import com.cernecommerce.core.domain.exception.pdv.LegacySessionDisabledException;
import com.cernecommerce.core.domain.exception.pdv.NotASessionLineException;
import com.cernecommerce.core.domain.exception.pdv.NoPayLaterSessionException;
import com.cernecommerce.core.domain.exception.pdv.SessionNotAwaitingPaymentException;
import com.cernecommerce.core.domain.exception.pdv.SessionNotEditableException;
import com.cernecommerce.core.domain.exception.pdv.SessionPaidPriceChangeException;
import com.cernecommerce.core.domain.exception.pdv.SameFlavorMixException;
import com.cernecommerce.core.domain.exception.pdv.SessionTierRequiredException;
import com.cernecommerce.core.domain.exception.pdv.ItemNotRoshExtraException;
import com.cernecommerce.core.domain.exception.pdv.RoshFlavorNotPendingException;
import com.cernecommerce.core.domain.exception.pdv.RoshFlavorPendingException;
import com.cernecommerce.core.domain.exception.pdv.CatalogItemNotAllowedOnTableException;
import com.cernecommerce.core.domain.exception.pdv.ComandaHasOpenItemsException;
import com.cernecommerce.core.domain.exception.pdv.InvalidSessionTransitionException;
import com.cernecommerce.core.domain.exception.pdv.SessionNotCollectedException;
import com.cernecommerce.core.domain.model.pdv.SessionAddon;
import com.cernecommerce.core.domain.model.pdv.SessionProgress;
import com.cernecommerce.core.domain.model.pdv.Charcoal;
import com.cernecommerce.core.domain.model.pdv.SessionSetup;
import com.cernecommerce.core.domain.model.pdv.SessionStatus;
import com.cernecommerce.core.domain.model.pdv.SessionAssetType;
import com.cernecommerce.core.domain.model.pdv.SessionSettings;
import com.cernecommerce.core.domain.model.pdv.SessionTier;
import com.cernecommerce.core.domain.exception.pdv.ComandaEmptyException;
import com.cernecommerce.core.domain.exception.pdv.ComandaItemNotFoundException;
import com.cernecommerce.core.domain.exception.pdv.ComandaNotFoundException;
import com.cernecommerce.core.domain.exception.pdv.ComandaMergeNotAllowedException;
import com.cernecommerce.core.domain.exception.pdv.ComandaTransferNotAllowedException;
import com.cernecommerce.core.domain.exception.pdv.CashRegisterSessionNotOwnedException;
import com.cernecommerce.core.domain.exception.pdv.ComandaPartiallyClosedException;
import com.cernecommerce.core.domain.exception.pdv.ComandaNotOpenException;
import com.cernecommerce.core.domain.exception.pdv.ComandaOnlyCourtesyException;
import com.cernecommerce.core.domain.exception.pdv.DiscountExceedsBillException;
import com.cernecommerce.core.domain.exception.pedido.BenefitConflictException;
import com.cernecommerce.core.domain.exception.pedido.DiscountLimitExceededException;
import com.cernecommerce.core.domain.exception.pdv.KitItemRemovalNotAllowedException;
import com.cernecommerce.core.domain.exception.pdv.LinkedItemIsChargedException;
import com.cernecommerce.core.domain.exception.pdv.LinkedSessionStillActiveException;
import com.cernecommerce.core.domain.exception.pdv.SessionWithdrawalReasonRequiredException;
import com.cernecommerce.core.domain.exception.pdv.ItemNotOpenInComandaException;
import com.cernecommerce.core.domain.exception.pdv.LinkedItemMustCloseTogetherException;
import com.cernecommerce.core.domain.exception.pdv.LinkedItemRequiredException;
import com.cernecommerce.core.domain.exception.pdv.NotASessionProductException;
import com.cernecommerce.core.domain.exception.pdv.EssenceMustBeFlavorException;
import com.cernecommerce.core.domain.exception.pdv.NotAnOpenRoshException;
import com.cernecommerce.core.domain.exception.pdv.NotAvailableForTableException;
import com.cernecommerce.core.domain.exception.pdv.NotesTooLongException;
import com.cernecommerce.core.domain.exception.pdv.SessionEssenceRequiredException;
import com.cernecommerce.core.domain.exception.pdv.SessionEssenceSkuRequiredException;
import com.cernecommerce.core.domain.exception.pdv.SessionNotPaidException;
import com.cernecommerce.core.domain.exception.pdv.SessionAlreadyDuploException;
import com.cernecommerce.core.domain.exception.pdv.SessionNotDuploException;
import com.cernecommerce.core.domain.exception.pdv.RoshAlreadyChargedException;
import com.cernecommerce.core.domain.exception.pdv.RoshAlreadyStartedException;
import com.cernecommerce.core.domain.exception.pdv.SessionNotPaidForCollectException;
import com.cernecommerce.core.domain.exception.pdv.MenuSessionNotAllowedOnItemsException;
import com.cernecommerce.core.domain.exception.pdv.OpenRoshNotPricedException;
import com.cernecommerce.core.domain.exception.pdv.SurchargeInvalidException;
import com.cernecommerce.core.domain.exception.pdv.SurchargeNotApplicableException;
import com.cernecommerce.core.domain.exception.pdv.SurchargeOnCourtesyException;
import com.cernecommerce.core.domain.model.Money;
import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.cashback.CashbackRate;
import com.cernecommerce.core.domain.model.estoque.KitChannel;
import com.cernecommerce.core.domain.model.estoque.StockMovementOrigin;
import com.cernecommerce.core.domain.model.estoque.StockMovementOriginContext;
import com.cernecommerce.core.domain.model.estoque.KitQuote;
import com.cernecommerce.core.domain.model.estoque.KitSelection;
import com.cernecommerce.core.domain.model.estoque.MovementType;
import com.cernecommerce.core.domain.model.estoque.OpenPackage;
import com.cernecommerce.core.domain.model.pagamento.OrderPayment;
import com.cernecommerce.core.domain.model.pdv.CashRegisterSession;
import com.cernecommerce.core.domain.model.pdv.Comanda;
import com.cernecommerce.core.domain.model.pdv.ComandaItem;
import com.cernecommerce.core.domain.model.pdv.ComandaStatus;
import com.cernecommerce.core.domain.model.pedido.ConsumptionMode;
import com.cernecommerce.core.domain.model.pedido.DiscountProration;
import com.cernecommerce.core.domain.model.pedido.Order;
import com.cernecommerce.core.domain.model.notification.NotificationType;
import com.cernecommerce.core.domain.model.pedido.OrderItem;
import com.cernecommerce.core.domain.model.recebivel.OnAccountChannel;
import com.cernecommerce.core.ports.in.CashbackUseCase;
import com.cernecommerce.core.ports.in.ComandaUseCase;
import com.cernecommerce.core.ports.in.PdvUseCase.SaleItemCommand;
import com.cernecommerce.core.ports.in.EstoqueUseCase;
import com.cernecommerce.core.ports.in.KitBuilderUseCase;
import com.cernecommerce.core.ports.in.NotificationUseCase;
import com.cernecommerce.core.ports.in.PdvUseCase.PaymentCommand;
import com.cernecommerce.core.ports.out.pagamento.OrderPaymentRepository;
import com.cernecommerce.core.ports.out.pdv.ComandaRepository;
import com.cernecommerce.core.ports.out.pedido.OrderRepository;
import com.cernecommerce.core.ports.out.user.UserRepository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Comanda de mesa (PDV-F009): pedidos incrementais de uma sessão de caixa aberta por horas — o
 * caso do lounge de narguilé. Endpoints novos, sem tocar em {@code PdvService.registerSale}.
 *
 * <h2>Baixa de estoque imediata, não atômica ao longo da vida da comanda</h2>
 * <p>Cada {@link #addItem} debita o estoque na hora, no mesmo instante em que o item é lançado —
 * reflete o evento físico real (a essência foi preparada e servida). Diferente de
 * {@code registerSale}, que debita tudo numa única transação no fechamento, aqui cada chamada é
 * seu próprio commit: não dá para segurar uma transação de banco aberta pelas horas em que uma
 * comanda fica em uso. A contrapartida é que itens já lançados <b>não</b> fazem rollback se um
 * lançamento posterior falhar — {@link #cancelComanda} cobre o abandono explícito, devolvendo cada
 * item ao estoque, mas não há varredura automática para comanda esquecida aberta sem cancelamento.
 * Limitação conhecida, documentada no README do módulo.</p>
 *
 * <h2>Caixa por atendente, mesas compartilhadas (PDV-F010)</h2>
 * <p><b>Abrir</b> uma comanda exige a própria sessão — a mesa nasce na gaveta de quem a abriu, e é
 * esse depósito que vai baixar estoque. <b>Operar</b> uma mesa já aberta (lançar, fechar, cancelar)
 * não exige posse: o atendente que assume o posto do colega precisa enxergar e tocar as mesas do
 * salão. O controle de acesso ali é a permissão {@code PDV_COMANDA_MANAGE}, não a posse da gaveta.</p>
 *
 * <p>Não é regressão do isolamento de PDV-C004: aquele resolveu a <i>venda de balcão</i>, onde
 * vender no caixa alheio criava diferença sem dono, e {@code registerSale} e os movimentos de caixa
 * continuam exigindo posse. O consumo da mesa é do salão, não do operador.</p>
 *
 * <p>A contrapartida é <b>onde o dinheiro entra</b>: o pedido nasce na sessão de <b>quem fecha</b>
 * (via {@code getCurrentSession}), não na que abriu a comanda. É a leitura que bate com a
 * conferência física — a cédula está na gaveta de quem recebeu — e é o que impede o pedido de cair
 * numa sessão que o colega já encerrou.</p>
 *
 * <h2>Mesa compartilhada exige trava na leitura (PDV-C008)</h2>
 * <p>Abrir a mesa para qualquer atendente teve um preço que só aparece sob concorrência: lançar,
 * fechar e cancelar <b>decidem sobre o estado que leram</b> — {@code requireOpen} é a decisão — e
 * duas dessas decisões tomadas em paralelo sobre a mesma comanda se contradizem. B fecha e gera o
 * pedido; a leitura de A continua dizendo ABERTA, e o item de A entra numa mesa cujo pedido já foi
 * pago. O estoque saiu no commit do {@code addItem}, e ninguém é cobrado por ele.</p>
 *
 * <p>Por isso os três caminhos passam por {@code getComandaForUpdate}, e só a consulta de tela
 * continua lendo sem trava. <b>Um {@code @Version} não resolveria:</b> a versão otimista só colide
 * quando o UPDATE é emitido, e o Hibernate compara o agregado com o snapshot que ele mesmo
 * carregou — regravar estado velho por cima não conta como alteração, nenhum UPDATE sai, nenhuma
 * colisão aparece. A corrida é sobre a leitura, e é lá que a trava tem que estar.</p>
 *
 * <h2>Reaproveita {@code PdvService}, não duplica</h2>
 * <p>Posse de sessão e validação de pagamento/troco são as mesmas regras da venda de balcão — a de
 * troco em pagamento dividido, em particular, já foi endurecida uma vez (mais estrita que o
 * desenho original do plano). Duplicá-la aqui arriscaria as duas cópias divergirem em silêncio, o
 * tipo de bug que as tabelas de Regras de Negócio deste projeto existem para prevenir. Por isso
 * este service recebe o bean <b>concreto</b> {@code PdvService} (não a interface {@code PdvUseCase},
 * que esconderia os métodos package-private) e chama {@code requireOwnOpenSession}/
 * {@code validatePaymentsAndComputeChange} diretamente — primeira dependência service-para-service
 * do projeto, deliberada.</p>
 */
public class ComandaService implements ComandaUseCase {

    private final ComandaRepository comandaRepository;
    private final EstoqueUseCase estoqueUseCase;
    private final OrderRepository orderRepository;
    private final OrderPaymentRepository orderPaymentRepository;
    private final CashbackUseCase cashbackUseCase;
    private final PdvService pdvService;

    /** Quem pode agir sobre uma mesa é quem recebe o aviso de que existe uma esquecida. */
    private static final String COMANDA_MANAGE_PERMISSION = "PDV_COMANDA_MANAGE";

    /** PDV-F013 — destinatários do alerta de mesa esquecida e o canal por onde ele sai. */
    private final NotificationUseCase notificationUseCase;
    private final UserRepository userRepository;

    /**
     * PDV-F015 — percentual da taxa de serviço, no molde de {@code pdv.sale.max-discount-percent}.
     * Configuração e não constante porque 10% é o costume do salão, não uma lei.
     */
    private final BigDecimal serviceFeePercent;

    /** PDV-F019 — validação e cotação do kit montável. Nulo só nos testes que não o exercitam. */
    private final KitBuilderUseCase kitBuilderUseCase;

    /** PDV-F021 — cardápio de sessão. Nulo só nos testes que não o exercitam. */
    private final SessionMenuService sessionMenu;

    /**
     * PDV-F021 — a sessão baseada em produto (PDV-F010) foi substituída pelo cardápio. Em produção
     * vem de {@code pdv.sessao.legacy-enabled} (padrão {@code false}); os construtores antigos a
     * mantêm ligada para os testes da sessão por produto continuarem exercitando aquele caminho.
     */
    private final boolean legacySessionEnabled;

    /**
     * PDV-F024 — a mesa passou a ser só sessões do cardápio. Em produção vem de
     * {@code pdv.mesa.catalog-items-enabled} (padrão {@code false}); os construtores antigos a mantêm
     * ligada para os testes da comanda por produto continuarem exercitando aquele caminho.
     */
    private final boolean catalogItemsEnabled;

    /**
     * PDV-F049 — a sessão aceita essência só em texto, sem SKU do catálogo? Em produção vem de
     * {@code pdv.sessao.essencia-livre-permitida} (padrão {@code true} durante o rollout do catálogo
     * do Salão); desligada, o servidor garante a mesma regra que o PDV já segue.
     */
    private final boolean freeTextEssenceAllowed;

    /** Promoção por quantidade ("leve 4 por R$ 10"); ver {@link #recalculatePromotions}. */
    private QuantityPromotionUseCase quantityPromotions;

    /** PDV-F064 — o pacote de essência que o cliente trouxe. Nulo nos testes que não o exercitam. */
    private EssenciaClienteService essenciaCliente;

    /** Categoria usada para resolver a taxa de cashback da linha de sessão, que não tem produto. */
    static final String SESSION_CASHBACK_CATEGORY = "Sessão";

    public ComandaService(ComandaRepository comandaRepository, EstoqueUseCase estoqueUseCase,
            OrderRepository orderRepository, OrderPaymentRepository orderPaymentRepository,
            CashbackUseCase cashbackUseCase, PdvService pdvService,
            NotificationUseCase notificationUseCase, UserRepository userRepository,
            BigDecimal serviceFeePercent) {
        this(comandaRepository, estoqueUseCase, orderRepository, orderPaymentRepository, cashbackUseCase,
                pdvService, notificationUseCase, userRepository, serviceFeePercent, null);
    }

    public ComandaService(ComandaRepository comandaRepository, EstoqueUseCase estoqueUseCase,
            OrderRepository orderRepository, OrderPaymentRepository orderPaymentRepository,
            CashbackUseCase cashbackUseCase, PdvService pdvService,
            NotificationUseCase notificationUseCase, UserRepository userRepository,
            BigDecimal serviceFeePercent, KitBuilderUseCase kitBuilderUseCase) {
        this(comandaRepository, estoqueUseCase, orderRepository, orderPaymentRepository, cashbackUseCase,
                pdvService, notificationUseCase, userRepository, serviceFeePercent, kitBuilderUseCase, null, true);
    }

    public ComandaService(ComandaRepository comandaRepository, EstoqueUseCase estoqueUseCase,
            OrderRepository orderRepository, OrderPaymentRepository orderPaymentRepository,
            CashbackUseCase cashbackUseCase, PdvService pdvService,
            NotificationUseCase notificationUseCase, UserRepository userRepository,
            BigDecimal serviceFeePercent, KitBuilderUseCase kitBuilderUseCase,
            SessionMenuService sessionMenu, boolean legacySessionEnabled) {
        this(comandaRepository, estoqueUseCase, orderRepository, orderPaymentRepository, cashbackUseCase,
                pdvService, notificationUseCase, userRepository, serviceFeePercent, kitBuilderUseCase, sessionMenu,
                legacySessionEnabled, true);
    }

    public ComandaService(ComandaRepository comandaRepository, EstoqueUseCase estoqueUseCase,
            OrderRepository orderRepository, OrderPaymentRepository orderPaymentRepository,
            CashbackUseCase cashbackUseCase, PdvService pdvService,
            NotificationUseCase notificationUseCase, UserRepository userRepository,
            BigDecimal serviceFeePercent, KitBuilderUseCase kitBuilderUseCase,
            SessionMenuService sessionMenu, boolean legacySessionEnabled, boolean catalogItemsEnabled) {
        this(comandaRepository, estoqueUseCase, orderRepository, orderPaymentRepository, cashbackUseCase,
                pdvService, notificationUseCase, userRepository, serviceFeePercent, kitBuilderUseCase, sessionMenu,
                legacySessionEnabled, catalogItemsEnabled, true);
    }

    public ComandaService(ComandaRepository comandaRepository, EstoqueUseCase estoqueUseCase,
            OrderRepository orderRepository, OrderPaymentRepository orderPaymentRepository,
            CashbackUseCase cashbackUseCase, PdvService pdvService,
            NotificationUseCase notificationUseCase, UserRepository userRepository,
            BigDecimal serviceFeePercent, KitBuilderUseCase kitBuilderUseCase,
            SessionMenuService sessionMenu, boolean legacySessionEnabled, boolean catalogItemsEnabled,
            boolean freeTextEssenceAllowed) {
        this.freeTextEssenceAllowed = freeTextEssenceAllowed;
        this.catalogItemsEnabled = catalogItemsEnabled;
        this.kitBuilderUseCase = kitBuilderUseCase;
        this.sessionMenu = sessionMenu;
        this.legacySessionEnabled = legacySessionEnabled;
        this.comandaRepository = comandaRepository;
        this.estoqueUseCase = estoqueUseCase;
        this.orderRepository = orderRepository;
        this.orderPaymentRepository = orderPaymentRepository;
        this.cashbackUseCase = cashbackUseCase;
        this.pdvService = pdvService;
        this.notificationUseCase = notificationUseCase;
        this.userRepository = userRepository;
        this.serviceFeePercent = serviceFeePercent == null ? BigDecimal.ZERO : serviceFeePercent;
    }

    @Override
    public BigDecimal getServiceFeePercent() {
        return serviceFeePercent;
    }

    @Override
    @Transactional
    public Comanda openComanda(Long sessionId, String tableOrCustomerLabel, Long customerId, String username) {
        // Abrir continua exigindo a PRÓPRIA sessão: a mesa nasce na gaveta de quem a abriu, e é
        // esse depósito que vai baixar estoque. O compartilhamento de PDV-F010 é sobre OPERAR mesa
        // já aberta (lançar/fechar/cancelar), não sobre criar uma no caixa alheio.
        CashRegisterSession session = pdvService.requireOwnOpenSession(sessionId, username);
        return comandaRepository.save(
                Comanda.open(sessionId, session.warehouseCode(), tableOrCustomerLabel, customerId, username));
    }

    /**
     * PDV-C038 — ver {@link ComandaUseCase#requireCanOpenComanda}. Sem {@code readOnly}: a conferência
     * trava a sessão em modo compartilhado (PDV-C035), e o Postgres recusa {@code FOR SHARE} em
     * transação somente leitura.
     */
    @Override
    @Transactional
    public void requireCanOpenComanda(Long sessionId, String username) {
        pdvService.requireOwnOpenSession(sessionId, username);
    }

    @Override
    @Transactional
    public Comanda addItem(Long comandaId, String sku, BigDecimal quantity, ConsumptionMode mode,
            boolean courtesy, Long linkedItemId, String notes, BigDecimal surchargeAmount, String username) {
        // Acréscimo é dinheiro: 2 casas antes de somar ao preço (ver Money#of).
        surchargeAmount = Money.of(surchargeAmount);
        // PDV-C008: leitura TRAVADA. Toda decisão abaixo — inclusive o requireOpen — é tomada
        // sobre este estado, e sem a trava o atendente A decidiria sobre uma mesa que B já fechou.
        Comanda comanda = getComandaForUpdate(comandaId);
        // PDV-F010: mesa é do salão, não do operador — ver PdvService.requireOpenSession.
        pdvService.requireOpenSession(comanda.sessionId());
        requireOpen(comanda);
        requireCatalogItemsAllowed(comanda);

        ConsumptionMode resolvedMode = mode == null ? ConsumptionMode.NORMAL : mode;
        // TROCA é cortesia por definição: não depende do cliente HTTP ter marcado o campo.
        boolean resolvedCourtesy = courtesy || resolvedMode.impliesCourtesy();

        // PDV-F021 — a linha do cardápio não tem produto: entra só por addSession/addRoshExtra.
        // PDV-F061 — idem o adicional pós-entrega: entra só por …/sessoes/{itemId}/adicionais.
        if (resolvedMode.isMenuSession() || resolvedMode == ConsumptionMode.ADICIONAL_SESSAO) {
            throw new MenuSessionNotAllowedOnItemsException(resolvedMode.name());
        }

        EstoqueUseCase.CatalogSaleInfo saleInfo = estoqueUseCase.resolveSaleInfo(sku);
        // PDV-F021 — sessão por produto substituída pelo cardápio: nem os modos da sessão antiga
        // nem um produto de sessão entram mais por aqui (a não ser com o legado religado).
        if (!legacySessionEnabled && (resolvedMode.isSessionMode() || saleInfo.sessionProduct())) {
            throw new LegacySessionDisabledException(sku);
        }
        // Todas as validações ANTES de qualquer escrita de estoque — mesma ordem de
        // PdvService.registerSale, e a razão é a mesma: aqui cada lançamento é seu próprio commit,
        // então um débito seguido de recusa deixaria saldo baixado sem linha na comanda.
        if (!saleInfo.availableForTable()) {
            throw new NotAvailableForTableException(sku);
        }
        if (resolvedMode.isSessionMode() && !saleInfo.sessionProduct()) {
            throw new NotASessionProductException(sku, resolvedMode.name());
        }
        // PDV-C020 — kit não pode ser sessão. Ele não tem saldo próprio: explode em componentes na
        // baixa (EST-F015), e não há como um kit ser "a lata" que o contador de EST-F027 controla.
        // O QA de 06/09/2026 achou kits oferecidos como sabor no dialog de sessão, a R$ 95 —
        // desencontro de dados que o filtro do cliente não pegava porque não olhava o tipo. O
        // frontend corrigiu o filtro; esta é a guarda que impede a combinação chegar ao estoque.
        if (resolvedMode.isSessionMode() && saleInfo.kit()) {
            throw new NotASessionProductException(sku, resolvedMode.name());
        }
        validateNotes(notes);
        validateSurcharge(surchargeAmount, resolvedMode, resolvedCourtesy);
        Long resolvedLink = resolveLinkedItem(comanda, resolvedMode, linkedItemId);

        // PDV-F011 — uma linha com nota ou acréscimo nunca é "item comum": fromCatalog resolveria
        // o preço pelo SKU e não teria onde guardar os dois campos.
        boolean plainCatalogLine = resolvedMode == ConsumptionMode.NORMAL && !resolvedCourtesy
                && notes == null && !hasSurcharge(surchargeAmount);
        ComandaItem item = plainCatalogLine
                ? ComandaItem.fromCatalog(sku, quantity, saleInfo.pricing(), saleInfo.productName())
                : ComandaItem.forSession(sku, quantity,
                        resolveUnitPrice(sku, resolvedMode, resolvedCourtesy, surchargeAmount, saleInfo),
                        saleInfo.pricing(), saleInfo.productName(), resolvedMode, resolvedCourtesy,
                        resolvedLink, notes, surchargeAmount);
        // V198 — carimbada no lançamento, como o preço: o fechamento tira a linha da base dos benefícios.
        item = item.withBenefitsExcluded(saleInfo.benefitsExcluded());

        // Debita agora, não no fechamento — ver a nota de classe sobre não-atomicidade. Cortesia
        // baixa estoque igual: o cliente não paga, mas a essência saiu.
        //
        // EST-F027 — dois caminhos, e a escolha é do PRODUTO, não do modo. Essência marcada como
        // produto de sessão com sessionsPerUnit declarado consome USO de uma lata aberta; a lata
        // inteira só sai do saldo quando é aberta. Antes disto, toda sessão baixava uma lata: com
        // sessionsPerUnit = 5, o estoque sumia cinco vezes mais rápido que a realidade.
        //
        // O critério é o produto porque NORMAL também é sessão quando o SKU é a essência — foi
        // exatamente o caso medido no QA (50 → 49 numa sessão simples). Produto sem
        // sessionsPerUnit segue baixando unidade, o que torna a adoção uma escolha por item de
        // catálogo em vez de uma virada de chave para a casa inteira.
        try (var origem = StockMovementOriginContext.open(StockMovementOrigin.comanda(comandaId))) {
            if (saleInfo.consumesOpenPackage()) {
                OpenPackage lata = estoqueUseCase.consumeSession(sku, comanda.warehouseCode(), quantity, username);
                item = item.withPackageCounter(lata.uses(), lata.sessionsPerUnit());
            } else {
                estoqueUseCase.adjustStock(sku, comanda.warehouseCode(), MovementType.SAIDA, quantity,
                        "Comanda #" + comandaId, username);
            }
        }

        return comandaRepository.save(recalculatePromotions(comanda.withAddedItem(item)));
    }

    @Override
    @Transactional
    public Comanda addKit(Long comandaId, KitSelection selection, String username) {
        // Mesmas travas e checagens de addItem, na mesma ordem: tudo validado antes da primeira
        // baixa, porque aqui cada lançamento é seu próprio commit.
        Comanda comanda = getComandaForUpdate(comandaId);
        pdvService.requireOpenSession(comanda.sessionId());
        requireOpen(comanda);
        requireCatalogItemsAllowed(comanda);

        KitQuote quote = kitBuilderUseCase.quote(selection, KitChannel.PDV);
        String bundleId = UUID.randomUUID().toString();
        Comanda updated = comanda;
        for (KitQuote.Line line : quote.lines()) {
            EstoqueUseCase.CatalogSaleInfo saleInfo = estoqueUseCase.resolveSaleInfo(line.sku());
            // Sem availableForTable: esse filtro é da venda avulsa na mesa ("isto é servido
            // aqui?"), e o kit é oferta montada pelo admin, que já escolheu o que entra nele.
            ComandaItem item = ComandaItem.fromCatalog(line.sku(), BigDecimal.ONE, saleInfo.pricing(),
                            saleInfo.productName())
                    .withKit(bundleId, quote.template().id(), line.discountAmount())
                    .withBenefitsExcluded(saleInfo.benefitsExcluded());
            try (var origem = StockMovementOriginContext.open(StockMovementOrigin.comanda(comandaId))) {
                estoqueUseCase.adjustStock(line.sku(), comanda.warehouseCode(), MovementType.SAIDA, BigDecimal.ONE,
                        "Comanda #" + comandaId + " (kit " + quote.template().name() + ")", username);
            }
            updated = updated.withAddedItem(item);
        }
        return comandaRepository.save(recalculatePromotions(updated));
    }

    @Override
    @Transactional
    public Comanda removeKit(Long comandaId, String kitBundleId, String username) {
        Comanda comanda = getComandaForUpdate(comandaId);
        pdvService.requireOpenSession(comanda.sessionId());
        requireOpen(comanda);

        List<ComandaItem> linhas = comanda.openItems().stream()
                .filter(i -> kitBundleId != null && kitBundleId.equals(i.kitBundleId()))
                .toList();
        if (linhas.isEmpty()) {
            throw new ComandaItemNotFoundException(null, comandaId);
        }
        Comanda semKit = comanda;
        for (ComandaItem linha : linhas) {
            semKit = semKit.withRemovedItem(linha.id());
            undoStock(comandaId, linha, comanda.warehouseCode(), "Remoção de kit da comanda #" + comandaId, username);
        }
        return comandaRepository.save(recalculatePromotions(semKit));
    }

    /**
     * O preço de cada modo. É a regra que a feature inteira gira em torno.
     *
     * <p><b>A armadilha é o open rosh:</b> a linha chega com o SKU da <i>variação</i> do sabor
     * (ex.: {@code SESS-BLUE}, preço 35), mas o valor cobrado é o {@code openRoshPrice} do produto
     * <b>pai</b> (ex.: 60). Resolver o preço pelo SKU, como em todos os outros modos, cobraria 35.
     * O SKU está ali para saber qual essência sair do estoque, não para precificar.</p>
     */
    private BigDecimal resolveUnitPrice(String sku, ConsumptionMode mode, boolean courtesy,
            BigDecimal surchargeAmount, EstoqueUseCase.CatalogSaleInfo saleInfo) {
        if (courtesy) {
            return BigDecimal.ZERO;
        }
        if (mode == ConsumptionMode.OPEN_ROSH) {
            if (saleInfo.openRoshPrice() == null || saleInfo.openRoshPrice().signum() <= 0) {
                throw new OpenRoshNotPricedException(sku);
            }
            // PDV-F011 — o acréscimo soma sobre o openRoshPrice do PAI, nunca sobre o preço da
            // variação do sabor. É a mesma armadilha do open rosh, um nível acima: quem somasse
            // sobre a variante cobraria a base errada e o erro passaria despercebido, porque o
            // total continuaria "parecendo" maior.
            return hasSurcharge(surchargeAmount)
                    ? saleInfo.openRoshPrice().add(surchargeAmount)
                    : saleInfo.openRoshPrice();
        }
        // NORMAL e SABOR_EXTRA cobram o preço da variação do sabor, como qualquer item de catálogo.
        return saleInfo.pricing().effectivePrice();
    }

    private static boolean hasSurcharge(BigDecimal surchargeAmount) {
        return surchargeAmount != null && surchargeAmount.signum() > 0;
    }

    /**
     * PDV-F011 — recusar em vez de truncar. Truncado, o operador não fica sabendo que perdeu parte
     * do registro, e o registro é justamente onde mora qual pinça saiu com aquela mesa.
     */
    private void validateNotes(String notes) {
        if (notes != null && notes.length() > ComandaItem.NOTES_MAX_LENGTH) {
            throw new NotesTooLongException(notes.length(), ComandaItem.NOTES_MAX_LENGTH);
        }
    }

    /**
     * PDV-F011 — as três recusas do acréscimo, cada uma com código próprio para a tela explicar o
     * motivo certo.
     *
     * <p>A ordem importa: cortesia é checada <b>antes</b> do modo porque {@code TROCA} é as duas
     * coisas ao mesmo tempo (cortesia e não-{@code OPEN_ROSH}), e o que o operador precisa ouvir
     * ali é "esta linha o cliente não paga", não "modo errado".</p>
     */
    private void validateSurcharge(BigDecimal surchargeAmount, ConsumptionMode mode, boolean courtesy) {
        if (surchargeAmount == null) {
            return;
        }
        if (surchargeAmount.signum() < 0) {
            throw new SurchargeInvalidException(surchargeAmount);
        }
        if (surchargeAmount.signum() == 0) {
            // Zero é o mesmo que não mandar: não vale acionar recusa nem permissão por um no-op.
            return;
        }
        if (courtesy) {
            throw new SurchargeOnCourtesyException(surchargeAmount);
        }
        if (mode != ConsumptionMode.OPEN_ROSH) {
            throw new SurchargeNotApplicableException(mode.name());
        }
    }

    /**
     * A linha de origem tem que existir <b>nesta</b> comanda — não basta o id ser válido em algum
     * lugar do banco, ou uma troca poderia se pendurar no open rosh da mesa ao lado.
     */
    private Long resolveLinkedItem(Comanda comanda, ConsumptionMode mode, Long linkedItemId) {
        if (!mode.requiresLinkedItem()) {
            return null;
        }
        if (linkedItemId == null) {
            throw new LinkedItemRequiredException(mode.name(), null, comanda.id());
        }
        ComandaItem linked = comanda.items().stream()
                .filter(i -> linkedItemId.equals(i.id()))
                .findFirst()
                .orElseThrow(() -> new LinkedItemRequiredException(mode.name(), linkedItemId, comanda.id()));
        // Trocas ilimitadas são a contrapartida do valor fixo do consumo livre. Permitir troca
        // cortesia sobre uma sessão comum daria narguilé de graça.
        if (mode == ConsumptionMode.TROCA && linked.mode() != ConsumptionMode.OPEN_ROSH) {
            throw new NotAnOpenRoshException(linkedItemId, linked.mode().name());
        }
        return linkedItemId;
    }

    /**
     * PDV-F021 — lança uma sessão do cardápio: preço da faixa (+ upgrade de vaso grande), essência
     * em texto, utensílios alocados. Não toca estoque. Ver {@link ComandaUseCase#addSession}.
     */
    @Override
    @Transactional
    public Comanda addSession(Long comandaId, Long tierId, String essencia, boolean vasoGrande, String username) {
        return addSession(comandaId, AddSessionCommand.simple(tierId, essencia, vasoGrande), username);
    }

    /**
     * PDV-F024 — sessão com carvão, adicionais e, no rosh duplo, o 2º rosh já pago na mesma
     * transação. Antes o front fazia duas chamadas e, se a segunda falhasse, removia a sessão à mão.
     */
    @Override
    @Transactional
    public Comanda addSession(Long comandaId, AddSessionCommand command, String username) {
        return addSession(comandaId, command, false, username);
    }

    /**
     * @param tierFixed PDV-F050 — {@code command.tierId()} vale como está, sem derivar da essência:
     *        o "repetir" sem sabor novo copia a faixa da origem.
     */
    private Comanda addSession(Long comandaId, AddSessionCommand command, boolean tierFixed, String username) {
        return addSession(comandaId, command, tierFixed, false, username);
    }

    /**
     * @param packagesAlreadyBought PDV-F061 — repetição com as essências já compradas: a sessão é da
     *        modalidade nova, mas sem pacote novo (nem baixa) — o cliente já levou os da origem.
     */
    private Comanda addSession(Long comandaId, AddSessionCommand command, boolean tierFixed,
            boolean packagesAlreadyBought, String username) {
        Comanda comanda = getComandaForUpdate(comandaId);
        pdvService.requireOpenSession(comanda.sessionId());
        requireOpen(comanda);
        SessionMenuService menu = requireSessionMenu();
        // PDV-F027 — sem trava de sessão ativa: a mesa pode ter vários narguilés ao mesmo tempo. O
        // limite é o que a casa tem de utensílio, conferido logo abaixo.

        // PDV-F064 — o pacote do cliente vem antes de tudo, na ordem do contrato com o front.
        PurchasedEssenceItem pacoteCliente = command.modalidade() == SessionModality.ESSENCIA_CLIENTE
                ? requireCustomerPackage(comanda, command) : null;

        // PDV-F042 — a essência do catálogo é validada antes de qualquer gravação e de reservar
        // utensílio: SKU que não é sabor de sessão não chega a criar a linha. PDV-F051 — até 2 sabores.
        List<Map.Entry<String, EstoqueUseCase.CatalogSaleInfo>> sabores =
                resolveFlavors(command.essenciaSku(), command.essenciaSku2());
        // PDV-F061 — as modalidades novas: sem duplo, com essência do catálogo marcada para elas, e o
        // narguilé do cliente nunca é vaso grande.
        SessionModality modality = command.modalidade();
        requireModalityAllowed(modality, command.duplo(), sabores);
        boolean vasoGrande = command.vasoGrande() && modality.allowsVasoGrande();
        // PDV-F061 — os pacotes da loja: obrigatórios nas modalidades novas, cada um liberado para ela, e
        // os sabores da sessão saem deles. Tudo validado antes de qualquer gravação.
        Map<String, Integer> pacotes = modality.usesStorePackages() && !packagesAlreadyBought
                ? resolvePackages(modality, command.pacotes()) : Map.of();
        Map<String, EstoqueUseCase.CatalogSaleInfo> infosPacotes = packageInfos(modality, pacotes.keySet());
        if (!pacotes.isEmpty()) {
            requireFlavorsInPackages(sabores, pacotes.keySet());
        }
        // PDV-F062 — a promo só usa lata já aberta: conferido antes de gravar, consumeEssence nunca
        // chega a abrir lata nova nem a tirar da loja.
        if (modality == SessionModality.PROMO_ESSENCIA) {
            requireOpenPackages(sabores, comanda, Set.of());
        }
        // PDV-F050 — a faixa é a da essência (a maior, na mescla); o tierId do pedido só vale para o
        // sabor sem faixa na ficha e para a sessão em texto. PDV-F061 — itens pessoais não exigem faixa;
        // PDV-F062 — nem a promo, cujo preço é fechado.
        // PDV-F064 — na essência do cliente vale só a faixa da ficha do sabor.
        SessionTier tier = tierFixed ? menu.requireActiveTier(command.tierId())
                : tierIsOptional(modality) ? tierForOptional(menu, command.tierId(), sabores)
                : modality == SessionModality.ESSENCIA_CLIENTE ? tierFor(menu, null, null, sabores)
                : tierFor(menu, command.tierId(), null, sabores);
        SessionSettings settings = menu.settings();
        String notes = sessionNotes(essenceText(command.essencia(), sabores), vasoGrande);
        List<SessionAddon> addons = menu.requireActiveAddons(command.adicionalIds());
        SessionTier tierRosh = null;
        String notesRosh = null;
        List<Map.Entry<String, EstoqueUseCase.CatalogSaleInfo>> saboresRosh = List.of();
        if (command.duplo()) {
            // PDV-F044 — sem sabor, o 2º rosh nasce pendente: o cliente escolhe quando a 1ª sessão
            // acaba (PUT …/rosh-sabor). Com sabor (client antigo), validado antes de qualquer gravação.
            if (roshFlavorGiven(command.essenciaRosh(), command.essenciaRoshSku())
                    || hasText(command.essenciaRoshSku2())) {
                saboresRosh = resolveFlavors(command.essenciaRoshSku(), command.essenciaRoshSku2());
                notesRosh = sessionNotes(essenceText(command.essenciaRosh(), saboresRosh), false);
            }
            // Rosh pendente e sem faixa própria: a mesma faixa da sessão, como antes de PDV-F050.
            tierRosh = saboresRosh.isEmpty() && command.tierIdRosh() == null ? tier
                    : tierFor(menu, command.tierIdRosh(), tier.id(), saboresRosh);
        }
        // Trava e confere os utensílios ANTES de gravar a linha: sem vaso livre não há sessão.
        // PDV-F061 — com itens pessoais o narguilé é do cliente: nada da casa fica preso.
        List<SessionAssetType> assets = modality.occupiesAssets()
                ? menu.reserveAssetsForSession(settings, vasoGrande) : List.of();

        SessionSetup setup = SessionSetup.of(command.carvao(), addons, vasoGrande, command.carvaoCortesia());
        BigDecimal price = sessionPrice(modality, tier, settings, setup);
        // PDV-F034 — paga no final vai direto ao preparo; o resto espera o pagamento (PDV-F027).
        SessionProgress progress = command.pagarNoFinal()
                ? SessionProgress.preparingPayLater(Instant.now())
                : SessionProgress.awaitingPayment();
        ComandaItem linha = ComandaItem.forMenuSession(sessionSku(modality, tier), price,
                sessionProductName(modality, tier, settings, setup), ConsumptionMode.SESSAO, false, null, notes,
                progress, setup).withModality(modality);
        // PDV-F061 — nas modalidades novas a sessão só carimba o sabor: quem sai do estoque são os pacotes.
        // PDV-F064 — na essência do cliente também: o pacote é dele, nada sai do Salão.
        ComandaItem item = (modality.stampsEssenceOnly() ? stampEssence(linha, sabores)
                : consumeEssence(linha, sabores, comanda, username))
                .withEssenceRatio(command.essenciaProporcao());

        Comanda saved = comandaRepository.save(comanda.withAddedItem(item));
        Long sessionItemId = newItemId(comanda, saved);
        if (!assets.isEmpty()) {
            menu.allocate(sessionItemId, assets);
        }
        if (pacoteCliente != null) {
            essenciaCliente.recordUse(pacoteCliente, sessionItemId, comanda.tableOrCustomerLabel(), username);
        }
        if (!pacotes.isEmpty()) {
            moveStock(comanda, pacotes, username);
            Comanda comPacotes = saved;
            for (ComandaItem pacote : packageLines(modality, pacotes, infosPacotes,
                    sabores.get(0).getKey(), sessionItemId)) {
                comPacotes = comPacotes.withAddedItem(pacote);
            }
            saved = comandaRepository.save(comPacotes);
        }
        if (!command.duplo()) {
            return saved;
        }
        // O 2º rosh usa o mesmo narguilé: nenhum utensílio novo. Cortesia a R$ 0 em qualquer dia —
        // o duplo é um modo da casa, não mais a promoção de diasDuploRosh.
        // PDV-F042 — o 2º rosh queima outra essência: consome a lata dela, mesmo sendo cortesia. O
        // pendente (PDV-F044) não tem sabor ainda, e consumeEssence não baixa nada sem ele.
        ComandaItem rosh = consumeEssence(duploRosh(tierRosh, sessionItemId, notesRosh, command.pagarNoFinal(),
                command.carvao()), saboresRosh, comanda, username);
        return comandaRepository.save(saved.withAddedItem(rosh));
    }

    /**
     * O preço da sessão do cardápio: a faixa, o upgrade de vaso grande, os adicionais e o acréscimo do
     * jumbo — que não entra quando o jumbo é cortesia (PDV-F057). Lançamento e edição (PDV-F058) usam
     * a mesma conta.
     */
    private static BigDecimal sessionPrice(SessionModality modality, SessionTier tier, SessionSettings settings,
            SessionSetup setup) {
        // PDV-F061 — a base muda com a modalidade: a faixa (padrão), a faixa com o desconto da compra de
        // essência (nunca negativa), ou o preço fixo de itens pessoais, que ignora a faixa.
        BigDecimal base = switch (modality) {
            case PADRAO -> tier.preco();
            // A maior faixa entre os sabores da sessão (tierFor), menos o desconto.
            case COMPRA_ESSENCIA -> tier.preco().subtract(settings.compraEssenciaDesconto()).max(BigDecimal.ZERO);
            case ITENS_PESSOAIS -> settings.itensPessoaisPreco();
            // PDV-F062 — preço fechado, qualquer que seja a faixa (ou sem faixa).
            case PROMO_ESSENCIA -> settings.promoEssenciaPreco();
            // PDV-F064 — a faixa da ficha menos o desconto da essência do cliente (nunca negativa).
            case ESSENCIA_CLIENTE -> tier.preco().subtract(settings.essenciaClienteDesconto()).max(BigDecimal.ZERO);
        };
        return (setup.vasoGrande() ? base.add(settings.upgradeVasoGrandePreco()) : base)
                .add(setup.addonsTotal()).add(settings.charcoalSurcharge(setup.charcoal(), setup.charcoalCourtesy()));
    }

    /** PDV-F061 — o SKU da linha: o da faixa, ou o sintético da modalidade sem faixa (itens pessoais, promo). */
    private static String sessionSku(SessionModality modality, SessionTier tier) {
        if (tier != null) {
            return tier.sku();
        }
        return modality == SessionModality.PROMO_ESSENCIA ? SessionModality.PROMO_ESSENCIA_SKU
                : SessionModality.ITENS_PESSOAIS_SKU;
    }

    /** PDV-F061/PDV-F062 — modalidades de preço que não depende da faixa: a faixa é só informação. */
    private static boolean tierIsOptional(SessionModality modality) {
        return modality == SessionModality.ITENS_PESSOAIS || modality == SessionModality.PROMO_ESSENCIA;
    }

    /** O nome da linha de sessão: a faixa e o que soma a ela, para o cupom e o histórico. */
    private static String sessionProductName(SessionModality modality, SessionTier tier, SessionSettings settings,
            SessionSetup setup) {
        // PDV-F061 — itens pessoais (e a promo, PDV-F062) podem não ter faixa: o preço é fixo.
        StringBuilder productName = new StringBuilder("Sessão");
        if (tier != null) {
            productName.append(' ').append(tier.nome());
        }
        if (modality == SessionModality.COMPRA_ESSENCIA) {
            productName.append(" (compra de essência)");
        } else if (modality == SessionModality.ITENS_PESSOAIS) {
            productName.append(" (itens pessoais)");
        } else if (modality == SessionModality.PROMO_ESSENCIA) {
            productName.append(" (promo de essência)");
        } else if (modality == SessionModality.ESSENCIA_CLIENTE) {
            productName.append(" (essência do cliente)");
        }
        if (setup.vasoGrande()) {
            productName.append(" + vaso grande");
        }
        if (setup.charcoalCourtesy()) {
            productName.append(" + carvão jumbo (cortesia)");
        } else if (settings.charcoalSurcharge(setup.charcoal()).signum() > 0) {
            productName.append(" + carvão jumbo");
        }
        setup.addons().forEach(a -> productName.append(" + ").append(a.nome()));
        return productName.toString();
    }

    /**
     * O 2º rosh do duplo: cortesia a R$ 0, ligado à sessão, na fila e herdando o "pagar no final"
     * dela. Com {@code notes} nula nasce com o sabor pendente (PDV-F044). Não baixa estoque — quem
     * baixa é o {@code consumeEssence} de quem chama, quando há sabor.
     */
    private static ComandaItem duploRosh(SessionTier tier, Long sessionItemId, String notes, boolean payLater,
            Charcoal carvao) {
        return ComandaItem.forMenuSession(tier.sku(), BigDecimal.ZERO, "2º rosh " + tier.nome() + " (duplo rosh)",
                ConsumptionMode.ROSH_EXTRA, true, sessionItemId, notes, SessionProgress.queued(payLater),
                SessionSetup.of(carvao, List.of()));
    }

    /**
     * PDV-F061 — as regras das modalidades novas, antes de qualquer gravação: sem duplo, com essência do
     * catálogo, e cada sabor marcado para a modalidade.
     */
    private static void requireModalityAllowed(SessionModality modality, boolean duplo,
            List<Map.Entry<String, EstoqueUseCase.CatalogSaleInfo>> sabores) {
        if (modality == SessionModality.PADRAO) {
            return;
        }
        if (duplo) {
            throw new SessionModalityDuploException(modality.name());
        }
        if (sabores.isEmpty()) {
            throw new SessionEssenceSkuRequiredException();
        }
        for (Map.Entry<String, EstoqueUseCase.CatalogSaleInfo> sabor : sabores) {
            var flags = sabor.getValue().sessionFlags();
            // PDV-F064 — a essência do cliente não tem marcação: o pacote já é dele.
            if (modality == SessionModality.ESSENCIA_CLIENTE) {
                continue;
            }
            // PDV-F062 — na promo a marcação é "fora da promo" (as deluxe), com erro próprio.
            if (modality == SessionModality.PROMO_ESSENCIA) {
                if (!flags.promoEssencia()) {
                    throw new SessionPromoExcludedException(sabor.getKey());
                }
                continue;
            }
            boolean liberada = modality == SessionModality.COMPRA_ESSENCIA ? flags.compraEssencia()
                    : flags.itensPessoais();
            if (!liberada) {
                throw new SessionEssenceNotAllowedException(sabor.getKey(), modality.name());
            }
        }
    }

    /**
     * PDV-F062 — cada sabor da promo tem lata aberta no depósito de sessão (a do Salão, com ele ativo).
     * Sabor sem lata configurada (vendido da prateleira) também recusa: a promo não tira da loja.
     *
     * @param jaNaLinha SKUs que a linha já usa (edição): o uso deles já foi contado e não se reconfere
     */
    private void requireOpenPackages(List<Map.Entry<String, EstoqueUseCase.CatalogSaleInfo>> sabores,
            Comanda comanda, Set<String> jaNaLinha) {
        for (Map.Entry<String, EstoqueUseCase.CatalogSaleInfo> sabor : sabores) {
            if (jaNaLinha.contains(sabor.getKey())) {
                continue;
            }
            if (!sabor.getValue().consumesOpenPackage()
                    || !estoqueUseCase.hasOpenPackage(sabor.getKey(), comanda.warehouseCode())) {
                throw new SessionPromoRequiresOpenPackageException(sabor.getKey());
            }
        }
    }

    /**
     * PDV-F061 — carimba os sabores na sessão {@code COMPRA_ESSENCIA} sem tocar em lata: o estoque sai
     * pelo pacote. Sem contador de lata, e o 2º sabor sem a marca de lata.
     */
    private static ComandaItem stampEssence(ComandaItem item,
            List<Map.Entry<String, EstoqueUseCase.CatalogSaleInfo>> sabores) {
        if (sabores.isEmpty()) {
            return item;
        }
        item = item.withEssence(sabores.get(0).getKey());
        if (sabores.size() > 1) {
            item = item.withSecondEssence(sabores.get(1).getKey(), false);
        }
        return item;
    }

    /**
     * PDV-F061 — os pacotes pedidos, somados por SKU na ordem em que chegaram. Nas modalidades novas é
     * obrigatório ter pelo menos 1.
     */
    private static Map<String, Integer> resolvePackages(SessionModality modality, List<ComandaUseCase.PackageChoice> pacotes) {
        Map<String, Integer> soma = new LinkedHashMap<>();
        if (pacotes != null) {
            for (ComandaUseCase.PackageChoice p : pacotes) {
                if (p == null || !hasText(p.sku()) || p.quantidade() < 1) {
                    throw new IllegalArgumentException("pacote da sessão exige sku e quantidade >= 1");
                }
                soma.merge(p.sku().trim(), p.quantidade(), Integer::sum);
            }
        }
        if (soma.isEmpty()) {
            throw new SessionPackagesRequiredException(modality.name());
        }
        return soma;
    }

    /**
     * PDV-F061 — cada SKU de pacote é essência de sessão vendável (mesma checagem do sabor) e está
     * liberado para a modalidade — a marca efetiva da variação, ou a do produto.
     */
    private Map<String, EstoqueUseCase.CatalogSaleInfo> packageInfos(SessionModality modality,
            java.util.Collection<String> skus) {
        Map<String, EstoqueUseCase.CatalogSaleInfo> infos = new LinkedHashMap<>();
        for (String sku : skus) {
            EstoqueUseCase.CatalogSaleInfo info = resolveEssence(sku);
            var flags = info.sessionFlags();
            boolean liberada = modality == SessionModality.COMPRA_ESSENCIA ? flags.compraEssencia()
                    : flags.itensPessoais();
            if (!liberada) {
                throw new SessionEssenceNotAllowedException(sku, modality.name());
            }
            infos.put(sku, info);
        }
        return infos;
    }

    /** PDV-F061 — os sabores da sessão (1 ou 2) saem dos pacotes comprados. */
    private static void requireFlavorsInPackages(List<Map.Entry<String, EstoqueUseCase.CatalogSaleInfo>> sabores,
            java.util.Collection<String> skus) {
        for (Map.Entry<String, EstoqueUseCase.CatalogSaleInfo> sabor : sabores) {
            if (!skus.contains(sabor.getKey())) {
                throw new SessionFlavorNotInPackagesException(sabor.getKey());
            }
        }
    }

    /**
     * PDV-F061 — as linhas de pacote da sessão: uma por SKU, pelo preço de venda. Nos itens pessoais, 1
     * pacote do sabor principal sai à parte, incluso a R$ 0, e o que sobrar dele é cobrado.
     */
    private static List<ComandaItem> packageLines(SessionModality modality, Map<String, Integer> pacotes,
            Map<String, EstoqueUseCase.CatalogSaleInfo> infos, String principal, Long sessionItemId) {
        List<ComandaItem> linhas = new ArrayList<>();
        for (Map.Entry<String, Integer> pacote : pacotes.entrySet()) {
            EstoqueUseCase.CatalogSaleInfo info = infos.get(pacote.getKey());
            String nome = "Pacote " + info.productName() + " (sessão)";
            int cobrados = pacote.getValue();
            if (modality.includesMainPackage() && pacote.getKey().equals(principal)) {
                linhas.add(ComandaItem.forIncludedPackage(pacote.getKey(), info.pricing(),
                        "Pacote " + info.productName() + " (incluso)", sessionItemId)
                        .withBenefitsExcluded(info.benefitsExcluded()));
                cobrados--;
            }
            if (cobrados > 0) {
                linhas.add(ComandaItem.forEssencePackage(pacote.getKey(), info.pricing(), nome, sessionItemId,
                        cobrados).withBenefitsExcluded(info.benefitsExcluded()));
            }
        }
        return linhas;
    }

    /**
     * PDV-F061 — o estoque dos pacotes, por SKU: positivo sai (SAIDA), negativo volta (ENTRADA). Do
     * depósito da comanda, como venda de balcão, com o mesmo erro de saldo.
     */
    private void moveStock(Comanda comanda, Map<String, Integer> delta, String username) {
        try (var origem = StockMovementOriginContext.open(StockMovementOrigin.comanda(comanda.id()))) {
            for (Map.Entry<String, Integer> d : delta.entrySet()) {
                if (d.getValue() == 0) {
                    continue;
                }
                boolean sai = d.getValue() > 0;
                estoqueUseCase.adjustStock(d.getKey(), comanda.warehouseCode(),
                        sai ? MovementType.SAIDA : MovementType.ENTRADA, BigDecimal.valueOf(Math.abs(d.getValue())),
                        (sai ? "Pacote vendido com a sessão" : "Pacote devolvido da sessão") + " — comanda #"
                                + comanda.id(), username);
            }
        }
    }

    /** PDV-F061 — quantos pacotes de cada SKU a sessão tem hoje (incluso e cobrado somados). */
    private static Map<String, Integer> packageQuantities(List<ComandaItem> pacotes) {
        Map<String, Integer> soma = new LinkedHashMap<>();
        for (ComandaItem p : pacotes) {
            soma.merge(p.sku(), p.quantity().intValue(), Integer::sum);
        }
        return soma;
    }

    /** PDV-F061 — itens pessoais sem faixa: a faixa da essência é só informação, e pode faltar. */
    private SessionTier tierForOptional(SessionMenuService menu, Long requestTierId,
            List<Map.Entry<String, EstoqueUseCase.CatalogSaleInfo>> sabores) {
        try {
            return tierFor(menu, requestTierId, null, sabores);
        } catch (SessionTierRequiredException e) {
            return null;
        }
    }

    /** PDV-F061 — as linhas de pacote ligadas à sessão (abertas ou pagas), na ordem de lançamento. */
    private static List<ComandaItem> packagesOf(Comanda comanda, Long sessionItemId) {
        return comanda.items().stream()
                .filter(i -> i.isPackageLine() && sessionItemId.equals(i.linkedItemId()))
                .toList();
    }

    /**
     * PDV-F053 — converte em duplo a sessão lançada como simples. Ver
     * {@link ComandaUseCase#convertToDuplo}.
     */
    @Override
    @Transactional
    public Comanda convertToDuplo(Long comandaId, Long sessionItemId, String username) {
        Comanda comanda = getComandaForUpdate(comandaId);
        pdvService.requireOpenSession(comanda.sessionId());
        requireOpen(comanda);
        SessionMenuService menu = requireSessionMenu();
        // Ainda no salão: a recolhida (e a desistida, que fica recolhida) não tem mais narguilé.
        ComandaItem sessao = comanda.items().stream()
                .filter(i -> i.id() != null && i.id().equals(sessionItemId) && i.mode() == ConsumptionMode.SESSAO)
                .filter(ComandaItem::isActiveSession)
                .findFirst()
                .orElseThrow(() -> new NotASessionLineException(sessionItemId, comandaId));
        // PDV-F061 — compra de essência e itens pessoais não têm 2º rosh.
        if (!sessao.effectiveModality().allowsDuplo()) {
            throw new SessionModalityDuploException(sessao.effectiveModality().name());
        }
        if (comanda.items().stream().anyMatch(i -> i.mode() == ConsumptionMode.ROSH_EXTRA
                && sessionItemId.equals(i.linkedItemId()))) {
            throw new SessionAlreadyDuploException(sessionItemId);
        }
        // Mesmo 2º rosh do duplo lançado sem sabor: a faixa da sessão, o sabor vem por rosh-sabor e
        // o recolhimento da sessão o promove. Usa o narguilé dela — nenhum utensílio novo.
        SessionTier tier = menu.requireActiveTier(tierIdOf(sessao));
        SessionSetup setup = sessao.setup();
        ComandaItem rosh = duploRosh(tier, sessionItemId, null, sessao.isPayLater(),
                setup == null ? null : setup.charcoal());
        return comandaRepository.save(comanda.withAddedItem(rosh));
    }

    /**
     * PDV-F055 — desfaz o "Tornar duplo". Ver {@link ComandaUseCase#undoDuplo}.
     */
    @Override
    @Transactional
    public DuploUndone undoDuplo(Long comandaId, Long sessionItemId, String username) {
        Comanda comanda = getComandaForUpdate(comandaId);
        pdvService.requireOpenSession(comanda.sessionId());
        requireOpen(comanda);
        comanda.items().stream()
                .filter(i -> i.id() != null && i.id().equals(sessionItemId) && i.mode() == ConsumptionMode.SESSAO)
                .findFirst()
                .orElseThrow(() -> new NotASessionLineException(sessionItemId, comandaId));
        List<ComandaItem> roshs = comanda.items().stream()
                .filter(i -> i.mode() == ConsumptionMode.ROSH_EXTRA && sessionItemId.equals(i.linkedItemId()))
                .toList();
        if (roshs.isEmpty()) {
            throw new SessionNotDuploException(sessionItemId);
        }
        // O 2º rosh do duplo é o cortesia; um rosh extra cobrado (PDV-F021) não é duplo a desfazer.
        ComandaItem rosh = roshs.stream()
                .filter(ComandaItem::courtesy)
                .findFirst()
                .orElseThrow(() -> new RoshAlreadyChargedException(roshs.getFirst().id()));
        if (!rosh.isOpen()) {
            throw new RoshAlreadyChargedException(rosh.id());
        }
        // Na fila nada queimou: o pendente não baixou nada e o com sabor devolve o uso da lata no
        // withoutLine. Do preparo em diante a essência queimou — é desistência.
        if (rosh.sessionStatus() != SessionStatus.NA_FILA) {
            throw new RoshAlreadyStartedException(rosh.id());
        }
        Comanda semRosh = withoutLine(comanda, rosh, "Desfeito o duplo da comanda #" + comandaId, username);
        return new DuploUndone(comandaRepository.save(semRosh), rosh.id());
    }

    /**
     * PDV-F027 — nova sessão com a configuração de uma anterior da mesa. Monta o mesmo pedido que o
     * operador faria e delega a {@link #addSession(Long, AddSessionCommand, String)}: faixa e
     * adicionais são revalidados (inativos recusam) e o preço é o de agora, não o da origem.
     */
    @Override
    @Transactional
    public Comanda repeatSession(Long comandaId, Long sourceItemId, RepeatSessionCommand command, String username) {
        Comanda comanda = getComandaForUpdate(comandaId);
        ComandaItem origem = comanda.items().stream()
                .filter(i -> sourceItemId != null && sourceItemId.equals(i.id()) && i.mode() == ConsumptionMode.SESSAO)
                .findFirst()
                .orElseThrow(() -> new NotASessionLineException(sourceItemId, comandaId));
        SessionSetup setup = origem.setup();
        boolean vasoGrande = setup != null && setup.vasoGrande();
        // PDV-F042 — sabor novo (em texto ou do catálogo) troca os dois juntos; sem sabor novo, repete
        // o texto E o SKU da origem. Trocar só o texto e arrastar o SKU antigo baixaria a lata errada.
        boolean saborNovo = (command.essencia() != null && !command.essencia().isBlank())
                || command.essenciaSku() != null || hasText(command.essenciaSku2());
        String essencia = saborNovo ? command.essencia() : origem.sessionEssencia();
        String essenciaSku = saborNovo ? command.essenciaSku() : origem.essenceSku();
        // PDV-F051 — sem sabor novo a mescla da origem se repete inteira; com sabor novo, só o que veio.
        String essenciaSku2 = saborNovo ? command.essenciaSku2() : origem.essenceSku2();
        // PDV-F061 — origem das modalidades novas: repete com as essências que o cliente já comprou
        // (mesma modalidade e preço, sem pacote novo), ou como sessão padrão da casa (faixa e lata).
        SessionModality origemModalidade = origem.effectiveModality();
        boolean comEssenciasCompradas = origemModalidade.usesStorePackages()
                && command.repeticao() != ComandaUseCase.RepeatMode.PADRAO;
        // PDV-F062 — a promo se repete como promo, pelo preço de hoje e com a lata aberta conferida de
        // novo no addSession; com repeticao=PADRAO, vira sessão padrão pela faixa.
        boolean repetePromo = origemModalidade == SessionModality.PROMO_ESSENCIA
                && command.repeticao() != ComandaUseCase.RepeatMode.PADRAO;
        // PDV-F064 — a essência do cliente se repete como novo uso do mesmo pacote, com as mesmas validações
        // (o limite vale, salvo usarAcimaDoLimite); com repeticao=PADRAO, vira sessão padrão pela faixa.
        boolean repeteEssenciaCliente = origemModalidade == SessionModality.ESSENCIA_CLIENTE
                && command.repeticao() != ComandaUseCase.RepeatMode.PADRAO;
        Long pedidoItemId = repeteEssenciaCliente
                ? requireEssenciaCliente().orderItemOf(origem.id()).orElseThrow(() ->
                        new CustomerPackageInvalidException("A sessão " + sourceItemId + " não tem pacote do cliente"))
                : null;
        SessionModality modalidade = comEssenciasCompradas || repetePromo || repeteEssenciaCliente
                ? origemModalidade : SessionModality.PADRAO;
        if (comEssenciasCompradas) {
            Set<String> compradas = purchasedEssences(comanda, origem);
            for (String sku : new String[]{essenciaSku, essenciaSku2}) {
                if (hasText(sku) && !compradas.contains(sku)) {
                    throw new SessionFlavorNotInPackagesException(sku);
                }
            }
        }
        AddSessionCommand add = new AddSessionCommand(tierIdOrNull(origem), essencia,
                vasoGrande && modalidade.allowsVasoGrande(),
                setup == null ? null : setup.charcoal(),
                setup == null ? List.of() : setup.addons().stream().map(SessionSetup.Addon::addonId).toList(),
                command.duplo(), command.essenciaRosh(), command.tierIdRosh(), command.pagarNoFinal(),
                essenciaSku, command.essenciaRoshSku(), essenciaSku2, null,
                saborNovo ? null : origem.essenceRatio(),
                // PDV-F057 — a cortesia do jumbo é decisão de quem repete, não herança da origem.
                command.carvaoCortesia(), modalidade, List.of(), pedidoItemId, command.usarAcimaDoLimite());
        // PDV-F050 — trocando o sabor, a faixa é a da nova essência (a da origem só cobre o sabor sem
        // faixa); sem sabor novo, é cópia da origem. PDV-F061 — saindo de modalidade nova, a faixa sai
        // sempre do sabor: a origem pode não ter faixa, ou ter só a de informação.
        boolean tierFixed = !saborNovo && origemModalidade == SessionModality.PADRAO;
        return addSession(comandaId, add, tierFixed, comEssenciasCompradas, username);
    }

    /** PDV-F058 — edita a sessão ainda não entregue. Ver {@link ComandaUseCase#editSession}. */
    @Override
    @Transactional
    public SessionEdited editSession(Long comandaId, Long sessionItemId, EditSessionCommand command,
            String username) {
        Comanda comanda = getComandaForUpdate(comandaId);
        pdvService.requireOpenSession(comanda.sessionId());
        requireOpen(comanda);
        SessionMenuService menu = requireSessionMenu();
        ComandaItem antes = requireSessionLine(comanda, sessionItemId);
        // Entregue, o narguilé está com o cliente; recolhida, já voltou. Nos dois, nada muda mais.
        if (antes.sessionStatus() == SessionStatus.ENTREGUE || antes.sessionStatus() == SessionStatus.RECOLHIDO) {
            throw new SessionNotEditableException(sessionItemId, antes.sessionStatus());
        }

        // Mesmas validações e mesma conta do lançamento, todas antes de qualquer escrita.
        List<Map.Entry<String, EstoqueUseCase.CatalogSaleInfo>> sabores =
                resolveFlavors(command.essenciaSku(), command.essenciaSku2());
        // PDV-F061 — a modalidade não muda na edição: vale a da linha, com as mesmas regras do lançamento.
        SessionModality modality = antes.effectiveModality();
        requireModalityAllowed(modality, false, sabores);
        // PDV-F064 — o pacote do cliente não muda na edição: o sabor continua o dele.
        if (modality == SessionModality.ESSENCIA_CLIENTE
                && (sabores.size() != 1 || !sabores.get(0).getKey().equals(antes.essenceSku()))) {
            throw new CustomerPackageInvalidException("A essência da sessão com o pacote do cliente não muda: "
                    + antes.essenceSku());
        }
        boolean vasoGrande = command.vasoGrande() && modality.allowsVasoGrande();

        // PDV-F061 — os pacotes da loja: os pedidos (ou os atuais, se não vieram). Mudou o conjunto — ou,
        // nos itens pessoais, o sabor principal, que decide qual pacote é o incluso —, as linhas se refazem
        // e só a diferença mexe no estoque. Pacote já pago não se reescreve.
        List<ComandaItem> pacotesAtuais = modality.usesStorePackages() ? packagesOf(comanda, sessionItemId)
                : List.of();
        Map<String, Integer> pacotesAntes = packageQuantities(pacotesAtuais);
        Map<String, Integer> pacotesDepois = !modality.usesStorePackages() ? Map.of()
                : command.pacotes() == null ? pacotesAntes : resolvePackages(modality, command.pacotes());
        if (!pacotesDepois.isEmpty()) {
            requireFlavorsInPackages(sabores, pacotesDepois.keySet());
        }
        String principalDepois = sabores.isEmpty() ? null : sabores.get(0).getKey();
        boolean refazerPacotes = !pacotesDepois.isEmpty() && (!pacotesDepois.equals(pacotesAntes)
                || (modality.includesMainPackage() && !Objects.equals(antes.essenceSku(), principalDepois)));
        Map<String, EstoqueUseCase.CatalogSaleInfo> infosPacotes = refazerPacotes
                ? packageInfos(modality, pacotesDepois.keySet()) : Map.of();
        if (refazerPacotes && pacotesAtuais.stream().anyMatch(pacote -> !pacote.isOpen())) {
            throw new SessionPackagePaidException(sessionItemId);
        }

        // PDV-F062 — trocar o sabor da promo exige lata aberta do sabor novo; o que a linha já usa teve
        // o uso contado no lançamento.
        if (modality == SessionModality.PROMO_ESSENCIA) {
            Set<String> naLinha = new HashSet<>();
            if (antes.essenceSku() != null) {
                naLinha.add(antes.essenceSku());
            }
            if (antes.essenceSku2() != null) {
                naLinha.add(antes.essenceSku2());
            }
            requireOpenPackages(sabores, comanda, naLinha);
        }

        SessionTier tier = tierIsOptional(modality)
                ? tierForOptional(menu, command.tierId(), sabores)
                : tierFor(menu, command.tierId(), null, sabores);
        SessionSettings settings = menu.settings();
        String notes = sessionNotes(essenceText(command.essencia(), sabores), vasoGrande);
        List<SessionAddon> addons = menu.requireActiveAddons(command.adicionalIds());
        SessionSetup setup = SessionSetup.of(command.carvao(), addons, vasoGrande, command.carvaoCortesia());
        BigDecimal price = sessionPrice(modality, tier, settings, setup);
        // O pedido que cobrou a sessão não muda: paga, a edição só vale com o mesmo valor.
        if (!antes.isOpen() && price.compareTo(antes.unitPrice()) != 0) {
            throw new SessionPaidPriceChangeException(sessionItemId, antes.unitPrice(), price);
        }

        ComandaItem depois = antes.withSessionConfig(sessionSku(modality, tier), price,
                sessionProductName(modality, tier, settings, setup), notes, setup);
        boolean saborMudou = !Objects.equals(antes.essenceSku(), principalDepois)
                || !Objects.equals(antes.essenceSku2(), sabores.size() > 1 ? sabores.get(1).getKey() : null);
        Comanda base = comanda;
        if (refazerPacotes) {
            Map<String, Integer> delta = new LinkedHashMap<>();
            pacotesDepois.forEach((sku, qtd) -> delta.merge(sku, qtd, Integer::sum));
            pacotesAntes.forEach((sku, qtd) -> delta.merge(sku, -qtd, Integer::sum));
            moveStock(comanda, delta, username);
            for (ComandaItem pacote : pacotesAtuais) {
                base = base.withRemovedItem(pacote.id());
            }
        }
        if (modality.stampsEssenceOnly()) {
            // A sessão das modalidades novas só carimba o sabor: não há lata a devolver nem a gastar.
            depois = saborMudou ? stampEssence(depois, sabores) : depois.withEssenceStampFrom(antes);
        } else if (saborMudou) {
            // Devolve o uso da lata antiga mesmo em preparo: a troca é de quem ainda não recebeu o
            // narguilé, e a essência antiga não chegou a ser queimada. Não passa por undoStock, cuja
            // guarda (essenceBurned) é a da remoção, não a da troca.
            String motivo = "Troca de sabor da sessão da comanda #" + comandaId;
            if (antes.essenceSku() != null) {
                undoOne(comandaId, antes.essenceSku(), antes.consumedPackage(), antes.quantity(), comanda.warehouseCode(),
                        motivo, username);
            }
            if (antes.essenceSku2() != null) {
                undoOne(comandaId, antes.essenceSku2(), antes.essence2Package(), antes.quantity(), comanda.warehouseCode(),
                        motivo, username);
            }
            depois = consumeEssence(depois, sabores, comanda, username);
        } else {
            depois = depois.withEssenceStampFrom(antes);
        }
        depois = depois.withEssenceRatio(command.essenciaProporcao());

        boolean vasoAntes = antes.setup() != null && antes.setup().vasoGrande();
        // PDV-F061 — itens pessoais não ocupam utensílio: não há o que liberar nem reservar.
        if (modality.occupiesAssets() && vasoAntes != vasoGrande) {
            // Libera antes de reservar: os inclusos desta mesma sessão voltam a contar como livres.
            // Sem peça do vaso novo, a exceção desfaz a liberação junto com o resto.
            menu.release(List.of(sessionItemId));
            menu.allocate(sessionItemId, menu.reserveAssetsForSession(settings, vasoGrande));
        }

        Comanda editada = base.withUpdatedItem(depois);
        if (refazerPacotes) {
            for (ComandaItem pacote : packageLines(modality, pacotesDepois, infosPacotes, principalDepois,
                    sessionItemId)) {
                editada = editada.withAddedItem(pacote);
            }
        }
        Comanda saved = comandaRepository.save(editada);
        return new SessionEdited(saved, antes, depois);
    }

    /** PDV-F061 — adicional depois da entrega. Ver {@link ComandaUseCase#addSessionAddon}. */
    @Override
    @Transactional
    public Comanda addSessionAddon(Long comandaId, Long sessionItemId, Long addonId, String username) {
        Comanda comanda = getComandaForUpdate(comandaId);
        pdvService.requireOpenSession(comanda.sessionId());
        requireOpen(comanda);
        SessionMenuService menu = requireSessionMenu();
        ComandaItem sessao = comanda.items().stream()
                .filter(i -> sessionItemId != null && sessionItemId.equals(i.id()) && i.mode() == ConsumptionMode.SESSAO
                        && i.session() != null)
                .findFirst()
                .orElseThrow(() -> new NotASessionLineException(sessionItemId, comandaId));
        // Recolhida (o que inclui a desistida) já saiu da mesa: não há onde pôr o filtro.
        if (sessao.isWithdrawn() || sessao.sessionStatus() == SessionStatus.RECOLHIDO) {
            throw new SessionCollectedException(sessionItemId);
        }
        SessionAddon addon = menu.requireActiveAddon(addonId);
        // Antes da entrega vale qualquer adicional ativo, como na edição; com o narguilé na mesa, só o
        // marcado para isso.
        if (sessao.sessionStatus() == SessionStatus.ENTREGUE && !addon.permitePosEntrega()) {
            throw new SessionAddonNotAfterDeliveryException(addon.nome());
        }
        // Sem pedido ainda (aguardando, ou paga no final): o adicional entra na própria sessão. Já
        // cobrada: vira uma cobrança nova e o valor pago fica como está.
        Comanda atualizada = sessao.isOpen()
                ? comanda.withUpdatedItem(sessao.withAddedAddon(addon))
                : comanda.withAddedItem(ComandaItem.forAfterDeliveryAddon(addon, sessionItemId));
        return comandaRepository.save(atualizada);
    }

    /** PDV-F059 — ver {@link ComandaUseCase#convertSessionToPayLater}. */
    @Override
    @Transactional
    public Comanda convertSessionToPayLater(Long comandaId, Long sessionItemId, String username) {
        Comanda comanda = getComandaForUpdate(comandaId);
        pdvService.requireOpenSession(comanda.sessionId());
        requireOpen(comanda);
        ComandaItem sessao = requireSessionLine(comanda, sessionItemId);
        if (sessao.sessionStatus() != SessionStatus.AGUARDANDO_PAGAMENTO || !sessao.isOpen()) {
            throw new SessionNotAwaitingPaymentException(sessionItemId);
        }
        Comanda convertida = comanda.withUpdatedItem(sessao.convertedToPayLater(Instant.now()));
        // O 2º rosh ligado (duplo ou extra) herda a marca, como no lançamento com pagarNoFinal.
        for (ComandaItem rosh : comanda.items()) {
            if (rosh.mode() == ConsumptionMode.ROSH_EXTRA && sessionItemId.equals(rosh.linkedItemId())
                    && rosh.isOpen()) {
                convertida = convertida.withUpdatedItem(rosh.withPayLaterInherited());
            }
        }
        return comandaRepository.save(convertida);
    }

    /** A linha de sessão {@code itemId} desta comanda, que não seja desistida. */
    private static ComandaItem requireSessionLine(Comanda comanda, Long itemId) {
        return comanda.items().stream()
                .filter(i -> itemId != null && itemId.equals(i.id()) && i.mode() == ConsumptionMode.SESSAO)
                .filter(i -> i.session() != null && !i.isWithdrawn())
                .findFirst()
                .orElseThrow(() -> new NotASessionLineException(itemId, comanda.id()));
    }

    /** Ligado pelo {@code CoreBeanConfig}. Nulo nos testes antigos: a comanda não aplica promoção. */
    public void setQuantityPromotions(QuantityPromotionUseCase quantityPromotions) {
        this.quantityPromotions = quantityPromotions;
    }

    /** PDV-F064 — ligado pelo {@code CoreBeanConfig}. Sem ele, a sessão {@code ESSENCIA_CLIENTE} é recusada. */
    public void setEssenciaCliente(EssenciaClienteService essenciaCliente) {
        this.essenciaCliente = essenciaCliente;
    }

    private EssenciaClienteService requireEssenciaCliente() {
        if (essenciaCliente == null) {
            throw new IllegalStateException("essência do cliente não configurada neste ComandaService");
        }
        return essenciaCliente;
    }

    /**
     * PDV-F064 — as validações da sessão com a essência do cliente, antes de qualquer outra: mesa com
     * cliente, o item é um pacote dele que ainda vale, o sabor é o do pacote, dentro da validade e do limite.
     * Sessão de um sabor só: a mescla não tem de onde tirar o 2º.
     */
    private PurchasedEssenceItem requireCustomerPackage(Comanda comanda, AddSessionCommand command) {
        PurchasedEssenceItem pacote = requireEssenciaCliente().requireUsable(comanda, command.pedidoItemId(),
                command.essenciaSku(), command.usarAcimaDoLimite());
        if (hasText(command.essenciaSku2())) {
            throw new CustomerPackageInvalidException("A sessão com a essência do cliente tem um sabor só");
        }
        return pacote;
    }

    /**
     * Promoção por quantidade na mesa (canal COMANDA): recalcula a comanda inteira a cada item que entra
     * ou sai e grava o desconto nas linhas em aberto. Remover uma unidade e deixar o grupo incompleto
     * derruba a promoção daquelas linhas, o que é esperado.
     *
     * <p>Só conta o consumo comum: linha {@code NORMAL} em aberto, fora de kit, sem cortesia e que não
     * seja compra na loja (que já levou a promoção do balcão no lançamento). Sessão, rosh, sabor extra
     * e troca ficam de fora.</p>
     *
     * <p>Conta dividida: as linhas elegíveis já cobradas também entram no motor, para o grupo que
     * começou numa conta e terminou na outra continuar valendo. Elas nunca são reescritas. O desconto
     * de cada SKU nas linhas em aberto é o que o motor dá sobre todas as unidades menos o que as
     * cobradas daquele SKU já levaram, com piso em zero (o que já foi pago não é cobrado de volta).
     * Sem isto, qualquer lançamento depois de uma conta dividida derrubava a promoção do restante.</p>
     */
    private Comanda recalculatePromotions(Comanda comanda) {
        if (quantityPromotions == null) {
            return comanda;
        }
        List<ComandaItem> pool = comanda.items().stream().filter(ComandaService::inPromotionPool).toList();
        List<ComandaItem> charged = comanda.items().stream()
                .filter(i -> !i.isOpen() && promotionEligible(i)).toList();
        List<ComandaItem> engineLines = new ArrayList<>(charged);
        engineLines.addAll(pool);
        QuantityPromotionEngine.Result result = pool.isEmpty() ? QuantityPromotionEngine.Result.EMPTY
                : quantityPromotions.calculate(PromotionChannel.COMANDA, Instant.now(), engineLines.stream()
                        .map(i -> new QuantityPromotionEngine.CartLine(i.sku(), i.quantity(), i.unitPrice()))
                        .toList(), Map.of());

        Map<ComandaItem, ComandaItem> replaced = new IdentityHashMap<>();
        for (ComandaItem item : pool) {
            replaced.put(item, item.withoutPromotion());
        }
        result.bySku().forEach((sku, promo) -> {
            List<ComandaItem> lines = pool.stream().filter(i -> i.sku().equals(sku)).toList();
            if (lines.isEmpty()) {
                return;
            }
            BigDecimal alreadyCharged = charged.stream().filter(i -> i.sku().equals(sku))
                    .map(ComandaItem::promotionDiscount).reduce(BigDecimal.ZERO, BigDecimal::add);
            List<BigDecimal> room = lines.stream().map(ComandaItem::subtotal).toList();
            BigDecimal amount = promo.discount().subtract(alreadyCharged)
                    .min(room.stream().reduce(BigDecimal.ZERO, BigDecimal::add));
            if (amount.signum() <= 0) {
                return;
            }
            List<BigDecimal> parts = DiscountProration.distribute(room, amount);
            for (int k = 0; k < lines.size(); k++) {
                replaced.put(lines.get(k), lines.get(k).withPromotion(promo.promotionId(), promo.promotionName(),
                        parts.get(k)));
            }
        });
        boolean changed = replaced.entrySet().stream().anyMatch(e -> !e.getKey().equals(e.getValue()));
        return changed ? comanda.withItemsReplaced(i -> replaced.getOrDefault(i, i)) : comanda;
    }

    private static boolean inPromotionPool(ComandaItem i) {
        return i.isOpen() && promotionEligible(i);
    }

    /** Consumo comum que a promoção por quantidade enxerga, em aberto ou já cobrado. */
    private static boolean promotionEligible(ComandaItem i) {
        return i.mode() == ConsumptionMode.NORMAL && !i.inKit() && !i.courtesy()
                && !i.storePurchase() && !i.isWithdrawn() && i.sessionLink() == null && i.unitPrice() != null && i.unitPrice().signum() > 0;
    }

    /** Sobrescrita para levar o {@code @Transactional} (o default da interface chamaria por fora do proxy). */
    @Override
    @Transactional
    public Comanda addStorePurchaseToTab(Long comandaId, List<SaleItemCommand> items, String username) {
        return addStorePurchaseToTab(comandaId, items, username, PdvUseCase.PromotionCheck.strict(null));
    }

    /** PDV-F060 — ver {@link ComandaUseCase#addStorePurchaseToTab}. */
    @Override
    @Transactional
    public Comanda addStorePurchaseToTab(Long comandaId, List<SaleItemCommand> items, String username,
            PdvUseCase.PromotionCheck promotionCheck) {
        Comanda comanda = getComandaForUpdate(comandaId);
        pdvService.requireOpenSession(comanda.sessionId());
        requireOpen(comanda);
        // Sem sessão paga no final em aberto não há cobrança no fim da mesa a que juntar a compra.
        boolean temPagarNoFinal = comanda.items().stream()
                .anyMatch(i -> i.mode() == ConsumptionMode.SESSAO && i.isPayLater() && i.isOpen() && !i.isWithdrawn());
        if (!temPagarNoFinal) {
            throw new NoPayLaterSessionException(comandaId);
        }
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("a compra na loja precisa de ao menos um item");
        }

        // Todas as validações antes de qualquer baixa, como no registerSale. Não passa pela trava de
        // itens de catálogo na mesa nem por availableForTable: é compra de loja, não consumo do salão.
        List<ComandaItem> linhas = new ArrayList<>(items.size());
        List<OrderItem> conferencia = new ArrayList<>(items.size());
        for (SaleItemCommand command : items) {
            EstoqueUseCase.CatalogSaleInfo saleInfo = estoqueUseCase.resolveSaleInfo(command.sku());
            BigDecimal discount = Money.of(command.discountAmount());
            validateNotes(command.note());
            // Mesma checagem de desconto da linha do caixa (não passa do bruto) e mesmo teto, abaixo.
            conferencia.add(OrderItem.fromCatalog(command.sku(), command.quantity(), saleInfo.pricing(), discount,
                    saleInfo.productName()));
            ComandaItem linha = command.note() == null
                    ? ComandaItem.fromCatalog(command.sku(), command.quantity(), saleInfo.pricing(),
                            saleInfo.productName())
                    : ComandaItem.forSession(command.sku(), command.quantity(), saleInfo.pricing().effectivePrice(),
                            saleInfo.pricing(), saleInfo.productName(), ConsumptionMode.NORMAL, false, null,
                            command.note(), null);
            linhas.add(linha.asStorePurchase(discount).withBenefitsExcluded(saleInfo.benefitsExcluded()));
        }
        // Promoção por quantidade: é compra de balcão, então vale o canal PDV, com a mesma conferência
        // (409 PROMOTION_CHANGED) da venda do caixa. O desconto vai na linha e fica fora do recálculo da mesa.
        PdvUseCase.PromotionCheck check = promotionCheck == null ? PdvUseCase.PromotionCheck.strict(null)
                : promotionCheck;
        QuantityPromotionUseCase.PromotedSale promovidos = quantityPromotions == null
                ? QuantityPromotionUseCase.withoutPromotions(conferencia, check)
                : quantityPromotions.applyToSale(Instant.now(), conferencia, items, check, null);
        conferencia = promovidos.items();
        for (int i = 0; i < linhas.size(); i++) {
            OrderItem conferida = conferencia.get(i);
            if (conferida.promotionDiscountAmount().signum() > 0) {
                linhas.set(i, linhas.get(i).withPromotion(conferida.promotionId(), conferida.promotionName(),
                        conferida.promotionDiscountAmount()));
            }
        }
        Order conferenciaDaCompra = Order.openMesa(comanda.sessionId(), comanda.warehouseCode(),
                comanda.customerId(), comandaId, comanda.tableOrCustomerLabel(), conferencia);
        if (promovidos.total().signum() > 0) {
            pdvService.requireDiscountWithinLimit(conferenciaDaCompra, promovidos.total());
        } else {
            pdvService.requireDiscountWithinLimit(conferenciaDaCompra);
        }

        // Baixa agora, do depósito da comanda — o da sessão de caixa, o mesmo da venda do balcão. E como
        // no balcão, sempre a unidade inteira: a lata de essência vendida na loja sai fechada, não é uso
        // de lata aberta do salão. Sem contador na linha, a remoção devolve com ENTRADA.
        Comanda comCompra = comanda;
        for (ComandaItem linha : linhas) {
            try (var origem = StockMovementOriginContext.open(StockMovementOrigin.comanda(comandaId))) {
                estoqueUseCase.adjustStock(linha.sku(), comanda.warehouseCode(), MovementType.SAIDA, linha.quantity(),
                        "Compra na loja — comanda #" + comandaId, username);
            }
            comCompra = comCompra.withAddedItem(linha);
        }
        Comanda saved = comandaRepository.save(comCompra);
        // PDV-F036 — depois do save da comanda: a mesa "comprou na loja".
        comandaRepository.recordStorePurchase(comandaId, true, username, Instant.now());
        return saved;
    }

    /**
     * PDV-F021 — 2º rosh de uma sessão: nova essência, mesmos utensílios. De graça (cortesia) no
     * primeiro rosh extra de uma sessão em dia de duplo rosh; pelo preço da faixa nos demais casos.
     * Ver {@link ComandaUseCase#addRoshExtra}.
     */
    @Override
    @Transactional
    public Comanda addRoshExtra(Long comandaId, Long sessionItemId, Long tierId, String essencia, String username) {
        return addRoshExtra(comandaId, sessionItemId, tierId, essencia, null, username);
    }

    /** PDV-F042 — o rosh extra com o sabor do catálogo. Ver {@link ComandaUseCase#addRoshExtra}. */
    @Override
    @Transactional
    public Comanda addRoshExtra(Long comandaId, Long sessionItemId, Long tierId, String essencia,
            String essenciaSku, String username) {
        Comanda comanda = getComandaForUpdate(comandaId);
        pdvService.requireOpenSession(comanda.sessionId());
        requireOpen(comanda);
        SessionMenuService menu = requireSessionMenu();

        // PDV-F023 — a sessão é paga na hora, então o pai do rosh já pode estar cobrado. O que importa
        // é ele ainda estar no salão: rosh extra de sessão recolhida não tem narguilé onde ir.
        ComandaItem sessao = comanda.items().stream()
                .filter(i -> i.id() != null && i.id().equals(sessionItemId) && i.mode() == ConsumptionMode.SESSAO)
                .filter(i -> i.session() == null ? i.isOpen() : !i.session().isCollected())
                .findFirst()
                .orElseThrow(() -> new NotASessionLineException(sessionItemId, comandaId));
        // PDV-F061 — como o duplo: sessão de compra de essência ou itens pessoais não ganha rosh da casa.
        if (!sessao.effectiveModality().allowsDuplo()) {
            throw new SessionModalityDuploException(sessao.effectiveModality().name());
        }
        List<Map.Entry<String, EstoqueUseCase.CatalogSaleInfo>> sabores = resolveFlavors(essenciaSku, null);
        SessionTier tier = tierFor(menu, tierId, tierIdOf(sessao), sabores);
        String notes = sessionNotes(essenceText(essencia, sabores), false);

        boolean promoJaUsada = comanda.items().stream()
                .anyMatch(i -> sessionItemId.equals(i.linkedItemId()) && i.mode() == ConsumptionMode.ROSH_EXTRA
                        && i.courtesy());
        boolean promo = !promoJaUsada && menu.isDuploRoshDay(menu.settings(), comanda.openedAt());
        // PDV-F034 — rosh de sessão paga no final herda a marca: a mesa paga tudo na conta.

        ComandaItem item = consumeEssence(ComandaItem.forMenuSession(tier.sku(), promo ? BigDecimal.ZERO : tier.preco(),
                "2º rosh " + tier.nome() + (promo ? " (duplo rosh)" : ""), ConsumptionMode.ROSH_EXTRA, promo,
                sessionItemId, notes, SessionProgress.queued(sessao.isPayLater()), null), sabores, comanda,
                username);
        return comandaRepository.save(comanda.withAddedItem(item));
    }

    /** PDV-F024 — ver {@link #catalogItemsEnabled}. */
    private void requireCatalogItemsAllowed(Comanda comanda) {
        if (!catalogItemsEnabled) {
            throw new CatalogItemNotAllowedOnTableException(comanda.id());
        }
    }

    private SessionMenuService requireSessionMenu() {
        if (sessionMenu == null) {
            throw new IllegalStateException("cardápio de sessão não configurado neste ComandaService");
        }
        return sessionMenu;
    }

    /** Essência obrigatória (é o que a casa quer saber depois) e o vaso, na nota da linha. */
    private String sessionNotes(String essencia, boolean vasoGrande) {
        if (essencia == null || essencia.isBlank()) {
            throw new SessionEssenceRequiredException("essência");
        }
        String notes = essencia.trim() + (vasoGrande ? ComandaItem.VASO_GRANDE_NOTE_SUFFIX : "");
        validateNotes(notes);
        return notes;
    }

    /**
     * PDV-F042 — resolve e valida o sabor do catálogo escolhido para a sessão. Nulo sem SKU (sessão
     * só em texto, como antes). Recusa o que não é sabor de sessão — isqueiro, kit — com o mesmo
     * {@code NOT_A_SESSION_PRODUCT} de PDV-C020, e a base de um produto com variações: a lata e o
     * saldo são por sabor.
     *
     * <p>PDV-F049 — é por aqui que passa todo sabor escolhido (sessão, repetir, rosh extra, sabor do
     * 2º rosh), e por isso a trava do texto livre mora aqui. O 2º rosh pendente não chega a chamar.</p>
     */
    private EstoqueUseCase.CatalogSaleInfo resolveEssence(String essenceSku) {
        if (essenceSku == null || essenceSku.isBlank()) {
            if (!freeTextEssenceAllowed) {
                throw new SessionEssenceSkuRequiredException();
            }
            return null;
        }
        EstoqueUseCase.CatalogSaleInfo info = estoqueUseCase.resolveSaleInfo(essenceSku);
        if (!info.sessionProduct() || info.kit()) {
            throw new NotASessionProductException(essenceSku, ConsumptionMode.SESSAO.name());
        }
        if (info.parentWithVariants()) {
            throw new EssenceMustBeFlavorException(essenceSku);
        }
        return info;
    }

    /**
     * PDV-F051 — os sabores do catálogo da linha: nenhum (texto), um, ou dois na sessão mesclada, cada
     * um como SKU → {@code CatalogSaleInfo}. Tudo validado antes de qualquer gravação: o 2º sabor exige
     * o 1º e tem de ser outro. (Par em vez de record próprio: tipo aninhado em {@code core.service}
     * fere a regra de HexagonalArchitectureTest.)
     */
    private List<Map.Entry<String, EstoqueUseCase.CatalogSaleInfo>> resolveFlavors(String essenceSku,
            String essenceSku2) {
        if (!hasText(essenceSku2)) {
            EstoqueUseCase.CatalogSaleInfo info = resolveEssence(essenceSku);
            return info == null ? List.of() : List.of(Map.entry(essenceSku, info));
        }
        if (!hasText(essenceSku)) {
            throw new SessionEssenceSkuRequiredException();
        }
        if (essenceSku.equals(essenceSku2)) {
            throw new SameFlavorMixException(essenceSku);
        }
        return List.of(Map.entry(essenceSku, resolveEssence(essenceSku)),
                Map.entry(essenceSku2, resolveEssence(essenceSku2)));
    }

    /**
     * PDV-F050 — a faixa da linha sai da essência: a da ficha de cada sabor, se ativa; senão a do
     * pedido ({@code requestTierId}) e, faltando ela, {@code fallbackTierId} (a da sessão-pai, no
     * rosh). Na mescla (PDV-F051), a de maior preço. Sem sabor do catálogo, vale a do pedido.
     *
     * @throws SessionTierRequiredException sem faixa de onde tirar
     */
    private SessionTier tierFor(SessionMenuService menu, Long requestTierId, Long fallbackTierId,
            List<Map.Entry<String, EstoqueUseCase.CatalogSaleInfo>> sabores) {
        Long pedida = requestTierId != null ? requestTierId : fallbackTierId;
        SessionTier escolhida = null;
        for (Map.Entry<String, EstoqueUseCase.CatalogSaleInfo> sabor : sabores) {
            SessionTier tier = menu.findActiveTier(sabor.getValue().sessionTierId()).orElse(null);
            if (tier == null) {
                if (pedida == null) {
                    throw new SessionTierRequiredException(sabor.getKey());
                }
                tier = menu.requireActiveTier(pedida);
            }
            if (escolhida == null || tier.preco().compareTo(escolhida.preco()) > 0) {
                escolhida = tier;
            }
        }
        if (escolhida != null) {
            return escolhida;
        }
        if (pedida == null) {
            throw new SessionTierRequiredException(null);
        }
        return menu.requireActiveTier(pedida);
    }

    /**
     * O texto da essência: o digitado, ou — escolhido só do catálogo — o nome do produto. Na mescla
     * (PDV-F051), "nome1 + nome2"; dois sabores do mesmo produto têm o mesmo nome, e aí vão os SKUs.
     */
    private static String essenceText(String typed,
            List<Map.Entry<String, EstoqueUseCase.CatalogSaleInfo>> sabores) {
        if (hasText(typed) || sabores.isEmpty()) {
            return typed;
        }
        if (sabores.size() == 1) {
            return sabores.get(0).getValue().productName();
        }
        String nome1 = sabores.get(0).getValue().productName();
        String nome2 = sabores.get(1).getValue().productName();
        return Objects.equals(nome1, nome2)
                ? nome1 + " (" + sabores.get(0).getKey() + " + " + sabores.get(1).getKey() + ")"
                : nome1 + " + " + nome2;
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    /**
     * PDV-F042 — tira do estoque a essência da sessão e carimba o sabor na linha. Com lata
     * configurada consome um USO da lata aberta do sabor (abrindo outra com {@code SAIDA} quando a
     * atual acabou); sem lata, a escolha veio da prateleira de venda e sai uma unidade como uso da
     * loja — o mesmo critério de {@code addItem}, decidido pelo produto e não pela tela.
     */
    private ComandaItem consumeEssence(ComandaItem item,
            List<Map.Entry<String, EstoqueUseCase.CatalogSaleInfo>> sabores, Comanda comanda, String username) {
        if (sabores.isEmpty()) {
            return item;
        }
        Map.Entry<String, EstoqueUseCase.CatalogSaleInfo> primeiro = sabores.get(0);
        OpenPackage lata = consumeOne(primeiro, comanda, username);
        if (lata != null) {
            item = item.withPackageCounter(lata.uses(), lata.sessionsPerUnit());
        }
        item = item.withEssence(primeiro.getKey());
        // PDV-F051 — o 2º sabor da mescla: 1 uso da lata dele também, na mesma transação. Faltou lata
        // (SALAO_SEM_ESTOQUE) em qualquer um, a exceção desfaz os dois. O contador da linha é o do 1º.
        if (sabores.size() > 1) {
            Map.Entry<String, EstoqueUseCase.CatalogSaleInfo> segundo = sabores.get(1);
            item = item.withSecondEssence(segundo.getKey(), consumeOne(segundo, comanda, username) != null);
        }
        return item;
    }

    /** Um sabor: um uso da lata (devolvida) ou, sem lata configurada, 1 unidade como uso da loja (nulo). */
    private OpenPackage consumeOne(Map.Entry<String, EstoqueUseCase.CatalogSaleInfo> sabor, Comanda comanda,
            String username) {
        try (var origem = StockMovementOriginContext.open(StockMovementOrigin.comanda(comanda.id()))) {
            if (sabor.getValue().consumesOpenPackage()) {
                return estoqueUseCase.consumeSession(sabor.getKey(), comanda.warehouseCode(), BigDecimal.ONE,
                        username);
            }
            estoqueUseCase.adjustStock(sabor.getKey(), comanda.warehouseCode(), MovementType.SAIDA, BigDecimal.ONE,
                    "Uso da loja — sessão da comanda #" + comanda.id(), username);
            return null;
        }
    }

    /** PDV-F061 — a faixa da linha, ou nulo na sessão de itens pessoais sem faixa ({@code SESS-PESSOAL}). */
    private static Long tierIdOrNull(ComandaItem sessao) {
        return sessao.sessionTierId();
    }

    /**
     * PDV-F061 — o que o cliente já comprou na sessão {@code origem}: os pacotes ligados a ela e os
     * sabores dela (a origem pode ser uma repetição, sem pacote próprio).
     */
    private static Set<String> purchasedEssences(Comanda comanda, ComandaItem origem) {
        Set<String> skus = new LinkedHashSet<>();
        packagesOf(comanda, origem.id()).forEach(p -> skus.add(p.sku()));
        if (origem.essenceSku() != null) {
            skus.add(origem.essenceSku());
        }
        if (origem.essenceSku2() != null) {
            skus.add(origem.essenceSku2());
        }
        return skus;
    }

    /** A faixa de uma linha de sessão vem do SKU sintético {@code SESS-{id}}. */
    private static Long tierIdOf(ComandaItem sessao) {
        try {
            return Long.valueOf(sessao.sku().substring(SessionTier.SKU_PREFIX.length()));
        } catch (RuntimeException e) {
            throw new IllegalStateException("linha de sessão com SKU fora do padrão: " + sessao.sku(), e);
        }
    }

    /** Id da linha que o save acabou de gerar — a que não existia antes. */
    private static Long newItemId(Comanda before, Comanda after) {
        Set<Long> antes = before.items().stream().map(ComandaItem::id).filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return after.items().stream().map(ComandaItem::id)
                .filter(id -> id != null && !antes.contains(id))
                .max(Long::compareTo)
                .orElseThrow(() -> new IllegalStateException("linha de sessão gravada sem id"));
    }

    /** PDV-F021 — devolve à casa os utensílios das linhas de sessão informadas. */
    private void releaseSessionAssets(List<ComandaItem> items) {
        if (sessionMenu == null) {
            return;
        }
        List<Long> ids = items.stream()
                .filter(i -> i.mode() == ConsumptionMode.SESSAO && i.id() != null)
                .map(ComandaItem::id)
                .toList();
        if (!ids.isEmpty()) {
            sessionMenu.release(ids);
        }
    }

    @Override
    @Transactional
    public Comanda removeItem(Long comandaId, Long itemId, String username) {
        return removeItem(comandaId, itemId, username, null);
    }

    @Override
    @Transactional
    public Comanda removeItem(Long comandaId, Long itemId, String username, String reason) {
        // PDV-C008 — quarto caminho de mutação, e portanto quarta leitura travada. Sem ela,
        // remover e fechar em paralelo devolveriam ao estoque um item que o outro caminho acabou
        // de cobrar no pedido.
        Comanda comanda = getComandaForUpdate(comandaId);
        // PDV-F010: mesa compartilhada — ver PdvService.requireOpenSession. Mesmo critério de
        // addItem e cancelComanda: a sessão de ORIGEM tem que estar aberta, porque é o depósito
        // dela que recebe a devolução.
        pdvService.requireOpenSession(comanda.sessionId());
        requireOpen(comanda);

        ComandaItem alvo = comanda.items().stream()
                .filter(i -> itemId != null && itemId.equals(i.id()))
                .findFirst()
                .orElseThrow(() -> new ComandaItemNotFoundException(itemId, comandaId));
        // PDV-C023 — linha já cobrada pertence a um pedido pago: tirá-la da comanda liberaria o
        // utensílio de uma sessão que pode estar na mesa e, no catálogo, devolveria ao estoque
        // mercadoria vendida. Quem quer desfazer uma venda paga reembolsa o pedido.
        if (!alvo.isOpen()) {
            throw new ItemNotOpenInComandaException(comandaId, List.of(itemId));
        }
        // PDV-F061 — o pacote da compra de essência sai junto com a sessão, nunca sozinho.
        if (alvo.isPackageLine()) {
            throw new SessionLinkedLineException(itemId);
        }
        // PDV-F019 — linha de kit sai só com o pacote inteiro.
        if (alvo.inKit()) {
            throw new KitItemRemovalNotAllowedException(itemId, alvo.kitBundleId());
        }
        // PDV-C036 — sessão já servida e não paga não se apaga: é desistência, com motivo.
        if (alvo.requiresWithdrawal()) {
            return withdrawSession(comanda, alvo, reason, username);
        }

        // A troca sai junto (é cortesia e não existe sem a sessão); o sabor extra barra, porque
        // pode estar cobrado — ver o javadoc de Comanda.withRemovedItem.
        List<ComandaItem> cobradasPenduradas = comanda.chargedChildrenOf(itemId);
        if (!cobradasPenduradas.isEmpty()) {
            throw new LinkedItemIsChargedException(itemId,
                    cobradasPenduradas.stream().map(ComandaItem::id).toList());
        }

        // Sem checagem de "última linha": comanda vazia é estado legítimo — é como ela nasce, e o
        // COMANDA_EMPTY do fechamento já barra fechá-la assim.
        return comandaRepository.save(recalculatePromotions(withoutLine(comanda, alvo,
                "Remoção de item da comanda #" + comandaId, username)));
    }

    /**
     * Tira a linha (e o que sai junto com ela) da comanda, devolvendo estoque e utensílios e acertando
     * o grupo do rosh. Não salva. Comum à remoção de item e ao desfazer do duplo (PDV-F055).
     */
    private Comanda withoutLine(Comanda comanda, ComandaItem alvo, String motivo, String username) {
        Long itemId = alvo.id();
        // Captura ANTES de remover: depois da remoção a comanda não sabe mais quais linhas saíram,
        // e são elas que precisam ter o estoque devolvido.
        List<ComandaItem> removidas = comanda.itemsRemovedWith(itemId);
        Comanda semItem = comanda.withRemovedItem(itemId);

        // Devolve o que cada linha removida havia debitado — mesma ENTRADA de cancelComanda. A
        // cortesia também volta: ela não foi cobrada, mas a essência tinha saído do estoque.
        for (ComandaItem removida : removidas) {
            undoStock(comanda.id(), removida, comanda.warehouseCode(), motivo, username);
        }
        // PDV-F021 — sessão removida devolve os utensílios à casa.
        releaseSessionAssets(removidas);
        // PDV-F064 — sessão com a essência do cliente removida: o uso do pacote deixa de contar.
        reverseCustomerPackageUses(removidas);
        // PDV-C027 — rosh removido: o grupo dele se acerta como num recolhimento. Sem isto, removido
        // o último rosh ativo de uma sessão já recolhida, o vaso ficava preso até a mesa fechar.
        Long raizDoRosh = alvo.mode() == ConsumptionMode.ROSH_EXTRA ? alvo.linkedItemId() : null;
        if (raizDoRosh != null && semItem.items().stream().anyMatch(i -> raizDoRosh.equals(i.id()))) {
            semItem = settleSessionGroup(semItem, raizDoRosh, Instant.now());
        }
        return semItem;
    }

    /**
     * PDV-C036 — a desistência de uma sessão servida. Apagar a linha (o caminho até aqui) era dar o
     * narguilé de graça só com {@code PDV_COMANDA_MANAGE} — uma cortesia sem a alçada de cortesia — e a
     * linha sumia do histórico e da conta de desistidas. Decisão do dono (2026-10-08): motivo
     * obrigatório, e a linha fica, recolhida e a R$ 0, com quem registrou.
     *
     * <p>O rosh ligado ainda no salão barra: ele usa o mesmo narguilé, e o vaso voltaria à casa em uso.
     * O rosh na fila se remove pela via comum (não foi servido); o servido também desiste.</p>
     */
    private Comanda withdrawSession(Comanda comanda, ComandaItem alvo, String reason, String username) {
        if (reason == null || reason.isBlank()) {
            throw new SessionWithdrawalReasonRequiredException(alvo.id());
        }
        if (alvo.mode() == ConsumptionMode.SESSAO) {
            List<Long> roshsAtivos = comanda.items().stream()
                    .filter(i -> alvo.id().equals(i.linkedItemId()) && i.isActiveSession())
                    .map(ComandaItem::id)
                    .toList();
            if (!roshsAtivos.isEmpty()) {
                throw new LinkedSessionStillActiveException(alvo.id(), roshsAtivos);
            }
        }
        Instant agora = Instant.now();
        Comanda desistida = comanda.withWithdrawnItem(alvo.id(), reason.trim(), username, agora);
        // PDV-F064 — a desistência estorna o uso do pacote do cliente: a sessão não foi aproveitada.
        reverseCustomerPackageUses(List.of(alvo));
        // Mesmo acerto do recolhimento: o vaso volta quando o grupo inteiro saiu do salão, e a fila anda.
        Long raiz = alvo.mode() == ConsumptionMode.SESSAO ? alvo.id() : alvo.linkedItemId();
        return comandaRepository.save(recalculatePromotions(settleSessionGroup(desistida, raiz, agora)));
    }

    /** PDV-F064 — estorna o uso do pacote do cliente das sessões {@code ESSENCIA_CLIENTE} entre as linhas. */
    private void reverseCustomerPackageUses(List<ComandaItem> linhas) {
        List<Long> ids = linhas.stream()
                .filter(i -> i.id() != null && i.mode() == ConsumptionMode.SESSAO
                        && i.effectiveModality() == SessionModality.ESSENCIA_CLIENTE)
                .map(ComandaItem::id)
                .toList();
        if (!ids.isEmpty()) {
            requireEssenciaCliente().reverseUses(ids);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Comanda getComanda(Long comandaId) {
        return comandaRepository.findById(comandaId)
                .orElseThrow(() -> new ComandaNotFoundException(comandaId));
    }

    /**
     * PDV-C008 — leitura travada para os três caminhos que mudam a comanda. A consulta de tela
     * (`GET /pdv/comandas/{id}`) continua usando {@link #getComanda}: travar linha para exibir
     * seguraria a mesa enquanto alguém apenas olha.
     */
    private Comanda getComandaForUpdate(Long comandaId) {
        return comandaRepository.findByIdForUpdate(comandaId)
                .orElseThrow(() -> new ComandaNotFoundException(comandaId));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<Comanda> listOpenComandas(Long sessionId, String warehouseCode, int page, int size) {
        return comandaRepository.findOpen(sessionId, warehouseCode, page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Comanda> listOpenComandasByCustomer(Long customerId) {
        List<Long> ids = comandaRepository.findOpenIdsByCustomerId(customerId);
        return ids.isEmpty() ? List.of() : comandaRepository.findAllByIds(ids);
    }

    @Override
    @Transactional(readOnly = true)
    public Set<Long> findOpenComandaIds(java.util.Collection<Long> comandaIds) {
        return comandaIds == null || comandaIds.isEmpty() ? Set.of() : comandaRepository.findOpenIdsAmong(comandaIds);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Comanda> listComandasByIds(List<Long> comandaIds) {
        return comandaIds == null || comandaIds.isEmpty() ? List.of() : comandaRepository.findAllByIds(comandaIds);
    }

    /** Sobrescrita só para levar o {@code @Transactional} — o default da interface chamaria por {@code this}. */
    @Override
    @Transactional
    public Order closeComanda(Long comandaId, List<PaymentCommand> payments, BigDecimal discountAmount,
            boolean applyServiceFee, List<Long> itemIds, String username) {
        return closeComanda(comandaId, payments, discountAmount, applyServiceFee, itemIds, BigDecimal.ZERO, username);
    }

    /** Sobrescrita só para levar o {@code @Transactional} — o default da interface chamaria por {@code this}. */
    @Override
    @Transactional
    public Order closeComanda(Long comandaId, List<PaymentCommand> payments, BigDecimal discountAmount,
            boolean applyServiceFee, List<Long> itemIds, BigDecimal cashbackToRedeem, String username) {
        return closeComanda(comandaId, payments, discountAmount, applyServiceFee, itemIds, cashbackToRedeem,
                PdvUseCase.BossDiscountRequest.legacy(), username);
    }

    @Override
    @Transactional
    public Order closeComanda(Long comandaId, List<PaymentCommand> payments, BigDecimal discountAmount,
            boolean applyServiceFee, List<Long> itemIds, BigDecimal cashbackToRedeem,
            PdvUseCase.BossDiscountRequest bossDiscount, String username) {
        PdvUseCase.BossDiscountRequest boss = bossDiscount == null ? PdvUseCase.BossDiscountRequest.legacy()
                : bossDiscount;
        // Exclusividade: na mesma conta é OU o desconto do chefe OU o resgate de cashback.
        if (boss.percent() != null && cashbackToRedeem != null && cashbackToRedeem.signum() > 0) {
            throw new BenefitConflictException();
        }
        // O desconto do chefe é do fechamento da conta inteira: a conta dividida não leva.
        if (boss.percent() != null && itemIds != null && !itemIds.isEmpty()) {
            throw new DiscountLimitExceededException(
                    "Desconto do chefe só no fechamento da conta inteira da mesa, não na conta dividida.");
        }
        // 2 casas antes do rateio: DiscountProration fecha no centavo e não sabe distribuir 0,005.
        discountAmount = Money.of(discountAmount);
        // PDV-C008 — ver getComandaForUpdate. É aqui que a trava mais importa: sem ela, dois
        // fechamentos concorrentes da mesma mesa gerariam dois pedidos concluídos dos mesmos itens.
        Comanda comanda = getComandaForUpdate(comandaId);
        requireOpen(comanda);
        // PDV-F017 — "vazia" passou a significar "sem linha em aberto". Uma comanda cujas linhas já
        // foram todas cobradas em fechamentos parciais não deveria nem chegar aqui (o último
        // fechamento a encerra), mas a checagem é a rede de segurança.
        if (comanda.openItems().isEmpty()) {
            throw new ComandaEmptyException(comandaId);
        }
        // O escopo deste fechamento: as linhas escolhidas, ou todas as abertas quando o cliente não
        // escolhe. Daqui para baixo NADA olha comanda.items() de novo — desconto, taxa, pagamento e
        // cashback são todos sobre o escopo, e misturar as duas leituras é o erro que faria o
        // cliente da primeira conta pagar o consumo da mesa inteira.
        List<ComandaItem> escopo = resolveClosingScope(comanda, itemIds);
        boolean partial = itemIds != null && !itemIds.isEmpty();
        // PDV-F023 — fechar sem itemIds encerra a mesa, e encerrar com narguilé no salão liberaria
        // utensílio que continua em uso. Cancelar segue permitido.
        if (!partial && comanda.hasActiveSession()) {
            throw new SessionNotCollectedException(comandaId);
        }
        // PDV-F010, decisão do dono: quando B fecha a mesa aberta por A, o pedido entra na gaveta
        // de B — o dinheiro pertence a quem o recebeu, e é a conferência de B que precisa fechar no
        // fim do turno. Também é o que impede o pedido de cair numa sessão que A já encerrou.
        // Sem sessão aberta não há como receber: getCurrentSession recusa com 409.
        CashRegisterSession receivingSession = pdvService.getCurrentSession(username);
        // PDV-C035 — o pedido vai para esta sessão: trava compartilhada e releitura, para um
        // fechamento de caixa concorrente não deixar o pagamento num caixa já fechado.
        pdvService.requireOpenSession(receivingSession.id());
        // Comanda só de cortesias não fecha — irmã de COMANDA_EMPTY. Pelo desenho da feature a
        // cortesia é sempre acessória de uma sessão paga, então total zero aqui é erro de
        // lançamento, e fechá-lo geraria um pedido concluído de R$ 0 que ninguém revisaria.
        if (escopo.stream().allMatch(ComandaItem::courtesy)) {
            throw new ComandaOnlyCourtesyException(comandaId);
        }

        // PDV-F014 — o desconto é pedido sobre a conta ("tira 20 reais"), mas o modelo guarda
        // desconto POR ITEM: Order.discountAmount é a soma dos itens, e é sobre o líquido de cada
        // item que o cashback é creditado e a margem calculada. Ratear é o que impede a casa de
        // pagar cashback sobre dinheiro que não recebeu e de ver margem cheia numa venda abatida.
        // A cortesia absorve zero por construção — a proporção de uma linha de valor zero é zero.
        //
        // PDV-F019 — a base do rateio é o LÍQUIDO do desconto de kit: a linha de kit já vem abatida,
        // e ratear sobre o bruto poderia dar a ela mais desconto total que o valor dela.
        //
        // Cashback × desconto do chefe — a base é só a das linhas ELEGÍVEIS: a linha de categoria fora dos
        // benefícios (cigarros, palheiros…) entra com zero, e por isso recebe zero do rateio por construção.
        List<BigDecimal> lineAmounts = escopo.stream()
                .map(i -> i.benefitsExcluded() ? BigDecimal.ZERO : i.netSubtotal())
                .toList();
        // PDV-C016 — desconto maior que a conta é recusado AQUI, com código próprio. distribute()
        // já recusava (não há como ratear um abatimento maior que a soma das linhas sem violar a
        // invariante de OrderItem), mas com IllegalArgumentException, que o handler global achata
        // num 400 genérico. E o problema maior é a ORDEM: o rateio roda ANTES de
        // requireDiscountWithinLimit, então o desconto absurdo nunca chegava ao
        // 409 DISCOUNT_LIMIT_EXCEEDED que a tela já trata — pedir 11% dava um erro acionável,
        // pedir o dobro da conta dava "Requisição inválida". A checagem fica no service e não
        // dentro de distribute: aquela é função pura de aritmética, e o vocabulário de erro do PDV
        // não é dela.
        BigDecimal eligibleBill = lineAmounts.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (discountAmount != null && discountAmount.signum() > 0) {
            if (eligibleBill.signum() == 0) {
                throw new DiscountLimitExceededException(
                        "Desconto do chefe não incide sobre itens fora dos benefícios (cigarros, palheiros…).");
            }
            if (discountAmount.compareTo(eligibleBill) > 0) {
                throw new DiscountExceedsBillException(comandaId, discountAmount, eligibleBill);
            }
        }
        // O percentual sobre a base elegível (ou, no legado sem percentual, o teto). Antes do rateio, que só
        // distribui o que já passou pela regra.
        int eligibleLines = (int) lineAmounts.stream().filter(a -> a.signum() > 0).count();
        pdvService.requireBossDiscount(boss,
                discountAmount == null ? BigDecimal.ZERO : discountAmount, eligibleBill, eligibleLines);
        List<BigDecimal> lineDiscounts = DiscountProration.distribute(lineAmounts, discountAmount);

        // Cada ComandaItem já tem preço e custo congelados no lançamento — vira OrderItem por
        // reconstituição (of), NUNCA por fromCatalog de novo: reprecificar aqui repreçaria em
        // silêncio itens que o cliente já consumiu, se o catálogo mudou nas horas em que a
        // comanda ficou aberta. Com o open rosh isso ficou ainda mais crítico: fromCatalog
        // resolveria pelo SKU da variação e cobraria o preço do sabor no lugar do valor fixo.
        List<OrderItem> orderItems = new ArrayList<>(escopo.size());
        // PDV-C052 — uma consulta de taxa por SKU distinto, não por linha: toda linha de sessão pedia
        // a mesma taxa da categoria "Sessão" de novo.
        Map<String, Optional<CashbackRate>> rates = new HashMap<>();
        for (int i = 0; i < escopo.size(); i++) {
            ComandaItem item = escopo.get(i);
            // CRM-F003, mesma regra do balcão (PdvService.registerSale): a taxa vigente é resolvida
            // e CARIMBADA no pedido, para mudar a taxa amanhã não reescrever o cashback de hoje.
            // Sem isto o cliente vinculado na abertura chega ao pedido e não ganha nada — o
            // recordEarnedForOrder lá embaixo é chamado, mas não acha item nenhum com valor a
            // lançar. Cortesia não precisa de exceção: o ganho é sobre o líquido, e o líquido dela
            // é zero por construção.
            // PDV-F021 — sessão do cardápio não tem produto: a taxa sai da categoria "Sessão" (ou da
            // global), sem ir ao catálogo, que não conhece o SKU sintético.
            CashbackRate rate = rates.computeIfAbsent(item.mode().isCatalogLine() + "|" + item.sku(),
                    k -> Optional.ofNullable(item.mode().isCatalogLine()
                            ? cashbackUseCase.resolveApplicableRate(item.sku())
                            : cashbackUseCase.resolveApplicableRate(item.sku(), SESSION_CASHBACK_CATEGORY)))
                    .orElse(null);
            // PDV-F011: notes e surchargeAmount atravessam junto com mode/courtesy. A nota porque
            // "qual pinça saiu com aquela mesa" é pergunta feita DEPOIS do fechamento; o acréscimo
            // porque não dá para reconstruí-lo do unitPrice, que já é a soma.
            // Promoção por quantidade: já está em lineDiscount(); aqui só atravessa o detalhamento.
            // V198 — linha fora dos benefícios: taxa zero, qualquer que seja a resolvida.
            BigDecimal percent = item.benefitsExcluded() ? BigDecimal.ZERO : rate == null ? null : rate.percent();
            orderItems.add(OrderItem.of(null, item.sku(), item.quantity(), item.unitPrice(), item.costPrice(),
                    lineDiscounts.get(i).add(item.lineDiscount()), percent,
                    item.productName(), item.mode(),
                    item.courtesy(), item.notes(), item.surchargeAmount(),
                    // PDV-F024 — o carvão atravessa como o notes: só registro.
                    item.setup() == null || item.setup().charcoal() == null ? null
                            : item.setup().charcoal().name(),
                    item.promotionId(), item.promotionName(), item.promotionDiscount(), item.benefitsExcluded()));
        }

        // O canal é imutável: o pedido da mesa precisa NASCER MESA, não virar depois. O depósito
        // continua sendo o da comanda (é de lá que o estoque saiu, item a item), mesmo quando quem
        // fecha é de outra gaveta.
        Order order = Order.openMesa(receivingSession.id(), comanda.warehouseCode(), comanda.customerId(),
                comandaId, comanda.tableOrCustomerLabel(), orderItems)
                .withBossDiscountPercent(boss.percent());
        // O teto do desconto de conta já foi conferido acima (requireBossDiscount, sobre a base elegível).
        // O desconto de kit, de promoção e o da compra na loja (lineDiscount) não são concedidos aqui e
        // ficam fora dele, como sempre ficaram (PDV-F019, PDV-F060).

        // PDV-F015 — a taxa entra por último, sobre o LÍQUIDO: os 10% incidem sobre o que o cliente
        // de fato vai pagar pela mercadoria, não sobre o valor antes do abatimento. Cobrar serviço
        // sobre um desconto que a casa acabou de conceder seria devolver parte dele com a outra mão.
        // PDV-F023 — a sessão de narguilé nunca leva taxa: a base são só as linhas de catálogo.
        // PDV-F060 — a compra na loja também não: é compra de loja, não consumo de salão.
        if (applyServiceFee) {
            Set<Integer> semTaxa = new HashSet<>();
            for (int i = 0; i < escopo.size(); i++) {
                // PDV-F061 — o pacote da compra de essência é parte da sessão: como ela, não leva taxa.
                if (escopo.get(i).storePurchase() || escopo.get(i).sessionLink() != null) {
                    semTaxa.add(i);
                }
            }
            order = order.withServiceFeeOnCatalogLines(serviceFeePercent, semTaxa);
        }
        // V186 — resgate de cashback do cliente da comanda, depois da taxa (que é sobre as linhas e
        // não encolhe) e antes de validar o pagamento. Conta dividida: o teto é sobre este escopo.
        if (cashbackToRedeem != null && cashbackToRedeem.signum() > 0) {
            cashbackUseCase.validateRedemption(comanda.customerId(), order.eligibleMerchandiseNet(), cashbackToRedeem);
            order = order.withCashbackRedeemed(cashbackToRedeem);
        }

        // Valida contra totalPayable, não contra netAmount: o cliente paga a mercadoria MAIS a
        // taxa, e o troco sai dessa conta. É o único lugar do módulo em que os dois números diferem.
        BigDecimal changeAmount = pdvService.validatePaymentsAndComputeChange(payments, order.totalPayable());
        // CRM-F010 — marcar na mesa segue a regra do balcão: VIP, prazo, limite, sem vencido. A taxa
        // de serviço e o desconto já incidiram — o MARCADO cobre o que sobrou a pagar. O limite é o de
        // MESA (o recebível nasce com comanda_id).
        pdvService.validateOnAccount(comanda.customerId(), OnAccountChannel.MESA, payments);

        // Sem novo adjustStock aqui: o estoque já saiu item a item em addItem.
        Order saved = orderRepository.save(
                order.concluded(orderRepository.nextOrderNumber(), changeAmount, Instant.now()));
        for (PaymentCommand payment : payments) {
            orderPaymentRepository.save(PdvService.toPaymentLine(saved.id(), payment));
        }
        pdvService.recordReceivableIfOnAccount(saved, comandaId, payments, username);
        cashbackUseCase.redeemForOrder(saved);
        cashbackUseCase.recordEarnedForOrder(saved);

        // PDV-F017 — marca as linhas cobradas e só ENCERRA a mesa quando não sobra nenhuma aberta.
        // Enquanto sobra, a comanda continua ABERTA com order_id nulo, que é exatamente o que o
        // ck_comanda_status_consistency da V104 exige — por isso a conta dividida não precisou de
        // status novo nem de migration no cabeçalho.
        List<Long> escopoIds = escopo.stream().map(ComandaItem::id).toList();
        Comanda cobrada = comanda.withItemsClosedIn(saved.id(), escopoIds);
        // PDV-F023 — fechamento parcial NUNCA encerra a mesa nem libera utensílio, mesmo levando a
        // última linha aberta: com a sessão paga no lançamento, toda sessão é a última linha aberta,
        // e a mesa fecharia com o narguilé ainda nela. Quem libera é o RECOLHIDO; quem encerra é o
        // close sem itemIds ou o finish.
        if (partial) {
            // PDV-F027 — a sessão paga agora sai de AGUARDANDO_PAGAMENTO e vai ao preparo.
            comandaRepository.save(cobrada.withSessionsPaid(escopoIds, Instant.now()));
            return saved;
        }
        releaseSessionAssets(escopo);
        comandaRepository.save(cobrada.closed(saved.id(), Instant.now()));
        comandaRepository.recordClosing(comandaId, username, null);
        return saved;
    }

    /**
     * As linhas que este fechamento cobra (PDV-F017): as escolhidas, ou todas as abertas quando
     * {@code itemIds} vem nulo/vazio — o caminho de sempre, que precisa continuar idêntico.
     *
     * <p>A validação de vínculo é o que impede a conta dividida de partir um consumo ao meio: um
     * {@code OPEN_ROSH} e as {@code TROCA}/{@code SABOR_EXTRA} pendurados nele saem juntos ou não
     * saem. Checa nos dois sentidos porque as duas seleções erradas são igualmente fáceis de fazer
     * na tela — marcar a troca sem a sessão, ou a sessão sem a troca.</p>
     */
    private List<ComandaItem> resolveClosingScope(Comanda comanda, List<Long> itemIds) {
        // PDV-C036 — a desistência não é cobrada nem vai ao cupom como linha de R$ 0.
        List<ComandaItem> abertas = comanda.openItems().stream().filter(i -> !i.isWithdrawn()).toList();
        if (itemIds == null || itemIds.isEmpty()) {
            return abertas;
        }
        Set<Long> escolhidos = new LinkedHashSet<>(itemIds);
        Set<Long> abertosIds = abertas.stream().map(ComandaItem::id).collect(Collectors.toSet());
        List<Long> invalidos = escolhidos.stream().filter(id -> !abertosIds.contains(id)).toList();
        if (!invalidos.isEmpty()) {
            throw new ItemNotOpenInComandaException(comanda.id(), invalidos);
        }

        List<Long> faltando = new ArrayList<>();
        for (ComandaItem item : abertas) {
            boolean dentro = escolhidos.contains(item.id());
            // Filha dentro exige o pai dentro — se o pai ainda estiver aberto. PDV-F023: o rosh extra
            // lançado depois de a sessão ter sido paga tem o pai já cobrado, e cobra sozinho.
            if (dentro && item.linkedItemId() != null && !escolhidos.contains(item.linkedItemId())
                    && abertosIds.contains(item.linkedItemId())) {
                faltando.add(item.linkedItemId());
            }
            // Pai dentro exige toda filha ainda aberta dentro.
            if (!dentro && item.linkedItemId() != null && escolhidos.contains(item.linkedItemId())) {
                faltando.add(item.id());
            }
        }
        if (!faltando.isEmpty()) {
            throw new LinkedItemMustCloseTogetherException(comanda.id(), faltando.stream().distinct().toList());
        }
        return abertas.stream().filter(i -> escolhidos.contains(i.id())).toList();
    }

    /** PDV-F023 — encerra a mesa já toda paga. Ver {@link ComandaUseCase#finishComanda}. */
    @Override
    @Transactional
    public Comanda finishComanda(Long comandaId, String username) {
        Comanda comanda = getComandaForUpdate(comandaId);
        requireOpen(comanda);
        if (comanda.items().isEmpty()) {
            // Mesa sem consumo nenhum não tem pedido a pendurar no cabeçalho — a saída é cancelar.
            throw new ComandaEmptyException(comandaId);
        }
        // PDV-C042 — cortesia em aberto não é dívida: o rosh grátis lançado depois do pagamento não
        // tem o que cobrar, e contá-lo aqui deixava a mesa (e, por PDV-C005, o caixa) sem saída.
        if (!comanda.owedItems().isEmpty()) {
            throw new ComandaHasOpenItemsException(comandaId);
        }
        if (comanda.hasActiveSession()) {
            throw new SessionNotCollectedException(comandaId);
        }
        // Só cortesia e nada cobrado: não há pedido para o cabeçalho. É o mesmo erro do close.
        Long lastOrderId = comanda.lastChargedOrderId()
                .orElseThrow(() -> new ComandaOnlyCourtesyException(comandaId));
        // Tudo recolhido já liberou os utensílios; a chamada cobre linha anterior à V132.
        releaseSessionAssets(comanda.items());
        Comanda finished = comandaRepository.save(comanda.closed(lastOrderId, Instant.now()));
        comandaRepository.recordClosing(comandaId, username, null);
        return finished;
    }

    /**
     * PDV-F023 — avança o status de uma sessão. Ver {@link ComandaUseCase#updateSessionStatus}.
     *
     * <p>Ao recolher, os utensílios só voltam quando o <b>grupo</b> inteiro (a sessão e os roshs
     * ligados a ela) está recolhido: o 2º rosh usa o mesmo narguilé. E a próxima linha da fila do
     * mesmo grupo é promovida, começando o tempo de mesa dela (PDV-F027: fila por narguilé).</p>
     */
    @Override
    @Transactional
    public Comanda updateSessionStatus(Long comandaId, Long itemId, SessionStatus status, String username) {
        Comanda comanda = getComandaForUpdate(comandaId);
        requireOpen(comanda);
        ComandaItem item = comanda.items().stream()
                .filter(i -> itemId != null && itemId.equals(i.id()))
                .findFirst()
                .orElseThrow(() -> new ComandaItemNotFoundException(itemId, comandaId));
        if (item.session() == null) {
            throw new NotASessionLineException(itemId, comandaId);
        }
        if (!item.session().status().canTransitionTo(status)) {
            throw new InvalidSessionTransitionException(itemId, item.session().status(), status);
        }
        // PDV-F044 — o 2º rosh sem sabor não tem o que preparar; quem o tira da fila é o rosh-sabor.
        if (status == SessionStatus.PREPARANDO && item.isEssencePending()) {
            throw new RoshFlavorPendingException(itemId);
        }
        // PDV-C026 — sair da fila para o preparo exige estar pago (ver isReleasedForPreparation).
        if (item.sessionStatus() == SessionStatus.NA_FILA && status == SessionStatus.PREPARANDO
                && !comanda.isReleasedForPreparation(item)) {
            throw new SessionNotPaidException(itemId);
        }
        // PDV-F063 — a sessão paga no final é recolhida como uma sessão paga (ENTREGUE → RECOLHIDO):
        // libera os utensílios, promove a fila, e o valor fica a receber na mesa até o close
        // completo ("Cobrar e encerrar") ou o parcial com a linha. O finish continua recusando a mesa
        // com linha a receber (COMANDA_HAS_OPEN_ITEMS).
        // A desistência (PREPARANDO → RECOLHIDO) não muda (PDV-F040): quem desistiu sem pagar sai
        // pela remoção da linha. A cortesia não tem o que cobrar.
        // PDV-C046 — na desistência do duplo, a raiz sai sem pagar enquanto o 2º rosh ainda está na
        // mesa (ou na fila), e a cobrança de tudo passa para ele.
        if (status == SessionStatus.RECOLHIDO && item.sessionStatus() != SessionStatus.ENTREGUE) {
            boolean raiz = item.mode() == ConsumptionMode.SESSAO;
            if (owesOnCollect(item) && !(raiz && hasActiveRosh(comanda, item.id()))) {
                throw new SessionNotPaidForCollectException(itemId);
            }
            if (item.mode() == ConsumptionMode.ROSH_EXTRA && comanda.items().stream()
                    .anyMatch(i -> i.id() != null && i.id().equals(item.linkedItemId()) && owesOnCollect(i))) {
                throw new SessionNotPaidForCollectException(itemId);
            }
        }
        Instant now = Instant.now();
        Comanda updated = comanda.withSessionStatus(itemId, status, now);

        if (status == SessionStatus.RECOLHIDO) {
            Long rootId = item.mode() == ConsumptionMode.SESSAO ? item.id() : item.linkedItemId();
            updated = settleSessionGroup(updated, rootId, now);
        }
        return comandaRepository.save(updated);
    }

    /**
     * PDV-F044 — o sabor do 2º rosh do duplo, escolhido quando a 1ª sessão acaba. Ver
     * {@link ComandaUseCase#setRoshFlavor}.
     *
     * <p>Funciona nas duas ordens, porque o front grava o sabor <b>antes</b> de recolher quando o
     * operador escolhe na hora: com a sessão-pai ainda no salão o rosh só fica pronto na fila, e o
     * recolhimento o promove ({@link #settleSessionGroup}); com ela já recolhida, o acerto do grupo
     * aqui mesmo o põe no preparo.</p>
     */
    @Override
    @Transactional
    public Comanda setRoshFlavor(Long comandaId, Long itemId, String essencia, String essenciaSku, Long tierId,
            String username) {
        return setRoshFlavor(comandaId, itemId, essencia, essenciaSku, null, tierId, username);
    }

    /** PDV-F051 — o sabor do 2º rosh, com o 2º sabor da mescla. Ver {@link ComandaUseCase#setRoshFlavor}. */
    @Override
    @Transactional
    public Comanda setRoshFlavor(Long comandaId, Long itemId, String essencia, String essenciaSku,
            String essenciaSku2, Long tierId, String username) {
        Comanda comanda = getComandaForUpdate(comandaId);
        // Baixa a lata do sabor no depósito da sessão de origem — mesmo critério de addRoshExtra.
        pdvService.requireOpenSession(comanda.sessionId());
        requireOpen(comanda);
        ComandaItem rosh = comanda.items().stream()
                .filter(i -> itemId != null && itemId.equals(i.id()))
                .findFirst()
                .orElseThrow(() -> new ComandaItemNotFoundException(itemId, comandaId));
        if (rosh.mode() != ConsumptionMode.ROSH_EXTRA) {
            throw new ItemNotRoshExtraException(itemId, comandaId);
        }
        if (!rosh.isEssencePending()) {
            throw new RoshFlavorNotPendingException(itemId);
        }
        SessionMenuService menu = requireSessionMenu();
        ComandaItem sessao = comanda.items().stream()
                .filter(i -> rosh.linkedItemId().equals(i.id()))
                .findFirst()
                .orElseThrow(() -> new NotASessionLineException(rosh.linkedItemId(), comandaId));
        // Validado antes de baixar qualquer coisa: SKU que não é sabor não toca a lata.
        List<Map.Entry<String, EstoqueUseCase.CatalogSaleInfo>> sabores = resolveFlavors(essenciaSku, essenciaSku2);
        String notes = sessionNotes(essenceText(essencia, sabores), false);
        SessionTier tier = tierFor(menu, tierId, tierIdOf(sessao), sabores);

        ComandaItem comSabor = consumeEssence(rosh.withRoshFlavor(tier.sku(), "2º rosh " + tier.nome()
                + " (duplo rosh)", notes), sabores, comanda, username);
        Comanda updated = comanda.withUpdatedItem(comSabor);
        if (!sessao.isActiveSession()) {
            updated = settleSessionGroup(updated, sessao.id(), Instant.now());
        }
        return comandaRepository.save(updated);
    }

    /** PDV-F040 — a linha paga no final ainda a cobrar: a desistência dela não sai sem pagar. */
    private static boolean owesOnCollect(ComandaItem item) {
        return item.isPayLater() && item.isOpen() && !item.courtesy();
    }

    /**
     * PDV-C046 — a sessão {@code rootId} tem um rosh ligado ainda no salão (na fila, sabor pendente
     * incluído). O recolhido e o desistido não contam: a desistência fica recolhida.
     */
    private static boolean hasActiveRosh(Comanda comanda, Long rootId) {
        return comanda.items().stream().anyMatch(i -> i.mode() == ConsumptionMode.ROSH_EXTRA
                && rootId.equals(i.linkedItemId()) && i.isActiveSession());
    }

    /** PDV-F044 — o client mandou o sabor do 2º rosh: texto ou SKU do catálogo. */
    private static boolean roshFlavorGiven(String essencia, String essenciaSku) {
        return (essencia != null && !essencia.isBlank()) || (essenciaSku != null && !essenciaSku.isBlank());
    }

    /**
     * Depois que uma linha do grupo de um narguilé (a sessão {@code rootId} e os roshs ligados a ela)
     * sai do salão — recolhida, ou removida (PDV-C027) —, o grupo se acerta: os utensílios voltam
     * quando o grupo inteiro está recolhido (o 2º rosh usa o mesmo narguilé), e a próxima linha da
     * fila entra no preparo se o narguilé ficou livre e ela já está paga (PDV-C026).
     */
    private Comanda settleSessionGroup(Comanda updated, Long rootId, Instant now) {
        if (rootId == null) {
            return updated;
        }
        List<ComandaItem> grupo = updated.items().stream()
                .filter(i -> rootId.equals(i.id()) || rootId.equals(i.linkedItemId()))
                .filter(i -> i.mode().isMenuSession())
                .toList();
        if (grupo.stream().noneMatch(ComandaItem::isActiveSession)) {
            releaseSessionAssets(grupo.stream().filter(i -> rootId.equals(i.id())).toList());
        }
        boolean narguileEmUso = grupo.stream().anyMatch(i -> i.sessionStatus() == SessionStatus.PREPARANDO
                || i.sessionStatus() == SessionStatus.ENTREGUE);
        if (narguileEmUso) {
            return updated;
        }
        return updated.nextQueuedSessionOf(rootId)
                .filter(updated::isReleasedForPreparation)
                .map(next -> updated.withSessionStatus(next.id(), SessionStatus.PREPARANDO, now))
                .orElse(updated);
    }

    @Override
    @Transactional
    public Comanda cancelComanda(Long comandaId, String username) {
        return cancelComanda(comandaId, username, null);
    }

    @Override
    @Transactional
    public Comanda cancelComanda(Long comandaId, String username, String reason) {
        // PDV-C008 — ver getComandaForUpdate. Sem a trava, cancelar e fechar em paralelo
        // devolveriam o estoque de itens que o outro caminho acabou de cobrar.
        Comanda comanda = getComandaForUpdate(comandaId);
        // PDV-F010: mesa compartilhada — ver PdvService.requireOpenSession.
        pdvService.requireOpenSession(comanda.sessionId());
        requireOpen(comanda);
        // PDV-C021 — com linha cobrada, cancelar mentiria nas duas pontas: devolveria ao estoque
        // mercadoria vendida e encerraria como abandono uma mesa com pedido pago (que sairia do
        // histórico e dos indicadores, que contam só FECHADA). Com a sessão paga no lançamento
        // (PDV-F027) isso é o normal do salão. A saída é remover as linhas abertas e encerrar.
        if (comanda.items().stream().anyMatch(i -> !i.isOpen())) {
            throw new ComandaPartiallyClosedException(comandaId);
        }

        // Devolve cada item já debitado — mesmo padrão de OrderService.refundOrder.
        for (ComandaItem item : comanda.items()) {
            undoStock(comandaId, item, comanda.warehouseCode(), "Cancelamento de comanda #" + comandaId, username);
        }
        releaseSessionAssets(comanda.items());
        // PDV-F064 — mesa cancelada: os usos de pacote do cliente das sessões dela deixam de contar.
        reverseCustomerPackageUses(comanda.items());
        Comanda cancelled = comandaRepository.save(comanda.cancelled(Instant.now()));
        comandaRepository.recordClosing(comandaId, username,
                reason == null || reason.isBlank() ? null : reason.trim());
        return cancelled;
    }

    /**
     * Desfaz a baixa de estoque de uma linha — remoção de item e cancelamento de comanda.
     *
     * <p><b>Linha de lata NÃO devolve unidade</b> (EST-F027), e essa assimetria é o desenho, não um
     * caso esquecido: a essência já foi queimada e não voltou para a prateleira. Uma {@code ENTRADA}
     * aqui inventaria saldo — trocaria um erro visível (a mesa cancelada) por um invisível (o saldo
     * mentindo para cima, que só apareceria no próximo balanço sem ninguém saber de onde veio). O
     * que se desfaz é a contagem de usos.</p>
     *
     * <p>Quem decide é a própria linha, por {@code consumedPackage()}, e não uma releitura do
     * catálogo: o produto pode ter deixado de ser vendido por sessão desde o lançamento, e o
     * desfazimento tem que espelhar o que de fato aconteceu, não o cadastro de hoje.</p>
     */
    private void undoStock(Long comandaId, ComandaItem item, String warehouseCode, String reason, String username) {
        // PDV-F061 — o pacote da compra de essência é linha de catálogo comum: volta ao depósito da
        // comanda pelo caminho de baixo (ENTRADA de 1 unidade), como qualquer item do balcão.
        // PDV-F021 — sessão do cardápio só em texto nunca baixou estoque; não há o que devolver.
        // PDV-F042 — com essência do catálogo, devolve-se o SABOR (stockSku), não a faixa SESS-{id}.
        if (!item.consumedStock()) {
            return;
        }
        // PDV-F042 — sessão que já saiu da espera queimou a essência: cancelar a mesa ou remover o
        // rosh depois disso não devolve uso nem unidade (ver ComandaItem.essenceBurned).
        if (item.essenceSku() != null && item.essenceBurned()) {
            return;
        }
        undoOne(comandaId, item.stockSku(), item.consumedPackage(), item.quantity(), warehouseCode, reason, username);
        // PDV-F051 — o 2º sabor da mescla se desfaz pelo que ele mesmo consumiu (lata ou unidade).
        if (item.essenceSku2() != null) {
            undoOne(comandaId, item.essenceSku2(), item.essence2Package(), item.quantity(), warehouseCode, reason,
                    username);
        }
    }

    private void undoOne(Long comandaId, String sku, boolean fromPackage, BigDecimal quantity, String warehouseCode,
            String reason, String username) {
        if (fromPackage) {
            estoqueUseCase.releaseSession(sku, warehouseCode, quantity);
        } else {
            try (var origem = StockMovementOriginContext.open(StockMovementOrigin.comanda(comandaId))) {
                estoqueUseCase.adjustStock(sku, warehouseCode, MovementType.ENTRADA, quantity, reason, username);
            }
        }
    }

    /** PDV-F016 — trocar de mesa é renomear. Ver {@link ComandaUseCase#renameComanda}. */
    @Override
    @Transactional
    public Comanda renameComanda(Long comandaId, String newLabel, String username) {
        Comanda comanda = getComandaForUpdate(comandaId);
        pdvService.requireOpenSession(comanda.sessionId());
        requireOpen(comanda);
        return comandaRepository.save(comanda.withLabel(newLabel));
    }

    /** PDV-F020 — ver {@link ComandaUseCase#linkCustomer}. */
    @Override
    @Transactional
    public Comanda linkCustomer(Long comandaId, Long customerId, String username) {
        Comanda comanda = getComandaForUpdate(comandaId);
        pdvService.requireOpenSession(comanda.sessionId());
        requireOpen(comanda);
        return comandaRepository.save(comanda.withCustomer(customerId));
    }

    /**
     * PDV-F016 — juntar duas mesas. Ver {@link ComandaUseCase#mergeComanda} para o desenho.
     *
     * <p>As duas comandas são travadas <b>em ordem crescente de id</b>, e não na ordem em que o
     * cliente as mandou. Duas junções simultâneas em sentidos opostos (A→B e B→A) travariam uma a
     * linha que a outra espera — o deadlock clássico de duas travas sem ordem canônica. Ordenar por
     * id elimina o ciclo por construção.</p>
     */
    @Override
    @Transactional
    public Comanda mergeComanda(Long fromComandaId, Long toComandaId, String username) {
        if (fromComandaId == null || fromComandaId.equals(toComandaId)) {
            throw new ComandaMergeNotAllowedException("Origem e destino precisam ser comandas distintas.");
        }
        // Ordem canônica das travas — ver o javadoc acima. As comandas são lidas JÁ travadas: a
        // decisão de mesclar é tomada sobre o estado que a trava garante que ninguém muda.
        Comanda origem;
        Comanda destino;
        if (fromComandaId < toComandaId) {
            origem = getComandaForUpdate(fromComandaId);
            destino = getComandaForUpdate(toComandaId);
        } else {
            destino = getComandaForUpdate(toComandaId);
            origem = getComandaForUpdate(fromComandaId);
        }
        requireOpen(origem);
        requireOpen(destino);

        if (!origem.warehouseCode().equals(destino.warehouseCode())) {
            throw new ComandaMergeNotAllowedException("As mesas são de depósitos diferentes: "
                    + origem.warehouseCode() + " e " + destino.warehouseCode()
                    + ". O estoque de cada linha saiu do depósito da comanda que a recebeu.");
        }
        // PDV-F031 — com a sessão paga no lançamento (PDV-F027), recusar origem com linha cobrada
        // tornava quase toda mesa de narguilé impossível de juntar. Vão as linhas em aberto e o
        // grupo inteiro de toda sessão ainda no salão, paga ou não (ver itemIdsToMoveOnMerge); a
        // linha cobrada fica onde está, e o pedido dela continua apontando para esta comanda.
        // Decidido ANTES do move: depois dele, a origem lida aqui está velha.
        List<Long> aMover = origem.itemIdsToMoveOnMerge();
        Optional<Long> pedidoDaOrigem = origem.lastChargedOrderId();

        // Reatribuição por FK, preservando ids — é o que mantém linkedItemId e a alocação de
        // utensílio (por comanda_item_id) válidos. Ver o javadoc de ComandaRepository.moveItems.
        comandaRepository.moveItems(fromComandaId, toComandaId, aMover);

        // PDV-C022 — RELER a origem. O objeto lido acima ainda contém as linhas movidas, e o save
        // dele as reinseria como linhas novas na origem (o move limpou o contexto de persistência,
        // e o save não acha par para elas): toda junção deixava cópias na mesa encerrada.
        Comanda origemAtual = getComandaForUpdate(fromComandaId);

        // Sem adjustStock: a mercadoria não voltou para a prateleira, mudou de conta. Com linha já
        // cobrada a origem termina FECHADA no último pedido dela — é receita real, e o histórico e
        // os indicadores só contam FECHADA. Sem nenhuma, CANCELADA, o único estado terminal sem
        // pedido que o ck_comanda_status_consistency da V104 aceita; o que distingue este
        // cancelamento de um abandono é o motivo gravado e o evento COMANDA_MERGED na trilha.
        Instant agora = Instant.now();
        comandaRepository.save(pedidoDaOrigem.isPresent()
                ? origemAtual.closed(pedidoDaOrigem.get(), agora)
                : origemAtual.cancelled(agora));
        comandaRepository.recordClosing(fromComandaId, username, "Juntada à comanda #" + toComandaId);
        // Promoção por quantidade: as linhas que chegaram podem fechar (ou completar) um grupo no destino.
        // Relido pelo mesmo motivo da origem: o objeto de antes do move não tem as linhas movidas.
        Comanda destinoAtual = getComandaForUpdate(toComandaId);
        Comanda recalculado = recalculatePromotions(destinoAtual);
        if (recalculado != destinoAtual) {
            comandaRepository.save(recalculado);
        }
        return getComanda(toComandaId);
    }

    /** PDV-F054 — passagem de turno. Ver {@link ComandaUseCase#transferComandas}. */
    @Override
    @Transactional
    public List<Comanda> transferComandas(Long fromSessionId, Long toSessionId, List<Long> comandaIds,
            String username, boolean canTransferAny) {
        if (fromSessionId == null || fromSessionId.equals(toSessionId)) {
            throw new ComandaTransferNotAllowedException("Origem e destino precisam ser caixas distintos.");
        }
        // Posse primeiro, sem trava: quem não pode transferir não chega a segurar mesa nenhuma.
        CashRegisterSession origem = pdvService.getSession(fromSessionId);
        CashRegisterSession destino = pdvService.getSession(toSessionId);
        if (!canTransferAny && !origem.belongsTo(username) && !destino.belongsTo(username)) {
            throw new CashRegisterSessionNotOwnedException(fromSessionId, username);
        }
        List<Long> ids = (comandaIds == null || comandaIds.isEmpty()
                ? comandaRepository.findOpenIdsBySessionId(fromSessionId)
                : comandaIds).stream().distinct().sorted().toList();
        // Comandas ANTES das sessões e em ordem de id: é a ordem de addItem/close (comanda, depois
        // sessão), então duas operações nunca se esperam em ciclo.
        List<Comanda> mesas = new ArrayList<>(ids.size());
        for (Long id : ids) {
            mesas.add(getComandaForUpdate(id));
        }
        // Trava compartilhada nos dois caixas (PDV-C035): um fechamento simultâneo do destino espera,
        // e quem chega depois dele relê CLOSED.
        pdvService.requireOpenSession(fromSessionId);
        destino = pdvService.requireOpenSession(toSessionId);
        List<Comanda> transferidas = new ArrayList<>(mesas.size());
        for (Comanda mesa : mesas) {
            requireOpen(mesa);
            if (!fromSessionId.equals(mesa.sessionId())) {
                throw new ComandaTransferNotAllowedException("A comanda #" + mesa.id() + " não é do caixa #"
                        + fromSessionId + ".");
            }
            if (!mesa.warehouseCode().equals(destino.warehouseCode())) {
                throw new ComandaTransferNotAllowedException("A comanda #" + mesa.id() + " é do depósito "
                        + mesa.warehouseCode() + " e o caixa #" + toSessionId + " é do " + destino.warehouseCode()
                        + ": o estoque das linhas saiu do depósito da mesa.");
            }
            transferidas.add(comandaRepository.save(mesa.withSession(toSessionId)));
        }
        return transferidas;
    }

    /**
     * PDV-F013 — a varredura de mesa esquecida. Ver o javadoc de
     * {@link ComandaUseCase#findStaleResolvableComandaIds} para o porquê de só a mesa que não deve nada
     * ser encerrada, e de esta ser a única operação de comanda que não exige caixa aberto.
     *
     * <p>As que não devem nada — vazias e todas pagas sem sessão no salão — vêm de consulta própria:
     * misturadas às com consumo (que a varredura só alerta), 200 mesas esquecidas com consumo
     * esgotavam o lote e estas nunca eram vistas (PDV-C024).</p>
     */
    @Override
    @Transactional(readOnly = true)
    public List<Long> findStaleResolvableComandaIds(int staleHours, int batchSize) {
        return comandaRepository.findStaleIdsWithNothingOwed(staleCutoff(staleHours), batchSize);
    }

    /** PDV-C054 — uma mesa por transação: a trava dura só a decisão sobre ela. */
    @Override
    @Transactional
    public StaleComandaOutcome resolveStaleComanda(Long id) {
        // Mesma trava de addItem/close/cancel (PDV-C008). Sem ela a varredura poderia encerrar
        // uma mesa no instante em que um atendente lança o primeiro item nela — e o item cairia
        // numa comanda já encerrada, com o estoque debitado e ninguém para cobrar. Com a trava o
        // addItem espera e depois falha com ComandaNotOpenException: o operador VÊ o erro.
        Comanda comanda = comandaRepository.findByIdForUpdate(id).orElse(null);
        // Entre a consulta e a trava a mesa pode ter mudado: reconfere tudo sobre o estado travado.
        // PDV-C042 — "não deve nada" ignora a cortesia em aberto, como o finish.
        if (comanda == null || !comanda.isOpen() || !comanda.owedItems().isEmpty()
                || comanda.hasActiveSession()) {
            return StaleComandaOutcome.SKIPPED;
        }
        // Só cortesia, sem linha cobrada: não há pedido para encerrar — fica para o alerta.
        if (!comanda.items().isEmpty() && !comanda.hasNothingOwed()) {
            return StaleComandaOutcome.SKIPPED;
        }
        if (comanda.items().isEmpty()) {
            // Sem adjustStock: não há item, logo não há nada que tenha saído do estoque.
            comandaRepository.save(comanda.cancelled(Instant.now()));
            comandaRepository.recordClosing(id, "system", "Mesa vazia esquecida (varredura automática)");
            return StaleComandaOutcome.CANCELLED;
        }
        // PDV-F032 — toda paga e nada no salão: é o finish que ninguém apertou. Encerrar não
        // cobra nem devolve nada, e tira a mesa do caminho do fechamento do caixa (PDV-C005).
        releaseSessionAssets(comanda.items());
        comandaRepository.save(comanda.closed(comanda.lastChargedOrderId().orElseThrow(), Instant.now()));
        comandaRepository.recordClosing(id, "system", "Mesa paga encerrada (varredura automática)");
        return StaleComandaOutcome.FINISHED;
    }

    /**
     * As que devem algo: só alerta. Lidas SEM trava — a varredura não decide nada sobre elas, e
     * segurar a linha de cada mesa enquanto as notificações saem travaria o salão à toa. PDV-C054 —
     * numa consulta (em lotes), não uma por mesa.
     */
    @Override
    @Transactional(readOnly = true)
    public int alertStaleComandasWithConsumption(int staleHours, int batchSize) {
        List<Comanda> withConsumption = comandaRepository.findAllByIds(
                        comandaRepository.findOpenIdsOlderThan(staleCutoff(staleHours), batchSize)).stream()
                .filter(c -> c.isOpen() && (!c.owedItems().isEmpty() || c.hasActiveSession()
                        || (!c.items().isEmpty() && !c.hasNothingOwed())))
                .toList();
        if (!withConsumption.isEmpty()) {
            dispatchStaleComandaAlerts(withConsumption, staleHours);
        }
        return withConsumption.size();
    }

    private static Instant staleCutoff(int staleHours) {
        return Instant.now().minus(staleHours, ChronoUnit.HOURS);
    }

    /**
     * Uma notificação por destinatário listando <b>todas</b> as mesas, não uma por mesa — mesmo
     * princípio de {@code EstoqueService.notifyIfBelowReorderPoint}: dez mesas esquecidas numa noite
     * são um aviso, não dez.
     */
    private void dispatchStaleComandaAlerts(List<Comanda> comandas, int staleHours) {
        String title = "Mesa aberta há mais de " + staleHours + "h";
        StringBuilder body = new StringBuilder(comandas.size() == 1
                ? "A mesa a seguir está aberta com consumo e não foi fechada:"
                : comandas.size() + " mesas estão abertas com consumo e não foram fechadas:");
        comandas.forEach(c -> body.append("\n- ").append(c.tableOrCustomerLabel())
                .append(" (comanda #").append(c.id()).append("): ")
                .append(c.owedItems().size()).append(" item(ns) a cobrar, total ").append(c.runningTotal())
                .append(", aberta em ").append(c.openedAt()));
        // O estoque destas NÃO foi devolvido de propósito: a essência foi consumida. Quem receber o
        // aviso decide entre cobrar, fechar como perda ou cancelar assumindo a devolução.
        body.append("\n\nO estoque destas mesas continua debitado — a varredura não devolve saldo de "
                + "consumo real. Feche ou cancele cada uma pelo PDV.");

        userRepository.findUsernamesByPermission(COMANDA_MANAGE_PERMISSION)
                .forEach(username -> notificationUseCase.notify(username, NotificationType.SYSTEM,
                        title, body.toString()));
    }

    private void requireOpen(Comanda comanda) {
        if (comanda.status() != ComandaStatus.ABERTA) {
            throw new ComandaNotOpenException(comanda.id(), comanda.status());
        }
    }

    // ── PDV-F029: histórico e indicadores de mesas ──────────────────────────────────────────

    private static final java.time.ZoneId ZONA_LOJA = java.time.ZoneId.of("America/Sao_Paulo");
    private static final int MAX_ANALYTICS_DAYS = 366;

    @Override
    @Transactional(readOnly = true)
    public PageResult<ComandaHistoryEntry> listHistory(ComandaHistoryFilter filter, int page, int size) {
        PageResult<ClosedComanda> result = comandaRepository.findHistory(filter, page, size);
        Map<Long, List<Order>> ordersByComanda = ordersByComanda(result.content());
        List<ComandaHistoryEntry> content = result.content().stream()
                .map(c -> historyEntry(c, ordersByComanda.getOrDefault(c.comanda().id(), List.of()), Map.of()))
                .toList();
        return new PageResult<>(content, result.page(), result.size(), result.totalElements(), result.totalPages());
    }

    @Override
    @Transactional(readOnly = true)
    public ComandaHistoryEntry getHistoryEntry(Long comandaId) {
        ClosedComanda closed = comandaRepository.findWithClosing(comandaId)
                .orElseThrow(() -> new ComandaNotFoundException(comandaId));
        List<Order> orders = ordersByComanda(List.of(closed)).getOrDefault(comandaId, List.of());
        // PDV-C054 — uma consulta para os pagamentos de todos os pedidos da mesa, não uma por pedido:
        // com a sessão paga no lançamento, a mesa tem um pedido por sessão.
        Map<Long, List<OrderPayment>> found = orderPaymentRepository.findByOrderIds(
                orders.stream().map(Order::id).toList());
        Map<Long, List<OrderPayment>> payments = new LinkedHashMap<>();
        for (Order order : orders) {
            payments.put(order.id(), found.getOrDefault(order.id(), List.of()));
        }
        return withTimeline(historyEntry(closed, orders, payments));
    }

    /** PDV-F036 — ver {@link ComandaUseCase#recordStorePurchase}. */
    @Override
    @Transactional
    public void recordStorePurchase(Long comandaId, boolean boughtInStore, Long orderId, String username) {
        if (orderId != null && orderRepository.findById(orderId).isEmpty()) {
            throw new OrderNotFoundException(orderId);
        }
        Instant agora = Instant.now();
        // Venda ligada é compra feita: a resposta acompanha.
        if (!comandaRepository.recordStorePurchase(comandaId, boughtInStore || orderId != null, username, agora)) {
            throw new ComandaNotFoundException(comandaId);
        }
        if (orderId != null) {
            comandaRepository.linkStorePurchase(comandaId, orderId, username, agora);
        }
    }

    /** PDV-F036 — ver {@link ComandaUseCase#listStorePurchases}. */
    @Override
    @Transactional(readOnly = true)
    public List<Order> listStorePurchases(Long comandaId) {
        return ordersInOrder(comandaRepository.findStorePurchaseOrderIds(comandaId));
    }

    /** PDV-C060 — ver {@link ComandaUseCase#listStorePurchasesByComandas}. */
    @Override
    @Transactional(readOnly = true)
    public Map<Long, List<Order>> listStorePurchasesByComandas(java.util.Collection<Long> comandaIds) {
        if (comandaIds == null || comandaIds.isEmpty()) return Map.of();
        Map<Long, List<Long>> orderIds = comandaRepository.findStorePurchaseOrderIdsByComanda(comandaIds);
        Map<Long, Order> orders = orderRepository.findAllByIds(orderIds.values().stream().flatMap(List::stream)
                        .distinct().toList()).stream()
                .collect(Collectors.toMap(Order::id, o -> o, (a, b) -> a));
        Map<Long, List<Order>> result = new LinkedHashMap<>();
        orderIds.forEach((comandaId, ids) -> result.put(comandaId,
                ids.stream().map(orders::get).filter(Objects::nonNull).toList()));
        return result;
    }

    /** Os pedidos dos ids numa consulta, na ordem dos ids; o que sumiu fica de fora. */
    private List<Order> ordersInOrder(List<Long> ids) {
        if (ids.isEmpty()) return List.of();
        Map<Long, Order> orders = orderRepository.findAllByIds(ids).stream()
                .collect(Collectors.toMap(Order::id, o -> o, (a, b) -> a));
        return ids.stream().map(orders::get).filter(Objects::nonNull).toList();
    }

    /**
     * PDV-F035 — a linha do tempo de cada sessão da mesa e os dois intervalos dela: da abertura à
     * 1ª sessão e do último recolhimento ao encerramento. O pagamento de cada linha é a conclusão do
     * pedido que a cobrou.
     */
    private static ComandaHistoryEntry withTimeline(ComandaHistoryEntry e) {
        Comanda comanda = e.comanda();
        Map<Long, Instant> paidAt = new HashMap<>();
        for (Order order : e.orders()) {
            paidAt.put(order.id(), order.concludedAt() != null ? order.concludedAt() : order.createdAt());
        }
        List<SessionTimeline> sessions = comanda.items().stream()
                .map(i -> SessionTimeline.of(i, i.closedInOrderId() == null ? null : paidAt.get(i.closedInOrderId())))
                .filter(Objects::nonNull)
                .toList();
        Instant primeira = comanda.items().stream()
                .filter(i -> i.mode() == ConsumptionMode.SESSAO)
                .map(ComandaItem::addedAt)
                .min(Comparator.naturalOrder()).orElse(null);
        Instant ultimoRecolhimento = sessions.stream()
                .allMatch(t -> t.recolhidaEm() != null)
                ? sessions.stream().map(SessionTimeline::recolhidaEm).max(Comparator.naturalOrder()).orElse(null)
                : null;
        return new ComandaHistoryEntry(comanda, e.closedBy(), e.cancelReason(), e.orders(), e.paymentsByOrder(),
                e.durationMinutes(), e.totalPaid(), e.serviceFeeTotal(), e.discountTotal(), e.courtesyTotal(),
                e.sessionsCount(), e.storePurchase(), sessions,
                SessionTimeline.minutes(comanda.openedAt(), primeira),
                SessionTimeline.minutes(ultimoRecolhimento, comanda.closedAt()));
    }

    @Override
    @Transactional(readOnly = true)
    public ComandaAnalytics analytics(Instant from, Instant to, String warehouseCode) {
        if (from == null || to == null || from.isAfter(to)) {
            throw new InvalidReportPeriodException("Informe 'from' e 'to', com 'from' antes de 'to'");
        }
        if (Duration.between(from, to).toDays() > MAX_ANALYTICS_DAYS) {
            throw new InvalidReportPeriodException("Intervalo máximo permitido: " + MAX_ANALYTICS_DAYS + " dias");
        }
        // PDV-C050 — em blocos de ANALYTICS_CHUNK mesas: carrega, soma e descarta. Antes as mesas do
        // período inteiro (até 366 dias), com itens, pedidos e itens dos pedidos, ficavam na memória ao
        // mesmo tempo só para virar uma dúzia de números. A aritmética é a mesma: médias como soma e
        // contagem (MinutesAverage), arredondadas no fim.
        int mesas = 0;
        BigDecimal receita = BigDecimal.ZERO;
        BigDecimal taxaServico = BigDecimal.ZERO;
        BigDecimal desconto = BigDecimal.ZERO;
        MinutesAverage permanencia = new MinutesAverage();
        int sessoes = 0;
        BigDecimal receitaSessoes = BigDecimal.ZERO;
        MinutesAverage espera = new MinutesAverage();
        MinutesAverage preparo = new MinutesAverage();
        MinutesAverage naMesa = new MinutesAverage();
        int pagasNoFinal = 0;
        int desistidas = 0;
        int mesasComSessao = 0;
        int respondidas = 0;
        int compraram = 0;
        Map<String, AnalyticsGroup> byAttendant = new TreeMap<>();
        Map<String, AnalyticsGroup> byTable = new TreeMap<>();
        Map<String, String> tableDisplay = new HashMap<>();
        Map<Integer, AnalyticsGroup> byHour = new TreeMap<>();

        List<Long> ids = comandaRepository.findClosedIdsBetween(from, to, warehouseCode);
        for (int i = 0; i < ids.size(); i += ANALYTICS_CHUNK) {
            List<ClosedComanda> chunk = comandaRepository.findClosedByIds(
                    ids.subList(i, Math.min(i + ANALYTICS_CHUNK, ids.size())));
            Map<Long, List<Order>> ordersByComanda = ordersByComanda(chunk);
            for (ClosedComanda c : chunk) {
                ComandaHistoryEntry e = historyEntry(c, ordersByComanda.getOrDefault(c.comanda().id(), List.of()),
                        Map.of());
                mesas++;
                receita = receita.add(e.totalPaid());
                taxaServico = taxaServico.add(e.serviceFeeTotal());
                desconto = desconto.add(e.discountTotal());
                permanencia.add(e.durationMinutes());
                for (Order order : e.orders()) {
                    if (order.status() == OrderStatus.REEMBOLSADO) {
                        continue;
                    }
                    for (OrderItem item : order.items()) {
                        if (item.mode() == ConsumptionMode.SESSAO) {
                            sessoes++;
                            receitaSessoes = receitaSessoes.add(item.netAmount());
                        }
                    }
                }
                byAttendant.computeIfAbsent(e.comanda().openedBy(), k -> new AnalyticsGroup())
                        .add(e.totalPaid(), e.durationMinutes());
                String label = e.comanda().tableOrCustomerLabel().trim();
                String key = label.toLowerCase(java.util.Locale.ROOT);
                tableDisplay.putIfAbsent(key, label);
                byTable.computeIfAbsent(key, k -> new AnalyticsGroup()).add(e.totalPaid(), e.durationMinutes());
                byHour.computeIfAbsent(e.comanda().openedAt().atZone(ZONA_LOJA).getHour(), k -> new AnalyticsGroup())
                        .add(e.totalPaid(), e.durationMinutes());
                // PDV-F035 — médias de fase sobre as linhas SESSAO (o rosh extra divide o narguilé com ela).
                for (ComandaItem item : e.comanda().items()) {
                    SessionTimeline t = item.mode() == ConsumptionMode.SESSAO ? SessionTimeline.of(item, null) : null;
                    if (t == null) {
                        continue;
                    }
                    if (!t.pagarNoFinal()) {
                        espera.add(t.esperaMin());
                    }
                    preparo.add(t.preparoMin());
                    naMesa.add(t.naMesaMin());
                    pagasNoFinal += t.pagarNoFinal() ? 1 : 0;
                    desistidas += t.desistida() ? 1 : 0;
                }
                // PDV-F036 — conversão de quem fez sessão em compra na loja: só mesas com sessão, e a
                // taxa só sobre as respondidas — "não respondido" não é "não comprou".
                if (e.sessionsCount() > 0) {
                    mesasComSessao++;
                    if (e.storePurchase() != null) {
                        respondidas++;
                        compraram += e.storePurchase().bought() ? 1 : 0;
                    }
                }
            }
        }

        List<PorAtendente> porAtendente = byAttendant.entrySet().stream()
                .map(en -> new PorAtendente(en.getKey(), en.getValue().mesas(), en.getValue().receita()))
                .sorted(Comparator.comparing(PorAtendente::receita).reversed())
                .toList();
        List<PorMesa> porMesa = byTable.entrySet().stream()
                .map(en -> new PorMesa(tableDisplay.get(en.getKey()), en.getValue().mesas(), en.getValue().receita(),
                        en.getValue().permanenciaMediaMin()))
                .sorted(Comparator.comparing(PorMesa::receita).reversed())
                .toList();
        List<PorHora> porHora = byHour.entrySet().stream()
                .map(en -> new PorHora(en.getKey(), en.getValue().mesas(), en.getValue().receita()))
                .toList();
        SessoesNarguile sessoesNarguile = new SessoesNarguile(sessoes, receitaSessoes, espera.roundedOrNull(),
                preparo.roundedOrNull(), naMesa.roundedOrNull(), pagasNoFinal, desistidas);
        BigDecimal taxa = respondidas == 0 ? null
                : BigDecimal.valueOf(compraram * 100L)
                        .divide(BigDecimal.valueOf(respondidas), 2, java.math.RoundingMode.HALF_UP);
        BigDecimal ticket = mesas == 0 ? BigDecimal.ZERO
                : receita.divide(BigDecimal.valueOf(mesas), 2, java.math.RoundingMode.HALF_UP);
        return new ComandaAnalytics(mesas, ticket, permanencia.roundedOrZero(), receita, taxaServico, desconto,
                sessoesNarguile, porAtendente, porMesa, porHora,
                new CompraNaLoja(mesasComSessao, respondidas, compraram, taxa));
    }

    /** PDV-C050 — mesas por bloco no analytics: limita a memória sem multiplicar as consultas. */
    static final int ANALYTICS_CHUNK = 500;

    private Map<Long, List<Order>> ordersByComanda(List<ClosedComanda> comandas) {
        if (comandas.isEmpty()) {
            return Map.of();
        }
        return orderRepository.findByComandaIds(comandas.stream().map(c -> c.comanda().id()).toList()).stream()
                .collect(Collectors.groupingBy(Order::comandaId, LinkedHashMap::new, Collectors.toList()));
    }

    private static ComandaHistoryEntry historyEntry(ClosedComanda closed, List<Order> orders,
            Map<Long, List<OrderPayment>> payments) {
        Comanda comanda = closed.comanda();
        Long duration = comanda.closedAt() == null ? null
                : Duration.between(comanda.openedAt(), comanda.closedAt()).toMinutes();
        List<Order> paid = orders.stream().filter(o -> o.status() != OrderStatus.REEMBOLSADO).toList();
        // A cortesia é gravada com preço zero (ck_comanda_item_courtesy_is_free) e o preço de venda
        // não fica em lugar nenhum: o que a casa deu é medido pelo custo congelado na linha.
        BigDecimal courtesy = BigDecimal.ZERO;
        for (Order order : paid) {
            for (OrderItem item : order.items()) {
                if (item.courtesy() && item.costPrice() != null) {
                    courtesy = courtesy.add(item.quantity().multiply(item.costPrice()));
                }
            }
        }
        courtesy = courtesy.setScale(2, java.math.RoundingMode.HALF_UP);
        int sessions = (int) comanda.items().stream().filter(i -> i.mode() == ConsumptionMode.SESSAO).count();
        return new ComandaHistoryEntry(comanda, closed.closedBy(), closed.cancelReason(), orders, payments, duration,
                paid.stream().map(Order::totalPayable).reduce(BigDecimal.ZERO, BigDecimal::add),
                paid.stream().map(Order::serviceFeeAmount).reduce(BigDecimal.ZERO, BigDecimal::add),
                paid.stream().map(Order::discountAmount).reduce(BigDecimal.ZERO, BigDecimal::add),
                courtesy, sessions, closed.storePurchase(), List.of(), null, null);
    }

}
