package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.crm.CashbackPorPedido;
import com.cernecommerce.core.domain.model.crm.EventoTimeline;
import com.cernecommerce.core.domain.model.crm.EventoTimeline.Tipo;
import com.cernecommerce.core.domain.model.crm.PadraoDeCompra;
import com.cernecommerce.core.domain.model.crm.TimelineCursor;
import com.cernecommerce.core.ports.out.crm.FichaClienteQuery;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * {@link FichaClienteQuery} em SQL puro, no padrão de {@link ClienteListaJdbc}: fragmentos fixos, só parâmetro
 * nomeado, e só SQL que roda no Postgres e no H2. Pedido pago e líquido vêm de {@link PedidoPagoSql}.
 */
@Repository
@Transactional(readOnly = true)
public class FichaClienteJdbc implements FichaClienteQuery {

    private static final String STATUS_FIADO_ABERTO = "('ABERTO','PARCIAL','VENCIDO')";

    /** Reembolso por pedido, só dos pedidos deste cliente; o alias {@code rb} é o que {@link PedidoPagoSql} usa. */
    private static final String REEMBOLSOS_DO_CLIENTE = "(SELECT r.order_id, SUM(r.amount) AS valor"
            + " FROM order_item_refund r JOIN sales_order ro ON ro.id = r.order_id WHERE ro.customer_id = :id"
            + " GROUP BY r.order_id)";

    private final NamedParameterJdbcTemplate jdbc;

    public FichaClienteJdbc(JdbcTemplate jdbc) {
        this.jdbc = new NamedParameterJdbcTemplate(jdbc);
    }

    @Override
    public List<PadraoDeCompra.Pedido> pedidos(Long customerId) {
        return jdbc.query("SELECT o.sold_at, o.channel, " + PedidoPagoSql.LIQUIDO + " AS liquido"
                + " FROM sales_order o LEFT JOIN " + REEMBOLSOS_DO_CLIENTE + " rb ON rb.order_id = o.id"
                + " WHERE o.customer_id = :id AND o.status IN " + PedidoPagoSql.STATUS
                + " ORDER BY o.sold_at", new MapSqlParameterSource("id", customerId),
                (rs, i) -> new PadraoDeCompra.Pedido(rs.getTimestamp("sold_at").toInstant(), rs.getString("channel"),
                        rs.getBigDecimal("liquido")));
    }

    /**
     * Valor da linha como nos relatórios ({@code quantity * unit_price - discount_amount}) menos o reembolsado
     * nela, inclusive a peça devolvida numa troca. A variação herda categoria, marca e imagem do pai; o nome do
     * catálogo só vale para o produto em si (o da variação está no nome congelado do item).
     */
    @Override
    public List<PadraoDeCompra.Item> itens(Long customerId) {
        String sql = "WITH it AS ("
                + " SELECT oi.sku, MAX(oi.product_name) AS nome_item, MAX(o.sold_at) AS ultima,"
                + " SUM(oi.quantity - COALESCE(rf.qtd, 0)) AS quantidade,"
                + " SUM(oi.quantity * oi.unit_price - oi.discount_amount - COALESCE(rf.valor, 0)) AS total"
                + " FROM order_item oi JOIN sales_order o ON o.id = oi.order_id"
                + " LEFT JOIN (SELECT r.order_item_id, SUM(r.quantity) AS qtd, SUM(r.amount) AS valor"
                + " FROM order_item_refund r JOIN sales_order ro ON ro.id = r.order_id WHERE ro.customer_id = :id"
                + " GROUP BY r.order_item_id) rf ON rf.order_item_id = oi.id"
                + " WHERE o.customer_id = :id AND o.status IN " + PedidoPagoSql.STATUS
                + " AND oi.quantity > COALESCE(rf.qtd, 0)"
                + " GROUP BY oi.sku)"
                + " SELECT it.sku, it.nome_item, it.ultima, it.quantidade, it.total, p.name AS nome_catalogo,"
                + " COALESCE(v.image_url, pv.image_url, p.image_url) AS image_url,"
                + " cat.id AS categoria_id, cat.name AS categoria_nome, br.id AS marca_id, br.name AS marca_nome,"
                + " t.nome AS faixa"
                + " FROM it"
                + " LEFT JOIN product p ON p.sku = it.sku"
                + " LEFT JOIN product_variant v ON v.sku = it.sku"
                + " LEFT JOIN product pv ON pv.id = v.product_id"
                + " LEFT JOIN product_category cat ON cat.id = COALESCE(p.category_id, pv.category_id)"
                + " LEFT JOIN product_brand br ON br.id = COALESCE(p.brand_id, pv.brand_id)"
                + " LEFT JOIN session_tier t ON it.sku = CONCAT('SESS-', CAST(t.id AS VARCHAR(20)))"
                + " ORDER BY it.sku";
        return jdbc.query(sql, new MapSqlParameterSource("id", customerId), (rs, i) -> new PadraoDeCompra.Item(
                rs.getString("sku"), rs.getString("nome_item"), rs.getString("nome_catalogo"),
                rs.getString("image_url"), rs.getString("faixa"), longOuNulo(rs, "categoria_id"),
                rs.getString("categoria_nome"), longOuNulo(rs, "marca_id"), rs.getString("marca_nome"),
                rs.getBigDecimal("quantidade"), rs.getBigDecimal("total"), instante(rs, "ultima")));
    }

