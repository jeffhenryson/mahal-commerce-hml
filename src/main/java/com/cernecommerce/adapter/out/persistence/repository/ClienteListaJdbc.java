package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.crm.CalculadoraRfm;
import com.cernecommerce.core.domain.model.crm.ClienteMetricas;
import com.cernecommerce.core.domain.model.crm.ClienteRfm;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Cadastro;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Compra;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Faixa;
import com.cernecommerce.core.domain.model.crm.CustomerFilter;
import com.cernecommerce.core.domain.model.crm.CustomerIdentifiers;
import com.cernecommerce.core.domain.model.crm.DadosOportunidade;
import com.cernecommerce.core.domain.model.crm.DetectorDuplicados;
import com.cernecommerce.core.domain.model.crm.FiltroOportunidade;
import com.cernecommerce.core.domain.model.crm.NivelCliente;
import com.cernecommerce.core.domain.model.crm.SegmentoRfm;
import com.cernecommerce.core.ports.out.crm.ClienteListaQuery;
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
import java.time.ZoneId;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * {@link ClienteListaQuery} em SQL puro, no padrão de {@link CatalogoListaJdbc}: o SQL é montado de fragmentos
 * fixos, nada do request vira texto de SQL, e o fragmento de um filtro só entra quando ele veio (o que também
 * evita parâmetro nulo sem tipo no Postgres). Só SQL que roda no Postgres e no H2 do perfil {@code dev}.
 *
 * <p>Regras espelhadas do Java, que mudam junto: pedido pago e líquido ({@link PedidoPagoSql}), limite efetivo
 * ({@code ReceivableService.totalLimit}) e saldo de cashback ({@code CashbackEntryJpaRepository}).</p>
 */
@Repository
@Transactional(readOnly = true)
public class ClienteListaJdbc implements ClienteListaQuery {

    private static final ZoneId ZONA_LOJA = ZoneId.of("America/Sao_Paulo");

    /** Unidades da linha que não foram devolvidas. */
    private static final String ITEM_NAO_DEVOLVIDO = " AND oi.quantity > COALESCE((SELECT SUM(ri.quantity)"
            + " FROM order_item_refund ri WHERE ri.order_id = oi.order_id AND ri.order_item_id = oi.id), 0)";

    private static final String TEM_ETIQUETA_VIP = "(SELECT vt.customer_id FROM customer_tags vt"
            + " JOIN tags t ON t.id = vt.tag_id WHERE UPPER(TRIM(t.nome)) = 'VIP')";

    static final String SEM_ANIVERSARIO = "c.aniversario_mes IS NULL";
    static final String SEM_TELEFONE = "(c.contato IS NULL OR c.contato = '')";

    private static final int MAX_IDS_PARAMETRO = 1000;

    private final NamedParameterJdbcTemplate jdbc;

    public ClienteListaJdbc(JdbcTemplate jdbc) {
        this.jdbc = new NamedParameterJdbcTemplate(jdbc);
    }

    @Override
    public PageResult<ClienteMetricas> listar(Consulta consulta, int page, int size) {
        if (ninguem(consulta)) {
            return new PageResult<>(List.of(), page, size, 0, 0);
        }
        MapSqlParameterSource params = new MapSqlParameterSource();
        String base = sql(consulta, params);
        long offset = (long) page * size;
        params.addValue("limitePagina", size);
        params.addValue("deslocamento", offset);

        long[] total = {-1};
        List<ClienteMetricas> linhas = jdbc.query("WITH " + base
                + " SELECT m.*, COUNT(*) OVER () AS total_linhas FROM m" + filtrosCalculados(consulta, params)
                + " ORDER BY " + ordem(consulta) + " LIMIT :limitePagina OFFSET :deslocamento", params,
                (rs, i) -> {
                    total[0] = rs.getLong("total_linhas");
                    return linha(rs, consulta.filtro().oportunidade() != null);
                });
        if (total[0] < 0) {
            total[0] = offset == 0 ? 0 : contar("WITH " + base + " SELECT COUNT(*) FROM m"
                    + filtrosCalculados(consulta, params), params);
        }
        return new PageResult<>(linhas, page, size, total[0], (int) ((total[0] + size - 1) / size));
    }

    @Override
    public List<ClienteMetricas> listarTodos(Consulta consulta) {
        if (ninguem(consulta)) {
            return List.of();
        }
        MapSqlParameterSource params = new MapSqlParameterSource();
        return jdbc.query("WITH " + sql(consulta, params) + " SELECT m.* FROM m"
                + filtrosCalculados(consulta, params) + " ORDER BY " + ordem(consulta), params,
                (rs, i) -> linha(rs, consulta.filtro().oportunidade() != null));
    }

    @Override
    public List<DetectorDuplicados.Identidade> identidades() {
        return jdbc.query("SELECT c.id, c.nome, c.phone_normalized FROM customers c"
                + " WHERE c.anonymized_at IS NULL ORDER BY c.id",
                (rs, i) -> new DetectorDuplicados.Identidade(rs.getLong("id"), rs.getString("nome"),
                        rs.getString("phone_normalized")));
    }

