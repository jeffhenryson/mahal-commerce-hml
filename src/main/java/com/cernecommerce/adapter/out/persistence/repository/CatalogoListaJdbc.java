package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.SortDirection;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta.Canal;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta.EstoqueSituacao;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta.Faixa;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta.Situacao;
import com.cernecommerce.core.domain.model.estoque.CatalogoMetricas;
import com.cernecommerce.core.domain.model.estoque.ProductFilter;
import com.cernecommerce.core.ports.out.estoque.CatalogoListaQuery;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * {@link CatalogoListaQuery} em SQL puro (PROMPT_BACKEND_CATALOGO_LISTA): filtra, ordena e pagina o
 * catálogo no banco, com saldo e vendas agregados por produto numa passada só (um {@code GROUP BY} sobre
 * os itens de pedido, não uma consulta por produto).
 *
 * <p>O SQL é montado de fragmentos fixos: nada que vem do request vira texto de SQL, só parâmetro
 * nomeado. Fragmento de filtro só entra quando o filtro veio, o que também evita parâmetro nulo sem
 * tipo no Postgres. Só SQL que roda no Postgres e no H2 do perfil {@code dev}.</p>
 *
 * <p>Regras espelhadas do Java, que mudam junto:</p>
 * <ul>
 *   <li>preço efetivo e margem: {@code Pricing.effectivePrice()}/{@code marginPercent()};</li>
 *   <li>kit de receita: {@code EstoqueService.computeKitAvailability} (disponível ÷ quantidade, componente
 *       arquivado vale zero, receita vazia vale zero);</li>
 *   <li>nível crítico: {@code ReorderPoint.effectiveCriticalQuantity}, como em
 *       {@code ReorderPointJpaRepository.countAlertsRaw};</li>
 *   <li>venda: os status de receita dos indicadores; variação
 *       conta no pai, kit conta como o kit.</li>
 * </ul>
 */
@Repository
@Transactional(readOnly = true)
public class CatalogoListaJdbc implements CatalogoListaQuery {

    /** Mesmo filtro de {@code OrderJpaRepository.findRevenueTotals} e dos indicadores. */
    private static final String STATUS_RECEITA = "('PAGO','SEPARADO','ENVIADO','ENTREGUE','CONCLUIDO','RESERVADO')";

    private static final String CRITICO_EFETIVO = "COALESCE(rp.critical_quantity,"
            + " CASE WHEN rp.min_quantity = FLOOR(rp.min_quantity) THEN FLOOR(rp.min_quantity / 2)"
            + " ELSE rp.min_quantity / 2 END)";

    private final NamedParameterJdbcTemplate jdbc;

    public CatalogoListaJdbc(JdbcTemplate jdbc) {
        this.jdbc = new NamedParameterJdbcTemplate(jdbc);
    }

    @Override
    public PageResult<CatalogoMetricas> listar(Pedido pedido) {
        MapSqlParameterSource params = new MapSqlParameterSource();
        String ctes = ctes(pedido, params);
        String where = filtrosCalculados(pedido, params);

        int offset = pedido.page() * pedido.size();
        params.addValue("limite", pedido.size());
        params.addValue("deslocamento", offset);
        String sql = ctes
                + " SELECT c.*, COUNT(*) OVER () AS total FROM calc c"
                + where
                + " ORDER BY " + ordem(pedido)
                + " LIMIT :limite OFFSET :deslocamento";

        long[] total = {-1};
        List<CatalogoMetricas> linhas = jdbc.query(sql, params, (rs, i) -> {
            total[0] = rs.getLong("total");
            return linha(rs);
        });
        long totalElements = total[0] >= 0 ? total[0]
                : offset == 0 ? 0 : contar(ctes + " SELECT COUNT(*) FROM calc c" + where, params);
        int totalPages = (int) ((totalElements + pedido.size() - 1) / pedido.size());
        return new PageResult<>(linhas, pedido.page(), pedido.size(), totalElements, totalPages);
    }

    private long contar(String sql, MapSqlParameterSource params) {
        Long n = jdbc.queryForObject(sql, params, Long.class);
        return n == null ? 0 : n;
    }

