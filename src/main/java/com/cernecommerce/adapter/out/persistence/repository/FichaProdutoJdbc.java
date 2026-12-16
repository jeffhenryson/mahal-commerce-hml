package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.estoque.ficha.CategoriaMovimento;
import com.cernecommerce.core.domain.model.estoque.ficha.VendasProduto;
import com.cernecommerce.core.domain.model.pdv.SessionAddon;
import com.cernecommerce.core.domain.model.pdv.SessionTier;
import com.cernecommerce.core.ports.out.estoque.FichaProdutoQuery;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** {@link FichaProdutoQuery} em SQL que roda no Postgres e no H2, com o pedido pago de {@link PedidoPagoSql}. */
@Repository
@Transactional(readOnly = true)
public class FichaProdutoJdbc implements FichaProdutoQuery {

    /** Reembolsado por item, só dos SKUs: {@code rf.qtd} e {@code rf.valor}. */
    private static final String REEMBOLSADO = " LEFT JOIN (SELECT r.order_item_id, SUM(r.quantity) AS qtd,"
            + " SUM(r.amount) AS valor FROM order_item_refund r"
            + " JOIN order_item ri ON ri.id = r.order_item_id WHERE ri.sku IN (:skus)"
            + " GROUP BY r.order_item_id) rf ON rf.order_item_id = oi.id";

    /** Itens vendidos dos SKUs, em pedido pago, menos os todo reembolsados. */
    private static final String VENDIDOS = " FROM order_item oi JOIN sales_order o ON o.id = oi.order_id"
            + " LEFT JOIN customers c ON c.id = o.customer_id AND c.anonymized_at IS NULL"
            + REEMBOLSADO
            + " WHERE oi.sku IN (:skus) AND o.status IN " + PedidoPagoSql.STATUS
            + " AND oi.quantity > COALESCE(rf.qtd, 0)";

    private static final String MAIS_NOVAS = " ORDER BY m.created_at DESC, m.id DESC";

    /**
     * {@link CategoriaMovimento}, com os mesmos critérios que a ficha do admin usava. A origem só é gravada desde a
     * V181: sem ela, vale o começo do motivo, que o sistema escreve sempre igual.
     */
    private static final String CATEGORIA = "CASE"
            + " WHEN x.counterpart_warehouse_id IS NOT NULL OR x.origin_type = 'TRANSFER'"
            + " OR x.reason LIKE 'Consumo do Sal%' THEN 'TRANSFERENCIA'"
            + " WHEN x.origin_type = 'PACKAGING' OR x.reason LIKE 'Quebra autom%' THEN 'ABERTURA_CAIXA'"
            + " WHEN x.origin_type = 'STOCK_COUNT' OR x.reason LIKE 'Contagem #%'"
            + " OR x.reason LIKE 'Balan%o de invent%' THEN 'CONTAGEM'"
            + " WHEN x.type = 'AJUSTE' THEN 'AJUSTE'"
            + " WHEN x.reason LIKE 'Abertura de lata%' OR x.reason LIKE 'Convers%o: %'"
            + " OR x.reason LIKE 'Convers%o para %' OR x.reason LIKE 'Convers%o de %' THEN 'OUTRO'"
            + " WHEN x.origin_type IN ('ORDER', 'COMANDA', 'RESERVATION')"
            + " THEN CASE WHEN x.type = 'ENTRADA' THEN 'DEVOLUCAO' ELSE 'VENDA' END"
            + " WHEN x.origin_type IS NULL AND x.type = 'SAIDA' AND (x.reason LIKE 'Venda balc%'"
            + " OR x.reason LIKE 'Venda comanda%' OR x.reason LIKE 'Venda marketplace%'"
            + " OR x.reason LIKE 'Comanda #%' OR x.reason LIKE 'Consumo da reserva #%'"
            + " OR x.reason LIKE 'Compra na loja%' OR x.reason LIKE 'Pacote vendido com a sess%'"
            + " OR x.reason LIKE 'Troca no pedido %') THEN 'VENDA'"
            + " WHEN x.origin_type IS NULL AND x.type = 'ENTRADA' AND (x.reason LIKE 'Cancelamento de comanda #%'"
            + " OR x.reason LIKE 'Remo%o de % da comanda #%' OR x.reason LIKE 'Reembolso do pedido %'"
            + " OR x.reason LIKE 'Estorno %' OR x.reason LIKE 'Troca no pedido %'"
            + " OR x.reason LIKE 'Pacote devolvido da sess%') THEN 'DEVOLUCAO'"
            + " WHEN x.type = 'ENTRADA' THEN 'ENTRADA'"
            + " ELSE 'AJUSTE' END";