    @Override
    public Extras extras(Long customerId, Instant agora) {
        MapSqlParameterSource params = new MapSqlParameterSource("id", customerId)
                .addValue("agora", Timestamp.from(agora))
                .addValue("hoje", Date.valueOf(LocalDate.ofInstant(agora, PadraoDeCompra.ZONA_LOJA)));
        return jdbc.queryForObject("SELECT"
                + " (SELECT MIN(r.due_date) FROM customer_receivable r WHERE r.customer_id = :id"
                + " AND r.status IN " + STATUS_FIADO_ABERTO + " AND r.due_date < :hoje"
                + " AND r.amount > r.amount_paid) AS vencido_desde,"
                + " (SELECT COUNT(*) FROM customer_receivable r WHERE r.customer_id = :id"
                + " AND r.status IN " + STATUS_FIADO_ABERTO + ") AS marcados,"
                // Ganho ainda na carência e não anulado: a mesma base do saldo, só que do lado de lá do agora.
                + " (SELECT COALESCE(SUM(e.amount), 0) FROM cashback_entry e WHERE e.customer_id = :id"
                + " AND e.type = 'EARNED' AND e.available_at > :agora"
                + " AND NOT EXISTS (SELECT 1 FROM cashback_entry x WHERE x.reverses_entry_id = e.id)) AS pendente,"
                + " (SELECT COUNT(*) FROM customer_notes n WHERE n.customer_id = :id) AS notas"
                + " FROM (SELECT 1 AS um) uma", params, (rs, i) -> {
                    Date vencido = rs.getDate("vencido_desde");
                    return new Extras(vencido == null ? null : vencido.toLocalDate(),
                            rs.getBigDecimal("pendente").setScale(2, java.math.RoundingMode.HALF_UP),
                            rs.getLong("marcados"), rs.getLong("notas"));
                });
    }

    // ------------------------------------------------------------------------------------------------
    // Linha do tempo
    // ------------------------------------------------------------------------------------------------

    private static final String NULO_TEXTO = "CAST(NULL AS VARCHAR(500))";
    private static final String NULO_VALOR = "CAST(NULL AS NUMERIC(14, 2))";
    private static final String NULO_ID = "CAST(NULL AS BIGINT)";

    /**
     * Um {@code UNION ALL} só com as fontes pedidas. Todo ramo devolve as mesmas colunas, nesta ordem: tipo, em,
     * chave, valor, order_id, order_number, autor, t1, t2, t3, qtd. O cursor é comparado por extenso (sem
     * tupla), para rodar também no H2.
     */
    /** {@code anulado}: algum lançamento (estorno ou expiração) aponta para este. */
    @Override
    public List<CashbackPorPedido.Lancamento> cashback(Long customerId, Instant desde) {
        MapSqlParameterSource params = new MapSqlParameterSource("id", customerId);
        String sql = "SELECT e.id, e.type, e.order_id, o.order_number, e.order_item_id, oi.sku, oi.product_name,"
                + " oi.quantity, e.amount, e.created_at, e.available_at, e.expires_at,"
                + " COALESCE(e.revoke_reason, CASE WHEN e.reason = 'BIRTHDAY_GIFT'"
                + " THEN 'Presente de aniversário' END) AS motivo,"
                + " CASE WHEN EXISTS (SELECT 1 FROM cashback_entry v WHERE v.reverses_entry_id = e.id)"
                + " THEN 1 ELSE 0 END AS anulado"
                + " FROM cashback_entry e"
                + " LEFT JOIN sales_order o ON o.id = e.order_id"
                + " LEFT JOIN order_item oi ON oi.id = e.order_item_id"
                + " WHERE e.customer_id = :id";
        if (desde != null) {
            params.addValue("desde", Timestamp.from(desde));
            sql += " AND e.created_at >= :desde";
        }
        return jdbc.query(sql + " ORDER BY e.id", params, (rs, i) -> new CashbackPorPedido.Lancamento(
                rs.getLong("id"), rs.getString("type").trim(), rs.getObject("order_id", Long.class),
                rs.getString("order_number"), rs.getObject("order_item_id", Long.class), rs.getString("sku"),
                rs.getString("product_name"), rs.getBigDecimal("quantity"), rs.getBigDecimal("amount"),
                instante(rs, "created_at"), instante(rs, "available_at"), instante(rs, "expires_at"),
                rs.getString("motivo"), rs.getInt("anulado") == 1));
    }