    @Override
    public List<String> origens() {
        return valores("origem");
    }

    @Override
    public List<String> cidades() {
        return valores("cidade");
    }

    /** {@code coluna} é sempre literal desta classe. */
    private List<String> valores(String coluna) {
        return jdbc.getJdbcOperations().queryForList("SELECT x.valor FROM (SELECT DISTINCT TRIM(c." + coluna
                + ") AS valor FROM customers c WHERE c.anonymized_at IS NULL AND c." + coluna + " IS NOT NULL) x"
                + " WHERE x.valor <> '' ORDER BY LOWER(x.valor), x.valor", String.class);
    }

    private long contar(String sql, MapSqlParameterSource params) {
        Long n = jdbc.queryForObject(sql, params, Long.class);
        return n == null ? 0 : n;
    }

    private static boolean ninguem(Consulta consulta) {
        List<Long> ids = consulta.filtro().criterios().ids();
        return ids != null && ids.isEmpty();
    }

    // ------------------------------------------------------------------------------------------------
    // CTEs
    // ------------------------------------------------------------------------------------------------

    /** Termina na CTE {@code m}: uma linha por cliente, com os números e o que a ordem usa. */
    private static String sql(Consulta consulta, MapSqlParameterSource params) {
        return sql(consulta, params, consulta.filtro().oportunidade() != null, true);
    }

    /**
     * A {@code m} dos cartões: só as colunas que {@link OportunidadeSql} usa. Sem o canal preferido, a frequência e o
     * limite de crédito, a consulta cai quase pela metade. Não serve para os filtros calculados da lista.
     */
    static String sqlDosCartoes(Consulta consulta, MapSqlParameterSource params) {
        return sql(consulta, params, true, false);
    }