    private static final String MOVIMENTACOES = "SELECT x.id, x.sku, w.code AS warehouse_code, x.type, x.quantity,"
            + " x.reason, x.username, x.created_at, x.lot_code, x.unit_cost, x.origin_type, x.origin_id,"
            + " x.goods_receipt_id, x.balance_before, x.balance_after, " + CATEGORIA + " AS categoria"
            + " FROM stock_movement x LEFT JOIN warehouse w ON w.id = x.warehouse_id WHERE x.sku IN (:skus)";

    private static final String VENDAS_DA_SESSAO = "SELECT oi.id, oi.sku, o.warehouse_code, 'SAIDA' AS type,"
            + " oi.quantity - COALESCE(rf.qtd, 0) AS quantity, 'Venda' AS reason,"
            + " CAST(NULL AS VARCHAR(80)) AS username, o.sold_at AS created_at,"
            + " CAST(NULL AS VARCHAR(50)) AS lot_code, CAST(NULL AS NUMERIC(14, 2)) AS unit_cost,"
            + " 'ORDER' AS origin_type, o.id AS origin_id, CAST(NULL AS BIGINT) AS goods_receipt_id,"
            + " CAST(NULL AS NUMERIC(14, 3)) AS balance_before, CAST(NULL AS NUMERIC(14, 3)) AS balance_after,"
            + " 'VENDA' AS categoria" + VENDIDOS;

    private final NamedParameterJdbcTemplate jdbc;

    public FichaProdutoJdbc(JdbcTemplate jdbc) {
        this.jdbc = new NamedParameterJdbcTemplate(jdbc);
    }

    @Override
    public Map<String, Saldo> saldos(Collection<String> skus, Long warehouseId) {
        MapSqlParameterSource p = new MapSqlParameterSource("skus", skus);
        Map<String, Saldo> out = new HashMap<>();
        jdbc.query("SELECT sb.sku, SUM(sb.quantity) AS qtd, SUM(sb.quantity - sb.reserved_quantity) AS disp"
                + " FROM stock_balance sb WHERE sb.sku IN (:skus)" + noDeposito("sb", warehouseId, p)
                + " GROUP BY sb.sku", p, rs -> {
                    out.put(rs.getString("sku"), new Saldo(rs.getBigDecimal("qtd"), rs.getBigDecimal("disp")));
                });
        return out;
    }

    @Override
    public BigDecimal montaveis(String kitSku, Long warehouseId) {
        MapSqlParameterSource p = new MapSqlParameterSource("kit", kitSku);
        BigDecimal n = jdbc.queryForObject("SELECT MIN(FLOOR(CASE WHEN cp.status = 'ARQUIVADO'"
                + " OR cvp.status = 'ARQUIVADO' THEN 0 ELSE COALESCE(s.disp, 0) END / kc.quantity))"
                + " FROM product_kit_component kc"
                + " LEFT JOIN (SELECT sb.sku, SUM(sb.quantity - sb.reserved_quantity) AS disp FROM stock_balance sb"
                + " WHERE 1 = 1" + noDeposito("sb", warehouseId, p) + " GROUP BY sb.sku) s ON s.sku = kc.component_sku"
                + " LEFT JOIN product cp ON cp.sku = kc.component_sku"
                + " LEFT JOIN product_variant cv ON cv.sku = kc.component_sku"
                + " LEFT JOIN product cvp ON cvp.id = cv.product_id"
                + " WHERE kc.kit_sku = :kit", p, BigDecimal.class);
        return n == null ? BigDecimal.ZERO : n;
    }

    @Override
    public Optional<Reposicao> reposicao(Collection<String> skus, Long warehouseId) {
        MapSqlParameterSource p = new MapSqlParameterSource("skus", skus);
        return jdbc.query("SELECT SUM(rp.min_quantity) AS minimo,"
                + " SUM(GREATEST(rp.min_quantity - COALESCE(sb.quantity, 0), 0)) AS falta"
                + " FROM stock_reorder_point rp"
                + " LEFT JOIN stock_balance sb ON sb.sku = rp.sku AND sb.warehouse_id = rp.warehouse_id"
                + " WHERE rp.sku IN (:skus) AND rp.min_quantity > 0" + noDeposito("rp", warehouseId, p), p,
                rs -> rs.next() && rs.getBigDecimal("minimo") != null
                        ? Optional.of(new Reposicao(rs.getBigDecimal("minimo"), rs.getBigDecimal("falta")))
                        : Optional.<Reposicao>empty());
    }