    @Override
    public List<EventoTimeline.Linha> timeline(Long customerId, Set<Tipo> tipos, TimelineCursor depois,
            int limite) {
        List<String> ramos = new ArrayList<>();
        for (Tipo tipo : Tipo.values()) {
            if (tipos.contains(tipo)) {
                ramos.addAll(ramos(tipo));
            }
        }
        if (ramos.isEmpty()) {
            return List.of();
        }
        MapSqlParameterSource params = new MapSqlParameterSource("id", customerId).addValue("limite", limite);
        StringBuilder sql = new StringBuilder("SELECT t.* FROM (")
                .append(String.join(" UNION ALL ", ramos)).append(") t");
        if (depois != null) {
            params.addValue("cEm", Timestamp.from(depois.em()))
                    .addValue("cTipo", depois.tipo().name())
                    .addValue("cChave", depois.chave());
            sql.append(" WHERE t.em < :cEm OR (t.em = :cEm AND (t.tipo < :cTipo")
                    .append(" OR (t.tipo = :cTipo AND t.chave < :cChave)))");
        }
        sql.append(" ORDER BY t.em DESC, t.tipo DESC, t.chave DESC LIMIT :limite");
        return jdbc.query(sql.toString(), params, (rs, i) -> linha(rs));
    }

    private static List<String> ramos(Tipo tipo) {
        return switch (tipo) {
            case PEDIDO -> List.of(ramo(tipo, "o.sold_at", "o.id", PedidoPagoSql.LIQUIDO, "o.id", "o.order_number",
                    NULO_TEXTO, "o.channel", "o.status", NULO_TEXTO, NULO_ID)
                    + " FROM sales_order o LEFT JOIN " + REEMBOLSOS_DO_CLIENTE + " rb ON rb.order_id = o.id"
                    + " WHERE o.customer_id = :id AND o.status IN " + PedidoPagoSql.STATUS);
            // Um pagamento de marcados pode quitar vários: um evento por lote.
            case FIADO_PAGAMENTO -> List.of(ramo(tipo, "b.received_at", "b.id", "SUM(p.amount)", NULO_ID,
                    NULO_TEXTO, "b.received_by", "CASE WHEN MIN(p.method) = MAX(p.method) THEN MIN(p.method) END",
                    NULO_TEXTO, NULO_TEXTO, NULO_ID)
                    + " FROM receivable_payment_batch b JOIN receivable_payment p ON p.batch_id = b.id"
                    + " WHERE b.customer_id = :id GROUP BY b.id, b.received_at, b.received_by");
            // Agrupado por pedido e tipo: duas sessões de R$ 0,75 viram uma linha de R$ 1,50.
            case CASHBACK -> List.of(ramo(tipo, "MIN(e.created_at)", "MIN(e.id)", "SUM(e.amount)", "e.order_id",
                    "o.order_number", NULO_TEXTO, "e.type", "MIN(e.reason)", NULO_TEXTO, "COUNT(*)")
                    + " FROM cashback_entry e LEFT JOIN sales_order o ON o.id = e.order_id"
                    + " WHERE e.customer_id = :id GROUP BY e.order_id, e.type, o.order_number,"
                    // Sem pedido (presente), cada lançamento é uma linha.
                    + " CASE WHEN e.order_id IS NULL THEN e.id END");
            case NOTA -> List.of(ramo(tipo, "n.criado_em", "n.id", NULO_VALOR, NULO_ID, NULO_TEXTO, "n.autor",
                    texto("n.texto"), NULO_TEXTO, NULO_TEXTO, NULO_ID)
                    + " FROM customer_notes n WHERE n.customer_id = :id");
            // A marcação e a remoção são dois eventos; a remoção leva a chave negativa.
            case ATENCAO -> List.of(
                    ramo(tipo, "a.marcado_em", "a.id", NULO_VALOR, NULO_ID, NULO_TEXTO, "a.marcado_por",
                            "a.nivel", "a.motivo", texto("a.descricao"), NULO_ID)
                            + " FROM cliente_atencao a WHERE a.customer_id = :id",
                    ramo(tipo, "a.removido_em", "-a.id", NULO_VALOR, NULO_ID, NULO_TEXTO, "a.removido_por",
                            "a.nivel", "a.motivo", texto("a.motivo_remocao"), NULO_ID)
                            + " FROM cliente_atencao a WHERE a.customer_id = :id AND a.removido_em IS NOT NULL");
            // A chave negativa é a de customer_contact. Os de automação já vêm do campaign_log.
            case MENSAGEM -> List.of(ramo(tipo, "l.disparado_em", "l.id", NULO_VALOR, NULO_ID, NULO_TEXTO,
                    NULO_TEXTO, "ca.nome", "ca.canal", NULO_TEXTO, NULO_ID)
                    + " FROM campaign_log l JOIN campaign_automations ca ON ca.id = l.automation_id"
                    + " WHERE l.customer_id = :id AND l.status = 'ENVIADO'",
                    ramo(tipo, "k.enviado_em", "-k.id", NULO_VALOR, NULO_ID, NULO_TEXTO, "k.enviado_por",
                            "k.oportunidade", "k.canal", NULO_TEXTO, NULO_ID)
                            + " FROM customer_contact k WHERE k.customer_id = :id AND k.desfeito_em IS NULL"
                            + " AND k.canal <> 'AUTOMACAO'");
        };
    }

