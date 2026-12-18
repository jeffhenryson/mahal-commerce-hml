package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.crm.DadosOportunidade.Detalhes;
import com.cernecommerce.core.domain.model.crm.DadosOportunidade.PrimeiraCompra;
import com.cernecommerce.core.domain.model.crm.DadosOportunidade.ProdutoFavorito;
import com.cernecommerce.core.domain.model.crm.Oportunidade;
import com.cernecommerce.core.domain.model.crm.Oportunidade.Aniversario;
import com.cernecommerce.core.domain.model.crm.PainelOportunidades.CartaoOportunidade;
import com.cernecommerce.core.domain.model.crm.PainelOportunidades.ClienteDoCartao;
import com.cernecommerce.core.domain.model.crm.PainelOportunidades.RetornoDoCartao;
import com.cernecommerce.core.ports.out.crm.ClienteListaQuery;
import com.cernecommerce.core.ports.out.crm.OportunidadesQuery;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** {@link OportunidadesQuery}: os cartões saem da mesma CTE {@code m} da lista, numa consulta só. */
@Repository
@Transactional(readOnly = true)
public class OportunidadesJdbc implements OportunidadesQuery {

    private static final ZoneId ZONA_LOJA = ZoneId.of("America/Sao_Paulo");
    private static final int CLIENTES_NO_CARTAO = 3;
    /** Não é cartão: só entra na conta do menu. */
    private static final String HOJE = "hoje";

    private static final RetornoDoCartao SEM_CONTATOS = new RetornoDoCartao(0, 0, BigDecimal.ZERO.setScale(2));

    private final NamedParameterJdbcTemplate jdbc;

    public OportunidadesJdbc(JdbcTemplate jdbc) {
        this.jdbc = new NamedParameterJdbcTemplate(jdbc);
    }

    /** O que se acumula de um cartão ao ler as linhas. */
    private static final class Parcial {
        private long quantidade;
        private BigDecimal valor = BigDecimal.ZERO;
        private final List<ClienteDoCartao> clientes = new ArrayList<>();
    }

    @Override
    public Cartoes cartoes(ClienteListaQuery.Consulta consulta) {
        LocalDate hoje = LocalDate.ofInstant(consulta.agora(), ZONA_LOJA);
        MapSqlParameterSource params = new MapSqlParameterSource();
        String base = ClienteListaJdbc.sqlDosCartoes(consulta, params);
        List<String> ramos = new ArrayList<>();
        for (Oportunidade o : Oportunidade.values()) {
            ramos.add(ramo(o.codigo(), o, Aniversario.MES, hoje));
        }
        ramos.add(ramo(HOJE, Oportunidade.ANIVERSARIANTES, Aniversario.HOJE, hoje));

        Map<String, Parcial> porTipo = new HashMap<>();
        long[] menu = {0};
        jdbc.query("WITH " + base + ", op_todas AS (" + String.join(" UNION ALL ", ramos) + ")"
                + " SELECT x.tipo, x.id, x.quantidade, x.total, c.nome, c.avatar_url,"
                + " (SELECT COUNT(DISTINCT y.id) FROM op_todas y WHERE y.tipo IN ('" + HOJE + "', '"
                + Oportunidade.RESGATAR.codigo() + "', '" + Oportunidade.PRIMEIRA_COMPRA.codigo()
                + "') AND y.contatado = 0) AS menu"
                + " FROM (SELECT t.tipo, t.id, t.rn, COUNT(*) OVER (PARTITION BY t.tipo) AS quantidade,"
                + " SUM(t.valor) OVER (PARTITION BY t.tipo) AS total FROM op_todas t) x"
                + " JOIN customers c ON c.id = x.id WHERE x.rn <= " + CLIENTES_NO_CARTAO
                + " ORDER BY x.tipo, x.rn", params, rs -> {
                    menu[0] = rs.getLong("menu");
                    Parcial p = porTipo.computeIfAbsent(rs.getString("tipo"), k -> new Parcial());
                    p.quantidade = rs.getLong("quantidade");
                    BigDecimal total = rs.getBigDecimal("total");
                    p.valor = total == null ? BigDecimal.ZERO : total;
                    p.clientes.add(new ClienteDoCartao(rs.getLong("id"), rs.getString("nome"),
                            rs.getString("avatar_url")));
                });

        Map<String, RetornoDoCartao> retornos = retornos(hoje);
        List<CartaoOportunidade> cartoes = new ArrayList<>();
        for (Oportunidade o : Oportunidade.values()) {
            Parcial p = porTipo.getOrDefault(o.codigo(), new Parcial());
            cartoes.add(new CartaoOportunidade(o.codigo(), p.quantidade, o.temValor() ? dinheiro(p.valor) : null,
                    List.copyOf(p.clientes), retornos.getOrDefault(o.codigo(), SEM_CONTATOS)));
        }
        return new Cartoes(menu[0], cartoes);
    }