    @Override
    public BigDecimal vendidas(Collection<String> skus, Instant de) {
        BigDecimal n = jdbc.queryForObject("SELECT SUM(oi.quantity - COALESCE(rf.qtd, 0))" + VENDIDOS
                        + " AND o.sold_at >= :de",
                new MapSqlParameterSource("skus", skus).addValue("de", Timestamp.from(de)), BigDecimal.class);
        return n == null ? BigDecimal.ZERO : n;
    }

    @Override
    public Instant ultimaVenda(Collection<String> skus) {
        return instante("SELECT MAX(o.sold_at)" + VENDIDOS, skus);
    }

    @Override
    public Instant ultimaEntrada(Collection<String> skus) {
        return instante("SELECT MAX(m.created_at) FROM stock_movement m WHERE m.sku IN (:skus)"
                + " AND m.type = 'ENTRADA' AND m.counterpart_warehouse_id IS NULL"
                + " AND (m.origin_type IS NULL OR m.origin_type IN ('GOODS_RECEIPT', 'MANUAL'))", skus);
    }

    @Override
    public Optional<Sessao> sessao(String sku) {
        List<String> vendido = jdbc.queryForList("SELECT oi.product_name FROM order_item oi WHERE oi.sku = :sku"
                + " ORDER BY oi.id DESC LIMIT 1", new MapSqlParameterSource("sku", sku), String.class);
        String nomeItem = vendido.isEmpty() ? null : vendido.get(0);
        boolean adicional = sku.startsWith(SessionAddon.SKU_PREFIX);
        Long id = numero(sku.substring((adicional ? SessionAddon.SKU_PREFIX : SessionTier.SKU_PREFIX).length()));
        if (id != null) {
            List<Sessao> cadastro = jdbc.query(adicional
                            ? "SELECT nome, preco, CAST(NULL AS VARCHAR(255)) AS marcas, ativo FROM session_addon"
                                    + " WHERE id = :id"
                            : "SELECT nome, preco, marcas, ativo FROM session_tier WHERE id = :id",
                    new MapSqlParameterSource("id", id), (rs, i) -> new Sessao(rs.getString("nome"),
                            rs.getBigDecimal("preco"), rs.getString("marcas"), rs.getBoolean("ativo"), nomeItem));
            if (!cadastro.isEmpty()) {
                return Optional.of(cadastro.get(0));
            }
        }
        // Sem cadastro: faixa apagada, ou SESS-PESSOAL e SESS-PROMO, que não têm faixa.
        return vendido.isEmpty() ? Optional.empty() : Optional.of(new Sessao(null, null, null, null, nomeItem));
    }

    @Override
    public List<VendasProduto.Linha> linhas(Collection<String> skus, Instant de, Instant ate) {
        return jdbc.query("SELECT o.id AS pedido, o.sold_at, o.channel, o.customer_id, c.nome AS cliente,"
                        + " oi.cost_price, oi.quantity - COALESCE(rf.qtd, 0) AS unidades,"
                        + " oi.quantity * oi.unit_price - oi.discount_amount - COALESCE(rf.valor, 0) AS receita"
                        + VENDIDOS + " AND o.sold_at >= :de AND o.sold_at < :ate ORDER BY o.sold_at, oi.id",
                janela(skus, de, ate), (rs, i) -> new VendasProduto.Linha(rs.getLong("pedido"),
                        rs.getTimestamp("sold_at").toInstant(), rs.getString("channel"),
                        rs.getObject("customer_id") == null ? null : rs.getLong("customer_id"),
                        rs.getString("cliente"), rs.getBigDecimal("unidades"), rs.getBigDecimal("receita"),
                        rs.getBigDecimal("cost_price")));
    }

