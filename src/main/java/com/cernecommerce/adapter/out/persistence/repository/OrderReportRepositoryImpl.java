package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.Money;
import com.cernecommerce.core.domain.model.loja.DiaComercial;
import com.cernecommerce.core.domain.model.loja.HorarioLoja;
import com.cernecommerce.core.domain.model.pedido.MarginSummary;
import com.cernecommerce.core.domain.model.pedido.OrderStatus;
import com.cernecommerce.core.domain.model.pedido.OrderSummary;
import com.cernecommerce.core.domain.model.pedido.SalesChannel;
import com.cernecommerce.core.domain.model.pedido.TopSeller;
import com.cernecommerce.core.ports.out.loja.HorarioLojaRepository;
import com.cernecommerce.core.ports.out.pedido.OrderReportRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Repository
@Transactional(readOnly = true)
public class OrderReportRepositoryImpl implements OrderReportRepository {

    /** Fuso da loja: o "dia" da série é o do calendário de quem vende, não o do banco. */
    static final java.time.ZoneId STORE_ZONE = java.time.ZoneId.of("America/Sao_Paulo");

    private final OrderJpaRepository orderJpaRepository;
    private final OrderItemJpaRepository orderItemJpaRepository;
    /** Virada do dia comercial (V218); nulo nos testes antigos = dia do calendário. */
    private final HorarioLojaRepository horarioLojaRepository;

    /** Consultas do carrossel "Mais vendidos" (essências, catálogo, faixas) que não cabem nos repositórios JPA. */
    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager em;

    public OrderReportRepositoryImpl(OrderJpaRepository orderJpaRepository,
            OrderItemJpaRepository orderItemJpaRepository, HorarioLojaRepository horarioLojaRepository) {
        this.orderJpaRepository = orderJpaRepository;
        this.orderItemJpaRepository = orderItemJpaRepository;
        this.horarioLojaRepository = horarioLojaRepository;
    }

    private DiaComercial diaComercial() {
        HorarioLoja h = horarioLojaRepository == null ? null : horarioLojaRepository.carregar();
        return h == null ? DiaComercial.meiaNoite() : h.diaComercial();
    }

    @Override
    public OrderSummary summarize(SalesChannel channel, OrderStatus status, Long customerId, String warehouseCode,
            Instant from, Instant to, int topProductsLimit) {
        String channelName = channel == null ? null : channel.name();
        String statusName = status == null ? null : status.name();

        List<OrderJpaRepository.StatusCountProjection> statusCounts = orderJpaRepository
                .countByStatus(channelName, statusName, customerId, warehouseCode, from, to);
        Map<OrderStatus, Long> ordersByStatus = statusCounts.stream()
                .collect(Collectors.toMap(p -> OrderStatus.valueOf(p.getStatus()),
                        OrderJpaRepository.StatusCountProjection::getCount));
        long totalOrders = ordersByStatus.values().stream().mapToLong(Long::longValue).sum();
        long cancelledOrRefunded = ordersByStatus.getOrDefault(OrderStatus.CANCELADO, 0L)
                + ordersByStatus.getOrDefault(OrderStatus.REEMBOLSADO, 0L);
        BigDecimal cancelledOrRefundedRate = totalOrders == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(cancelledOrRefunded)
                        .divide(BigDecimal.valueOf(totalOrders), 4, RoundingMode.HALF_UP);

        OrderJpaRepository.HeaderTotalsProjection totals = orderJpaRepository
                .findRevenueTotals(channelName, statusName, customerId, warehouseCode, from, to);
        BigDecimal averageTicket = totals.getOrderCount() == 0 ? BigDecimal.ZERO
                : totals.getTotalRevenueNet()
                        .divide(BigDecimal.valueOf(totals.getOrderCount()), Money.MONEY_SCALE, Money.ROUNDING);

        Map<SalesChannel, BigDecimal> revenueByChannel = orderJpaRepository
                .findRevenueByChannel(channelName, statusName, customerId, warehouseCode, from, to).stream()
                .collect(Collectors.toMap(p -> SalesChannel.valueOf(p.getChannel()),
                        OrderJpaRepository.ChannelRevenueProjection::getRevenue));

        // Pendência 9 — dia comercial da loja (V218: antes da virada é o dia anterior), agrupado aqui.
        DiaComercial diaComercial = diaComercial();
        java.util.TreeMap<java.time.LocalDate, BigDecimal[]> byDay = new java.util.TreeMap<>();
        for (Object[] row : orderJpaRepository.findPaidInstantsAndAmounts(channelName, statusName, customerId,
                warehouseCode, from, to)) {
            java.time.LocalDate day = diaComercial.diaDe((Instant) row[0]);
            BigDecimal[] acc = byDay.computeIfAbsent(day, d -> new BigDecimal[]{BigDecimal.ZERO, BigDecimal.ZERO});
            acc[0] = acc[0].add((BigDecimal) row[1]);
            acc[1] = acc[1].add(BigDecimal.ONE);
        }
        List<OrderSummary.DailyRevenue> dailyRevenue = byDay.entrySet().stream()
                .map(e -> new OrderSummary.DailyRevenue(e.getKey(), e.getValue()[0], e.getValue()[1].longValue()))
                .toList();

        List<OrderSummary.TopProduct> topProducts = orderItemJpaRepository
                .findTopProducts(channelName, statusName, customerId, warehouseCode, from, to, null,
                        PageRequest.of(0, topProductsLimit))
                .stream()
                .map(OrderReportRepositoryImpl::toTopProduct)
                .toList();

        return new OrderSummary(totalOrders, totals.getTotalRevenueNet(), totals.getTotalRevenueGross(),
                averageTicket, revenueByChannel, ordersByStatus, cancelledOrRefundedRate,
                dailyRevenue, topProducts,
                orderItemJpaRepository.sumPromotionDiscount(channelName, statusName, customerId, warehouseCode, from, to),
                totals.getDeliveryFeeTotal(), totals.getServiceFeeTotal());
    }

