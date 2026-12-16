package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.StockBoxEntity;
import com.cernecommerce.core.domain.model.estoque.caixa.BoxComposition;
import com.cernecommerce.core.domain.model.estoque.caixa.ConsumoCaixas;
import com.cernecommerce.core.domain.model.estoque.caixa.OrigemCaixa;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBox;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBoxStatus;
import com.cernecommerce.core.ports.out.estoque.StockBoxRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * {@link StockBoxRepository}: as caixas por JPA, e o interruptor, os saldos, a última venda e a última composição
 * em SQL que roda no Postgres e no H2 do perfil {@code dev}.
 */
@Repository
public class StockBoxRepositoryImpl implements StockBoxRepository {

    private static final Set<StockBoxStatus> ATIVAS = EnumSet.of(StockBoxStatus.FECHADA, StockBoxStatus.ABERTA);

    private final StockBoxJpaRepository jpa;
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate named;

    public StockBoxRepositoryImpl(StockBoxJpaRepository jpa, JdbcTemplate jdbc) {
        this.jpa = jpa;
        this.jdbc = jdbc;
        this.named = new NamedParameterJdbcTemplate(jdbc);
    }

    @Override
    public StockBox save(StockBox box) {
        StockBoxEntity e = box.id() == null ? new StockBoxEntity()
                : jpa.findById(box.id()).orElseGet(StockBoxEntity::new);
        copiar(box, e);
        StockBoxEntity salva = jpa.saveAndFlush(e);
        if (salva.getCode() == null) {
            // O código vem do id, que só existe depois do INSERT (mesma transação).
            salva.setCode(StockBox.codigo(salva.getId()));
            salva = jpa.saveAndFlush(salva);
        }
        return toDomain(salva);
    }

    @Override
    public List<StockBox> saveAll(List<StockBox> boxes) {
        List<StockBox> out = new ArrayList<>(boxes.size());
        for (StockBox b : boxes) {
            out.add(save(b));
        }
        return out;
    }

    @Override
    public Optional<StockBox> findById(Long id) {
        return id == null ? Optional.empty() : jpa.findById(id).map(StockBoxRepositoryImpl::toDomain);
    }

    @Override
    public List<StockBox> findActive(String sku, Long warehouseId) {
        return map(jpa.findBySkuAndWarehouseIdAndStatusIn(sku, warehouseId, ATIVAS));
    }

    @Override
    public List<StockBox> find(String sku, Long warehouseId, Set<StockBoxStatus> statuses) {
        boolean todos = statuses == null || statuses.isEmpty();
        if (warehouseId == null) {
            return map(todos ? jpa.findBySku(sku) : jpa.findBySkuAndStatusIn(sku, statuses));
        }
        return map(todos ? jpa.findBySkuAndWarehouseId(sku, warehouseId)
                : jpa.findBySkuAndWarehouseIdAndStatusIn(sku, warehouseId, statuses));
    }

    @Override
    public List<StockBox> findActiveBySkus(Collection<String> skus, Long warehouseId) {
        if (skus == null || skus.isEmpty()) {
            return List.of();
        }
        return map(warehouseId == null ? jpa.findBySkuInAndStatusIn(skus, ATIVAS)
                : jpa.findBySkuInAndWarehouseIdAndStatusIn(skus, warehouseId, ATIVAS));
    }

    @Override
    public List<StockBox> findOpen(Long warehouseId) {
        return map(warehouseId == null ? jpa.findByStatusOrderByOpenedAtAscIdAsc(StockBoxStatus.ABERTA)
                : jpa.findByStatusAndWarehouseIdOrderByOpenedAtAscIdAsc(StockBoxStatus.ABERTA, warehouseId));
    }

    @Override
    public List<StockBox> findOpenedByOrder(Long orderId) {
        return map(jpa.findByOpenOrderIdOrderByIdAsc(orderId));
    }

    @Override
    public List<StockBox> findByGoodsReceipt(Long goodsReceiptId) {
        return map(jpa.findByGoodsReceiptIdOrderByIdAsc(goodsReceiptId));
    }