    @Override
    public List<Junto> compradoJunto(Collection<String> skus, Collection<String> familia, Instant de, Instant ate,
            int limite) {
        String chave = "COALESCE(p.sku, pv.sku, x.sku)";
        return jdbc.query("SELECT " + chave + " AS sku, MAX(COALESCE(p.name, pv.name)) AS nome_catalogo,"
                        + " MAX(x.product_name) AS nome_item, MAX(COALESCE(p.image_url, pv.image_url)) AS imagem,"
                        + " MAX(COALESCE(p.type, pv.type)) AS tipo, COUNT(DISTINCT x.order_id) AS pedidos"
                        + " FROM order_item x"
                        + " LEFT JOIN product p ON p.sku = x.sku"
                        + " LEFT JOIN product_variant v ON v.sku = x.sku"
                        + " LEFT JOIN product pv ON pv.id = v.product_id"
                        + " WHERE x.order_id IN (SELECT oi.order_id" + VENDIDOS
                        + " AND o.sold_at >= :de AND o.sold_at < :ate)"
                        + " AND x.sku NOT IN (:familia)"
                        + " AND x.quantity > COALESCE((SELECT SUM(xr.quantity) FROM order_item_refund xr"
                        + " WHERE xr.order_item_id = x.id), 0)"
                        + " GROUP BY " + chave + " ORDER BY pedidos DESC, sku LIMIT :limite",
                janela(skus, de, ate).addValue("familia", familia).addValue("limite", limite),
                (rs, i) -> new Junto(rs.getString("sku"), rs.getString("nome_catalogo"), rs.getString("nome_item"),
                        rs.getString("imagem"), rs.getString("tipo") == null ? null : "KIT".equals(rs.getString("tipo")),
                        rs.getLong("pedidos")));
    }

    @Override
    public Optional<VendasProduto.ClienteDoProduto> cliente(Collection<String> skus, Long customerId) {
        MapSqlParameterSource p = new MapSqlParameterSource("skus", skus).addValue("cliente", customerId);
        List<String> nome = jdbc.queryForList("SELECT nome FROM customers WHERE id = :cliente"
                + " AND anonymized_at IS NULL", p, String.class);
        if (nome.isEmpty()) {
            return Optional.empty();
        }
        return Optional.ofNullable(jdbc.queryForObject("SELECT COUNT(DISTINCT o.id) AS vezes,"
                        + " COALESCE(SUM(oi.quantity - COALESCE(rf.qtd, 0)), 0) AS unidades, MAX(o.sold_at) AS ultima"
                        + VENDIDOS + " AND o.customer_id = :cliente", p,
                (rs, i) -> new VendasProduto.ClienteDoProduto(nome.get(0), rs.getLong("vezes"),
                        VendasProduto.limpo(rs.getBigDecimal("unidades")),
                        rs.getTimestamp("ultima") == null ? null : rs.getTimestamp("ultima").toInstant())));
    }

    @Override
    public long contarMovimentos(FiltroMovimentos filtro) {
        MapSqlParameterSource p = new MapSqlParameterSource();
        Long n = jdbc.queryForObject("SELECT COUNT(*)" + fonte(filtro, p), p, Long.class);
        return n == null ? 0 : n;
    }

    @Override
    public List<Movimento> movimentos(FiltroMovimentos filtro, long offset, int limite) {
        MapSqlParameterSource p = new MapSqlParameterSource("offset", offset).addValue("limite", limite);
        return jdbc.query("SELECT m.*" + fonte(filtro, p) + MAIS_NOVAS + " LIMIT :limite OFFSET :offset", p,
                FichaProdutoJdbc::movimento);
    }

    @Override
    public List<Movimento> movimentosCandidatos(FiltroMovimentos filtro, Long orderId, Long customerId) {
        MapSqlParameterSource p = new MapSqlParameterSource("alvo", orderId != null ? orderId : customerId);
        String alvo = orderId != null ? "o.id = :alvo" : "o.customer_id = :alvo";
        return jdbc.query("SELECT m.*" + fonte(filtro, p)
                + " AND ((m.origin_type = 'ORDER' AND m.origin_id IN (SELECT o.id FROM sales_order o WHERE " + alvo
                + ")) OR (m.origin_type = 'COMANDA' AND m.origin_id IN (SELECT o.comanda_id FROM sales_order o"
                + " WHERE o.comanda_id IS NOT NULL AND " + alvo
                + ")) OR (m.origin_type = 'RESERVATION' AND m.origin_id IN (SELECT sr.id FROM sales_order o"
                + " JOIN stock_reservation sr ON sr.owner_reference = CONCAT('ORDER:', o.id) WHERE " + alvo + ")))"
                + MAIS_NOVAS, p, FichaProdutoJdbc::movimento);
    }

