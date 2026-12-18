package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.estoque.PromotionChangedException;
import com.cernecommerce.core.domain.model.Money;
import com.cernecommerce.core.domain.model.estoque.PromotionChannel;
import com.cernecommerce.core.domain.model.estoque.QuantityPromotion;
import com.cernecommerce.core.domain.model.estoque.QuantityPromotionEngine;
import com.cernecommerce.core.domain.model.pedido.DiscountProration;
import com.cernecommerce.core.ports.in.QuantityPromotionUseCase;
import com.cernecommerce.core.domain.exception.crm.DuplicateCustomerEmailException;
import com.cernecommerce.core.domain.exception.ecommerce.CartEmptyException;
import com.cernecommerce.core.domain.exception.ecommerce.CartItemNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.InvalidKitSelectionException;
import com.cernecommerce.core.domain.exception.estoque.ProductNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.ProductNotForSaleException;
import com.cernecommerce.core.domain.exception.pedido.InvalidDeliveryException;
import com.cernecommerce.core.domain.exception.pedido.OrderNotFoundException;
import com.cernecommerce.core.domain.exception.user.EmailAlreadyExistsException;
import com.cernecommerce.core.domain.exception.user.UsernameAlreadyExistsException;
import com.cernecommerce.core.domain.exception.user.UserNotFoundException;
import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.auth.User;
import com.cernecommerce.core.domain.model.cashback.CashbackRate;
import com.cernecommerce.core.domain.model.config.SystemConfig;
import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.ecommerce.AtendimentoPedidoApp;
import com.cernecommerce.core.domain.model.ecommerce.PreferenciaPagamento;
import com.cernecommerce.core.domain.model.ecommerce.Cart;
import com.cernecommerce.core.domain.model.ecommerce.CartItem;
import com.cernecommerce.core.domain.model.estoque.Category;
import com.cernecommerce.core.domain.model.estoque.KitChannel;
import com.cernecommerce.core.domain.model.estoque.KitQuote;
import com.cernecommerce.core.domain.model.estoque.KitSelection;
import com.cernecommerce.core.domain.model.estoque.Product;
import com.cernecommerce.core.domain.model.estoque.ProductStatus;
import com.cernecommerce.core.domain.model.estoque.ProductVariant;
import com.cernecommerce.core.domain.model.estoque.Warehouse;
import com.cernecommerce.core.domain.model.notification.OrderEmailView;
import com.cernecommerce.core.domain.model.pagamento.OrderPayment;
import com.cernecommerce.core.domain.model.pagamento.PaymentMethod;
import com.cernecommerce.core.domain.model.notification.NotificationType;
import com.cernecommerce.core.domain.model.pedido.DeliveryMethod;
import com.cernecommerce.core.domain.model.pedido.DeliveryType;
import com.cernecommerce.core.domain.model.pedido.Order;
import com.cernecommerce.core.domain.model.pedido.OrderDelivery;
import com.cernecommerce.core.domain.model.pedido.OrderItem;
import com.cernecommerce.core.ports.in.AvisoOperadoresUseCase;
import com.cernecommerce.core.ports.out.ecommerce.CentralPedidosConfigRepository;
import com.cernecommerce.core.domain.model.ecommerce.CentralPedidosConfig;
import com.cernecommerce.core.domain.exception.ecommerce.PedidoAppIndisponivelException;
import com.cernecommerce.core.ports.in.CashbackUseCase;
import com.cernecommerce.core.ports.in.CrmUseCase;
import com.cernecommerce.core.ports.in.EstoqueUseCase;
import com.cernecommerce.core.ports.in.KitBuilderUseCase;
import com.cernecommerce.core.ports.in.OrderUseCase;
import com.cernecommerce.core.ports.in.ShopUseCase;
import com.cernecommerce.core.ports.in.UserUseCase;
import com.cernecommerce.core.ports.out.SystemConfigPort;
import com.cernecommerce.core.ports.out.ecommerce.AtendimentoPedidoAppRepository;
import com.cernecommerce.core.ports.out.ecommerce.CartRepository;
import com.cernecommerce.core.ports.out.ecommerce.PaymentGatewayPort;
import com.cernecommerce.core.ports.out.AfterCommitExecutor;
import com.cernecommerce.core.ports.out.notification.EmailPort;
import com.cernecommerce.core.ports.out.pagamento.OrderPaymentRepository;
import com.cernecommerce.core.ports.out.pedido.OrderRepository;