    /** Dos contatos feitos no mês corrente. A compra pode ter vindo depois da virada. */
    private Map<String, RetornoDoCartao> retornos(LocalDate hoje) {
        Map<String, RetornoDoCartao> out = new HashMap<>();
        jdbc.query("SELECT k.oportunidade, COUNT(*) AS contatados, COUNT(k.voltou_em) AS voltaram,"
                + " COALESCE(SUM(k.valor_retorno), 0) AS valor FROM customer_contact k"
                + " WHERE k.desfeito_em IS NULL AND k.oportunidade IS NOT NULL AND k.enviado_em >= :mes"
                + " GROUP BY k.oportunidade", new MapSqlParameterSource("mes",
                        Timestamp.from(hoje.withDayOfMonth(1).atStartOfDay(ZONA_LOJA).toInstant())),
                rs -> {
                    out.put(rs.getString("oportunidade"), new RetornoDoCartao(rs.getLong("contatados"),
                            rs.getLong("voltaram"), dinheiro(rs.getBigDecimal("valor"))));
                });
        return out;
    }

    private static String ramo(String tipo, Oportunidade o, Aniversario aniversario, LocalDate hoje) {
        return "SELECT '" + tipo + "' AS tipo, m.id, m.contatado, " + OportunidadeSql.valor(o) + " AS valor,"
                + " ROW_NUMBER() OVER (ORDER BY " + OportunidadeSql.ordem(o, aniversario, hoje) + ") AS rn"
                + " FROM m WHERE " + OportunidadeSql.condicao(o, aniversario, hoje);
    }

    @Override
    public Map<Long, Detalhes> detalhes(Collection<Long> customerIds) {
        if (customerIds.isEmpty()) {
            return Map.of();
        }
        MapSqlParameterSource params = new MapSqlParameterSource("ids", customerIds);
        Map<Long, ProdutoFavorito> favoritos = favoritos(params);
        Map<Long, Detalhes> out = new HashMap<>();
        // Uma linha por item do primeiro pedido pago; o LEFT JOIN mantém o pedido que ficou sem itens.
        jdbc.query("SELECT pr.customer_id, pr.sold_at, pr.liquido, i.nome FROM ("
                + " SELECT o.id, o.customer_id, o.sold_at, " + PedidoPagoSql.LIQUIDO + " AS liquido,"
                + " ROW_NUMBER() OVER (PARTITION BY o.customer_id ORDER BY o.sold_at, o.id) AS rn"
                + " FROM sales_order o LEFT JOIN " + PedidoPagoSql.REEMBOLSOS + " rb ON rb.order_id = o.id"
                + " WHERE o.customer_id IN (:ids) AND o.status IN " + PedidoPagoSql.STATUS + ") pr"
                + " LEFT JOIN (SELECT oi.order_id, MIN(oi.id) AS ordem, " + NOME + " AS nome"
                + " FROM order_item oi JOIN sales_order io ON io.id = oi.order_id AND io.customer_id IN (:ids)"
                + CATALOGO + " WHERE " + NAO_DEVOLVIDO + " GROUP BY oi.order_id, " + NOME + ") i ON i.order_id = pr.id"
                + " WHERE pr.rn = 1 ORDER BY pr.customer_id, i.ordem", params, rs -> {
                    Long id = rs.getLong("customer_id");
                    Detalhes d = out.get(id);
                    if (d == null) {
                        d = new Detalhes(new PrimeiraCompra(LocalDate.ofInstant(
                                rs.getTimestamp("sold_at").toInstant(), ZONA_LOJA),
                                dinheiro(rs.getBigDecimal("liquido")), new ArrayList<>()), favoritos.get(id));
                        out.put(id, d);
                    }
                    if (rs.getString("nome") != null) {
                        d.primeiraCompra().itens().add(rs.getString("nome"));
                    }
                });
        return out;
    }