    @Override
    public long posicao(FiltroMovimentos filtro, Movimento movimento) {
        MapSqlParameterSource p = new MapSqlParameterSource("em", Timestamp.from(movimento.createdAt()))
                .addValue("id", movimento.id());
        Long n = jdbc.queryForObject("SELECT COUNT(*)" + fonte(filtro, p)
                + " AND (m.created_at > :em OR (m.created_at = :em AND m.id > :id))", p, Long.class);
        return n == null ? 0 : n;
    }

    @Override
    public Map<Long, PedidoDoMovimento> pedidosDe(Collection<Movimento> movimentos) {
        Map<Long, Long> daReserva = pedidosDasReservas(origens(movimentos, "RESERVATION"));
        Comandas comandas = comandas(origens(movimentos, "COMANDA"));
        Map<Long, Long> pedidoPorMovimento = new HashMap<>();
        for (Movimento m : movimentos) {
            if (m.originId() == null || m.originType() == null) {
                continue;
            }
            Long pedido = switch (m.originType()) {
                case "ORDER" -> m.originId();
                case "RESERVATION" -> daReserva.get(m.originId());
                case "COMANDA" -> comandas.pedido(m.originId(), m.sku());
                default -> null;
            };
            if (pedido != null) {
                pedidoPorMovimento.put(m.id(), pedido);
            }
        }
        if (pedidoPorMovimento.isEmpty()) {
            return Map.of();
        }
        Map<Long, PedidoDoMovimento> pedidos = new HashMap<>();
        jdbc.query("SELECT o.id, o.order_number, o.customer_id, c.nome FROM sales_order o"
                        + " LEFT JOIN customers c ON c.id = o.customer_id AND c.anonymized_at IS NULL"
                        + " WHERE o.id IN (:ids)",
                new MapSqlParameterSource("ids", new HashSet<>(pedidoPorMovimento.values())), rs -> {
                    pedidos.put(rs.getLong("id"), new PedidoDoMovimento(rs.getLong("id"),
                            rs.getString("order_number"), inteiro(rs, "customer_id"), rs.getString("nome")));
                });
        Map<Long, PedidoDoMovimento> out = new HashMap<>();
        pedidoPorMovimento.forEach((movimento, pedido) -> {
            if (pedidos.containsKey(pedido)) {
                out.put(movimento, pedidos.get(pedido));
            }
        });
        return out;
    }

    private static Set<Long> origens(Collection<Movimento> movimentos, String tipo) {
        Set<Long> out = new HashSet<>();
        movimentos.stream().filter(m -> tipo.equals(m.originType()) && m.originId() != null)
                .forEach(m -> out.add(m.originId()));
        return out;
    }

    /** O dono da reserva é texto livre na API: só {@code ORDER:número} é pedido do app. */
    private Map<Long, Long> pedidosDasReservas(Set<Long> reservas) {
        Map<Long, Long> out = new HashMap<>();
        if (!reservas.isEmpty()) {
            jdbc.query("SELECT sr.id, sr.owner_reference FROM stock_reservation sr WHERE sr.id IN (:ids)",
                    new MapSqlParameterSource("ids", reservas), rs -> {
                        String dono = rs.getString("owner_reference");
                        Long pedido = dono != null && dono.startsWith("ORDER:") ? numero(dono.substring(6)) : null;
                        if (pedido != null) {
                            out.put(rs.getLong("id"), pedido);
                        }
                    });
        }
        return out;
    }

    /**
     * @param unico  comandas fechadas com um pedido só
     * @param porSku {@code comanda|sku} e os pedidos que cobraram linhas dele; nulo no conjunto = linha em aberto
     */
    private record Comandas(Map<Long, Long> unico, Map<String, Set<Long>> porSku) {

        Long pedido(Long comanda, String sku) {
            if (unico.containsKey(comanda)) {
                return unico.get(comanda);
            }
            Set<Long> pedidos = porSku.getOrDefault(comanda + "|" + sku, Set.of());
            return pedidos.size() == 1 ? pedidos.iterator().next() : null;
        }
    }