    private static String ramo(Tipo tipo, String em, String chave, String valor, String orderId, String orderNumber,
            String autor, String t1, String t2, String t3, String qtd) {
        return "SELECT CAST('" + tipo.name() + "' AS VARCHAR(20)) AS tipo, " + em + " AS em, " + chave + " AS chave, "
                + valor + " AS valor, " + orderId + " AS order_id, " + orderNumber + " AS order_number, "
                + varchar(autor) + " AS autor, " + varchar(t1) + " AS t1, " + varchar(t2) + " AS t2, " + t3 + " AS t3, "
                + qtd + " AS qtd";
    }

    /**
     * No H2 dos testes o Hibernate cria as colunas de enum como ENUM, e o UNION tipava a coluna pelo enum de um ramo
     * ({@code 'BALCAO'} não cabia no nível da atenção). O cast deixa todos os ramos em VARCHAR.
     */
    private static String varchar(String expressao) {
        return "CAST(" + expressao + " AS VARCHAR(500))";
    }

    /** Coluna TEXT cortada em VARCHAR: o título só usa o começo, e o H2 não une CLOB com VARCHAR. */
    private static String texto(String coluna) {
        return "CAST(SUBSTRING(" + coluna + ", 1, 500) AS VARCHAR(500))";
    }

    private static EventoTimeline.Linha linha(ResultSet rs) throws SQLException {
        BigDecimal valor = rs.getBigDecimal("valor");
        return new EventoTimeline.Linha(Tipo.valueOf(rs.getString("tipo").trim()), instante(rs, "em"),
                rs.getLong("chave"), valor == null ? null : valor.setScale(2, java.math.RoundingMode.HALF_UP),
                longOuNulo(rs, "order_id"), rs.getString("order_number"), rs.getString("autor"),
                rs.getString("t1"), rs.getString("t2"), rs.getString("t3"), longOuNulo(rs, "qtd"));
    }

    private static Instant instante(ResultSet rs, String coluna) throws SQLException {
        Timestamp t = rs.getTimestamp(coluna);
        return t == null ? null : t.toInstant();
    }

    private static Long longOuNulo(ResultSet rs, String coluna) throws SQLException {
        long v = rs.getLong(coluna);
        return rs.wasNull() ? null : v;
    }
}
