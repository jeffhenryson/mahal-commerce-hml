package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.estoque.ProductNotFoundException;
import com.cernecommerce.core.domain.exception.pedido.OrderNotFoundException;
import com.cernecommerce.core.domain.exception.pdv.CustomerPackageExpiredException;
import com.cernecommerce.core.domain.exception.pdv.CustomerPackageInvalidException;
import com.cernecommerce.core.domain.exception.pdv.CustomerPackageLimitException;
import com.cernecommerce.core.domain.exception.pdv.SessionCustomerRequiredException;
import com.cernecommerce.core.domain.model.auth.User;
import com.cernecommerce.core.domain.model.estoque.Product;
import com.cernecommerce.core.domain.model.estoque.ProductAttribute;
import com.cernecommerce.core.domain.model.estoque.ProductVariant;
import com.cernecommerce.core.domain.model.pdv.Comanda;
import com.cernecommerce.core.domain.model.pdv.EssencePackageUsage;
import com.cernecommerce.core.domain.model.pdv.PurchaseLookup;
import com.cernecommerce.core.domain.model.pdv.PurchasedEssenceItem;
import com.cernecommerce.core.domain.model.pedido.OrderStatus;
import com.cernecommerce.core.ports.in.EssenciaClienteUseCase;
import com.cernecommerce.core.ports.in.EstoqueUseCase;
import com.cernecommerce.core.ports.out.pdv.EssencePackageUsageRepository;
import com.cernecommerce.core.ports.out.user.UserRepository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * PDV-F064 — o pacote de essência que o cliente comprou numa compra anterior, usado na sessão
 * {@code ESSENCIA_CLIENTE}.
 *
 * <p>O {@code ComandaService} chama {@link #requireUsable}, {@link #recordUse} e {@link #reverseUses} dentro da
 * transação da sessão: o uso nasce e é estornado junto com a linha. A leitura (lista do cliente e o número do
 * uso de cada sessão) é a {@link EssenciaClienteUseCase}.</p>
 *
 * <p>O dono do pacote é {@code sales_order.customer_id}. O vínculo de cliente feito depois da venda
 * ({@code order_customer_link}) já grava ali o dono novo; a tabela de vínculos é só o histórico. Pacote de
 * compra anônima (sem dono) vale em qualquer mesa: quem tem o cupom tem a essência.</p>
 */
public class EssenciaClienteService implements EssenciaClienteUseCase {

    private final EssencePackageUsageRepository usageRepository;
    private final EstoqueUseCase estoqueUseCase;
    private final SessionMenuService sessionMenu;
    private final UserRepository userRepository;
    private final Clock clock;

    public EssenciaClienteService(EssencePackageUsageRepository usageRepository, EstoqueUseCase estoqueUseCase,
            SessionMenuService sessionMenu, UserRepository userRepository, Clock clock) {
        this.usageRepository = usageRepository;
        this.estoqueUseCase = estoqueUseCase;
        this.sessionMenu = sessionMenu;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    /**
     * As validações do lançamento, na ordem do contrato com o front, antes de qualquer gravação.
     *
     * @param essenceSku o sabor da sessão: tem de ser o SKU do item comprado
     * @param overLimit  o operador confirmou usar acima do limite
     * @return o pacote, para {@link #recordUse}
     */
    public PurchasedEssenceItem requireUsable(Comanda comanda, Long orderItemId, String essenceSku,
            boolean overLimit) {
        // Sem pacote escolhido numa mesa sem cliente, o que falta primeiro é o cliente.
        if (orderItemId == null) {
            if (comanda.customerId() == null) {
                throw new SessionCustomerRequiredException(comanda.id());
            }
            throw new CustomerPackageInvalidException("Escolha a essência que o cliente comprou (pedidoItemId)");
        }
        PurchasedEssenceItem item = usageRepository.findPurchasedItem(orderItemId).orElse(null);
        // Compra anônima: quem tem o cupom tem a essência, em qualquer mesa. Com dono, só na mesa dele.
        boolean anonima = item != null && item.customerId() == null;
        if (!anonima && comanda.customerId() == null) {
            throw new SessionCustomerRequiredException(comanda.id());
        }
        if (item == null) {
            throw new CustomerPackageInvalidException("Item de pedido " + orderItemId + " não encontrado");
        }
        if (!anonima && !comanda.customerId().equals(item.customerId())) {
            throw new CustomerPackageInvalidException("O item " + orderItemId + " não é de um pedido deste cliente");
        }
        if (!OrderStatus.CONCLUIDO.name().equals(item.orderStatus())) {
            throw new CustomerPackageInvalidException("O pedido do item " + orderItemId + " não está concluído");
        }
        if (item.remainingQuantity().signum() <= 0) {
            throw new CustomerPackageInvalidException("O item " + orderItemId + " foi totalmente reembolsado");
        }
        Product product = sessionProduct(item.sku())
                .orElseThrow(() -> new CustomerPackageInvalidException(
                        "O item " + orderItemId + " não é essência de sessão"));
        if (product.sessionTierId() == null) {
            throw new CustomerPackageInvalidException("A essência " + item.sku() + " não tem faixa de sessão");
        }
        if (!item.sku().equals(essenceSku)) {
            throw new CustomerPackageInvalidException("A essência da sessão (" + essenceSku
                    + ") não é a do pacote do cliente (" + item.sku() + ")");
        }
        Integer validadeDias = sessionMenu.getSettings().essenciaClienteValidadeDias();
        if (expired(item, validadeDias, clock.instant())) {
            throw new CustomerPackageExpiredException(orderItemId, validadeDias);
        }
        Long limite = limit(product, item);
        if (limite != null && !overLimit) {
            long usos = usageRepository.countActiveByOrderItem(orderItemId);
            if (usos >= limite) {
                throw new CustomerPackageLimitException(orderItemId, usos, limite);
            }
        }
        return item;
    }

    /** Grava o uso da sessão recém-lançada. */
    public void recordUse(PurchasedEssenceItem item, Long comandaItemId, String tableLabel, String username) {
        Long operatorId = username == null ? null
                : userRepository.findByUsername(username).map(User::getId).orElse(null);
        usageRepository.save(EssencePackageUsage.register(item, comandaItemId, tableLabel, operatorId,
                clock.instant()));
    }

    /** Estorna o uso das linhas (sessão removida, desistida ou mesa cancelada). Linha sem uso é ignorada. */
    public void reverseUses(Collection<Long> comandaItemIds) {
        List<Long> ids = comandaItemIds.stream().filter(Objects::nonNull).distinct().toList();
        if (!ids.isEmpty()) {
            usageRepository.reverseActiveByComandaItems(ids, clock.instant());
        }
    }

    /** O item de pedido da sessão {@code ESSENCIA_CLIENTE}: o do seu uso mais recente, estornado ou não. */
    public Optional<Long> orderItemOf(Long comandaItemId) {
        List<EssencePackageUsage> usos = usageRepository.findByComandaItems(List.of(comandaItemId));
        return usos.isEmpty() ? Optional.empty() : Optional.of(usos.getLast().orderItemId());
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, UsoDaSessao> usosDasSessoes(Collection<Long> comandaItemIds) {
        List<Long> ids = comandaItemIds.stream().filter(Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return Map.of();
        }
        // O uso mais recente de cada linha: o repetir e o estorno não regravam, e só há mais de um se a
        // linha foi estornada e o id reaproveitado — o que não acontece com BIGSERIAL.
        Map<Long, EssencePackageUsage> porLinha = new LinkedHashMap<>();
        for (EssencePackageUsage u : usageRepository.findByComandaItems(ids)) {
            porLinha.put(u.comandaItemId(), u);
        }
        if (porLinha.isEmpty()) {
            return Map.of();
        }
        Set<Long> pacotes = porLinha.values().stream().map(EssencePackageUsage::orderItemId)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        // Ativos de cada pacote em ordem de id: a posição de um uso é o número dele.
        Map<Long, List<Long>> ativosPorPacote = new HashMap<>();
        for (EssencePackageUsage u : usageRepository.findActiveByOrderItems(pacotes)) {
            ativosPorPacote.computeIfAbsent(u.orderItemId(), k -> new ArrayList<>()).add(u.id());
        }
        Map<Long, UsoDaSessao> resultado = new LinkedHashMap<>();
        porLinha.forEach((linha, uso) -> {
            Integer ordem = null;
            if (uso.isActive()) {
                int pos = ativosPorPacote.getOrDefault(uso.orderItemId(), List.of()).indexOf(uso.id());
                ordem = pos < 0 ? null : pos + 1;
            }
            resultado.put(linha, new UsoDaSessao(uso.orderItemId(), ordem));
        });
        return resultado;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EssenciaComprada> listarCompradas(Long customerId) {
        return compradas(usageRepository.findPurchasedSessionItems(customerId));
    }

    @Override
    @Transactional(readOnly = true)
    public CompraEssencias buscarPelaCompra(String numero) {
        String orderNumber = numero == null ? "" : numero.trim().replaceFirst("^#", "").trim();
        if (orderNumber.isEmpty()) {
            throw new OrderNotFoundException(orderNumber);
        }
        PurchaseLookup pedido = usageRepository.findOrderByNumber(orderNumber)
                .orElseThrow(() -> new OrderNotFoundException(orderNumber));
        List<EssenciaComprada> essencias;
        if (!OrderStatus.CONCLUIDO.name().equals(pedido.status())) {
            essencias = List.of();
        } else if (pedido.customerId() != null) {
            essencias = listarCompradas(pedido.customerId());
        } else {
            essencias = compradas(usageRepository.findPurchasedSessionItemsOfOrder(pedido.orderId()));
        }
        return new CompraEssencias(pedido.orderId(), pedido.orderNumber(), pedido.status(), pedido.customerId(),
                pedido.customerName(), essencias);
    }

    /** Os itens como pacotes: sem os totalmente reembolsados, os vencidos e os que não são essência de sessão. */
    private List<EssenciaComprada> compradas(List<PurchasedEssenceItem> encontrados) {
        List<PurchasedEssenceItem> itens = encontrados.stream()
                .filter(i -> i.remainingQuantity().signum() > 0)
                .toList();
        if (itens.isEmpty()) {
            return List.of();
        }
        Integer validadeDias = sessionMenu.getSettings().essenciaClienteValidadeDias();
        Instant agora = clock.instant();
        Set<String> skus = itens.stream().map(PurchasedEssenceItem::sku).collect(Collectors.toSet());
        Map<String, Product> produtos = new HashMap<>();
        for (Product p : estoqueUseCase.findProductsByAnySku(skus)) {
            produtos.put(p.sku(), p);
            if (p.variants() != null) {
                p.variants().forEach(v -> produtos.put(v.sku(), p));
            }
        }
        Map<Long, List<EssencePackageUsage>> usos = usageRepository.findActiveByOrderItems(
                        itens.stream().map(PurchasedEssenceItem::orderItemId).toList()).stream()
                .collect(Collectors.groupingBy(EssencePackageUsage::orderItemId));
        List<EssenciaComprada> lista = new ArrayList<>();
        for (PurchasedEssenceItem item : itens) {
            Product p = produtos.get(item.sku());
            if (p == null || !isSessionEssence(p, item.sku()) || expired(item, validadeDias, agora)) {
                continue;
            }
            List<EssencePackageUsage> doItem = usos.getOrDefault(item.orderItemId(), List.of());
            Instant ultimo = doItem.stream().map(EssencePackageUsage::usedAt).max(Instant::compareTo).orElse(null);
            Long limite = limit(p, item);
            lista.add(new EssenciaComprada(item.orderId(), item.orderNumber(), item.orderItemId(), item.sku(),
                    flavor(p, item.sku()), p.brand(), weight(p, item.sku()), p.sessionTierId(), item.concludedAt(),
                    units(item), doItem.size(), limite, ultimo));
        }
        return lista;
    }

    private Optional<Product> sessionProduct(String sku) {
        try {
            Product p = estoqueUseCase.findProductBySku(sku);
            return isSessionEssence(p, sku) ? Optional.of(p) : Optional.empty();
        } catch (ProductNotFoundException e) {
            return Optional.empty();
        }
    }

    /** Essência de sessão de verdade: produto de sessão, não kit, e o SKU é o sabor (não a base com variações). */
    private static boolean isSessionEssence(Product p, String sku) {
        boolean baseComVariacoes = p.sku().equals(sku) && p.variants() != null && !p.variants().isEmpty();
        return p.sessionProduct() && !p.isKit() && !baseComVariacoes;
    }

    private static boolean expired(PurchasedEssenceItem item, Integer validadeDias, Instant agora) {
        return validadeDias != null && item.concludedAt() != null
                && item.concludedAt().plus(Duration.ofDays(validadeDias)).isBefore(agora);
    }

    /** {@code sessions_per_unit} × unidades que continuam do cliente; nulo sem "rende". */
    private static Long limit(Product p, PurchasedEssenceItem item) {
        Integer rende = p.sessionsPerUnit();
        return rende == null ? null : (long) rende * units(item);
    }

    private static int units(PurchasedEssenceItem item) {
        return item.remainingQuantity().max(BigDecimal.ZERO).intValue();
    }

    /** O sabor: o atributo "Sabor" da variação; sem ele, os atributos dela; sem variação, o nome do produto. */
    private static String flavor(Product p, String sku) {
        List<ProductAttribute> attrs = variantAttributes(p, sku);
        Optional<String> sabor = attribute(attrs, "sabor");
        if (sabor.isPresent()) {
            return sabor.get();
        }
        String outros = attrs.stream()
                .filter(a -> !isType(a, "peso"))
                .map(ProductAttribute::value).filter(Objects::nonNull)
                .collect(Collectors.joining(" · "));
        return outros.isBlank() ? p.name() : outros;
    }

    /** O peso: o atributo "Peso" da variação ou, sem ele, o do produto. */
    private static String weight(Product p, String sku) {
        return attribute(variantAttributes(p, sku), "peso")
                .or(() -> attribute(p.attributes() == null ? List.of() : p.attributes(), "peso"))
                .orElse(null);
    }

    private static List<ProductAttribute> variantAttributes(Product p, String sku) {
        if (p.variants() == null) {
            return List.of();
        }
        return p.variants().stream().filter(v -> v.sku().equals(sku)).findFirst()
                .map(ProductVariant::attributes).orElse(List.of());
    }

    private static Optional<String> attribute(List<ProductAttribute> attrs, String type) {
        return attrs.stream().filter(a -> isType(a, type)).map(ProductAttribute::value)
                .filter(v -> v != null && !v.isBlank()).findFirst();
    }

    private static boolean isType(ProductAttribute a, String type) {
        return a.type() != null && a.type().trim().toLowerCase(Locale.ROOT).equals(type);
    }
}
