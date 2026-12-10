package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.estoque.contagem.Perdas;
import com.cernecommerce.core.ports.out.estoque.PerdasRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.Collection;
import java.util.List;

/** Perdas, só leitura. SQL de texto fixo; filtro nulo fica fora do texto. */
@Repository
@Transactional(readOnly = true)
public class PerdasRepositoryImpl implements PerdasRepository {

    /** Item {@code i} aprovado que conta como perda: "erro de contagem" corrige o número, não é perda. */
    private static final String PERDA = " i.lot_code IS NULL AND i.decision = 'APROVADO' AND i.reason IS NOT NULL"
            + " AND i.reason <> 'ERRO_CONTAGEM'";

    private final NamedParameterJdbcTemplate named;

    @PersistenceContext
    private EntityManager em;

    public PerdasRepositoryImpl(JdbcTemplate jdbc) {
        this.named = new NamedParameterJdbcTemplate(jdbc);
    }

    @Override
    public List<ItemAprovado> aprovadosComFalta(Instant from, Instant to, Long warehouseId) {
        MapSqlParameterSource p = new MapSqlParameterSource();
        return named.query("SELECT i.*, c.warehouse_id FROM stock_count_item i"
                        + " JOIN stock_count c ON c.id = i.stock_count_id WHERE" + PERDA + " AND i.difference < 0"
                        + periodo("i.decided_at", from, to, p) + deposito("c.warehouse_id", warehouseId, p)
                        + " ORDER BY i.decided_at, i.id",
                p, (rs, n) -> new ItemAprovado(rs.getLong("stock_count_id"), rs.getLong("warehouse_id"),
                        ContagemCegaRepositoryImpl.mapearItem(rs, n)));
    }

    @Override
    public List<PrecoNaContagem> precos(Collection<Long> countIds) {
        if (countIds.isEmpty()) {
            return List.of();
        }
        return named.query("SELECT count_id, sku, unit_cost, sale_price FROM stock_count_snapshot"
                        + " WHERE count_id IN (:ids)", new MapSqlParameterSource("ids", countIds),
                (rs, n) -> new PrecoNaContagem(rs.getLong("count_id"), rs.getString("sku"),
                        rs.getBigDecimal("unit_cost"), rs.getBigDecimal("sale_price")));
    }

    @Override
    public List<ContagemDoSku> contagensDe(Collection<String> skus) {
        if (skus.isEmpty()) {
            return List.of();
        }
        // Balanço antigo (blind = FALSE) não grava counted_at nem decisão: vale o fechamento.
        return named.query("SELECT x.count_id, x.warehouse_id, x.sku, x.quando FROM ("
                        + "SELECT c.id AS count_id, c.warehouse_id, i.sku, COALESCE(i.counted_at, c.closed_at) AS quando"
                        + " FROM stock_count_item i JOIN stock_count c ON c.id = i.stock_count_id"
                        + " WHERE i.sku IN (:skus) AND i.counted_quantity IS NOT NULL"
                        + " AND (i.decision = 'APROVADO' OR (c.blind = FALSE AND c.status = 'APROVADA'))"
                        + ") x WHERE x.quando IS NOT NULL",
                new MapSqlParameterSource("skus", skus),
                (rs, n) -> new ContagemDoSku(rs.getLong("count_id"), rs.getLong("warehouse_id"), rs.getString("sku"),
                        instant(rs, "quando")));
    }

    @Override
    public List<Perdas.Sessao> sessoes(Instant de, Instant ate) {
        // Pelo Hibernate, não por JDBC: opened_at é TIMESTAMP sem fuso, e quem grava é ele. Ler pelo mesmo caminho
        // evita deslocar a sessão de turno.
        return em.createQuery("""
                SELECT w.id, s.operator, s.openedAt, s.closedAt
                FROM CashRegisterSessionEntity s, WarehouseEntity w
                WHERE w.code = s.warehouseCode AND s.openedAt < :ate AND (s.closedAt IS NULL OR s.closedAt > :de)
                ORDER BY s.openedAt
                """, Object[].class).setParameter("de", de).setParameter("ate", ate).getResultList().stream()
                .map(r -> new Perdas.Sessao((Long) r[0], (String) r[1], (Instant) r[2], (Instant) r[3]))
                .toList();
    }

    @Override
    public List<Perdas.CaixaPerdida> caixasPerdidas(Instant from, Instant to, Long warehouseId) {
        MapSqlParameterSource p = new MapSqlParameterSource();
        return named.query("SELECT b.code, b.sku, b.initial_units, b.lost_at, b.lost_count_id FROM stock_box b"
                        + " JOIN stock_count_item i ON i.stock_count_id = b.lost_count_id AND i.sku = b.sku"
                        + " WHERE b.status = 'PERDIDA' AND" + PERDA
                        + periodo("b.lost_at", from, to, p) + deposito("b.warehouse_id", warehouseId, p)
                        + " ORDER BY b.lost_at DESC, b.id DESC",
                p, (rs, n) -> new Perdas.CaixaPerdida(rs.getString("code"), rs.getString("sku"), rs.getString("sku"),
                        rs.getInt("initial_units"), instant(rs, "lost_at"), rs.getLong("lost_count_id")));
    }

    /** {@code coluna} é sempre literal desta classe. */
    private static String periodo(String coluna, Instant from, Instant to, MapSqlParameterSource p) {
        String sql = "";
        if (from != null) {
            sql += " AND " + coluna + " >= :from";
            p.addValue("from", Timestamp.from(from), Types.TIMESTAMP);
        }
        if (to != null) {
            sql += " AND " + coluna + " <= :to";
            p.addValue("to", Timestamp.from(to), Types.TIMESTAMP);
        }
        return sql;
    }

    private static String deposito(String coluna, Long warehouseId, MapSqlParameterSource p) {
        if (warehouseId == null) {
            return "";
        }
        p.addValue("wh", warehouseId);
        return " AND " + coluna + " = :wh";
    }

    private static Instant instant(ResultSet rs, String col) throws SQLException {
        Timestamp t = rs.getTimestamp(col);
        return t == null ? null : t.toInstant();
    }
}
