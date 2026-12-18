package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.crm.CalculadoraRfm.Compra;
import com.cernecommerce.core.domain.model.crm.CortesRfm;
import com.cernecommerce.core.domain.model.crm.MatrizRfm;
import com.cernecommerce.core.domain.model.crm.MetricasCliente;
import com.cernecommerce.core.domain.model.crm.SegmentoRfm;
import com.cernecommerce.core.ports.out.crm.MetricasClienteRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** {@link MetricasClienteRepository} em SQL que roda no Postgres e no H2. Pedido pago e líquido: {@link PedidoPagoSql}. */
@Repository
@Transactional
public class MetricasClienteJdbc implements MetricasClienteRepository {

    private static final int LOTE = 500;

    private final JdbcTemplate jdbc;

    public MetricasClienteJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<Long> travar(Long customerId, LocalDate hoje, Instant agora) {
        List<Object> params = new ArrayList<>(List.of(Date.valueOf(hoje), Timestamp.from(agora)));
        String soEste = soEste(" AND c.id = ?", customerId, params);
        // O ON CONFLICT cobre dois recálculos criando a mesma linha ao mesmo tempo.
        jdbc.update("INSERT INTO customer_metrics (customer_id, pedidos_12m, gasto_12m, gasto_90d, ticket_medio,"
                + " segmento_rfm, segmento_desde, updated_at)"
                + " SELECT c.id, 0, 0, 0, 0, 'SEM_COMPRAS', CAST(? AS DATE), CAST(? AS TIMESTAMP WITH TIME ZONE)"
                + " FROM customers c WHERE c.anonymized_at IS NULL" + soEste
                + " AND NOT EXISTS (SELECT 1 FROM customer_metrics m WHERE m.customer_id = c.id)"
                + " ON CONFLICT DO NOTHING", params.toArray());
        List<Object> daTrava = new ArrayList<>();
        // A exclusão do perfil apaga a linha: cliente anonimizado não tem o que travar.
        return jdbc.queryForList("SELECT m.customer_id FROM customer_metrics m WHERE 1 = 1"
                + soEste(" AND m.customer_id = ?", customerId, daTrava) + " ORDER BY m.customer_id FOR UPDATE",
                Long.class, daTrava.toArray());
    }