    /**
     * @param oportunidades com as colunas que {@link OportunidadeSql} usa
     * @param lista         com as colunas que só a lista mostra ou filtra
     */
    private static String sql(Consulta consulta, MapSqlParameterSource params, boolean oportunidades,
            boolean lista) {
        CustomerFilter f = consulta.filtro();
        CriteriosCliente c = f.criterios();
        LocalDate hoje = hoje(consulta);
        params.addValue("agora", Timestamp.from(consulta.agora()));
        params.addValue("hoje", Date.valueOf(hoje));
        params.addValue("limiteBalcao", consulta.limiteBalcao());
        params.addValue("limiteMesa", consulta.limiteMesa());

        // Com ids (a ficha, o export da seleção), só os pedidos e lançamentos deles são lidos.
        // Muitos ids (um segmento salvo) passariam do teto de parâmetros do Postgres: vão uma vez só, como números.
        String soIds = "";
        String soEstes = "";
        if (c.ids() != null && c.ids().size() <= MAX_IDS_PARAMETRO) {
            params.addValue("ids", c.ids());
            // O corte dos maiores compradores sai da base inteira, mesmo com a lista restrita.
            soIds = oportunidades ? "" : " AND %s.customer_id IN (:ids)";
            soEstes = " AND c.id IN (:ids)";
        } else if (c.ids() != null) {
            soEstes = " AND c.id IN (" + c.ids().stream().map(String::valueOf).collect(Collectors.joining(",")) + ")";
        }
        String noPeriodo = "";
        if (c.ultimos12Meses()) {
            params.addValue("periodoDe", inicio(hoje.minusMonths(12)));
            noPeriodo = "CASE WHEN p.sold_at >= :periodoDe THEN %s ELSE 0 END";
        }

        StringBuilder sql = new StringBuilder();
        sql.append("ped AS (")
                .append(" SELECT o.customer_id, o.channel, o.sold_at, ").append(PedidoPagoSql.LIQUIDO)
                .append(" AS liquido, ").append(diaDaLoja("o.sold_at", consulta.agora())).append(" AS dia_compra")
                .append(" FROM sales_order o LEFT JOIN ").append(PedidoPagoSql.REEMBOLSOS)
                .append(" rb ON rb.order_id = o.id")
                .append(" WHERE o.customer_id IS NOT NULL AND o.status IN ").append(PedidoPagoSql.STATUS)
                .append(soIds.formatted("o")).append("),");
        if (lista) {
            sql.append(" compras AS (")
                    .append(" SELECT p.customer_id, MAX(p.sold_at) AS ultima,")
                    .append(" SUM(").append(noPeriodo.isEmpty() ? "1" : noPeriodo.formatted("1")).append(") AS pedidos,")
                    .append(" SUM(").append(noPeriodo.isEmpty() ? "p.liquido" : noPeriodo.formatted("p.liquido"))
                    .append(") AS gasto,")
                    .append(" COUNT(DISTINCT p.dia_compra) AS dias,")
                    .append(" CAST(MIN(p.dia_compra) AS TIMESTAMP) AS primeiro_dia,")
                    .append(" CAST(MAX(p.dia_compra) AS TIMESTAMP) AS ultimo_dia")
                    .append(" FROM ped p GROUP BY p.customer_id),");
            // Canal com mais pedidos; no empate, o mais recente. DISTINCT ON e não ROW_NUMBER() = 1: do segundo o
            // Postgres espera poucas linhas e junta em laço, o que levava a lista de 5 mil clientes de 0,1 s para 0,9 s.
            sql.append(" canais AS (")
                    .append(" SELECT p.customer_id, p.channel, COUNT(*) AS qtd, MAX(p.sold_at) AS ultima")
                    .append(" FROM ped p GROUP BY p.customer_id, p.channel),")
                    .append(" canal AS (")
                    // qtd e ultima só porque o H2 pede no SELECT o que está na ordem.
                    .append(" SELECT DISTINCT ON (k.customer_id) k.customer_id, k.channel, k.qtd, k.ultima FROM canais k")
                    .append(" ORDER BY k.customer_id, k.qtd DESC, k.ultima DESC, k.channel),");
        }
        sql.append(" fiado AS (")
                .append(" SELECT r.customer_id, SUM(r.amount - r.amount_paid) AS aberto,")
                .append(" SUM(CASE WHEN r.due_date < :hoje THEN r.amount - r.amount_paid ELSE 0 END) AS vencido,")
                .append(" MIN(CASE WHEN r.due_date < :hoje AND r.amount > r.amount_paid THEN r.due_date END)")
                .append(" AS vencido_desde")
                .append(" FROM customer_receivable r WHERE r.status IN ('ABERTO','PARCIAL','VENCIDO')")
                .append(soIds.formatted("r")).append(" GROUP BY r.customer_id),");
        if (lista) {
            sql.append(" limites AS (")
                    .append(" SELECT l.customer_id,")
                    .append(" MAX(CASE WHEN l.channel = 'TOTAL' THEN l.credit_limit END) AS teto,")
                    .append(" MAX(CASE WHEN l.channel = 'BALCAO' THEN l.credit_limit END) AS balcao,")
                    .append(" MAX(CASE WHEN l.channel = 'MESA' THEN l.credit_limit END) AS mesa")
                    .append(" FROM customer_credit_limit l WHERE 1 = 1").append(soIds.formatted("l"))
                    .append(" GROUP BY l.customer_id),");
        }
        sql.append(" saldo AS (")
                .append(" SELECT e.customer_id, SUM(e.amount) AS valor FROM cashback_entry e")
                .append(" WHERE e.available_at <= :agora").append(soIds.formatted("e"))
                .append(" GROUP BY e.customer_id),");
        // O que ainda pode vencer: ganho liberado, não anulado, sem a parte já resgatada.
        sql.append(" vence AS (")
                .append(" SELECT g.customer_id, g.dia_fim, SUM(g.sobra) AS valor FROM (")
                .append(" SELECT e.customer_id, ").append(diaDaLoja("e.expires_at", consulta.agora()))
                .append(" AS dia_fim, e.amount - COALESCE((SELECT SUM(a.amount)")
                .append(" FROM cashback_redemption_allocation a WHERE a.earned_entry_id = e.id), 0) AS sobra")
                .append(" FROM cashback_entry e WHERE e.type = 'EARNED' AND e.available_at <= :agora")
                .append(" AND e.expires_at > :agora")
                .append(" AND NOT EXISTS (SELECT 1 FROM cashback_entry v WHERE v.reverses_entry_id = e.id)")
                .append(soIds.formatted("e")).append(") g WHERE g.sobra > 0 GROUP BY g.customer_id, g.dia_fim),")
                .append(" proximo AS (")
                .append(" SELECT DISTINCT ON (v.customer_id) v.customer_id, v.dia_fim, v.valor FROM vence v")
                .append(" ORDER BY v.customer_id, v.dia_fim),");

        if (oportunidades) {
            OportunidadeSql.parametros(params, consulta.limites(), hoje, consulta.agora());
            sql.append(ctesDeOportunidade(hoje, params));
        }

        sql.append(" m AS (")
                .append(" SELECT c.id, c.nome, c.email, c.cadastrado_em, c.estagio, unaccent(LOWER(c.cidade)) AS cidade,")
                .append(" c.aniversario_mes * 100 + c.aniversario_dia AS aniversario,");
        if (lista) {
            sql.append(" COALESCE(co.gasto, 0) AS gasto, COALESCE(co.pedidos, 0) AS pedidos,")
                    .append(" CASE WHEN COALESCE(co.pedidos, 0) = 0 THEN 0")
                    .append(" ELSE ROUND(co.gasto / co.pedidos, 2) END AS ticket,")
                    .append(" co.ultima,")
                    // O CAST é pelo Postgres: antes do 14, EXTRACT devolve double, e ROUND(double, n) não existe.
                    .append(" CASE WHEN co.dias >= 3 THEN ROUND(CAST(EXTRACT(EPOCH FROM co.ultimo_dia)")
                    .append(" - EXTRACT(EPOCH FROM co.primeiro_dia) AS NUMERIC(20, 2)) / 86400 / (co.dias - 1), 0)")
                    .append(" END AS frequencia,")
                    .append(" ca.channel AS canal,")
                    .append(" COALESCE(li.teto, COALESCE(li.balcao, CAST(:limiteBalcao AS NUMERIC(14, 2)))")
                    .append(" + COALESCE(li.mesa, CAST(:limiteMesa AS NUMERIC(14, 2)))) AS limite_credito,");
        } else {
            sql.append(" op.ultima,");
        }
        sql.append(" COALESCE(sa.valor, 0) AS cashback, px.dia_fim AS expira_em, px.valor AS expira_valor,")
                .append(" COALESCE(fi.aberto, 0) AS aberto, COALESCE(fi.vencido, 0) AS vencido,")
                // Sem linha em customer_metrics: cadastrado depois da última rodada e ainda sem compra.
                .append(" COALESCE(mt.segmento_rfm, 'SEM_COMPRAS') AS segmento_rfm, mt.segmento_desde,")
                .append(" mt.nota_r, mt.nota_f, mt.nota_m, mt.intervalo_mediano_dias AS intervalo,")
                .append(" mt.proxima_compra_esperada AS proxima_compra")
                .append(oportunidades ? COLUNAS_DE_OPORTUNIDADE : "")
                .append(" FROM customers c")
                .append(" LEFT JOIN customer_metrics mt ON mt.customer_id = c.id")
                .append(lista ? " LEFT JOIN compras co ON co.customer_id = c.id"
                        + " LEFT JOIN canal ca ON ca.customer_id = c.id"
                        + " LEFT JOIN limites li ON li.customer_id = c.id" : "")
                .append(" LEFT JOIN fiado fi ON fi.customer_id = c.id")
                .append(" LEFT JOIN saldo sa ON sa.customer_id = c.id")
                .append(" LEFT JOIN proximo px ON px.customer_id = c.id")
                .append(oportunidades ? " LEFT JOIN op ON op.customer_id = c.id"
                        + " LEFT JOIN movimento mv ON mv.customer_id = c.id"
                        + " LEFT JOIN contatados cto ON cto.customer_id = c.id CROSS JOIN topo" : "")
                // V206 — o cliente anonimizado não volta na lista nem no export.
                .append(" WHERE c.anonymized_at IS NULL")
                .append(filtrosDeSempre(f, params))
                .append(filtrosDeCadastro(c.cadastro(), hoje, params))
                .append(filtrosDeCompra(c.compra(), hoje, params))
                .append(filtrosDeRfm(c.rfm(), params))
                .append(soEstes)
                .append(")");
        return sql.toString();
    }