import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class ShopService implements ShopUseCase {

    private static final String MARKETPLACE_ORIGIN = "MARKETPLACE";

    // ECM-F009 — BALCAO: o pedido do app é pago no caixa, sem link de gateway. GATEWAY: o fluxo
    // InfinitePay de ECM-F004, intacto para quando a loja voltar a cobrar online.
    static final String MODO_PAGAMENTO_KEY = "shop.checkout.modo-pagamento";
    static final String MODO_GATEWAY = "GATEWAY";
    // ECM-F011 — até que horas do dia o pedido do app segura o estoque sem pagamento.
    static final String HORA_LIMITE_KEY = "shop.pedido.hora-limite";
    static final LocalTime HORA_LIMITE_PADRAO = LocalTime.of(22, 0);
    static final ZoneId ZONA_LOJA = ZoneId.of("America/Sao_Paulo");
    /**
     * A reserva vence um pouco DEPOIS do prazo do pedido: quem devolve o saldo é o varredor do
     * pedido, que cancela junto. Se a reserva vencesse antes, o pedido ficaria de pé sem estoque.
     */
    static final Duration FOLGA_RESERVA = Duration.ofMinutes(30);
    /** Quem recebe o aviso de pedido do app: quem vende no caixa. */
    static final String PERMISSAO_CAIXA = "PDV_SALE_MANAGE";
    /** ...e quem acompanha a Central de Pedidos (ECM-F012), que pode não vender no caixa. */
    static final String PERMISSAO_CENTRAL = "ONLINE_ORDER_READ";
    private static final String DESTINO_AVISO = "/pdv";

    private final CrmUseCase crmUseCase;
    private final UserUseCase userUseCase;
    private final EstoqueUseCase estoqueUseCase;
    private final CartRepository cartRepository;
    private final OrderRepository orderRepository;
    private final OrderUseCase orderUseCase;
    private final CashbackUseCase cashbackUseCase;
    private final PaymentGatewayPort paymentGatewayPort;
    private final OrderPaymentRepository orderPaymentRepository;
    private final EmailPort emailPort;
    private final KitBuilderUseCase kitBuilderUseCase;
    private final AfterCommitExecutor afterCommitExecutor;
    private final AtendimentoPedidoAppRepository atendimentoRepository;
    private final SystemConfigPort systemConfigPort;
    private final AvisoOperadoresUseCase avisoOperadores;
    /** ECM-F013 — se o app está recebendo, horários, entrega e retirada, da Central de Pedidos. */
    private final CentralPedidosConfigRepository centralConfig;
    private final Clock clock;
    /** Promoção por quantidade ("leve 4 por R$ 10"), canal MARKETPLACE. Nulo nos testes antigos. */
    private QuantityPromotionUseCase quantityPromotions;

    public ShopService(CrmUseCase crmUseCase, UserUseCase userUseCase, EstoqueUseCase estoqueUseCase,
            CartRepository cartRepository, OrderRepository orderRepository, OrderUseCase orderUseCase,
            CashbackUseCase cashbackUseCase, PaymentGatewayPort paymentGatewayPort,
            OrderPaymentRepository orderPaymentRepository, EmailPort emailPort,
            KitBuilderUseCase kitBuilderUseCase, AfterCommitExecutor afterCommitExecutor,
            AtendimentoPedidoAppRepository atendimentoRepository, SystemConfigPort systemConfigPort,
            AvisoOperadoresUseCase avisoOperadores, CentralPedidosConfigRepository centralConfig, Clock clock) {
        this.centralConfig = centralConfig;
        this.atendimentoRepository = atendimentoRepository;
        this.systemConfigPort = systemConfigPort;
        this.avisoOperadores = avisoOperadores;
        this.clock = clock == null ? Clock.systemUTC() : clock;
        this.kitBuilderUseCase = kitBuilderUseCase;
        this.afterCommitExecutor = afterCommitExecutor;
        this.crmUseCase = crmUseCase;
        this.userUseCase = userUseCase;
        this.estoqueUseCase = estoqueUseCase;
        this.cartRepository = cartRepository;
        this.orderRepository = orderRepository;
        this.orderUseCase = orderUseCase;
        this.cashbackUseCase = cashbackUseCase;
        this.paymentGatewayPort = paymentGatewayPort;
        this.orderPaymentRepository = orderPaymentRepository;
        this.emailPort = emailPort;
    }

    @Override
    @Transactional
    public CustomerRegistration registerCustomer(String nome, String email, String contato, String rawPassword,
            java.time.MonthDay aniversario) {
        Customer customer = crmUseCase.createCustomer(nome, contato, email, null, MARKETPLACE_ORIGIN, null,
                new CrmUseCase.CustomerExtras(null, null, aniversario));
        try {
            User user = userUseCase.createCustomerAccount(email, rawPassword, customer.id());
            return new CustomerRegistration(customer, user);
        } catch (UsernameAlreadyExistsException | EmailAlreadyExistsException ex) {
            // Do ponto de vista do cliente só existe um campo, email — username=email é detalhe
            // interno. Normaliza para o mesmo erro que o CRM já usa para email duplicado, em vez
            // de vazar USERNAME_ALREADY_EXISTS/EMAIL_ALREADY_EXISTS, que não fazem sentido para
            // quem preencheu um formulário sem campo de username.
            throw new DuplicateCustomerEmailException(email);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<CatalogItem> listCatalog(int page, int size, Boolean onSale, Long categoryId,
            String search) {
        Warehouse warehouse = estoqueUseCase.getDefaultWarehouse();
        PageResult<Product> products = estoqueUseCase.listMarketplaceCatalog(page, size, onSale, categoryId,
                search);
        Map<String, List<QuantityPromotion>> promos = marketplacePromotionsBySku();
        return new PageResult<>(
                products.content().stream().map(p -> toCatalogItem(p, warehouse.code(), promos)).toList(),
                products.page(), products.size(), products.totalElements(), products.totalPages());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Category> listCategories() {
        return estoqueUseCase.listActiveCategories();
    }

    @Override
    @Transactional(readOnly = true)
    public CatalogItemDetail getCatalogItem(String sku) {
        Product product = estoqueUseCase.findProductBySku(sku);
        // ECM-F013 — fora do app (Central de Pedidos/Estoque) é como não existir para o público.
        // EST-F054 — rascunho e arquivado também: só produto publicado está na vitrine.
        if (product.status() != ProductStatus.ATIVO || !product.active() || !product.pricing().isPriced()
                || !product.visibleInMarketplace()) {
            // Mesmo raciocínio de pedido de outro cliente (plano §5.4): o público não deve
            // conseguir distinguir "não existe" de "existe, mas não está à venda".
            throw new ProductNotFoundException(sku);
        }
        Warehouse warehouse = estoqueUseCase.getDefaultWarehouse();
        List<CatalogVariant> variants = product.variants().stream()
                .filter(ProductVariant::active)
                .map(v -> new CatalogVariant(v.sku(), v.attributes(), isAvailable(v.sku(), warehouse.code()),
                        product.effectivePricingFor(v.sku()).effectivePrice(), v.imageUrl()))
                .toList();
        return new CatalogItemDetail(product.sku(), product.name(), product.category(),
                product.pricing().effectivePrice(), isAvailable(product.sku(), warehouse.code()), variants,
                product.imageUrl(), product.onSale(), product.pricing().originalPrice(), product.superPromo(),
                product.description(), product.videoUrl(), product.images(),
                promotionsFor(product, marketplacePromotionsBySku()));
    }

    private CatalogItem toCatalogItem(Product product, String warehouseCode,
            Map<String, List<QuantityPromotion>> promos) {
        return new CatalogItem(product.sku(), product.name(), product.category(),
                product.pricing().effectivePrice(), isAvailable(product.sku(), warehouseCode),
                product.imageUrl(), product.onSale(), product.pricing().originalPrice(), product.superPromo(),
                promotionsFor(product, promos));
    }

    /** SKU → regras vigentes agora no marketplace que o incluem. Carregado uma vez por página. */
    private Map<String, List<QuantityPromotion>> marketplacePromotionsBySku() {
        if (quantityPromotions == null) {
            return Map.of();
        }
        Map<String, List<QuantityPromotion>> bySku = new HashMap<>();
        for (QuantityPromotion p : quantityPromotions.listVigentes(PromotionChannel.MARKETPLACE, clock.instant())) {
            for (String sku : p.skus()) {
                bySku.computeIfAbsent(sku, k -> new ArrayList<>()).add(p);
            }
        }
        return bySku;
    }

    /** Selo da vitrine: regras que incluem o produto ou qualquer variação dele, sem repetir, por id. */
    private static List<QuantityPromotion> promotionsFor(Product product, Map<String, List<QuantityPromotion>> promos) {
        if (promos.isEmpty()) {
            return List.of();
        }
        Map<Long, QuantityPromotion> found = new java.util.TreeMap<>();
        promos.getOrDefault(product.sku(), List.of()).forEach(p -> found.put(p.id(), p));
        product.variants().forEach(v -> promos.getOrDefault(v.sku(), List.of()).forEach(p -> found.put(p.id(), p)));
        return List.copyOf(found.values());
    }

    private boolean isAvailable(String sku, String warehouseCode) {
        return estoqueUseCase.getStockBalance(sku, warehouseCode).availableQuantity().signum() > 0;
    }

    // ---------------------------------------------------------------------------------------
    // Carrinho e checkout (ECM-F003 + ECM-C002, Fatia 9)
    // ---------------------------------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public ShopCashbackView getCashback(String username, BigDecimal merchandiseAmount) {
        Long customerId = requireCustomerId(username);
        return new ShopCashbackView(cashbackUseCase.getCustomerBalance(customerId),
                cashbackUseCase.quoteRedemption(customerId, merchandiseAmount == null ? BigDecimal.ZERO : merchandiseAmount));
    }

    @Override
    @Transactional(readOnly = true)
    public CartView getCart(String username) {
        Long customerId = requireCustomerId(username);
        Cart cart = cartRepository.findByCustomerId(customerId).orElse(Cart.empty(customerId));
        return toCartView(cart);
    }

    @Override
    @Transactional
    public CartView upsertCartItem(String username, String sku, BigDecimal quantity) {
        Long customerId = requireCustomerId(username);
        // Mesma checagem que o checkout fará de novo — o preço nunca é guardado no carrinho, então
        // não há como confiar que o que valia agora ainda vale na hora de fechar o pedido.
        requirePriced(sku);
        Cart cart = cartRepository.upsertItem(customerId, sku, quantity);
        return toCartView(cart);
    }

    @Override
    @Transactional
    public CartView removeCartItem(String username, String sku) {
        Long customerId = requireCustomerId(username);
        if (!cartRepository.removeItem(customerId, sku)) {
            throw new CartItemNotFoundException(sku);
        }
        Cart cart = cartRepository.findByCustomerId(customerId).orElse(Cart.empty(customerId));
        return toCartView(cart);
    }

    @Override
    @Transactional
    public CartView addKitToCart(String username, KitSelection selection) {
        Long customerId = requireCustomerId(username);
        KitQuote quote = kitBuilderUseCase.quote(selection, KitChannel.MARKETPLACE);
        String bundleId = UUID.randomUUID().toString();
        List<CartItem> items = quote.lines().stream()
                .map(line -> new CartItem(line.sku(), BigDecimal.ONE, bundleId, quote.template().id(), line.stepId()))
                .toList();
        return toCartView(cartRepository.addKitBundle(customerId, items));
    }

    @Override
    @Transactional
    public CartView removeKitFromCart(String username, String kitBundleId) {
        Long customerId = requireCustomerId(username);
        if (!cartRepository.removeKitBundle(customerId, kitBundleId)) {
            throw new CartItemNotFoundException(kitBundleId);
        }
        Cart cart = cartRepository.findByCustomerId(customerId).orElse(Cart.empty(customerId));
        return toCartView(cart);
    }

    /**
     * Agrupa as linhas de kit do carrinho por pacote, na ordem em que aparecem. A ordem das linhas
     * dentro do pacote é a ordem da escolha, e é ela que casa cada linha com a da cotação.
     */
    private static Map<String, List<CartItem>> kitBundles(Cart cart) {
        Map<String, List<CartItem>> bundles = new LinkedHashMap<>();
        for (CartItem item : cart.items()) {
            if (item.inKit()) {
                bundles.computeIfAbsent(item.kitBundleId(), k -> new ArrayList<>()).add(item);
            }
        }
        return bundles;
    }

    private static KitSelection toSelection(List<CartItem> bundle) {
        return new KitSelection(bundle.get(0).kitTemplateId(), bundle.stream()
                .map(i -> new KitSelection.Pick(i.kitStepId(), i.sku()))
                .toList());
    }

    @Override
    @Transactional
    public CheckoutResult checkout(String username, CheckoutCommand command) {
        CheckoutCommand escolha = command == null ? CheckoutCommand.retirada() : command;
        boolean balcao = !MODO_GATEWAY.equalsIgnoreCase(config(MODO_PAGAMENTO_KEY));
        // ECM-F013 — a Central de Pedidos diz se o app recebe agora e o quê.
        CentralPedidosConfig recebimento = centralConfig.atual();
        if (!recebimento.appAbertoEm(clock.instant().atZone(ZONA_LOJA))) {
            throw PedidoAppIndisponivelException.lojaFechada();
        }
        // Validado antes de tocar no carrinho: escolha inválida não custa reserva nem pedido.
        OrderDelivery delivery = balcao ? entregaDoCheckout(escolha.delivery()) : null;
        if (delivery != null) {
            exigirModalidade(delivery, recebimento);
        }
        PreferenciaPagamento preferencia = balcao ? preferenciaDoCheckout(delivery, escolha.preferenciaPagamento()) : null;

        Long customerId = requireCustomerId(username);
        Cart cart = cartRepository.findByCustomerId(customerId).orElse(Cart.empty(customerId));
        if (cart.isEmpty()) {
            throw new CartEmptyException();
        }
        Warehouse warehouse = estoqueUseCase.getDefaultWarehouse();

        // Preço, custo e taxa de cashback são resolvidos AGORA, do catálogo — nunca do que estava
        // no carrinho — mesmo caminho de PdvService.registerSale: fromCatalog recusa item sem
        // preço, e a taxa é carimbada aqui porque settleOnlineOrder/o webhook (que confirmam este
        // pedido mais tarde) não resolvem taxa nenhuma, só leem o que já foi carimbado.
        //
        // ECM-F008 — kit montável é RECOTADO aqui, pelo mesmo motivo: a cotação do carrinho não
        // prometeu nada. Pacote que deixou de fechar (item desativado, kit tirado de linha) recusa
        // o checkout inteiro com o código da regra, em vez de cobrar o kit sem o desconto em
        // silêncio. O desconto de cada linha é a parte rateada pela cotação.
        Map<String, Iterator<KitQuote.Line>> kitLines = new HashMap<>();
        for (Map.Entry<String, List<CartItem>> bundle : kitBundles(cart).entrySet()) {
            KitQuote quote = kitBuilderUseCase.quote(toSelection(bundle.getValue()), KitChannel.MARKETPLACE);
            kitLines.put(bundle.getKey(), quote.lines().iterator());
        }
        List<OrderItem> orderItems = new ArrayList<>(cart.items().size());
        for (CartItem cartItem : cart.items()) {
            EstoqueUseCase.CatalogSaleInfo saleInfo = estoqueUseCase.resolveSaleInfo(cartItem.sku());
            BigDecimal discount = cartItem.inKit()
                    ? kitLines.get(cartItem.kitBundleId()).next().discountAmount()
                    : BigDecimal.ZERO;
            OrderItem item = OrderItem.fromCatalog(cartItem.sku(), cartItem.quantity(),
                    saleInfo.pricing(), discount, saleInfo.productName());
            CashbackRate resolvedRate = cashbackUseCase.resolveApplicableRate(cartItem.sku());
            if (resolvedRate != null) {
                item = item.withCashbackPercent(resolvedRate.percent());
            }
            // V198 — categoria fora dos benefícios: não gera cashback e o saldo não abate o valor dela.
            item = item.withBenefitsExcluded(saleInfo.benefitsExcluded());
            orderItems.add(item);
        }

        // Promoção por quantidade recalculada aqui (canal MARKETPLACE), como o kit. Com
        // expectedPromotionDiscount, divergência é 409 PROMOTION_CHANGED. Sem ele (vitrine que ainda não
        // manda o campo) vale o calculado: o carrinho já é calculado no servidor e o cliente viu esse valor.
        orderItems = applyCheckoutPromotions(cart, orderItems, escolha.expectedPromotionDiscount());

        Order order = Order.openMarketplace(customerId, warehouse.code(), orderItems, delivery);
        if (delivery != null && delivery.isEntrega()
                && order.netAmount().compareTo(recebimento.entrega().pedidoMinimo()) < 0) {
            throw PedidoAppIndisponivelException.pedidoMinimo(recebimento.entrega().pedidoMinimo());
        }
        // V186 — resgate no checkout: o saldo sai debitado já aqui, para o mesmo saldo não ser usado
        // em dois pedidos abertos; recusa/expiração/cancelamento devolvem (OrderService.cancelOrder).
        // Depois do pedido mínimo, que é sobre a mercadoria.
        BigDecimal cashbackToRedeem = escolha.cashbackToRedeem();
        if (cashbackToRedeem != null && cashbackToRedeem.signum() > 0) {
            cashbackUseCase.validateRedemption(customerId, order.eligibleMerchandiseNet(), cashbackToRedeem);
            order = order.withCashbackRedeemed(cashbackToRedeem);
        }
        Order saved = orderRepository.save(order);
        cashbackUseCase.redeemForOrder(saved);

        // ECM-F011 — no balcão a reserva segura o estoque até o fim do dia; no gateway, a janela
        // curta padrão do pagamento online.
        Instant agora = clock.instant();
        Instant prazo = balcao ? prazoDoDia(agora) : null;
        Duration ttl = prazo == null ? null : Duration.between(agora, prazo).plus(FOLGA_RESERVA);

        // Se a reserva de qualquer item falhar (InsufficientStockException), a transação inteira
        // desfaz o pedido recém-criado — não fica um AGUARDANDO_PAGAMENTO com reserva pela metade.
        for (OrderItem item : orderItems) {
            estoqueUseCase.reserveStock(item.sku(), warehouse.code(), item.quantity(),
                    Order.reservationOwnerReference(saved.id()), ttl, username);
        }

        Customer customer = crmUseCase.findCustomerById(customerId);
        if (balcao) {
            AtendimentoPedidoApp atendimento = atendimentoRepository.save(AtendimentoPedidoApp.novo(saved.id(),
                    delivery.type(), preferencia, escolha.observacao(), prazo, agora));
            cartRepository.clear(customerId);
            avisarPedidoNovo(saved, customer.nome());
            enviarConfirmacao(saved, customer, null);
            return new CheckoutResult(saved, null, atendimento);
        }

        // ECM-F004: orderNsu é sempre o nosso Order.id — o InfinitePay não devolve identificador
        // de transação na criação do link, só no webhook; a correlação de volta é por este valor.
        PaymentGatewayPort.CheckoutLink link = paymentGatewayPort.createCheckoutLink(
                saved.id().toString(), saved.netAmount(), "Pedido " + saved.id(),
                customer.nome(), customer.email());
        orderPaymentRepository.save(
                OrderPayment.pending(saved.id(), PaymentMethod.GATEWAY_PIX, saved.netAmount()));

        cartRepository.clear(customerId);
        enviarConfirmacao(saved, customer, link.checkoutUrl());
        return new CheckoutResult(saved, link.checkoutUrl());
    }

    private void enviarConfirmacao(Order saved, Customer customer, String checkoutUrl) {
        if (customer.email() != null && !customer.email().isBlank()) {
            // Depois do commit: confirmação de um pedido que acabou revertido não pode sair.
            OrderEmailView view = OrderEmailView.of(saved, customer.nome());
            afterCommitExecutor.accumulate("shop.order-confirmation:" + saved.id(), saved, orders ->
                    emailPort.sendOrderConfirmation(customer.email(), view, checkoutUrl));
        }
    }

    /**
     * ECM-F009 — retirada quando o cliente não escolhe nada. Na entrega, a taxa que porventura
     * venha do cliente é descartada: quem a define é o caixa, no aceite.
     */
    private static OrderDelivery entregaDoCheckout(OrderDelivery escolhida) {
        if (escolhida == null || escolhida.type() == DeliveryType.RETIRADA) {
            return new OrderDelivery(DeliveryType.RETIRADA, null, null, null, null, null, null, null, null);
        }
        if (escolhida.method() == null) {
            throw new InvalidDeliveryException("entrega do app exige o método (MOTOBOY_LOJA, APP_99 ou UBER_FLASH)");
        }
        if (escolhida.method() == DeliveryMethod.CORREIOS) {
            throw new InvalidDeliveryException("o app não entrega pelos Correios");
        }
        // Entregador e códigos são do operador; do cliente só vêm endereço e método.
        return new OrderDelivery(DeliveryType.ENTREGA, escolhida.address(), escolhida.method(), null, null, null,
                null, null, BigDecimal.ZERO);
    }

    /** ECM-F013 — a modalidade escolhida está ligada e, na entrega, o bairro é atendido. */
    private static void exigirModalidade(OrderDelivery delivery, CentralPedidosConfig recebimento) {
        if (delivery.isEntrega()) {
            if (!recebimento.entrega().habilitada()) {
                throw PedidoAppIndisponivelException.modalidadeIndisponivel("Entrega");
            }
            String bairro = delivery.address() == null ? null : delivery.address().district();
            if (!recebimento.atendeBairro(bairro)) {
                throw PedidoAppIndisponivelException.foraDaArea(bairro);
            }
        } else if (!recebimento.retiradaHabilitada()) {
            throw PedidoAppIndisponivelException.modalidadeIndisponivel("Retirada");
        }
    }

    /** Entrega é Pix, cobrado pelo operador antes de despachar; retirada aceita o que a loja aceita. */
    private static PreferenciaPagamento preferenciaDoCheckout(OrderDelivery delivery, PreferenciaPagamento escolhida) {
        if (delivery.isEntrega()) {
            if (escolhida != null && escolhida != PreferenciaPagamento.PIX) {
                throw new InvalidDeliveryException("pedido com entrega é pago por Pix");
            }
            return PreferenciaPagamento.PIX;
        }
        return escolhida == null ? PreferenciaPagamento.PIX : escolhida;
    }

    /**
     * ECM-F011 — o horário-limite de hoje no fuso da loja; se já passou, o de amanhã. Valor
     * ilegível na configuração cai no padrão, em vez de derrubar o checkout.
     */
    Instant prazoDoDia(Instant agora) {
        LocalTime limite = HORA_LIMITE_PADRAO;
        String configurado = config(HORA_LIMITE_KEY);
        if (configurado != null && !configurado.isBlank()) {
            try {
                limite = LocalTime.parse(configurado.strip());
            } catch (DateTimeParseException e) {
                limite = HORA_LIMITE_PADRAO;
            }
        }
        ZonedDateTime local = agora.atZone(ZONA_LOJA);
        ZonedDateTime prazo = local.toLocalDate().atTime(limite).atZone(ZONA_LOJA);
        if (!prazo.isAfter(local)) {
            prazo = prazo.plusDays(1);
        }
        return prazo.toInstant();
    }

    private void avisarPedidoNovo(Order order, String cliente) {
        String tipo = order.delivery() != null && order.delivery().isEntrega() ? "Entrega" : "Retirada";
        avisoOperadores.avisar("shop.pedido-app.novo:" + order.id(), List.of(PERMISSAO_CAIXA, PERMISSAO_CENTRAL),
                NotificationType.PEDIDO_APP,
                "Pedido do app #" + order.id(),
                cliente + " — " + order.items().size() + " item(ns), R$ " + order.netAmount().toPlainString()
                        + " — " + tipo,
                DESTINO_AVISO);
    }

    private String config(String key) {
        return systemConfigPort.findByKey(key).map(SystemConfig::value)
                .orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<Order> listMyOrders(String username, int page, int size) {
        Long customerId = requireCustomerId(username);
        return orderUseCase.listOrders(null, null, customerId, null, null, page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public Order getMyOrder(String username, Long orderId) {
        Long customerId = requireCustomerId(username);
        return requireOwnOrder(orderId, customerId);
    }

    @Override
    @Transactional
    public Order cancelMyOrder(String username, Long orderId, String reason) {
        Long customerId = requireCustomerId(username);
        requireOwnOrder(orderId, customerId);
        Order cancelled = orderUseCase.cancelOrder(orderId, reason, username);
        // ECM-F010 — sai da fila do caixa. Se um operador já tinha pegado, ele é avisado: pode estar
        // separando o pedido agora.
        atendimentoRepository.findByOrderIdForUpdate(orderId)
                .filter(AtendimentoPedidoApp::emAndamento)
                .ifPresent(atendimento -> {
                    atendimentoRepository.save(atendimento.cancelado(reason, clock.instant()));
                    if (atendimento.sessionId() != null) {
                        avisoOperadores.avisar("shop.pedido-app.cancelado:" + orderId, PERMISSAO_CAIXA,
                                NotificationType.PEDIDO_APP, "Pedido do app #" + orderId + " cancelado",
                                "O cliente cancelou pelo app" + (reason == null || reason.isBlank() ? "." : ": " + reason),
                                DESTINO_AVISO);
                    }
                });
        return cancelled;
    }

    /**
     * Pedido de outro cliente responde igual a pedido inexistente — 404, nunca 403 (plano §5.4):
     * 403 confirmaria a existência do recurso e transformaria a rota num oráculo de enumeração.
     */
    private Order requireOwnOrder(Long orderId, Long customerId) {
        Order order = orderUseCase.getOrder(orderId);
        if (!customerId.equals(order.customerId())) {
            throw new OrderNotFoundException(orderId);
        }
        return order;
    }

    /**
     * Resolve o depósito padrão uma vez para o carrinho inteiro e propaga se não estiver
     * configurado — mesmo comportamento de {@link #listCatalog}, por consistência: se a vitrine
     * está fora do ar por falta de configuração, o carrinho também fica, em vez de mostrar
     * disponibilidade silenciosamente errada.
     */
    private CartView toCartView(Cart cart) {
        String warehouseCode = cart.isEmpty() ? null : estoqueUseCase.getDefaultWarehouse().code();
        // ECM-F008 — cada pacote é cotado para exibir o desconto. Pacote que não fecha mais aparece
        // sem desconto e indisponível, em vez de derrubar o GET do carrinho: é o checkout quem
        // recusa, e o cliente precisa enxergar o carrinho para remover o pacote.
        Map<String, Iterator<KitQuote.Line>> kitLines = new HashMap<>();
        for (Map.Entry<String, List<CartItem>> bundle : kitBundles(cart).entrySet()) {
            try {
                KitQuote quote = kitBuilderUseCase.quote(toSelection(bundle.getValue()), KitChannel.MARKETPLACE);
                kitLines.put(bundle.getKey(), quote.lines().iterator());
            } catch (InvalidKitSelectionException e) {
                // sem entrada no mapa = pacote inválido
            }
        }
        List<CartItemView> items = cart.items().stream()
                .map(item -> toCartItemView(item, warehouseCode, kitLines))
                .toList();
        // Promoção por quantidade (canal MARKETPLACE) sobre as unidades fora de kit.
        QuantityPromotionEngine.Result promo = marketplacePromotions(items);
        items = withPromotions(items, promo);
        BigDecimal gross = items.stream()
                .map(CartItemView::subtotal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal discountTotal = items.stream()
                .map(CartItemView::discountAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal promotionTotal = items.stream()
                .map(CartItemView::promotionDiscountAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CartView(items, gross.subtract(discountTotal).subtract(promotionTotal), cart.updatedAt(),
                discountTotal, promotionTotal);
    }

    private CartItemView toCartItemView(CartItem cartItem, String warehouseCode,
            Map<String, Iterator<KitQuote.Line>> kitLines) {
        BigDecimal unitPrice = estoqueUseCase.findPricingBySku(cartItem.sku()).effectivePrice();
        BigDecimal subtotal = unitPrice.multiply(cartItem.quantity());
        boolean available = isAvailable(cartItem.sku(), warehouseCode);
        if (!cartItem.inKit()) {
            return new CartItemView(cartItem.sku(), cartItem.quantity(), unitPrice, subtotal, available);
        }
        Iterator<KitQuote.Line> lines = kitLines.get(cartItem.kitBundleId());
        BigDecimal discount = lines == null ? BigDecimal.ZERO : lines.next().discountAmount();
        return new CartItemView(cartItem.sku(), cartItem.quantity(), unitPrice, subtotal, available && lines != null,
                cartItem.kitBundleId(), cartItem.kitTemplateId(), cartItem.kitStepId(), discount);
    }

    private List<OrderItem> applyCheckoutPromotions(Cart cart, List<OrderItem> orderItems, BigDecimal expected) {
        List<CartItemView> views = new ArrayList<>(orderItems.size());
        for (int i = 0; i < orderItems.size(); i++) {
            OrderItem o = orderItems.get(i);
            CartItem c = cart.items().get(i);
            views.add(new CartItemView(o.sku(), o.quantity(), o.unitPrice(), o.grossAmount(), true, c.kitBundleId(),
                    c.kitTemplateId(), c.kitStepId(), o.discountAmount()));
        }
        QuantityPromotionEngine.Result promo = marketplacePromotions(views);
        if (expected != null && Money.of(expected).compareTo(promo.total()) != 0) {
            throw new PromotionChangedException(Money.of(expected), promo.total());
        }
        List<CartItemView> promoted = withPromotions(views, promo);
        List<OrderItem> out = new ArrayList<>(orderItems.size());
        for (int i = 0; i < orderItems.size(); i++) {
            CartItemView v = promoted.get(i);
            out.add(orderItems.get(i).withPromotion(v.promotionId(), v.promotionName(), v.promotionDiscountAmount()));
        }
        return out;
    }

    /** Ligado pelo {@code CoreBeanConfig}. Nulo nos testes antigos: a loja não aplica promoção. */
    public void setQuantityPromotions(QuantityPromotionUseCase quantityPromotions) {
        this.quantityPromotions = quantityPromotions;
    }

    /** Promoção por quantidade das linhas do carrinho; unidades em kit montável não contam. */
    private QuantityPromotionEngine.Result marketplacePromotions(List<CartItemView> items) {
        if (quantityPromotions == null || items.isEmpty()) {
            return QuantityPromotionEngine.Result.EMPTY;
        }
        Map<String, Integer> unitsInKit = new HashMap<>();
        List<QuantityPromotionEngine.CartLine> lines = new ArrayList<>();
        for (CartItemView i : items) {
            if (i.unitPrice() == null) {
                continue;
            }
            lines.add(new QuantityPromotionEngine.CartLine(i.sku(), i.quantity(), i.unitPrice()));
            if (i.kitBundleId() != null) {
                unitsInKit.merge(i.sku(), i.quantity().intValue(), Integer::sum);
            }
        }
        return quantityPromotions.calculate(PromotionChannel.MARKETPLACE, clock.instant(), lines, unitsInKit);
    }

    /** Reparte o desconto de cada SKU entre as linhas avulsas (fora de kit) daquele SKU. */
    private static List<CartItemView> withPromotions(List<CartItemView> items, QuantityPromotionEngine.Result promo) {
        if (promo.isEmpty()) {
            return items;
        }
        List<CartItemView> out = new ArrayList<>(items);
        promo.bySku().forEach((sku, p) -> {
            List<Integer> idx = new ArrayList<>();
            List<BigDecimal> room = new ArrayList<>();
            for (int i = 0; i < out.size(); i++) {
                CartItemView v = out.get(i);
                if (v.sku().equals(sku) && v.kitBundleId() == null && v.subtotal() != null) {
                    idx.add(i);
                    room.add(v.subtotal());
                }
            }
            BigDecimal amount = p.discount().min(room.stream().reduce(BigDecimal.ZERO, BigDecimal::add));
            if (idx.isEmpty() || amount.signum() <= 0) {
                return;
            }
            List<BigDecimal> parts = DiscountProration.distribute(room, amount);
            for (int k = 0; k < idx.size(); k++) {
                out.set(idx.get(k), out.get(idx.get(k)).withPromotion(p.promotionId(), p.promotionName(), parts.get(k)));
            }
        });
        return out;
    }

    /** Mesma validação que {@link OrderItem#fromCatalog} faria no checkout — só descarta o resultado. */
    private void requirePriced(String sku) {
        // EST-F054 — produto excluído não entra no carrinho (o checkout recusaria do mesmo jeito).
        estoqueUseCase.requireNotArchived(sku);
        OrderItem.fromCatalog(sku, BigDecimal.ONE, estoqueUseCase.findPricingBySku(sku), BigDecimal.ZERO, null);
        // EST-F055 — item do salão não entra no carrinho (o checkout recusaria do mesmo jeito). Depois da
        // precificação: SKU inexistente ou sem preço continua saindo como 404/422.
        if (estoqueUseCase.findProductBySku(sku).isUsoSalao()) {
            throw new ProductNotForSaleException(sku);
        }
    }

    private Long requireCustomerId(String username) {
        User user = userUseCase.findByUsername(username).orElseThrow(() -> new UserNotFoundException(username));
        return user.getCustomerId();
    }
}