    private static final String NOME =
            "COALESCE(p.name, pv.name, oi.product_name, t.nome, oi.sku)";
    private static final String CATALOGO = " LEFT JOIN product p ON p.sku = oi.sku"
            + " LEFT JOIN product_variant v ON v.sku = oi.sku LEFT JOIN product pv ON pv.id = v.product_id"
            + " LEFT JOIN session_tier t ON oi.sku = CONCAT('SESS-', CAST(t.id AS VARCHAR(20)))";
    private static final String NAO_DEVOLVIDO = "oi.quantity > COALESCE((SELECT SUM(ri.quantity)"
            + " FROM order_item_refund ri WHERE ri.order_item_id = oi.id), 0)";

    /** A variação conta no produto pai: o favorito é "Essência Ziggy", não um sabor dela. */
    private Map<Long, ProdutoFavorito> favoritos(MapSqlParameterSource params) {
        String sku = "COALESCE(pv.sku, oi.sku)";
        Map<Long, ProdutoFavorito> out = new HashMap<>();
        jdbc.query("SELECT f.customer_id, f.sku, f.nome FROM (SELECT g.customer_id, g.sku, g.nome,"
                + " ROW_NUMBER() OVER (PARTITION BY g.customer_id ORDER BY g.pedidos DESC, g.gasto DESC, g.sku) AS rn"
                + " FROM (SELECT o.customer_id, " + sku + " AS sku, MAX(" + NOME + ") AS nome,"
                + " COUNT(DISTINCT o.id) AS pedidos,"
                + " SUM(oi.quantity * oi.unit_price - oi.discount_amount - COALESCE((SELECT SUM(rv.amount)"
                + " FROM order_item_refund rv WHERE rv.order_item_id = oi.id), 0)) AS gasto"
                + " FROM order_item oi JOIN sales_order o ON o.id = oi.order_id" + CATALOGO
                + " WHERE o.customer_id IN (:ids) AND o.status IN " + PedidoPagoSql.STATUS
                + " AND oi.sku NOT LIKE 'SESS-%' AND oi.sku NOT LIKE 'ADIC-%' AND " + NAO_DEVOLVIDO
                + " GROUP BY o.customer_id, " + sku + ") g) f WHERE f.rn = 1", params, rs -> {
                    out.put(rs.getLong("customer_id"),
                            new ProdutoFavorito(rs.getString("sku"), rs.getString("nome")));
                });
        return out;
    }

    @Override
    public SemDados semDados() {
        return jdbc.getJdbcOperations().queryForObject("SELECT COUNT(CASE WHEN "
                + ClienteListaJdbc.SEM_ANIVERSARIO + " THEN 1 END)"
                + " AS sem_aniversario, COUNT(CASE WHEN " + ClienteListaJdbc.SEM_TELEFONE + " THEN 1 END)"
                + " AS sem_telefone FROM customers c WHERE c.anonymized_at IS NULL",
                (rs, i) -> new SemDados(rs.getLong("sem_aniversario"), rs.getLong("sem_telefone")));
    }

    private static BigDecimal dinheiro(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }
}