    /**
     * Os números das oportunidades são sempre de toda a história ou da janela delas, sem o {@code periodo=12M}, e o
     * corte do topo é da base inteira. O {@code rn} compara sem divisão: {@code rn <= teto(n * percentual / 100)}.
     */
    private static String ctesDeOportunidade(LocalDate hoje, MapSqlParameterSource params) {
        params.addValue("opDe90", Date.valueOf(hoje.minusDays(CalculadoraRfm.DIAS_GASTO_RECENTE)));
        params.addValue("opDe12m", Date.valueOf(hoje.minusDays(CalculadoraRfm.DIAS_JANELA)));
        return " opn AS ("
                + " SELECT p.customer_id, COUNT(*) AS pedidos, SUM(p.liquido) AS gasto, MAX(p.dia_compra) AS ultimo,"
                + " MAX(p.sold_at) AS ultima,"
                + " SUM(CASE WHEN p.dia_compra >= :opDe90 THEN p.liquido ELSE 0 END) AS gasto_90d,"
                + " SUM(CASE WHEN p.dia_compra >= :opDe90 THEN 1 ELSE 0 END) AS pedidos_90d,"
                + " SUM(CASE WHEN p.dia_compra >= :opDe12m THEN p.liquido ELSE 0 END) AS gasto_12m,"
                + " MIN(CASE WHEN p.dia_compra >= :opDe12m THEN p.dia_compra END) AS primeiro_12m"
                + " FROM ped p JOIN customers k ON k.id = p.customer_id WHERE k.anonymized_at IS NULL"
                + " GROUP BY p.customer_id),"
                + " op AS (SELECT n.*, " + diasAteHoje("n.ultimo") + " AS dias_sem,"
                + " CASE WHEN n.primeiro_12m IS NULL THEN 0 ELSE ROUND(n.gasto_12m / GREATEST("
                + diasAteHoje("n.primeiro_12m") + " * 12 / 365.0, 1), 2) END AS gasto_medio FROM opn n),"
                + " topo AS (SELECT MIN(x.gasto_90d) AS corte FROM (SELECT n.gasto_90d,"
                + " ROW_NUMBER() OVER (ORDER BY n.gasto_90d DESC) AS rn, COUNT(*) OVER () AS n"
                + " FROM opn n WHERE n.gasto_90d > 0) x WHERE (x.rn - 1) * 100 < x.n * :opTopoPercent),"
                + " movimento AS (SELECT e.customer_id, MAX(e.created_at) AS ultimo FROM cashback_entry e"
                + " WHERE e.type IN ('EARNED', 'REDEEMED') GROUP BY e.customer_id),"
                + " contatados AS (SELECT DISTINCT k.customer_id FROM customer_contact k"
                + " WHERE k.desfeito_em IS NULL AND k.enviado_em > :opContatadoDesde),";
    }