    @Override
    public void assignOrder(Collection<Long> openMovementIds, Long orderId) {
        if (openMovementIds == null || openMovementIds.isEmpty() || orderId == null) {
            return;
        }
        // As caixas desta transação podem estar no contexto de persistência: grava antes de mexer por SQL.
        jpa.flush();
        named.update("UPDATE stock_box SET open_order_id = :pedido"
                        + " WHERE open_movement_id IN (:movimentos)",
                new MapSqlParameterSource("pedido", orderId).addValue("movimentos", openMovementIds));
    }

    @Override
    public void registrarSaidas(Long movementId, List<ConsumoCaixas.Saida> saidas) {
        if (movementId == null || saidas == null || saidas.isEmpty()) {
            return;
        }
        jpa.flush();
        for (ConsumoCaixas.Saida s : saidas) {
            jdbc.update("INSERT INTO stock_movement_box (movement_id, box_id, units) VALUES (?, ?, ?)",
                    movementId, s.boxId(), s.unidades());
        }
    }

    @Override
    public Map<Long, List<OrigemCaixa>> origensPorMovimento(Collection<Long> movementIds) {
        Map<Long, List<OrigemCaixa>> out = new HashMap<>();
        if (movementIds == null || movementIds.isEmpty()) {
            return out;
        }
        named.query("SELECT mb.movement_id, b.code, mb.units FROM stock_movement_box mb"
                        + " LEFT JOIN stock_box b ON b.id = mb.box_id"
                        + " WHERE mb.movement_id IN (:movimentos) ORDER BY mb.id",
                new MapSqlParameterSource("movimentos", movementIds), rs -> {
                    out.computeIfAbsent(rs.getLong("movement_id"), k -> new ArrayList<>())
                            .add(new OrigemCaixa(rs.getString("code"), rs.getBigDecimal("units")));
                });
        return out;
    }

    @Override
    public Optional<BoxComposition> lastComposition(String sku) {
        List<Long> ultima = jdbc.queryForList("SELECT entry_movement_id FROM stock_box"
                + " WHERE sku = ? AND entry_movement_id IS NOT NULL ORDER BY entry_movement_id DESC LIMIT 1",
                Long.class, sku);
        if (ultima.isEmpty()) {
            return Optional.empty();
        }
        Long movimento = ultima.get(0);
        List<Integer> caixas = jdbc.queryForList("SELECT initial_units FROM stock_box"
                + " WHERE sku = ? AND entry_movement_id = ? ORDER BY id", Integer.class, sku, movimento);
        List<BigDecimal> quantidade = jdbc.queryForList("SELECT quantity FROM stock_movement WHERE id = ?",
                BigDecimal.class, movimento);
        BigDecimal emCaixas = BigDecimal.valueOf(caixas.stream().mapToLong(Integer::longValue).sum());
        BigDecimal soltas = quantidade.isEmpty() || quantidade.get(0) == null ? BigDecimal.ZERO
                : quantidade.get(0).subtract(emCaixas).max(BigDecimal.ZERO);
        return Optional.of(new BoxComposition(caixas, soltas.stripTrailingZeros()));
    }

    @Override
    public Map<String, Instant> lastSaleAt(Collection<String> skus, Long warehouseId) {
        Map<String, Instant> out = new HashMap<>();
        if (skus == null || skus.isEmpty()) {
            return out;
        }
        MapSqlParameterSource p = new MapSqlParameterSource("skus", skus);
        String filtroDeposito = "";
        if (warehouseId != null) {
            p.addValue("deposito", warehouseId);
            filtroDeposito = " AND m.warehouse_id = :deposito";
        }
        named.query("SELECT m.sku, MAX(m.created_at) AS ultima FROM stock_movement m"
                        + " WHERE m.sku IN (:skus) AND m.type = 'SAIDA'"
                        + " AND m.origin_type IN ('ORDER', 'COMANDA', 'RESERVATION')" + filtroDeposito
                        + " GROUP BY m.sku",
                p, rs -> {
                    Timestamp t = rs.getTimestamp("ultima");
                    if (t != null) {
                        out.put(rs.getString("sku"), t.toInstant());
                    }
                });
        return out;
    }

