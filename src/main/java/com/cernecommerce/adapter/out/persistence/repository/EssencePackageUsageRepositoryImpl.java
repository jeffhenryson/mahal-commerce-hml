package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.EssencePackageUsageEntity;
import com.cernecommerce.core.domain.model.pdv.EssencePackageUsage;
import com.cernecommerce.core.domain.model.pdv.PurchaseLookup;
import com.cernecommerce.core.domain.model.pdv.PurchasedEssenceItem;
import com.cernecommerce.core.ports.out.pdv.EssencePackageUsageRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * PDV-F064 — os usos em JPA; a leitura dos pacotes comprados em SQL padrão (Postgres e o H2 dos testes),
 * porque cruza pedido, item, reembolso e catálogo sem precisar do agregado do pedido.
 */
@Repository
@Transactional
public class EssencePackageUsageRepositoryImpl implements EssencePackageUsageRepository {

    /** O item como pacote: dono e status do pedido, e o reembolso somado. */
    private static final String PURCHASED_SELECT = """
            SELECT o.id, o.order_number, oi.id, o.customer_id, o.status, oi.sku, oi.quantity,
                   (SELECT COALESCE(SUM(r.quantity), 0) FROM order_item_refund r WHERE r.order_item_id = oi.id),
                   o.concluded_at
              FROM order_item oi
              JOIN sales_order o ON o.id = oi.order_id
            """;

    /**
     * Filtro comum: pedido concluído e SKU de produto vendido por sessão. O SKU do item é o do produto (sem
     * variações) ou o de uma variação; session_product mora no pai.
     */
    private static final String CONCLUDED_SESSION_ITEMS = " AND o.status = 'CONCLUIDO'"
            + " AND EXISTS (SELECT 1 FROM product p LEFT JOIN product_variant v ON v.product_id = p.id"
            + "             WHERE p.session_product = TRUE AND (p.sku = oi.sku OR v.sku = oi.sku))"
            + " ORDER BY o.concluded_at DESC, oi.id DESC";

    private static final RowMapper<PurchasedEssenceItem> PURCHASED_ROW = (rs, i) -> new PurchasedEssenceItem(
            rs.getLong(1), rs.getString(2), rs.getLong(3), (Long) rs.getObject(4, Long.class), rs.getString(5),
            rs.getString(6), rs.getBigDecimal(7), rs.getBigDecimal(8), instant(rs.getTimestamp(9)));

    private final EssencePackageUsageJpaRepository jpa;
    private final JdbcTemplate jdbc;

    public EssencePackageUsageRepositoryImpl(EssencePackageUsageJpaRepository jpa, JdbcTemplate jdbc) {
        this.jpa = jpa;
        this.jdbc = jdbc;
    }

    @Override
    public EssencePackageUsage save(EssencePackageUsage usage) {
        EssencePackageUsageEntity e = new EssencePackageUsageEntity();
        e.setId(usage.id());
        e.setCustomerId(usage.customerId());
        e.setOrderId(usage.orderId());
        e.setOrderItemId(usage.orderItemId());
        e.setComandaItemId(usage.comandaItemId());
        e.setTableLabel(usage.tableLabel());
        e.setUsedAt(usage.usedAt());
        e.setOperatorId(usage.operatorId());
        e.setReversedAt(usage.reversedAt());
        return toDomain(jpa.save(e));
    }

    @Override
    @Transactional(readOnly = true)
    public long countActiveByOrderItem(Long orderItemId) {
        return jpa.countByOrderItemIdAndReversedAtIsNull(orderItemId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EssencePackageUsage> findByComandaItems(Collection<Long> comandaItemIds) {
        if (comandaItemIds.isEmpty()) {
            return List.of();
        }
        return jpa.findByComandaItemIdInOrderByIdAsc(comandaItemIds).stream().map(this::toDomain).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<EssencePackageUsage> findActiveByOrderItems(Collection<Long> orderItemIds) {
        if (orderItemIds.isEmpty()) {
            return List.of();
        }
        return jpa.findByOrderItemIdInAndReversedAtIsNullOrderByIdAsc(orderItemIds).stream()
                .map(this::toDomain).toList();
    }

    @Override
    public int reverseActiveByComandaItems(Collection<Long> comandaItemIds, Instant at) {
        if (comandaItemIds.isEmpty()) {
            return 0;
        }
        return jpa.reverseActive(comandaItemIds, at);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PurchasedEssenceItem> findPurchasedItem(Long orderItemId) {
        return jdbc.query(PURCHASED_SELECT + " WHERE oi.id = ?", PURCHASED_ROW, orderItemId).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PurchasedEssenceItem> findPurchasedSessionItems(Long customerId) {
        return jdbc.query(PURCHASED_SELECT + " WHERE o.customer_id = ?" + CONCLUDED_SESSION_ITEMS,
                PURCHASED_ROW, customerId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<PurchasedEssenceItem> findPurchasedSessionItemsOfOrder(Long orderId) {
        return jdbc.query(PURCHASED_SELECT + " WHERE o.id = ?" + CONCLUDED_SESSION_ITEMS, PURCHASED_ROW, orderId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<PurchaseLookup> findOrderByNumber(String orderNumber) {
        String sql = "SELECT o.id, o.order_number, o.status, o.customer_id, c.nome"
                + "  FROM sales_order o LEFT JOIN customers c ON c.id = o.customer_id"
                + " WHERE o.order_number = ?";
        return jdbc.query(sql, (rs, i) -> new PurchaseLookup(rs.getLong(1), rs.getString(2), rs.getString(3),
                (Long) rs.getObject(4, Long.class), rs.getString(5)), orderNumber).stream().findFirst();
    }

    private EssencePackageUsage toDomain(EssencePackageUsageEntity e) {
        return new EssencePackageUsage(e.getId(), e.getCustomerId(), e.getOrderId(), e.getOrderItemId(),
                e.getComandaItemId(), e.getTableLabel(), e.getUsedAt(), e.getOperatorId(), e.getReversedAt());
    }

    private static Instant instant(Timestamp ts) {
        return ts == null ? null : ts.toInstant();
    }
}