    private static final String COLUNAS_DE_OPORTUNIDADE = ", COALESCE(op.pedidos, 0) AS op_pedidos,"
            + " op.gasto AS op_gasto, op.dias_sem, COALESCE(op.gasto_medio, 0) AS gasto_medio,"
            + " CASE WHEN op.dias_sem > mt.intervalo_mediano_dias THEN op.dias_sem - mt.intervalo_mediano_dias END"
            + " AS dias_atraso, COALESCE(op.gasto_90d, 0) AS gasto_90d, COALESCE(op.pedidos_90d, 0) AS pedidos_90d,"
            + " topo.corte AS corte_topo, CASE WHEN COALESCE(op.gasto_90d, 0) < topo.corte"
            + " THEN topo.corte - COALESCE(op.gasto_90d, 0) END AS falta_topo,"
            + " (SELECT MAX(rc.ticket_medio_loja) FROM customer_rfm_cortes rc) AS ticket_loja,"
            + " fi.vencido_desde, mv.ultimo AS cashback_mov,"
            + " CASE WHEN cto.customer_id IS NULL THEN 0 ELSE 1 END AS contatado";

    /** Subtrair datas dá inteiro no Postgres e intervalo no H2; em segundos, os dois concordam. */
    private static String diasAteHoje(String dia) {
        return "GREATEST(CAST((EXTRACT(EPOCH FROM CAST(:hoje AS TIMESTAMP)) - EXTRACT(EPOCH FROM CAST(" + dia
                + " AS TIMESTAMP))) / 86400 AS INTEGER), 0)";
    }

    /** Mesmo critério de {@code CustomerJpaRepository.SEARCH_TEXT}: nome/email sem acento, contato e CPF. */
    private static String filtrosDeSempre(CustomerFilter f, MapSqlParameterSource params) {
        StringBuilder w = new StringBuilder();
        if (f.search() != null) {
            params.addValue("busca", "%" + f.search().toLowerCase(Locale.ROOT) + "%");
            params.addValue("buscaContato", "%" + f.search() + "%");
            w.append(" AND (unaccent(LOWER(c.nome)) LIKE unaccent(:busca)")
                    .append(" OR unaccent(LOWER(c.email)) LIKE unaccent(:busca)")
                    .append(" OR c.contato LIKE :buscaContato");
            String digitos = CustomerIdentifiers.digitsOrNull(f.search());
            if (digitos != null && digitos.length() >= 3) {
                params.addValue("buscaCpf", "%" + digitos + "%");
                w.append(" OR c.cpf LIKE :buscaCpf");
            }
            w.append(")");
        }
        if (!f.estagios().isEmpty()) {
            em(w, params, "c.estagio", "estagios", f.estagios().stream().map(Enum::name).toList());
        }
        em(w, params, "c.segmento", "segmentos", f.segmentos());
        // Origem é texto livre digitado no cadastro: compara sem caixa.
        em(w, params, "LOWER(c.origem)", "origens",
                f.origens().stream().map(o -> o.toLowerCase(Locale.ROOT)).toList());
        if (!f.tagIds().isEmpty()) {
            params.addValue("tags", f.tagIds());
            w.append(" AND c.id IN (SELECT ct.customer_id FROM customer_tags ct WHERE ct.tag_id IN (:tags))");
        }
        if (!f.atencao().isEmpty()) {
            params.addValue("niveis", f.atencao().stream().map(Enum::name).toList());
            w.append(" AND c.id IN (SELECT a.customer_id FROM cliente_atencao a")
                    .append(" WHERE a.removido_em IS NULL AND a.nivel IN (:niveis))");
        }
        return w.toString();
    }