    // ------------------------------------------------------------------------------------------------
    // CTEs
    // ------------------------------------------------------------------------------------------------

    private static String ctes(Pedido pedido, MapSqlParameterSource params) {
        String filtroArmazem = "";
        String filtroArmazemRp = "";
        if (pedido.warehouseId() != null) {
            params.addValue("armazem", pedido.warehouseId());
            filtroArmazem = " WHERE sb.warehouse_id = :armazem";
            filtroArmazemRp = " AND rp.warehouse_id = :armazem";
        }
        boolean janela = pedido.temJanela();
        if (janela) {
            params.addValue("vendasDe", ts(pedido.vendasDe()));
            params.addValue("vendasAte", ts(pedido.vendasAte()));
            params.addValue("anteriorDe", ts(pedido.anteriorDe()));
        }
        CatalogoConsulta c = pedido.consulta();

        StringBuilder sql = new StringBuilder("WITH ");
        // SKU → produto: o próprio SKU do pai e os das variações.
        sql.append("skus AS (")
                .append(" SELECT p.id AS product_id, p.sku FROM product p")
                .append(" UNION ALL SELECT v.product_id, v.sku FROM product_variant v),");
        // Saldo por SKU no armazém (ou em todos). disp = físico − reservado, base do kit de receita.
        sql.append(" saldo_sku AS (")
                .append(" SELECT sb.sku, SUM(sb.quantity) AS qtd, SUM(sb.quantity - sb.reserved_quantity) AS disp")
                .append(" FROM stock_balance sb").append(filtroArmazem).append(" GROUP BY sb.sku),");
        // Variações por produto: soma dos saldos e contagens para semEan/comVariacoes.
        sql.append(" variacoes AS (")
                .append(" SELECT v.product_id, COUNT(*) AS total,")
                .append(" SUM(CASE WHEN v.active THEN 1 ELSE 0 END) AS ativas,")
                .append(" SUM(CASE WHEN v.active AND (v.barcode IS NULL OR v.barcode = '') THEN 1 ELSE 0 END)")
                .append(" AS ativas_sem_ean,")
                .append(" SUM(COALESCE(s.qtd, 0)) AS qtd")
                .append(" FROM product_variant v LEFT JOIN saldo_sku s ON s.sku = v.sku")
                .append(" GROUP BY v.product_id),");
        // Kit de receita: quantos kits os componentes montam.
        sql.append(" kit AS (")
                .append(" SELECT p.id AS product_id,")
                .append(" MIN(FLOOR(CASE WHEN cp.status = 'ARQUIVADO' OR cvp.status = 'ARQUIVADO' THEN 0")
                .append(" ELSE COALESCE(s.disp, 0) END / kc.quantity)) AS qtd")
                .append(" FROM product p")
                .append(" JOIN product_kit_component kc ON kc.kit_sku = p.sku")
                .append(" LEFT JOIN saldo_sku s ON s.sku = kc.component_sku")
                .append(" LEFT JOIN product cp ON cp.sku = kc.component_sku")
                .append(" LEFT JOIN product_variant cv ON cv.sku = kc.component_sku")
                .append(" LEFT JOIN product cvp ON cvp.id = cv.product_id")
                .append(" WHERE p.type = 'KIT' AND p.kit_mode = 'LOJA'")
                .append(" GROUP BY p.id),");
        // Vendas por produto: última de sempre e, com janela, a janela e a anterior numa passada só.
        sql.append(" vendas AS (")
                .append(" SELECT s.product_id, MAX(o.sold_at) AS ultima");
        if (janela) {
            sql.append(", SUM(CASE WHEN o.sold_at >= :vendasDe AND o.sold_at < :vendasAte")
                    .append(" THEN oi.quantity ELSE 0 END) AS vendidos")
                    .append(", SUM(CASE WHEN o.sold_at >= :anteriorDe AND o.sold_at < :vendasDe")
                    .append(" THEN oi.quantity ELSE 0 END) AS anterior")
                    .append(", SUM(CASE WHEN o.sold_at >= :vendasDe AND o.sold_at < :vendasAte")
                    .append(" THEN oi.quantity * oi.unit_price - oi.discount_amount ELSE 0 END) AS fat");
        }
        sql.append(" FROM order_item oi")
                .append(" JOIN sales_order o ON o.id = oi.order_id")
                .append(" JOIN skus s ON s.sku = oi.sku")
                .append(" WHERE o.status IN ").append(STATUS_RECEITA)
                .append(" GROUP BY s.product_id),");
        // Produtos com algum SKU no nível crítico do ponto de reposição.
        if (c.estoqueSituacao().contains(EstoqueSituacao.CRITICO)) {
            sql.append(" critico AS (")
                    .append(" SELECT DISTINCT s.product_id FROM stock_reorder_point rp")
                    .append(" JOIN skus s ON s.sku = rp.sku")
                    .append(" LEFT JOIN stock_balance sb ON sb.sku = rp.sku AND sb.warehouse_id = rp.warehouse_id")
                    .append(" WHERE rp.min_quantity > 0")
                    .append(" AND COALESCE(sb.quantity, 0) <= ").append(CRITICO_EFETIVO)
                    .append(filtroArmazemRp).append("),");
        }
        // Fornecedor da última compra (recebimento de mercadoria, que a NF-e de entrada também gera).
        if (c.fornecedorId() != null) {
            sql.append(" ultima_compra AS (")
                    .append(" SELECT x.product_id, x.supplier_id FROM (")
                    .append(" SELECT s.product_id, gr.supplier_id, ROW_NUMBER() OVER (")
                    .append(" PARTITION BY s.product_id ORDER BY gr.received_at DESC, gr.id DESC) AS rn")
                    .append(" FROM goods_receipt_item gri")
                    .append(" JOIN goods_receipt gr ON gr.id = gri.goods_receipt_id")
                    .append(" JOIN skus s ON s.sku = gri.sku) x WHERE x.rn = 1),");
        }

        // Uma linha por produto, já com os filtros que só dependem do cadastro.
        sql.append(" linha AS (")
                .append(" SELECT p.id, p.name, p.created_at, p.updated_at, p.test_product, p.active, p.status,")
                .append(" p.cost_price AS custo,")
                .append(" COALESCE(p.sale_price, ROUND(p.cost_price * (1 + p.markup_percent / 100), 2)) AS preco,")
                .append(" CASE WHEN p.type = 'KIT' AND p.kit_mode = 'LOJA' THEN COALESCE(k.qtd, 0)")
                .append(" WHEN vr.total > 0 THEN vr.qtd")
                .append(" ELSE COALESCE(sp.qtd, 0) END AS estoque,")
                .append(janela ? " COALESCE(ve.vendidos, 0) AS vendidos," : " CAST(NULL AS NUMERIC) AS vendidos,")
                .append(janela ? " COALESCE(ve.anterior, 0) AS anterior," : " CAST(NULL AS NUMERIC) AS anterior,")
                .append(janela ? " COALESCE(ve.fat, 0) AS fat," : " CAST(NULL AS NUMERIC) AS fat,")
                .append(" ve.ultima")
                .append(" FROM product p")
                .append(" LEFT JOIN saldo_sku sp ON sp.sku = p.sku")
                .append(" LEFT JOIN variacoes vr ON vr.product_id = p.id")
                .append(" LEFT JOIN kit k ON k.product_id = p.id")
                .append(" LEFT JOIN vendas ve ON ve.product_id = p.id")
                .append(" WHERE 1 = 1")
                .append(filtrosDeCadastro(pedido, params))
                .append("),");

        // Campos derivados, para filtro e ordem usarem a mesma expressão que vai na resposta.
        sql.append(" calc AS (")
                .append(" SELECT l.*,")
                .append(" CASE WHEN l.custo IS NULL OR l.preco IS NULL OR l.preco = 0 THEN NULL")
                .append(" ELSE ROUND((l.preco - l.custo) * 100 / l.preco, 2) END AS margem,")
                .append(" CASE WHEN l.custo IS NULL OR l.preco IS NULL THEN NULL ELSE l.preco - l.custo END AS lucro,")
                .append(" CASE WHEN l.custo IS NULL THEN 0")
                .append(" ELSE ROUND(GREATEST(l.estoque, 0) * l.custo, 2) END AS valor,");
        if (janela) {
            params.addValue("dias", pedido.diasJanela());
            sql.append(" CASE WHEN l.estoque <= 0 THEN 0")
                    .append(" WHEN l.vendidos <= 0 THEN NULL")
                    .append(" ELSE ROUND(l.estoque * :dias / l.vendidos, 1) END AS cobertura");
        } else {
            sql.append(" CAST(NULL AS NUMERIC) AS cobertura");
        }
        sql.append(" FROM linha l)");
        return sql.toString();
    }