    @Override
    public List<OrderSummary.TopProduct> findTopProducts(SalesChannel channel, OrderStatus status,
            Long customerId, Instant from, Instant to, int limit, boolean byQuantity,
            OrderSummary.TopProduct.Kind kind) {
        String channelName = channel == null ? null : channel.name();
        String statusName = status == null ? null : status.name();
        String kindName = kind == null ? null : kind.name();
        Pageable pageable = PageRequest.of(0, limit);

        List<OrderItemJpaRepository.TopProductProjection> projections = byQuantity
                ? orderItemJpaRepository.findTopProductsByQuantity(channelName, statusName, customerId, null,
                        from, to, kindName, pageable)
                : orderItemJpaRepository.findTopProducts(channelName, statusName, customerId, null, from, to,
                        kindName, pageable);

        return projections.stream().map(OrderReportRepositoryImpl::toTopProduct).toList();
    }

    @Override
    public List<OrderSummary.TopProduct> findTopEssences(SalesChannel channel, Long customerId, Instant from,
            Instant to, int limit, boolean byQuantity) {
        // O 1º e o 2º sabor da sessão mesclada (PDV-F051) contam igual: os dois foram usados.
        Map<String, BigDecimal> usos = new java.util.HashMap<>();
        for (String coluna : List.of("essenceSku", "essenceSku2")) {
            jakarta.persistence.TypedQuery<Object[]> q = em.createQuery(
                    "SELECT ci." + coluna + ", SUM(ci.quantity) FROM ComandaItemEntity ci, OrderEntity o"
                            + " WHERE o.id = ci.closedInOrderId AND ci.mode = 'SESSAO' AND ci." + coluna
                            + " IS NOT NULL AND o.status IN :paid AND o.createdAt >= :from AND o.createdAt <= :to"
                            + (channel == null ? "" : " AND o.channel = :channel")
                            + (customerId == null ? "" : " AND o.customerId = :customerId")
                            + " GROUP BY ci." + coluna, Object[].class)
                    .setParameter("paid", CustomerInsightsRepositoryImpl.PAID_STATUSES)
                    .setParameter("from", from).setParameter("to", to);
            if (channel != null) {
                q.setParameter("channel", channel.name());
            }
            if (customerId != null) {
                q.setParameter("customerId", customerId);
            }
            for (Object[] r : q.getResultList()) {
                usos.merge((String) r[0], (BigDecimal) r[1], BigDecimal::add);
            }
        }
        Map<String, TopSeller.CatalogInfo> catalogo = catalogInfo(usos.keySet());
        return usos.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue().reversed()
                        .thenComparing(Map.Entry::getKey))
                .limit(limit)
                .map(e -> {
                    TopSeller.CatalogInfo info = catalogo.get(e.getKey());
                    return new OrderSummary.TopProduct(e.getKey(), info == null ? e.getKey() : info.name(),
                            e.getValue(), null, OrderSummary.TopProduct.Kind.ESSENCIA);
                })
                .toList();
    }

    @Override
    public Map<String, TopSeller.CatalogInfo> catalogInfo(java.util.Collection<String> skus) {
        Map<String, TopSeller.CatalogInfo> out = new java.util.HashMap<>();
        if (skus == null || skus.isEmpty()) {
            return out;
        }
        List<String> lista = List.copyOf(new java.util.LinkedHashSet<>(skus));
        Map<String, BigDecimal> saldo = new java.util.HashMap<>();
        for (Object[] r : em.createQuery("SELECT sb.sku, SUM(sb.quantity - sb.reservedQuantity) "
                + "FROM StockBalanceEntity sb WHERE sb.sku IN :skus GROUP BY sb.sku", Object[].class)
                .setParameter("skus", lista).getResultList()) {
            saldo.put((String) r[0], (BigDecimal) r[1]);
        }
        Map<String, BigDecimal[]> minimo = new java.util.HashMap<>();
        for (Object[] r : em.createQuery("SELECT rp.sku, MAX(rp.minQuantity), MAX(rp.criticalQuantity) "
                + "FROM ReorderPointEntity rp WHERE rp.sku IN :skus GROUP BY rp.sku", Object[].class)
                .setParameter("skus", lista).getResultList()) {
            minimo.put((String) r[0], new BigDecimal[] {(BigDecimal) r[1], (BigDecimal) r[2]});
        }
        // Variação: o nome leva o sabor/tamanho ("Ziggy 50g · Menta"), que é o que distingue no ranking.
        Map<String, String> atributos = new java.util.HashMap<>();
        for (Object[] r : em.createQuery("SELECT v.sku, a.value FROM ProductVariantEntity v JOIN v.attributes a "
                + "WHERE v.sku IN :skus ORDER BY a.value", Object[].class)
                .setParameter("skus", lista).getResultList()) {
            atributos.merge((String) r[0], (String) r[1], (a, b) -> a + " " + b);
        }
        List<Object[]> linhas = new java.util.ArrayList<>(em.createQuery(
                "SELECT p.sku, p.name, p.imageUrl, p.brand, p.category, p.testProduct FROM ProductEntity p"
                        + " WHERE p.sku IN :skus",
                Object[].class).setParameter("skus", lista).getResultList());
        linhas.addAll(em.createQuery("SELECT v.sku, p.name, COALESCE(v.imageUrl, p.imageUrl), p.brand, p.category, "
                + "p.testProduct FROM ProductVariantEntity v JOIN v.product p WHERE v.sku IN :skus", Object[].class)
                .setParameter("skus", lista).getResultList());
        for (Object[] r : linhas) {
            String sku = (String) r[0];
            String nome = atributos.containsKey(sku) ? r[1] + " · " + atributos.get(sku) : (String) r[1];
            BigDecimal[] min = minimo.get(sku);
            out.putIfAbsent(sku, new TopSeller.CatalogInfo(nome, (String) r[2], (String) r[3], (String) r[4],
                    saldo.get(sku), min == null ? null : min[0], min == null ? null : min[1],
                    Boolean.TRUE.equals(r[5])));
        }
        return out;
    }

    @Override
    public Map<Long, String> sessionTierNames(java.util.Collection<Long> ids) {
        Map<Long, String> out = new java.util.HashMap<>();
        if (ids == null || ids.isEmpty()) {
            return out;
        }
        for (Object[] r : em.createQuery("SELECT t.id, t.nome FROM SessionTierEntity t WHERE t.id IN :ids",
                Object[].class).setParameter("ids", List.copyOf(new java.util.HashSet<>(ids))).getResultList()) {
            out.put((Long) r[0], (String) r[1]);
        }
        return out;
    }

    private static OrderSummary.TopProduct toTopProduct(OrderItemJpaRepository.TopProductProjection p) {
        return new OrderSummary.TopProduct(p.getSku(),
                OrderSummary.TopProduct.nomeLegivel(p.getSku(), p.getCatalogName(), p.getItemName()),
                p.getQuantitySold(), p.getRevenue());
    }

    @Override
    public MarginSummary summarizeMargin(SalesChannel channel, String warehouseCode, Instant from, Instant to,
            int topProductsLimit) {
        String channelName = channel == null ? null : channel.name();

        OrderItemJpaRepository.MarginTotalsProjection totals = orderItemJpaRepository
                .findMarginTotals(channelName, warehouseCode, from, to);
        BigDecimal marginPercent = totals.getRevenue().signum() == 0 ? BigDecimal.ZERO
                : totals.getMargin().divide(totals.getRevenue(), Money.INTERMEDIATE_SCALE, Money.ROUNDING)
                        .multiply(Money.HUNDRED)
                        .setScale(Money.PERCENT_SCALE, Money.ROUNDING);

        List<MarginSummary.MarginByProduct> topProductsByMargin = orderItemJpaRepository
                .findTopProductsByMargin(channelName, warehouseCode, from, to, PageRequest.of(0, topProductsLimit))
                .stream()
                .map(p -> new MarginSummary.MarginByProduct(p.getSku(), p.getProductName(), p.getQuantitySold(),
                        p.getMargin()))
                .toList();

        return new MarginSummary(totals.getItemsConsidered(), totals.getRevenue(), totals.getCost(),
                totals.getMargin(), marginPercent, topProductsByMargin, totals.getPromotionDiscount(),
                totals.getDiscount().subtract(totals.getPromotionDiscount()));
    }
}
