package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.estoque.QuantityPromotion;
import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.auth.User;
import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.ecommerce.AtendimentoPedidoApp;
import com.cernecommerce.core.domain.model.ecommerce.PreferenciaPagamento;
import com.cernecommerce.core.domain.model.estoque.Category;
import com.cernecommerce.core.domain.model.estoque.KitSelection;
import com.cernecommerce.core.domain.model.estoque.ProductAttribute;
import com.cernecommerce.core.domain.model.pedido.Order;
import com.cernecommerce.core.domain.model.pedido.OrderDelivery;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public interface ShopUseCase {

    /** Resultado do autocadastro: o Customer (CRM) e o User (ROLE_CUSTOMER) recém-criados. */
    record CustomerRegistration(Customer customer, User user) {
    }

    /**
     * Autocadastro do cliente do marketplace (ECM-F001, Fatia 8): cria o {@code Customer} no CRM
     * e a conta de acesso (username = email, {@code ROLE_CUSTOMER}) em uma única transação — se
     * a conta colidir com um username/email já existente (operador ou outro cliente), nada é
     * persistido.
     */
    default CustomerRegistration registerCustomer(String nome, String email, String contato, String rawPassword) {
        return registerCustomer(nome, email, contato, rawPassword, null);
    }

    /** @param aniversario dia e mês, opcional (V243) */
    CustomerRegistration registerCustomer(String nome, String email, String contato, String rawPassword,
            java.time.MonthDay aniversario);

    /**
     * Item resumido do catálogo público (ECM-F002) — só o que a vitrine precisa para navegar.
     * {@code available} é booleano de propósito: a vitrine não expõe quantidade exata (sinal
     * comercial de concorrente), e a checagem que vale de verdade acontece na reserva do checkout
     * (ECM-F003), não aqui.
     */
    record CatalogItem(String sku, String name, String category, BigDecimal price, boolean available,
            String imageUrl, boolean onSale, BigDecimal originalPrice, boolean superPromo,
            List<QuantityPromotion> quantityPromotions) {

        /** {@code quantityPromotions}: regras "leve N por R$ X" vigentes no marketplace (selo da vitrine). */
        public CatalogItem {
            quantityPromotions = quantityPromotions == null ? List.of() : List.copyOf(quantityPromotions);
        }

        public CatalogItem(String sku, String name, String category, BigDecimal price, boolean available,
                String imageUrl, boolean onSale, BigDecimal originalPrice, boolean superPromo) {
            this(sku, name, category, price, available, imageUrl, onSale, originalPrice, superPromo, List.of());
        }
    }

    /** Variação de um item do catálogo, com disponibilidade própria — o preço é herdado do pai. */
    /**
     * @param price preço efetivo <b>desta</b> variação (EST-F020): o próprio, quando ela tem
     *        preço, ou o herdado do pai. Vem resolvido pelo backend para a vitrine não precisar
     *        reimplementar a precedência — e divergir dela.
     */
    record CatalogVariant(String sku, List<ProductAttribute> attributes, boolean available, BigDecimal price,
            String imageUrl) {

        /** Forma anterior ao EST-F056, sem foto própria (a vitrine usa a capa do produto). */
        public CatalogVariant(String sku, List<ProductAttribute> attributes, boolean available, BigDecimal price) {
            this(sku, attributes, available, price, null);
        }
    }

    /** Detalhe público de um item do catálogo (ECM-F002), com a grade de variações ativas. */
    record CatalogItemDetail(String sku, String name, String category, BigDecimal price, boolean available,
            List<CatalogVariant> variants, String imageUrl, boolean onSale, BigDecimal originalPrice,
            boolean superPromo, String description, String videoUrl, List<String> images,
            List<QuantityPromotion> quantityPromotions) {

        public CatalogItemDetail {
            quantityPromotions = quantityPromotions == null ? List.of() : List.copyOf(quantityPromotions);
        }

        public CatalogItemDetail(String sku, String name, String category, BigDecimal price, boolean available,
                List<CatalogVariant> variants, String imageUrl, boolean onSale, BigDecimal originalPrice,
                boolean superPromo, String description, String videoUrl, List<String> images) {
            this(sku, name, category, price, available, variants, imageUrl, onSale, originalPrice, superPromo,
                    description, videoUrl, images, List.of());
        }
    }

    /**
     * Catálogo público paginado (ECM-F002, Fatia 8): só produto ativo e precificado, com preço
     * efetivo e disponibilidade no depósito padrão do marketplace ({@code
     * EstoqueUseCase#getDefaultWarehouse}).
     *
     * @param onSale filtro opcional de promoção (Estágio 01 do admin) — {@code null} não filtra;
     *        {@code true} devolve só os produtos em promoção, para a vitrine "Promoções" do
     *        marketplace (mahal-market).
     * @throws com.cernecommerce.core.domain.exception.estoque.DefaultWarehouseNotConfiguredException
     *         se o depósito padrão do marketplace não estiver configurado
     */
    default PageResult<CatalogItem> listCatalog(int page, int size, Boolean onSale) {
        return listCatalog(page, size, onSale, null);
    }

    /**
     * @param categoryId filtro opcional de categoria — {@code null} devolve o catálogo inteiro,
     *        já na ordem da vitrine (categoria em destaque primeiro).
     */
    default PageResult<CatalogItem> listCatalog(int page, int size, Boolean onSale, Long categoryId) {
        return listCatalog(page, size, onSale, categoryId, null);
    }

    /**
     * @param search busca livre opcional (EST-F029) — nome, SKU, categoria ou marca, sem caixa nem
     *        acento. {@code null} não filtra.
     */
    PageResult<CatalogItem> listCatalog(int page, int size, Boolean onSale, Long categoryId, String search);

    /** Categorias ativas na ordem da vitrine — a primeira linha do app sai daqui. */
    java.util.List<Category> listCategories();

    /**
     * Detalhe público de um item do catálogo (ECM-F002), com a grade de variações ativas e a
     * disponibilidade de cada uma. Aceita qualquer SKU do catálogo — o do próprio pai ou o de uma
     * variação (mesma resolução de {@code EstoqueUseCase#findProductBySku}).
     *
     * @throws com.cernecommerce.core.domain.exception.estoque.ProductNotFoundException se o SKU
     *         não existir, ou existir mas estiver inativo ou sem preço — do ponto de vista do
     *         cliente, "fora de venda" e "não existe" são a mesma coisa (mesmo raciocínio de
     *         pedido de outro cliente responder 404, plano §5.4)
     * @throws com.cernecommerce.core.domain.exception.estoque.DefaultWarehouseNotConfiguredException
     *         se o depósito padrão do marketplace não estiver configurado
     */
    CatalogItemDetail getCatalogItem(String sku);

    // ---------------------------------------------------------------------------------------
    // Carrinho e checkout (ECM-F003 + ECM-C002, Fatia 9)
    // ---------------------------------------------------------------------------------------

    /**
     * Linha do carrinho já enriquecida para exibição (plano §2.9: preço é resolvido do catálogo
     * na exibição, nunca guardado). {@code unitPrice}/{@code subtotal} nulos e {@code available}
     * falso sinalizam um SKU que não resolve mais preço — hoje inalcançável na prática (nada
     * despreço um produto depois de precificado), mas o contrato não assume isso para sempre.
     */
    record CartItemView(String sku, BigDecimal quantity, BigDecimal unitPrice, BigDecimal subtotal,
            boolean available, String kitBundleId, Long kitTemplateId, Long kitStepId, BigDecimal discountAmount,
            Long promotionId, String promotionName, BigDecimal promotionDiscountAmount) {

        /**
         * {@code discountAmount} é o desconto do kit montável. {@code promotionDiscountAmount}, o da
         * promoção por quantidade, calculado no servidor e separado para a tela mostrar "Promoções".
         */
        public CartItemView {
            promotionDiscountAmount = promotionDiscountAmount == null ? BigDecimal.ZERO : promotionDiscountAmount;
        }

        public CartItemView(String sku, BigDecimal quantity, BigDecimal unitPrice, BigDecimal subtotal,
                boolean available, String kitBundleId, Long kitTemplateId, Long kitStepId, BigDecimal discountAmount) {
            this(sku, quantity, unitPrice, subtotal, available, kitBundleId, kitTemplateId, kitStepId, discountAmount,
                    null, null, BigDecimal.ZERO);
        }

        public CartItemView withPromotion(Long id, String name, BigDecimal amount) {
            return new CartItemView(sku, quantity, unitPrice, subtotal, available, kitBundleId, kitTemplateId,
                    kitStepId, discountAmount, id, name, amount);
        }

        /** Linha avulsa, sem desconto de kit. */
        public CartItemView(String sku, BigDecimal quantity, BigDecimal unitPrice, BigDecimal subtotal,
                boolean available) {
            this(sku, quantity, unitPrice, subtotal, available, null, null, null, BigDecimal.ZERO);
        }
    }

    /**
     * Carrinho do cliente autenticado, pronto para exibição. {@code total} já é o líquido — a
     * soma dos subtotais menos {@code discountTotal}, que é o desconto dos kits montáveis
     * (ECM-F008). Sem kit, {@code discountTotal} é zero e {@code total} é o que sempre foi.
     */
    record CartView(List<CartItemView> items, BigDecimal total, Instant updatedAt, BigDecimal discountTotal,
            BigDecimal promotionDiscountTotal) {

        /** {@code total} sai líquido do kit e da promoção por quantidade. */
        public CartView {
            promotionDiscountTotal = promotionDiscountTotal == null ? BigDecimal.ZERO : promotionDiscountTotal;
        }

        public CartView(List<CartItemView> items, BigDecimal total, Instant updatedAt, BigDecimal discountTotal) {
            this(items, total, updatedAt, discountTotal, BigDecimal.ZERO);
        }

        public CartView(List<CartItemView> items, BigDecimal total, Instant updatedAt) {
            this(items, total, updatedAt, BigDecimal.ZERO);
        }
    }

    /**
     * Carrinho do cliente autenticado (username resolvido do principal — nunca de um customerId
     * do request). Carrinho nunca usado devolve uma view vazia, não erro.
     */
    CartView getCart(String username);

    /**
     * Upsert de quantidade (PUT — idempotente): define a quantidade da linha, criando o carrinho e
     * a linha se for a primeira vez. Valida o SKU contra o catálogo (existe e tem preço) antes de
     * gravar — mesma checagem que o checkout fará de novo, porque o preço nunca é guardado aqui.
     *
     * @throws com.cernecommerce.core.domain.exception.estoque.ProductNotFoundException se o SKU
     *         não existir no catálogo
     * @throws com.cernecommerce.core.domain.exception.pedido.ProductNotPricedException se o
     *         produto não tiver preço a cobrar
     */
    CartView upsertCartItem(String username, String sku, BigDecimal quantity);

    /**
     * Remove uma linha do carrinho.
     *
     * @throws com.cernecommerce.core.domain.exception.ecommerce.CartItemNotFoundException se o SKU
     *         não estiver no carrinho
     */
    CartView removeCartItem(String username, String sku);

    /**
     * ECM-F008 — põe um kit montável no carrinho. A escolha é validada e cotada agora
     * ({@link KitBuilderUseCase#quote}) e de novo no checkout; o carrinho continua sem guardar
     * preço. Cada chamada é um pacote novo, mesmo que igual a um que já está no carrinho.
     *
     * @throws com.cernecommerce.core.domain.exception.estoque.InvalidKitSelectionException se a
     *         escolha não fecha um kit válido
     */
    CartView addKitToCart(String username, KitSelection selection);

    /**
     * Tira o pacote inteiro do carrinho — item de kit não sai sozinho, porque sem ele o desconto
     * cotado deixaria de valer.
     *
     * @throws com.cernecommerce.core.domain.exception.ecommerce.CartItemNotFoundException se o
     *         pacote não estiver no carrinho
     */
    CartView removeKitFromCart(String username, String kitBundleId);

    /**
     * Pedido criado, a URL do gateway (nula no modo {@code BALCAO}, ECM-F009) e o atendimento que
     * entrou na fila do caixa.
     */
    record CheckoutResult(Order order, String checkoutUrl, AtendimentoPedidoApp atendimento) {

        public CheckoutResult(Order order, String checkoutUrl) {
            this(order, checkoutUrl, null);
        }
    }

    /**
     * ECM-F009 — o que o cliente escolhe no checkout. {@code delivery} nula é retirada; na entrega
     * a taxa vem zerada (o caixa define no aceite) e a preferência tem de ser Pix.
     * {@code cashbackToRedeem} (V186): quanto do saldo de cashback usar; debitado já no checkout, e
     * devolvido se o pedido for recusado, expirar ou for cancelado.
     */
    record CheckoutCommand(OrderDelivery delivery, PreferenciaPagamento preferenciaPagamento, String observacao,
            BigDecimal expectedPromotionDiscount, BigDecimal cashbackToRedeem) {

        public CheckoutCommand(OrderDelivery delivery, PreferenciaPagamento preferenciaPagamento, String observacao,
                BigDecimal expectedPromotionDiscount) {
            this(delivery, preferenciaPagamento, observacao, expectedPromotionDiscount, null);
        }

        public CheckoutCommand(OrderDelivery delivery, PreferenciaPagamento preferenciaPagamento, String observacao) {
            this(delivery, preferenciaPagamento, observacao, null, null);
        }

        /** O checkout sem corpo, como o front antigo chama: retirada, pagando no balcão. */
        public static CheckoutCommand retirada() {
            return new CheckoutCommand(null, null, null);
        }
    }

    /** V186 — saldo de cashback do cliente e a prévia de resgate para um carrinho que vale {@code amount}. */
    record ShopCashbackView(com.cernecommerce.core.domain.model.cashback.CashbackBalance balance,
            com.cernecommerce.core.domain.model.cashback.CashbackRedemptionQuote quote) {
    }

    /**
     * V186 — saldo de cashback do cliente autenticado e quanto ele pode usar numa compra cuja
     * mercadoria vale {@code merchandiseAmount} (o total do carrinho, já com desconto/promoção).
     * Nulo vale zero — só o saldo.
     */
    ShopCashbackView getCashback(String username, BigDecimal merchandiseAmount);

    /** Checkout sem escolhas — retirada no balcão. Ver {@link #checkout(String, CheckoutCommand)}. */
    default CheckoutResult checkout(String username) {
        return checkout(username, CheckoutCommand.retirada());
    }

    /**
     * Checkout (ECM-F003 + ECM-F004): consome o carrinho do cliente autenticado inteiro, cria o
     * pedido em {@code AGUARDANDO_PAGAMENTO}, reserva o estoque de cada item no depósito padrão do
     * marketplace e cria a cobrança no gateway de pagamento, tudo na mesma transação — se a
     * reserva de qualquer item ou a criação da cobrança falhar, nada é persistido. O carrinho só é
     * esvaziado se tudo suceder.
     *
     * <p>ECM-F009/F010/F011 — no modo {@code BALCAO} ({@code shop.checkout.modo-pagamento}, o
     * padrão) não há cobrança no gateway: o pedido entra na fila do caixa com aviso em tempo real,
     * e a reserva vale até o horário-limite do dia ({@code shop.pedido.hora-limite}).</p>
     *
     * <p>Preço, custo e taxa de cashback são resolvidos e carimbados aqui — nunca do que estava no
     * carrinho — porque é o único jeito de a numeração e o valor cobrado corresponderem ao
     * catálogo no instante da compra, não no instante em que o item foi adicionado.</p>
     *
     * @throws com.cernecommerce.core.domain.exception.ecommerce.CartEmptyException se o carrinho
     *         estiver vazio
     * @throws com.cernecommerce.core.domain.exception.estoque.ProductNotFoundException se algum
     *         SKU do carrinho não existir mais no catálogo
     * @throws com.cernecommerce.core.domain.exception.pedido.ProductNotPricedException se algum
     *         item do carrinho não tiver mais preço
     * @throws com.cernecommerce.core.domain.exception.estoque.InsufficientStockException se algum
     *         item não tiver disponível suficiente
     * @throws com.cernecommerce.core.domain.exception.estoque.DefaultWarehouseNotConfiguredException
     *         se o depósito padrão do marketplace não estiver configurado
     * @throws com.cernecommerce.core.domain.exception.pagamento.PaymentGatewayException se o
     *         gateway falhar ao criar a cobrança
     * @throws com.cernecommerce.core.domain.exception.pedido.InvalidDeliveryException se a entrega
     *         vier sem endereço, ou com preferência de pagamento que não seja Pix
     */
    CheckoutResult checkout(String username, CheckoutCommand command);

    /** Pedidos do cliente autenticado, de qualquer canal, do mais recente para o mais antigo. */
    PageResult<Order> listMyOrders(String username, int page, int size);

    /**
     * Um pedido do cliente autenticado.
     *
     * @throws com.cernecommerce.core.domain.exception.pedido.OrderNotFoundException se o pedido
     *         não existir <b>ou</b> pertencer a outro cliente — as duas coisas respondem igual
     *         (404, não 403): confirmar que o pedido existe transformaria a rota num oráculo de
     *         enumeração (plano §5.4).
     */
    Order getMyOrder(String username, Long orderId);

    /**
     * Cancela um pedido do cliente autenticado (só antes de pagamento confirmado — a mesma máquina
     * de estados de {@link OrderUseCase#cancelOrder}, que faz o trabalho de verdade depois da
     * checagem de propriedade). Libera a reserva de estoque.
     *
     * @throws com.cernecommerce.core.domain.exception.pedido.OrderNotFoundException se o pedido
     *         não existir ou pertencer a outro cliente (mesmo raciocínio de {@link #getMyOrder})
     * @throws com.cernecommerce.core.domain.exception.pedido.InvalidOrderStatusTransitionException
     *         se o pedido já tiver pagamento confirmado
     */
    Order cancelMyOrder(String username, Long orderId, String reason);
}