    private static String filtrosDeCadastro(Cadastro k, LocalDate hoje, MapSqlParameterSource params) {
        StringBuilder w = new StringBuilder();
        if (k.aniversarioMes() != null) {
            params.addValue("aniversarioMes", k.aniversarioMes());
            w.append(" AND c.aniversario_mes = :aniversarioMes");
        }
        if (k.aniversarioDias() != null) {
            params.addValue("aniversarios", aniversarios(hoje, k.aniversarioDias()));
            w.append(" AND c.aniversario_mes * 100 + c.aniversario_dia IN (:aniversarios)");
        }
        desde(w, params, "c.cadastrado_em", "cadastradoDe", k.de());
        ate(w, params, "c.cadastrado_em", "cadastradoAte", k.ate());
        em(w, params, "unaccent(LOWER(TRIM(c.cidade)))", "cidades",
                k.cidades().stream().map(ClienteListaJdbc::semAcento).toList());
        if (!k.semTagIds().isEmpty()) {
            params.addValue("semTags", k.semTagIds());
            w.append(" AND NOT EXISTS (SELECT 1 FROM customer_tags st")
                    .append(" WHERE st.customer_id = c.id AND st.tag_id IN (:semTags))");
        }
        if (k.vip()) {
            w.append(" AND c.id IN ").append(TEM_ETIQUETA_VIP);
        }
        if (k.deOlho()) {
            w.append(" AND c.id IN (SELECT ol.customer_id FROM cliente_atencao ol WHERE ol.removido_em IS NULL)");
        }
        if (k.semTelefone()) {
            w.append(" AND ").append(SEM_TELEFONE);
        }
        if (k.semAniversario()) {
            w.append(" AND ").append(SEM_ANIVERSARIO);
        }
        if (k.semEmail()) {
            w.append(" AND (c.email IS NULL OR c.email = '')");
        }
        if (k.semCpf()) {
            w.append(" AND (c.cpf IS NULL OR c.cpf = '')");
        }
        return w.toString();
    }

    private static String filtrosDeRfm(CriteriosCliente.Rfm k, MapSqlParameterSource params) {
        StringBuilder w = new StringBuilder();
        if (k.nivel() != null) {
            w.append(k.nivel() == NivelCliente.VIP ? " AND c.id IN " : " AND c.id NOT IN ").append(TEM_ETIQUETA_VIP);
        }
        em(w, params, "COALESCE(mt.segmento_rfm, 'SEM_COMPRAS')", "segmentosRfm",
                k.segmentos().stream().map(Enum::name).toList());
        if (k.r() != null) {
            params.addValue("notaR", k.r());
            w.append(" AND mt.nota_r = :notaR");
        }
        if (k.f() != null) {
            params.addValue("notaF", k.f());
            w.append(" AND mt.nota_f = :notaF");
        }
        return w.toString();
    }

    private static String filtrosDeCompra(Compra k, LocalDate hoje, MapSqlParameterSource params) {
        StringBuilder janela = new StringBuilder();
        desde(janela, params, "o.sold_at", "compradoDe", k.nosDias() != null ? hoje.minusDays(k.nosDias()) : k.de());
        ate(janela, params, "o.sold_at", "compradoAte", k.ate());

        StringBuilder w = new StringBuilder();
        if (!k.skus().isEmpty()) {
            params.addValue("skus", k.skus());
            w.append(comprou(" AND (oi.sku IN (:skus) OR oi.sku IN (SELECT v.sku FROM product_variant v"
                    + " JOIN product p ON p.id = v.product_id WHERE p.sku IN (:skus)))", janela));
        }
        if (!k.categorias().isEmpty()) {
            params.addValue("categorias", k.categorias());
            w.append(comprou(skuDoProduto("p.category_id IN (:categorias)"), janela));
        }
        if (!k.marcas().isEmpty()) {
            params.addValue("marcas", k.marcas());
            w.append(comprou(skuDoProduto("p.brand_id IN (:marcas)"), janela));
        }
        if (!k.canais().isEmpty()) {
            params.addValue("canais", k.canais());
            w.append(" AND c.id IN (SELECT o.customer_id FROM sales_order o WHERE o.customer_id IS NOT NULL")
                    .append(" AND o.status IN ").append(PedidoPagoSql.STATUS)
                    .append(" AND o.channel IN (:canais)").append(janela).append(")");
        }
        if (k.salao()) {
            StringBuilder janelaSalao = new StringBuilder();
            desde(janelaSalao, params, "o.sold_at", "salaoDe", k.salaoDe());
            ate(janelaSalao, params, "o.sold_at", "salaoAte", k.salaoAte());
            w.append(comprou(" AND o.channel = 'MESA' AND oi.sku LIKE 'SESS-%'", janelaSalao));
        }
        if (k.essenciaPropria()) {
            w.append(" AND c.id IN (SELECT u.customer_id FROM essence_package_usage u")
                    .append(" WHERE u.customer_id IS NOT NULL AND u.reversed_at IS NULL)");
        }
        return w.toString();
    }

    /** Comprou, num pedido pago e na janela, algum item que casa e não foi todo devolvido. */
    private static String comprou(String item, CharSequence janela) {
        return " AND c.id IN (SELECT o.customer_id FROM order_item oi JOIN sales_order o ON o.id = oi.order_id"
                + " WHERE o.customer_id IS NOT NULL AND o.status IN " + PedidoPagoSql.STATUS + item + janela
                + ITEM_NAO_DEVOLVIDO + ")";
    }