    /** Filtros que só olham o cadastro do produto: entram no {@code WHERE} de {@code linha}. */
    private static String filtrosDeCadastro(Pedido pedido, MapSqlParameterSource params) {
        CatalogoConsulta c = pedido.consulta();
        ProductFilter b = c.base();
        StringBuilder w = new StringBuilder();

        if (b.search() != null) {
            params.addValue("busca", "%" + b.search() + "%");
            w.append(" AND (unaccent(LOWER(p.name)) LIKE unaccent(:busca)")
                    .append(" OR unaccent(LOWER(p.sku)) LIKE unaccent(:busca)")
                    .append(" OR unaccent(LOWER(p.category)) LIKE unaccent(:busca)")
                    .append(" OR unaccent(LOWER(p.brand)) LIKE unaccent(:busca))");
        }
        if (!c.categorias().isEmpty()) {
            params.addValue("categorias", c.categorias());
            w.append(" AND LOWER(p.category) IN (:categorias)");
        }
        if (!c.marcas().isEmpty()) {
            params.addValue("marcas", c.marcas());
            w.append(" AND LOWER(p.brand) IN (:marcas)");
        }
        igual(w, params, "p.active", "ativo", b.active());
        igual(w, params, "p.type", "tipo", b.type() == null ? null : b.type().name());
        igual(w, params, "p.kit_component_eligible", "elegivelKit", b.kitComponentEligible());
        igual(w, params, "p.status", "statusProduto", b.status() == null ? null : b.status().name());
        igual(w, params, "p.session_product", "sessao", b.sessionProduct());
        igual(w, params, "p.visible_in_marketplace", "noMarketplace", b.visibleInMarketplace());

        // Arquivados: archived=true traz só eles; situacao com EXCLUIDO os inclui; senão ficam fora.
        if (Boolean.TRUE.equals(b.archived())) {
            w.append(" AND p.status = 'ARQUIVADO'");
        } else if (!c.situacao().contains(Situacao.EXCLUIDO)) {
            w.append(" AND p.status <> 'ARQUIVADO'");
        }

        if (c.semFoto()) {
            w.append(" AND (p.image_url IS NULL OR p.image_url = '')")
                    .append(" AND NOT EXISTS (SELECT 1 FROM product_image pi WHERE pi.product_id = p.id)");
        }
        if (c.semCusto()) {
            w.append(" AND (p.cost_price IS NULL OR p.cost_price = 0)");
        }
        if (c.semEan()) {
            w.append(" AND (CASE WHEN vr.total > 0 THEN (CASE WHEN vr.ativas_sem_ean > 0 THEN 1 ELSE 0 END)")
                    .append(" WHEN p.barcode IS NULL OR p.barcode = '' THEN 1 ELSE 0 END) = 1");
        }
        if (c.semCategoria()) {
            w.append(" AND p.category_id IS NULL");
        }
        if (c.semMarca()) {
            w.append(" AND p.brand_id IS NULL");
        }
        if (c.promocao()) {
            w.append(" AND p.on_sale = TRUE");
        }
        if (c.superPromo()) {
            w.append(" AND p.super_promo = TRUE");
        }
        if (!c.canal().isEmpty()) {
            List<String> ou = new ArrayList<>();
            for (Canal canal : c.canal()) {
                ou.add(switch (canal) {
                    case PDV -> "p.visible_in_pos = TRUE";
                    case MARKETPLACE -> "p.visible_in_marketplace = TRUE";
                    case SALAO -> "p.available_for_table = TRUE";
                    case FORA_MARKETPLACE -> "p.visible_in_marketplace = FALSE";
                });
            }
            w.append(" AND (").append(String.join(" OR ", ou)).append(")");
        }
        if (c.comVariacoes()) {
            w.append(" AND vr.ativas > 0");
        }
        if (c.essencia()) {
            w.append(" AND (p.session_product = TRUE OR EXISTS (SELECT 1 FROM product_category pc")
                    .append(" WHERE pc.id = p.category_id AND pc.essencia = TRUE))");
        }
        if (c.itemSalao()) {
            w.append(" AND p.type = 'USO_SALAO'");
        }
        if (c.produtoTeste()) {
            w.append(" AND p.test_product = TRUE");
        }
        faixa(w, params, "COALESCE(p.sale_price, ROUND(p.cost_price * (1 + p.markup_percent / 100), 2))",
                "preco", c.preco());
        faixa(w, params, "p.cost_price", "custo", c.custo());
        if (c.fornecedorId() != null) {
            params.addValue("fornecedor", c.fornecedorId());
            w.append(" AND EXISTS (SELECT 1 FROM ultima_compra uc")
                    .append(" WHERE uc.product_id = p.id AND uc.supplier_id = :fornecedor)");
        }
        if (pedido.cadastradoDe() != null) {
            params.addValue("cadastradoDe", ts(pedido.cadastradoDe()));
            w.append(" AND p.created_at >= :cadastradoDe");
        }
        if (pedido.cadastradoAte() != null) {
            params.addValue("cadastradoAte", ts(pedido.cadastradoAte()));
            w.append(" AND p.created_at < :cadastradoAte");
        }
        if (c.atributo() != null) {
            params.addValue("atributoNome", c.atributo().nome().toLowerCase());
            params.addValue("atributoValor", c.atributo().valor().toLowerCase());
            w.append(" AND EXISTS (SELECT 1 FROM product_variant av")
                    .append(" JOIN product_attribute pa ON pa.variant_id = av.id")
                    .append(" WHERE av.product_id = p.id AND av.active = TRUE")
                    .append(" AND unaccent(LOWER(pa.attr_type)) = unaccent(:atributoNome)")
                    .append(" AND unaccent(LOWER(pa.attr_value)) = unaccent(:atributoValor))");
        }
        return w.toString();
    }

