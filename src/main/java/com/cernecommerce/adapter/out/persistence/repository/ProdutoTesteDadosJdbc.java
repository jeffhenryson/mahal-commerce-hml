package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.estoque.teste.MovimentoTeste;
import com.cernecommerce.core.ports.out.estoque.ProdutoTesteDadosQuery;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.MathContext;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Catálogo e histórico de estoque para os testes de produto (V222).
 *
 * <p><b>Classificação de {@code stock_movement}</b> (PROMPT_BACKEND_PRODUTOS_EM_TESTE §2), por origem + tipo:</p>
 * <ul>
 *   <li>transferência ({@code counterpart_warehouse_id} ou origem {@code TRANSFER}): fora — o escopo é a loja;</li>
 *   <li>SAIDA com origem {@code ORDER}, {@code COMANDA} ou {@code RESERVATION} (marketplace): venda;</li>
 *   <li>ENTRADA com origem {@code ORDER} ou {@code COMANDA}: devolução (reembolso, estorno, cancelamento);</li>
 *   <li>outra SAIDA (manual, embalagem, consumo) e AJUSTE para baixo: fora de venda;</li>
 *   <li>outra ENTRADA (compra, NF-e, estoque inicial) e AJUSTE para cima: lote.</li>
 * </ul>
 *
 * <p><b>Preço da venda:</b> o líquido por unidade do item do pedido ({@code order_item}) ou da comanda
 * ({@code comanda_item}, sem os itens retirados); sem item (venda pela reserva do marketplace, ou origem perdida),
 * o preço de venda do cadastro. O total do pedido vem de {@code sales_order} (na comanda, o pedido em que ela
 * fechou).</p>
 */
@Repository
@Transactional(readOnly = true)
public class ProdutoTesteDadosJdbc implements ProdutoTesteDadosQuery {

    private static final MathContext MC = MathContext.DECIMAL64;

    private final NamedParameterJdbcTemplate jdbc;

    public ProdutoTesteDadosJdbc(JdbcTemplate jdbc) {
        this.jdbc = new NamedParameterJdbcTemplate(jdbc);
    }