    /** A venda da variação conta no produto pai, que é quem tem categoria e marca. */
    private static String skuDoProduto(String condicao) {
        return " AND oi.sku IN (SELECT p.sku FROM product p WHERE " + condicao
                + " UNION ALL SELECT v.sku FROM product_variant v JOIN product p ON p.id = v.product_id WHERE "
                + condicao + ")";
    }

    /** Filtros sobre os números calculados: entram no {@code WHERE} sobre {@code m}. */
    private static String filtrosCalculados(Consulta consulta, MapSqlParameterSource params) {
        CriteriosCliente c = consulta.filtro().criterios();
        LocalDate hoje = hoje(consulta);
        StringBuilder w = new StringBuilder(" WHERE 1 = 1");
        if (c.recencia().semComprarDias() != null) {
            ate(w, params, "m.ultima", "semComprarAte", hoje.minusDays(c.recencia().semComprarDias()));
        }
        if (c.recencia().comprouNosDias() != null) {
            desde(w, params, "m.ultima", "comprouDesde", hoje.minusDays(c.recencia().comprouNosDias()));
        }
        desde(w, params, "m.ultima", "ultimaDe", c.recencia().ultimaDe());
        ate(w, params, "m.ultima", "ultimaAte", c.recencia().ultimaAte());
        faixa(w, params, "m.pedidos", "pedidos", c.valores().pedidos());
        faixa(w, params, "m.gasto", "gasto", c.valores().gasto());
        faixa(w, params, "m.ticket", "ticket", c.valores().ticket());
        if (c.fiado().aberto()) {
            w.append(" AND m.aberto > 0");
        }
        if (c.fiado().vencido()) {
            w.append(" AND m.vencido > 0");
        }
        if (c.fiado().limiteEstourado()) {
            w.append(" AND m.aberto > 0 AND m.aberto > m.limite_credito");
        }
        faixa(w, params, "m.cashback", "cashback", new Faixa(c.cashback().min(), null));
        if (c.cashback().expiraDias() != null) {
            params.addValue("expiraAte", Date.valueOf(hoje.plusDays(c.cashback().expiraDias())));
            w.append(" AND m.expira_em <= :expiraAte");
        }
        FiltroOportunidade op = consulta.filtro().oportunidade();
        if (op != null) {
            w.append(" AND ").append(OportunidadeSql.condicao(op.tipo(), op.aniversario(), hoje));
        }
        return w.toString();
    }

    /**
     * Nulos no fim nos dois sentidos e o id no desempate, para a paginação ser estável. O {@code switch} é a
     * lista fechada de expressões ({@link CustomerFilter#SORTABLE}).
     */
    private static String ordem(Consulta consulta) {
        CustomerFilter f = consulta.filtro();
        FiltroOportunidade op = f.oportunidade();
        if (op != null && op.ordemDela()) {
            return OportunidadeSql.ordem(op.tipo(), op.aniversario(), hoje(consulta));
        }
        String dir = f.ascending() ? "ASC" : "DESC";
        String expr = switch (f.sort()) {
            case "nome" -> "m.nome";
            case "email" -> "m.email";
            case "cadastradoEm" -> "m.cadastrado_em";
            case "estagio" -> "m.estagio";
            case "ultimaCompraEm" -> "m.ultima";
            case "pedidosCount" -> "m.pedidos";
            case "ltv" -> "m.gasto";
            case "ticketMedio" -> "m.ticket";
            case "openBalance" -> "m.aberto";
            case "overdueBalance" -> "m.vencido";
            case "cashback" -> "m.cashback";
            case "cashbackExpiraEm" -> "m.expira_em";
            case "frequenciaDias" -> "m.frequencia";
            case "cidade" -> "m.cidade";
            case "aniversario" -> "m.aniversario";
            case "proximaCompraEsperada" -> "m.proxima_compra";
            default -> throw new IllegalArgumentException("sort sem coluna: " + f.sort());
        };
        return expr + " " + dir + " NULLS LAST, m.id " + dir;
    }

    // ------------------------------------------------------------------------------------------------

    /**
     * Aniversários de hoje até daqui a {@code dias}, como {@code mês * 100 + dia}; a virada do ano sai de graça.
     * Quem nasceu em 29/02 entra no dia 28 quando o ano não é bissexto.
     */
    static Set<Integer> aniversarios(LocalDate hoje, int dias) {
        Set<Integer> out = new LinkedHashSet<>();
        for (int i = 0; i <= dias; i++) {
            LocalDate d = hoje.plusDays(i);
            out.add(d.getMonthValue() * 100 + d.getDayOfMonth());
            if (d.getMonthValue() == 2 && d.getDayOfMonth() == 28 && !d.isLeapYear()) {
                out.add(229);
            }
        }
        return out;
    }

