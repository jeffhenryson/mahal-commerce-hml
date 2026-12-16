package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.estoque.DadosVariacao;
import com.cernecommerce.core.ports.out.estoque.DadosVariacaoQuery;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/** SQL de {@link DadosVariacaoQuery}. Conta como venda os mesmos status da lista do catálogo. */
@Repository
public class DadosVariacaoJdbc implements DadosVariacaoQuery {

    private static final String SQL = "SELECT v.id, v.created_at, COALESCE(ve.qtd, 0) AS vendidos"
            + " FROM product_variant v LEFT JOIN ("
            + " SELECT oi.sku, SUM(oi.quantity) AS qtd FROM order_item oi"
            + " JOIN sales_order o ON o.id = oi.order_id"
            + " WHERE o.status IN " + CatalogoListaJdbc.STATUS_RECEITA + " AND o.sold_at >= :desde"
            + " AND oi.sku IN (SELECT x.sku FROM product_variant x WHERE x.product_id IN (:produtos))"
            + " GROUP BY oi.sku) ve ON ve.sku = v.sku"
            + " WHERE v.product_id IN (:produtos)";

    private final NamedParameterJdbcTemplate jdbc;

    public DadosVariacaoJdbc(JdbcTemplate jdbc) {
        this.jdbc = new NamedParameterJdbcTemplate(jdbc);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, DadosVariacao> porProdutos(Collection<Long> productIds, Instant desde) {
        if (productIds.isEmpty()) {
            return Map.of();
        }
        Map<Long, DadosVariacao> saida = new HashMap<>();
        jdbc.query(SQL, new MapSqlParameterSource("produtos", productIds).addValue("desde", Timestamp.from(desde)),
                rs -> {
                    saida.put(rs.getLong("id"), new DadosVariacao(rs.getTimestamp("created_at").toInstant(),
                            rs.getBigDecimal("vendidos")));
                });
        return saida;
    }
}