    @Override
    public Map<String, BigDecimal> balances(Collection<String> skus, Long warehouseId) {
        Map<String, BigDecimal> out = new HashMap<>();
        if (skus == null || skus.isEmpty()) {
            return out;
        }
        jpa.flush();
        MapSqlParameterSource p = new MapSqlParameterSource("skus", skus);
        String filtroDeposito = "";
        if (warehouseId != null) {
            p.addValue("deposito", warehouseId);
            filtroDeposito = " AND sb.warehouse_id = :deposito";
        }
        named.query("SELECT sb.sku, SUM(sb.quantity) AS qtd FROM stock_balance sb"
                        + " WHERE sb.sku IN (:skus)" + filtroDeposito + " GROUP BY sb.sku",
                p, rs -> {
                    out.put(rs.getString("sku"), rs.getBigDecimal("qtd"));
                });
        return out;
    }

    @Override
    public boolean isBoxControlled(String sku) {
        if (sku == null) {
            return false;
        }
        Long n = jdbc.queryForObject("SELECT (SELECT COUNT(*) FROM product WHERE sku = ? AND box_controlled = TRUE)"
                + " + (SELECT COUNT(*) FROM product_variant WHERE sku = ? AND box_controlled = TRUE)",
                Long.class, sku, sku);
        return n != null && n > 0;
    }

    @Override
    public Set<String> boxControlledAmong(Collection<String> skus) {
        Set<String> out = new HashSet<>();
        if (skus == null || skus.isEmpty()) {
            return out;
        }
        MapSqlParameterSource p = new MapSqlParameterSource("skus", skus);
        out.addAll(named.queryForList("SELECT sku FROM product WHERE sku IN (:skus) AND box_controlled = TRUE",
                p, String.class));
        out.addAll(named.queryForList(
                "SELECT sku FROM product_variant WHERE sku IN (:skus) AND box_controlled = TRUE", p, String.class));
        return out;
    }

    @Override
    public void setBoxControlled(String sku, boolean enabled) {
        // O produto pode ter sido criado nesta transação e ainda não estar no banco.
        jpa.flush();
        int base = jdbc.update("UPDATE product SET box_controlled = ? WHERE sku = ?", enabled, sku);
        if (base == 0) {
            jdbc.update("UPDATE product_variant SET box_controlled = ? WHERE sku = ?", enabled, sku);
        }
    }

    // ── Conversão ─────────────────────────────────────────────────────────────────────────

    private static List<StockBox> map(List<StockBoxEntity> entities) {
        return entities.stream().map(StockBoxRepositoryImpl::toDomain).toList();
    }

    private static void copiar(StockBox b, StockBoxEntity e) {
        e.setSku(b.sku());
        e.setWarehouseId(b.warehouseId());
        if (b.code() != null) {
            e.setCode(b.code());
        }
        e.setInitialUnits(b.initialUnits());
        e.setRemainingUnits(b.remainingUnits());
        e.setStatus(b.status());
        e.setEntryMovementId(b.entryMovementId());
        e.setGoodsReceiptId(b.goodsReceiptId());
        e.setStockCountId(b.stockCountId());
        e.setReceivedAt(b.receivedAt());
        e.setOpenedAt(b.openedAt());
        e.setOpenedBy(b.openedBy());
        e.setOpenReason(b.openReason());
        e.setOpenOrderId(b.openOrderId());
        e.setOpenMovementId(b.openMovementId());
        e.setEmptiedAt(b.emptiedAt());
        e.setLostAt(b.lostAt());
        e.setLostCountId(b.lostCountId());
        e.setCloseReason(b.closeReason());
    }

    static StockBox toDomain(StockBoxEntity e) {
        return new StockBox(e.getId(), e.getSku(), e.getWarehouseId(), e.getCode(), e.getInitialUnits(),
                e.getRemainingUnits(), e.getStatus(), e.getEntryMovementId(), e.getGoodsReceiptId(),
                e.getStockCountId(), e.getReceivedAt(), e.getOpenedAt(), e.getOpenedBy(), e.getOpenReason(),
                e.getOpenOrderId(), e.getOpenMovementId(), e.getEmptiedAt(), e.getLostAt(), e.getLostCountId(),
                e.getCloseReason(), e.getVersion());
    }
}