    /**
     * O dia da loja de uma coluna de instante. O banco guarda a hora no fuso da JVM, então basta somar a
     * diferença entre os dois (o Brasil não tem mais horário de verão).
     */
    private static String diaDaLoja(String coluna, Instant agora) {
        int segundos = ZONA_LOJA.getRules().getOffset(agora).getTotalSeconds()
                - ZoneId.systemDefault().getRules().getOffset(agora).getTotalSeconds();
        int minutos = segundos / 60;
        boolean horaCheia = minutos % 60 == 0;
        String ajuste = minutos == 0 ? "" : (minutos < 0 ? " - " : " + ") + "INTERVAL '"
                + Math.abs(horaCheia ? minutos / 60 : minutos) + (horaCheia ? "' HOUR" : "' MINUTE");
        return "CAST(" + coluna + ajuste + " AS DATE)";
    }

    private static LocalDate hoje(Consulta consulta) {
        return LocalDate.ofInstant(consulta.agora(), ZONA_LOJA);
    }

    private static Timestamp inicio(LocalDate dia) {
        return Timestamp.from(dia.atStartOfDay(ZONA_LOJA).toInstant());
    }

    private static void desde(StringBuilder w, MapSqlParameterSource params, String coluna, String nome,
            LocalDate dia) {
        if (dia != null) {
            params.addValue(nome, inicio(dia));
            w.append(" AND ").append(coluna).append(" >= :").append(nome);
        }
    }

    /** Até o fim do dia, inclusive. */
    private static void ate(StringBuilder w, MapSqlParameterSource params, String coluna, String nome,
            LocalDate dia) {
        if (dia != null) {
            params.addValue(nome, inicio(dia.plusDays(1)));
            w.append(" AND ").append(coluna).append(" < :").append(nome);
        }
    }

    private static void em(StringBuilder w, MapSqlParameterSource params, String expr, String nome,
            Collection<String> valores) {
        if (!valores.isEmpty()) {
            params.addValue(nome, valores);
            w.append(" AND ").append(expr).append(" IN (:").append(nome).append(")");
        }
    }

    private static void faixa(StringBuilder w, MapSqlParameterSource params, String expr, String nome, Faixa f) {
        if (f.min() != null) {
            params.addValue(nome + "Min", f.min());
            w.append(" AND ").append(expr).append(" >= :").append(nome).append("Min");
        }
        if (f.max() != null) {
            params.addValue(nome + "Max", f.max());
            w.append(" AND ").append(expr).append(" <= :").append(nome).append("Max");
        }
    }

    private static String semAcento(String texto) {
        return com.cernecommerce.infra.persistence.H2Unaccent.unaccent(texto.trim().toLowerCase(Locale.ROOT));
    }

    private static ClienteMetricas linha(ResultSet rs, boolean oportunidade) throws SQLException {
        Timestamp ultima = rs.getTimestamp("ultima");
        BigDecimal frequencia = rs.getBigDecimal("frequencia");
        Date expiraEm = rs.getDate("expira_em");
        return new ClienteMetricas(rs.getLong("id"), dinheiro(rs, "gasto"), rs.getLong("pedidos"),
                dinheiro(rs, "ticket"), ultima == null ? null : ultima.toInstant(),
                frequencia == null ? null : frequencia.intValue(), rs.getString("canal"), dinheiro(rs, "cashback"),
                expiraEm == null ? null : expiraEm.toLocalDate(), dinheiro(rs, "expira_valor"),
                dinheiro(rs, "aberto"), dinheiro(rs, "vencido"), dinheiro(rs, "limite_credito"),
                new ClienteRfm(inteiro(rs, "nota_r"), inteiro(rs, "nota_f"), inteiro(rs, "nota_m"),
                        SegmentoRfm.valueOf(rs.getString("segmento_rfm")), dia(rs, "segmento_desde")),
                inteiro(rs, "intervalo"), dia(rs, "proxima_compra"), !oportunidade ? null
                        : new DadosOportunidade(inteiro(rs, "dias_sem"), inteiro(rs, "dias_atraso"),
                                dinheiro(rs, "gasto_medio"), dinheiro(rs, "gasto_90d"), rs.getInt("pedidos_90d"),
                                dinheiro(rs, "falta_topo"), null, null, dia(rs, "vencido_desde")));
    }

    private static Integer inteiro(ResultSet rs, String coluna) throws SQLException {
        int v = rs.getInt(coluna);
        return rs.wasNull() ? null : v;
    }

    private static LocalDate dia(ResultSet rs, String coluna) throws SQLException {
        Date v = rs.getDate(coluna);
        return v == null ? null : v.toLocalDate();
    }

    private static BigDecimal dinheiro(ResultSet rs, String coluna) throws SQLException {
        BigDecimal v = rs.getBigDecimal(coluna);
        return v == null ? null : v.setScale(2, java.math.RoundingMode.HALF_UP);
    }
}