    /** Filtros sobre saldo, vendas e campos derivados: entram no {@code WHERE} sobre {@code calc}. */
    private static String filtrosCalculados(Pedido pedido, MapSqlParameterSource params) {
        CatalogoConsulta c = pedido.consulta();
        StringBuilder w = new StringBuilder(" WHERE 1 = 1");

        if (!c.situacao().isEmpty()) {
            List<String> ou = new ArrayList<>();
            for (Situacao s : c.situacao()) {
                ou.add(switch (s) {
                    case ATIVO -> "(c.active = TRUE AND c.status <> 'ARQUIVADO' AND c.estoque > 0)";
                    case SEM_ESTOQUE -> "(c.active = TRUE AND c.status <> 'ARQUIVADO' AND c.estoque <= 0)";
                    case INATIVO -> "(c.active = FALSE AND c.status <> 'ARQUIVADO')";
                    case EXCLUIDO -> "c.status = 'ARQUIVADO'";
                });
            }
            w.append(" AND (").append(String.join(" OR ", ou)).append(")");
        }
        if (!c.estoqueSituacao().isEmpty()) {
            List<String> ou = new ArrayList<>();
            for (EstoqueSituacao s : c.estoqueSituacao()) {
                ou.add(switch (s) {
                    case CRITICO -> "c.id IN (SELECT cr.product_id FROM critico cr)";
                    case ZERADO -> "c.estoque = 0";
                    case NEGATIVO -> "c.estoque < 0";
                    case EXCESSO -> "c.cobertura > " + EstoqueSituacao.COBERTURA_EXCESSO_DIAS;
                });
            }
            w.append(" AND (").append(String.join(" OR ", ou)).append(")");
        }
        if (c.semVendaDias() != null) {
            params.addValue("semVendaCorte", ts(pedido.agora().minus(Duration.ofDays(c.semVendaDias()))));
            w.append(" AND c.created_at < :semVendaCorte")
                    .append(" AND (c.ultima IS NULL OR c.ultima < :semVendaCorte)");
        }
        if (c.nuncaVendido()) {
            w.append(" AND c.ultima IS NULL");
        }
        if (c.emAlta()) {
            w.append(" AND c.vendidos >= 3 AND c.vendidos >= 1.5 * c.anterior");
        }
        if (c.margemBaixa()) {
            params.addValue("limiteMargemBaixa", pedido.limiteMargemBaixa());
            w.append(" AND c.margem < :limiteMargemBaixa");
        }
        if (c.margemNegativa()) {
            w.append(" AND c.custo IS NOT NULL AND c.preco < c.custo");
        }
        faixa(w, params, "c.margem", "margem", c.margem());
        faixa(w, params, "c.estoque", "estoque", c.estoque());
        faixa(w, params, "c.cobertura", "cobertura", c.cobertura());
        faixa(w, params, "c.vendidos", "vendidos", c.vendidos());
        if (pedido.ultimaVendaDe() != null) {
            params.addValue("ultimaVendaDe", ts(pedido.ultimaVendaDe()));
            w.append(" AND c.ultima >= :ultimaVendaDe");
        }
        if (pedido.ultimaVendaAte() != null) {
            params.addValue("ultimaVendaAte", ts(pedido.ultimaVendaAte()));
            w.append(" AND c.ultima < :ultimaVendaAte");
        }
        return w.toString();
    }