    private Comandas comandas(Set<Long> ids) {
        Map<Long, Long> unico = new HashMap<>();
        Map<String, Set<Long>> porSku = new HashMap<>();
        if (ids.isEmpty()) {
            return new Comandas(unico, porSku);
        }
        MapSqlParameterSource p = new MapSqlParameterSource("ids", ids);
        jdbc.query("SELECT o.comanda_id, MIN(o.id) AS pedido FROM sales_order o JOIN comanda c ON c.id = o.comanda_id"
                + " WHERE o.comanda_id IN (:ids) AND c.status = 'FECHADA'"
                + " GROUP BY o.comanda_id HAVING COUNT(*) = 1", p, rs -> {
                    unico.put(rs.getLong("comanda_id"), rs.getLong("pedido"));
                });
        // A essência queimada na sessão baixa pelo SKU dela, que não é o da linha.
        jdbc.query("SELECT ci.comanda_id, ci.sku, ci.essence_sku, ci.essence_sku2, ci.closed_in_order_id"
                + " FROM comanda_item ci WHERE ci.comanda_id IN (:ids) AND ci.withdrawn_reason IS NULL", p, rs -> {
                    Long pedido = inteiro(rs, "closed_in_order_id");
                    for (String coluna : List.of("sku", "essence_sku", "essence_sku2")) {
                        String sku = rs.getString(coluna);
                        if (sku != null) {
                            porSku.computeIfAbsent(rs.getLong("comanda_id") + "|" + sku, k -> new HashSet<>())
                                    .add(pedido);
                        }
                    }
                });
        return new Comandas(unico, porSku);
    }

    /**
     * {@code FROM (...) m WHERE ...}: as movimentações ou, na sessão, os itens vendidos com as mesmas colunas, como
     * saída de origem ORDER.
     */
    private static String fonte(FiltroMovimentos f, MapSqlParameterSource p) {
        p.addValue("skus", f.skus());
        StringBuilder sql = new StringBuilder(" FROM (").append(f.sessao() ? VENDAS_DA_SESSAO : MOVIMENTACOES)
                .append(") m WHERE 1 = 1");
        if (f.de() != null) {
            sql.append(" AND m.created_at >= :de");
            p.addValue("de", Timestamp.from(f.de()));
        }
        if (f.ate() != null) {
            sql.append(" AND m.created_at < :ate");
            p.addValue("ate", Timestamp.from(f.ate()));
        }
        if (f.warehouseCode() != null) {
            sql.append(" AND m.warehouse_code = :armazem");
            p.addValue("armazem", f.warehouseCode());
        }
        if (!f.tipos().isEmpty()) {
            sql.append(" AND m.categoria IN (:tipos)");
            p.addValue("tipos", f.tipos().stream().map(Enum::name).toList());
        }
        return sql.toString();
    }

    private static Movimento movimento(ResultSet rs, int i) throws SQLException {
        return new Movimento(rs.getLong("id"), rs.getString("sku"), rs.getString("warehouse_code"),
                rs.getString("type"), rs.getBigDecimal("quantity"), rs.getString("reason"), rs.getString("username"),
                rs.getTimestamp("created_at").toInstant(), rs.getString("lot_code"), rs.getBigDecimal("unit_cost"),
                rs.getString("origin_type"), inteiro(rs, "origin_id"), inteiro(rs, "goods_receipt_id"),
                rs.getBigDecimal("balance_before"), rs.getBigDecimal("balance_after"),
                CategoriaMovimento.valueOf(rs.getString("categoria")));
    }

    private static Long inteiro(ResultSet rs, String coluna) throws SQLException {
        long v = rs.getLong(coluna);
        return rs.wasNull() ? null : v;
    }

    private static MapSqlParameterSource janela(Collection<String> skus, Instant de, Instant ate) {
        return new MapSqlParameterSource("skus", skus).addValue("de", Timestamp.from(de))
                .addValue("ate", Timestamp.from(ate));
    }

    private Instant instante(String sql, Collection<String> skus) {
        Timestamp t = jdbc.queryForObject(sql, new MapSqlParameterSource("skus", skus), Timestamp.class);
        return t == null ? null : t.toInstant();
    }

    private static String noDeposito(String alias, Long warehouseId, MapSqlParameterSource p) {
        if (warehouseId == null) {
            return "";
        }
        p.addValue("deposito", warehouseId);
        return " AND " + alias + ".warehouse_id = :deposito";
    }

    private static Long numero(String texto) {
        try {
            return Long.valueOf(texto);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