    @Override
    public Optional<ProdutoInfo> produto(String sku) {
        List<Long> ids = jdbc.queryForList("SELECT p.id FROM product p WHERE p.sku = :sku"
                        + " UNION SELECT v.product_id FROM product_variant v WHERE v.sku = :sku",
                new MapSqlParameterSource("sku", sku), Long.class);
        if (ids.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(produtos(List.of(ids.get(0))).get(ids.get(0)));
    }

    @Override
    public Map<Long, ProdutoInfo> produtos(Collection<Long> productIds) {
        Map<Long, ProdutoInfo> out = new LinkedHashMap<>();
        if (productIds == null || productIds.isEmpty()) {
            return out;
        }
        MapSqlParameterSource ids = new MapSqlParameterSource("ids", productIds);
        Map<Long, List<Variante>> variantes = new HashMap<>();
        Map<String, List<String>> atributos = new HashMap<>();
        jdbc.query("SELECT v.sku, a.attr_value FROM product_variant v JOIN product_attribute a ON a.variant_id = v.id"
                        + " WHERE v.product_id IN (:ids) ORDER BY a.attr_value",
                ids, rs -> {
                    atributos.computeIfAbsent(rs.getString(1), k -> new ArrayList<>()).add(rs.getString(2));
                });
        Map<Long, String> nomes = new HashMap<>();
        jdbc.query("SELECT p.id, p.name FROM product p WHERE p.id IN (:ids)", ids,
                rs -> {
                    nomes.put(rs.getLong(1), rs.getString(2));
                });
        jdbc.query("SELECT v.product_id, v.sku FROM product_variant v WHERE v.product_id IN (:ids) ORDER BY v.id",
                ids, rs -> {
                    long productId = rs.getLong(1);
                    String sku = rs.getString(2);
                    List<String> attrs = atributos.get(sku);
                    String base = nomes.getOrDefault(productId, sku);
                    String nome = attrs == null || attrs.isEmpty() ? sku : base + " · " + String.join(" ", attrs);
                    variantes.computeIfAbsent(productId, k -> new ArrayList<>()).add(new Variante(sku, nome));
                });
        jdbc.query("SELECT p.id, p.sku, p.name, p.brand, p.category, p.image_url, p.cost_price, p.test_product,"
                        + " p.active, p.created_at FROM product p WHERE p.id IN (:ids)",
                ids, rs -> {
                    long id = rs.getLong("id");
                    Timestamp criado = rs.getTimestamp("created_at");
                    out.put(id, new ProdutoInfo(id, rs.getString("sku"), rs.getString("name"), rs.getString("brand"),
                            rs.getString("category"), rs.getString("image_url"), rs.getBigDecimal("cost_price"),
                            rs.getBoolean("test_product"), rs.getBoolean("active"),
                            criado == null ? null : criado.toInstant(), variantes.getOrDefault(id, List.of())));
                });
        return out;
    }

    private record Linha(long id, String sku, Instant em, String tipo, BigDecimal qtd, String origemTipo,
            Long origemId, BigDecimal custo, boolean transferencia, BigDecimal antes, BigDecimal depois) {
    }

    private record PrecoPedido(BigDecimal precoUnitario, Long pedidoId, BigDecimal pedidoTotal) {
    }

    @Override
    public List<MovimentoTeste> movimentos(ProdutoInfo produto, Instant desde) {
        List<String> skus = produto.skus();
        MapSqlParameterSource params = new MapSqlParameterSource("skus", skus)
                .addValue("desde", Timestamp.from(desde));
        List<Linha> linhas = jdbc.query("SELECT m.id, m.sku, m.created_at, m.type, m.quantity, m.origin_type,"
                        + " m.origin_id, m.unit_cost, m.counterpart_warehouse_id, m.balance_before, m.balance_after"
                        + " FROM stock_movement m WHERE m.sku IN (:skus) AND m.created_at >= :desde"
                        + " ORDER BY m.created_at, m.id",
                params, (rs, i) -> new Linha(rs.getLong("id"), rs.getString("sku"),
                        rs.getTimestamp("created_at").toInstant(), rs.getString("type"), rs.getBigDecimal("quantity"),
                        rs.getString("origin_type"), rs.getObject("origin_id", Long.class),
                        rs.getBigDecimal("unit_cost"), rs.getObject("counterpart_warehouse_id") != null,
                        rs.getBigDecimal("balance_before"), rs.getBigDecimal("balance_after")));

        Set<Long> pedidos = new HashSet<>();
        Set<Long> comandas = new HashSet<>();
        for (Linha l : linhas) {
            if ("SAIDA".equals(l.tipo()) && l.origemId() != null) {
                if ("ORDER".equals(l.origemTipo())) {
                    pedidos.add(l.origemId());
                } else if ("COMANDA".equals(l.origemTipo())) {
                    comandas.add(l.origemId());
                }
            }
        }
        Map<String, PrecoPedido> precoPedido = precosDePedido(pedidos, skus);
        Map<String, PrecoPedido> precoComanda = precosDeComanda(comandas, skus);
        Map<String, BigDecimal> precoCadastro = precosDeCadastro(produto);

        List<MovimentoTeste> out = new ArrayList<>();
        for (Linha l : linhas) {
            if (l.transferencia() || "TRANSFER".equals(l.origemTipo())) {
                continue;
            }
            String origem = l.origemId() == null ? null : l.origemTipo() + ":" + l.origemId();
            switch (l.tipo()) {
                case "ENTRADA" -> {
                    if ("ORDER".equals(l.origemTipo()) || "COMANDA".equals(l.origemTipo())) {
                        out.add(MovimentoTeste.devolucao(l.sku(), l.em(), l.qtd(), origem));
                    } else {
                        out.add(MovimentoTeste.lote(l.sku(), l.em(), l.qtd(), l.custo()));
                    }
                }
                case "SAIDA" -> {
                    if ("ORDER".equals(l.origemTipo()) || "COMANDA".equals(l.origemTipo())
                            || "RESERVATION".equals(l.origemTipo())) {
                        PrecoPedido p = "ORDER".equals(l.origemTipo()) ? precoPedido.get(l.origemId() + "|" + l.sku())
                                : "COMANDA".equals(l.origemTipo()) ? precoComanda.get(l.origemId() + "|" + l.sku())
                                : null;
                        BigDecimal preco = p != null && p.precoUnitario() != null ? p.precoUnitario()
                                : precoCadastro.get(l.sku());
                        out.add(MovimentoTeste.venda(l.sku(), l.em(), l.qtd(), origem, preco,
                                p == null ? null : p.pedidoId(), p == null ? null : p.pedidoTotal()));
                    } else {
                        out.add(MovimentoTeste.foraDeVenda(l.sku(), l.em(), l.qtd()));
                    }
                }
                case "AJUSTE" -> {
                    if (l.antes() == null || l.depois() == null) {
                        continue;
                    }
                    BigDecimal delta = l.depois().subtract(l.antes());
                    if (delta.signum() > 0) {
                        out.add(MovimentoTeste.lote(l.sku(), l.em(), delta, l.custo()));
                    } else if (delta.signum() < 0) {
                        out.add(MovimentoTeste.foraDeVenda(l.sku(), l.em(), delta.negate()));
                    }
                }
                default -> {
                }
            }
        }
        return out;
    }

    private Map<String, PrecoPedido> precosDePedido(Set<Long> pedidos, List<String> skus) {
        Map<String, PrecoPedido> out = new HashMap<>();
        if (pedidos.isEmpty()) {
            return out;
        }
        jdbc.query("SELECT oi.order_id, oi.sku, SUM(oi.quantity) AS qtd,"
                        + " SUM(oi.quantity * oi.unit_price - oi.discount_amount) AS liquido, o.total_amount"
                        + " FROM order_item oi JOIN sales_order o ON o.id = oi.order_id"
                        + " WHERE oi.order_id IN (:ids) AND oi.sku IN (:skus)"
                        + " GROUP BY oi.order_id, oi.sku, o.total_amount",
                new MapSqlParameterSource("ids", pedidos).addValue("skus", skus), rs -> {
                    long pedido = rs.getLong("order_id");
                    out.put(pedido + "|" + rs.getString("sku"), new PrecoPedido(
                            porUnidade(rs.getBigDecimal("liquido"), rs.getBigDecimal("qtd")), pedido,
                            rs.getBigDecimal("total_amount")));
                });
        return out;
    }

    private Map<String, PrecoPedido> precosDeComanda(Set<Long> comandas, List<String> skus) {
        Map<String, PrecoPedido> out = new HashMap<>();
        if (comandas.isEmpty()) {
            return out;
        }
        jdbc.query("SELECT ci.comanda_id, ci.sku, SUM(ci.quantity) AS qtd,"
                        + " SUM(ci.quantity * ci.unit_price - ci.promotion_discount_amount"
                        + "     - COALESCE(ci.store_discount_amount, 0) - COALESCE(ci.kit_discount_amount, 0)) AS liquido,"
                        + " MAX(ci.closed_in_order_id) AS pedido, MAX(o.total_amount) AS total"
                        + " FROM comanda_item ci LEFT JOIN sales_order o ON o.id = ci.closed_in_order_id"
                        + " WHERE ci.comanda_id IN (:ids) AND ci.sku IN (:skus) AND ci.withdrawn_reason IS NULL"
                        + " GROUP BY ci.comanda_id, ci.sku",
                new MapSqlParameterSource("ids", comandas).addValue("skus", skus), rs -> {
                    out.put(rs.getLong("comanda_id") + "|" + rs.getString("sku"), new PrecoPedido(
                            porUnidade(rs.getBigDecimal("liquido"), rs.getBigDecimal("qtd")),
                            rs.getObject("pedido", Long.class), rs.getBigDecimal("total")));
                });
        return out;
    }

    /** Preço de venda do cadastro por SKU: o da variação, ou o do pai. */
    private Map<String, BigDecimal> precosDeCadastro(ProdutoInfo produto) {
        Map<String, BigDecimal> out = new HashMap<>();
        MapSqlParameterSource id = new MapSqlParameterSource("id", produto.id());
        BigDecimal doPai = jdbc.query("SELECT p.sale_price FROM product p WHERE p.id = :id", id,
                rs -> rs.next() ? rs.getBigDecimal(1) : null);
        if (doPai != null) {
            out.put(produto.sku(), doPai);
        }
        jdbc.query("SELECT v.sku, v.sale_price FROM product_variant v WHERE v.product_id = :id", id, rs -> {
            BigDecimal proprio = rs.getBigDecimal(2);
            BigDecimal preco = proprio != null ? proprio : doPai;
            if (preco != null) {
                out.put(rs.getString(1), preco);
            }
        });
        return out;
    }

    @Override
    public Map<String, BigDecimal> saldo(ProdutoInfo produto) {
        Map<String, BigDecimal> out = new LinkedHashMap<>();
        jdbc.query("SELECT b.sku, SUM(b.quantity) FROM stock_balance b WHERE b.sku IN (:skus) GROUP BY b.sku",
                new MapSqlParameterSource("skus", produto.skus()), rs -> {
                    out.put(rs.getString(1), rs.getBigDecimal(2));
                });
        return out;
    }

    @Override
    public Optional<Instant> primeiraEntrada(ProdutoInfo produto, Instant desde) {
        MapSqlParameterSource params = new MapSqlParameterSource("skus", produto.skus());
        String filtroDesde = "";
        if (desde != null) {
            filtroDesde = " AND m.created_at >= :desde";
            params.addValue("desde", Timestamp.from(desde));
        }
        Timestamp em = jdbc.query("SELECT MIN(m.created_at) FROM stock_movement m"
                        + " WHERE m.sku IN (:skus) AND m.counterpart_warehouse_id IS NULL"
                        + " AND COALESCE(m.origin_type, '') NOT IN ('ORDER', 'COMANDA', 'TRANSFER')"
                        + " AND (m.type = 'ENTRADA' OR (m.type = 'AJUSTE' AND m.balance_after > m.balance_before))"
                        + filtroDesde,
                params, rs -> rs.next() ? rs.getTimestamp(1) : null);
        return Optional.ofNullable(em).map(Timestamp::toInstant);
    }

    private static BigDecimal porUnidade(BigDecimal liquido, BigDecimal qtd) {
        if (liquido == null || qtd == null || qtd.signum() <= 0) {
            return null;
        }
        return liquido.divide(qtd, MC);
    }
}