    @Override
    @Transactional(readOnly = true)
    public List<Compra> compras(Long customerId) {
        List<Object> params = new ArrayList<>();
        return jdbc.query("SELECT o.customer_id, o.sold_at, " + PedidoPagoSql.LIQUIDO + " AS liquido"
                + " FROM sales_order o LEFT JOIN " + PedidoPagoSql.REEMBOLSOS + " rb ON rb.order_id = o.id"
                + " WHERE o.customer_id IS NOT NULL AND o.status IN " + PedidoPagoSql.STATUS
                + soEste(" AND o.customer_id = ?", customerId, params) + " ORDER BY o.sold_at, o.id",
                (rs, i) -> new Compra(rs.getLong("customer_id"), rs.getTimestamp("sold_at").toInstant(),
                        rs.getBigDecimal("liquido")), params.toArray());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CortesRfm> cortes() {
        return jdbc.query("SELECT * FROM customer_rfm_cortes WHERE id = 1", (rs, i) -> new CortesRfm(
                lerCortes(rs, "r"), lerCortes(rs, "f"), lerCortes(rs, "m"), rs.getBigDecimal("ticket_medio_loja"),
                rs.getTimestamp("calculado_em").toInstant())).stream().findFirst();
    }

    private static List<BigDecimal> lerCortes(ResultSet rs, String letra) throws SQLException {
        List<BigDecimal> cortes = new ArrayList<>();
        for (int i = 1; i <= 4; i++) {
            BigDecimal corte = rs.getBigDecimal(letra + i);
            if (corte != null) {
                cortes.add(corte);
            }
        }
        return cortes;
    }

    @Override
    public void gravarCortes(CortesRfm c) {
        jdbc.update("INSERT INTO customer_rfm_cortes (id, ticket_medio_loja, calculado_em)"
                + " VALUES (1, 0, ?) ON CONFLICT DO NOTHING", Timestamp.from(c.calculadoEm()));
        List<Object> params = new ArrayList<>();
        for (List<BigDecimal> cortes : List.of(c.recencia(), c.frequencia(), c.monetario())) {
            for (int i = 0; i < 4; i++) {
                params.add(cortes.isEmpty() ? null : cortes.get(i));
            }
        }
        params.add(c.ticketMedioLoja());
        params.add(Timestamp.from(c.calculadoEm()));
        jdbc.update("UPDATE customer_rfm_cortes SET r1 = ?, r2 = ?, r3 = ?, r4 = ?, f1 = ?, f2 = ?, f3 = ?, f4 = ?,"
                + " m1 = ?, m2 = ?, m3 = ?, m4 = ?, ticket_medio_loja = ?, calculado_em = ? WHERE id = 1",
                params.toArray());
    }

    @Override
    public void gravar(List<MetricasCliente> metricas, LocalDate hoje, Instant agora) {
        jdbc.batchUpdate("UPDATE customer_metrics SET primeira_compra_em = ?, primeiro_pedido_valor = ?,"
                + " ultima_compra_em = ?, pedidos_12m = ?, gasto_12m = ?, gasto_90d = ?, ticket_medio = ?,"
                + " intervalo_mediano_dias = ?, proxima_compra_esperada = ?, nota_r = ?, nota_f = ?, nota_m = ?,"
                + " segmento_desde = CASE WHEN segmento_rfm = ? THEN segmento_desde ELSE CAST(? AS DATE) END,"
                + " segmento_rfm = ?, updated_at = ? WHERE customer_id = ?", metricas, LOTE, (ps, m) -> {
                    ps.setTimestamp(1, instante(m.primeiraCompraEm()));
                    ps.setBigDecimal(2, m.primeiroPedidoValor());
                    ps.setTimestamp(3, instante(m.ultimaCompraEm()));
                    ps.setInt(4, m.pedidos12m());
                    ps.setBigDecimal(5, m.gasto12m());
                    ps.setBigDecimal(6, m.gasto90d());
                    ps.setBigDecimal(7, m.ticketMedio());
                    ps.setObject(8, m.intervaloMedianoDias(), java.sql.Types.INTEGER);
                    ps.setDate(9, m.proximaCompraEsperada() == null ? null : Date.valueOf(m.proximaCompraEsperada()));
                    ps.setObject(10, m.r(), java.sql.Types.INTEGER);
                    ps.setObject(11, m.f(), java.sql.Types.INTEGER);
                    ps.setObject(12, m.m(), java.sql.Types.INTEGER);
                    ps.setString(13, m.segmento().name());
                    ps.setDate(14, Date.valueOf(hoje));
                    ps.setString(15, m.segmento().name());
                    ps.setTimestamp(16, Timestamp.from(agora));
                    ps.setLong(17, m.customerId());
                });
    }

    @Override
    public void gravarHistorico(Long customerId, String mes) {
        List<Object> params = new ArrayList<>(List.of(mes));
        jdbc.update("UPDATE customer_segment_history SET segmento = (SELECT m.segmento_rfm FROM customer_metrics m"
                + " WHERE m.customer_id = customer_segment_history.customer_id) WHERE mes = ?"
                + soEste(" AND customer_id = ?", customerId, params)
                + " AND customer_id IN (SELECT k.customer_id FROM customer_metrics k)", params.toArray());
        params = new ArrayList<>(List.of(mes, mes));
        jdbc.update("INSERT INTO customer_segment_history (customer_id, mes, segmento)"
                + " SELECT m.customer_id, CAST(? AS VARCHAR(7)), m.segmento_rfm FROM customer_metrics m"
                + " WHERE NOT EXISTS (SELECT 1 FROM customer_segment_history h WHERE h.customer_id = m.customer_id"
                + " AND h.mes = ?)" + soEste(" AND m.customer_id = ?", customerId, params), params.toArray());
    }

    @Override
    @Transactional(readOnly = true)
    public List<MatrizRfm.Celula> celulas() {
        return jdbc.query("SELECT m.nota_r, m.nota_f, COUNT(*) AS clientes, SUM(m.gasto_12m) AS gasto"
                + " FROM customer_metrics m JOIN customers c ON c.id = m.customer_id"
                + " WHERE c.anonymized_at IS NULL AND m.segmento_rfm NOT IN ('SEM_COMPRAS', 'PERDIDOS', 'NOVOS')"
                + " GROUP BY m.nota_r, m.nota_f", (rs, i) -> {
                    int r = rs.getInt("nota_r");
                    int f = rs.getInt("nota_f");
                    return new MatrizRfm.Celula(r, f, rs.getLong("clientes"),
                            rs.getBigDecimal("gasto").setScale(2, RoundingMode.HALF_UP), SegmentoRfm.dasNotas(r, f));
                });
    }

    @Override
    @Transactional(readOnly = true)
    public Map<SegmentoRfm, Long> contarPorSegmento() {
        Map<SegmentoRfm, Long> out = new EnumMap<>(SegmentoRfm.class);
        jdbc.query("SELECT x.segmento, COUNT(*) AS clientes FROM (SELECT COALESCE(m.segmento_rfm, 'SEM_COMPRAS')"
                + " AS segmento FROM customers c LEFT JOIN customer_metrics m ON m.customer_id = c.id"
                + " WHERE c.anonymized_at IS NULL) x GROUP BY x.segmento", rs -> {
                    out.put(SegmentoRfm.valueOf(rs.getString("segmento")), rs.getLong("clientes"));
                });
        return out;
    }

    @Override
    @Transactional(readOnly = true)
    public List<MatrizRfm.MesRfm> historico(Long customerId, String desdeMes) {
        return jdbc.query("SELECT h.mes, h.segmento FROM customer_segment_history h WHERE h.customer_id = ?"
                + " AND h.mes >= ? ORDER BY h.mes", (rs, i) -> new MatrizRfm.MesRfm(rs.getString("mes"),
                        SegmentoRfm.valueOf(rs.getString("segmento"))), customerId, desdeMes);
    }

    @Override
    public void apagar(Long customerId) {
        jdbc.update("DELETE FROM customer_segment_history WHERE customer_id = ?", customerId);
        jdbc.update("DELETE FROM customer_metrics WHERE customer_id = ?", customerId);
    }

    private static String soEste(String condicao, Long customerId, List<Object> params) {
        if (customerId == null) {
            return "";
        }
        params.add(customerId);
        return condicao;
    }

    private static Timestamp instante(Instant i) {
        return i == null ? null : Timestamp.from(i);
    }
}