    /**
     * Ordem da lista: nulos no fim nos dois sentidos e desempate por nome e id, para a paginação ser
     * estável. O {@code switch} é a lista fechada de expressões; a direção vem de um enum.
     */
    private static String ordem(Pedido pedido) {
        String dir = pedido.direction() == SortDirection.DESC ? "DESC" : "ASC";
        String expr = switch (pedido.sort()) {
            case ID -> "c.id";
            case NAME -> "c.name";
            case SALE_PRICE -> "c.preco";
            case PRECO_CUSTO -> "c.custo";
            case MARGEM_PERCENT -> "c.margem";
            case LUCRO_UNIDADE -> "c.lucro";
            case ESTOQUE -> "c.estoque";
            case VALOR_ESTOQUE -> "c.valor";
            case COBERTURA_DIAS -> "c.cobertura";
            case VENDIDOS_PERIODO -> "c.vendidos";
            case FATURAMENTO_PERIODO -> "c.fat";
            case ULTIMA_VENDA -> "c.ultima";
            case CREATED_AT -> "c.created_at";
            case UPDATED_AT -> "c.updated_at";
        };
        return expr + " " + dir + " NULLS LAST, c.name ASC, c.id ASC";
    }

    // ------------------------------------------------------------------------------------------------

    private static void igual(StringBuilder w, MapSqlParameterSource params, String coluna, String nome,
            Object valor) {
        if (valor != null) {
            params.addValue(nome, valor);
            w.append(" AND ").append(coluna).append(" = :").append(nome);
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

    private static CatalogoMetricas linha(ResultSet rs) throws SQLException {
        return new CatalogoMetricas(
                rs.getLong("id"),
                rs.getBigDecimal("estoque"),
                rs.getBigDecimal("vendidos"),
                rs.getBigDecimal("anterior"),
                rs.getBigDecimal("fat"),
                instante(rs.getTimestamp("ultima")),
                rs.getBigDecimal("cobertura"),
                rs.getBigDecimal("lucro"),
                rs.getBigDecimal("valor"),
                instante(rs.getTimestamp("created_at")),
                instante(rs.getTimestamp("updated_at")),
                rs.getBoolean("test_product"));
    }

    private static Instant instante(Timestamp t) {
        return t == null ? null : t.toInstant();
    }

    private static Timestamp ts(Instant i) {
        return Timestamp.from(i);
    }
}
