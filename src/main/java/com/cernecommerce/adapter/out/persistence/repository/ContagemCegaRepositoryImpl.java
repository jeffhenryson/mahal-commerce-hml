package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.estoque.StockCountStatus;
import com.cernecommerce.core.domain.model.estoque.contagem.AtribuicaoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.CigarroDoItem;
import com.cernecommerce.core.domain.model.estoque.contagem.DecisaoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.DecisaoDoItem;
import com.cernecommerce.core.domain.model.estoque.contagem.MotivoDiferenca;
import com.cernecommerce.core.domain.model.estoque.contagem.NivelCigarro;
import com.cernecommerce.core.domain.model.estoque.contagem.ContagemCega;
import com.cernecommerce.core.domain.model.estoque.contagem.EscopoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.ItemContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.TipoItemContagem;
import com.cernecommerce.core.ports.out.estoque.ContagemCegaRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.text.Normalizer;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Contagem cega em JDBC (V225–V227). As colunas novas são só leitura nas entities, para o save do balanço antigo
 * (JPA, que reconstrói a entity do record) nunca apagá-las. Todo SQL é de texto fixo; o que vem do pedido entra só
 * como parâmetro.
 */
@Repository
@Transactional
public class ContagemCegaRepositoryImpl implements ContagemCegaRepository {

    static final ObjectMapper JSON = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    private static final String FILTRO_PRODUTO = " p.active = TRUE AND p.status = 'ATIVO' AND p.type <> 'KIT'"
            + " AND p.lot_tracked = FALSE";

    private final NamedParameterJdbcTemplate named;

    public ContagemCegaRepositoryImpl(JdbcTemplate jdbc) {
        this.named = new NamedParameterJdbcTemplate(jdbc);
    }

    // ── Escopo e abertura ─────────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<SkuContavel> contaveis(Long warehouseId, EscopoContagem escopo) {
        MapSqlParameterSource p = new MapSqlParameterSource("wh", warehouseId);
        StringBuilder filtro = new StringBuilder(FILTRO_PRODUTO);
        if (!escopo.categories().isEmpty()) {
            filtro.append(" AND p.category_id IN (:cats)");
            p.addValue("cats", escopo.categories());
        }
        if (!escopo.brands().isEmpty()) {
            filtro.append(" AND p.brand_id IN (:brands)");
            p.addValue("brands", escopo.brands());
        }
        // Custo efetivo (EST-F007), na ordem do resto do sistema: médio do depósito, da variação, do produto pai. Sem
        // nenhum, fica nulo na foto, e não zero: é o que GET /estoque/losses conta em productsWithoutCost.
        String sql = "SELECT x.sku, x.caixas, x.category_id, x.brand_id, x.nome, pc.name AS categoria,"
                + " pb.name AS marca, sb.quantity, COALESCE(sb.average_cost, x.custo) AS custo, x.preco"
                + " FROM ("
                // Base sem variações, ou base vendável (EST-F036); base só-estrutura fica fora.
                + "  SELECT p.sku AS sku, p.box_controlled AS caixas, p.category_id AS category_id,"
                + "   p.brand_id AS brand_id, p.name AS nome, p.sale_price AS preco, p.cost_price AS custo"
                + "  FROM product p WHERE" + filtro
                + "   AND (p.parent_sellable = TRUE OR NOT EXISTS"
                + "    (SELECT 1 FROM product_variant v0 WHERE v0.product_id = p.id))"
                + "  UNION ALL"
                + "  SELECT v.sku, v.box_controlled, p.category_id, p.brand_id, p.name,"
                + "   COALESCE(v.sale_price, p.sale_price), COALESCE(v.cost_price, p.cost_price)"
                + "  FROM product_variant v JOIN product p ON p.id = v.product_id"
                + "  WHERE v.active = TRUE AND" + filtro
                + " ) x"
                + " LEFT JOIN product_category pc ON pc.id = x.category_id"
                + " LEFT JOIN product_brand pb ON pb.id = x.brand_id"
                + " LEFT JOIN stock_balance sb ON sb.sku = x.sku AND sb.warehouse_id = :wh";
        return named.query(sql, p, (rs, i) -> new SkuContavel(rs.getString("sku"), rs.getBoolean("caixas"),
                longOrNull(rs, "category_id"), longOrNull(rs, "brand_id"),
                chave(rs.getString("categoria"), rs.getString("marca"), rs.getString("nome"), rs.getString("sku")),
                rs.getBigDecimal("quantity"), rs.getBigDecimal("custo"), rs.getBigDecimal("preco")));
    }

    /** categoria → marca → nome → SKU, sem acento e sem caixa; sem categoria/marca vai para o fim. */
    static String chave(String categoria, String marca, String nome, String sku) {
        String k = norm(categoria) + "|" + norm(marca) + "|" + norm(nome) + "|" + sku;
        return k.length() > 400 ? k.substring(0, 400) : k;
    }

    private static String norm(String s) {
        if (s == null || s.isBlank()) {
            return "~~";
        }
        return Normalizer.normalize(s.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> comDiferencaNaUltima(Long warehouseId) {
        return new HashSet<>(named.queryForList("SELECT i.sku FROM stock_count_item i"
                + " WHERE i.stock_count_id = (SELECT MAX(c.id) FROM stock_count c WHERE c.warehouse_id = :wh"
                + "  AND c.status IN ('APROVADA', 'PARCIAL', 'FECHADA'))"
                + " AND i.difference IS NOT NULL AND i.difference <> 0",
                new MapSqlParameterSource("wh", warehouseId), String.class));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Sobreposicao> sobreposicao(Long warehouseId, Collection<String> skus) {
        if (skus.isEmpty()) {
            return Optional.empty();
        }
        // Balanço antigo aberto (blind = FALSE) não tem itens de antemão: cobre o depósito inteiro. Na cega, a foto
        // tem uma linha por SKU (também por nível de cigarro, que divide um item só).
        List<Sobreposicao> r = named.query("SELECT c.id, c.display_number FROM stock_count c"
                + " WHERE c.warehouse_id = :wh AND c.status IN ('ABERTA', 'EM_REVISAO')"
                + " AND (c.blind = FALSE OR EXISTS (SELECT 1 FROM stock_count_snapshot f"
                + "  WHERE f.count_id = c.id AND f.sku IN (:skus)))"
                + " ORDER BY c.id LIMIT 1",
                new MapSqlParameterSource("wh", warehouseId).addValue("skus", skus),
                (rs, i) -> new Sobreposicao(rs.getLong("id"), intOrNull(rs, "display_number")));
        return r.stream().findFirst();
    }

    @Override
    public void marcarCega(Long countId, EscopoContagem escopo, boolean split, Instant snapshotAt) {
        named.update("UPDATE stock_count SET blind = TRUE, scope = :scope, split = :split, snapshot_at = :at"
                        + " WHERE id = :id",
                new MapSqlParameterSource("id", countId).addValue("scope", json(escopo), Types.VARCHAR)
                        .addValue("split", split).addValue("at", Timestamp.from(snapshotAt), Types.TIMESTAMP));
    }

    @Override
    public void gravarFoto(Long countId, List<LinhaFoto> linhas) {
        MapSqlParameterSource[] lote = linhas.stream().map(l -> new MapSqlParameterSource("c", countId)
                .addValue("sku", l.sku())
                .addValue("q", l.quantity(), Types.NUMERIC)
                .addValue("cb", l.closedBoxes(), Types.INTEGER)
                .addValue("cu", l.closedUnits(), Types.INTEGER)
                .addValue("ou", l.openUnits(), Types.INTEGER)
                .addValue("lu", l.looseUnits(), Types.NUMERIC)
                .addValue("cost", l.unitCost(), Types.NUMERIC)
                .addValue("price", l.salePrice(), Types.NUMERIC)
                .addValue("cat", l.categoryId(), Types.BIGINT)
                .addValue("brand", l.brandId(), Types.BIGINT)
                .addValue("sk", l.sortKey(), Types.VARCHAR)).toArray(MapSqlParameterSource[]::new);
        named.batchUpdate("INSERT INTO stock_count_snapshot (count_id, sku, quantity, closed_boxes, closed_units,"
                + " open_units, loose_units, unit_cost, sale_price, category_id, brand_id, sort_key)"
                + " VALUES (:c, :sku, :q, :cb, :cu, :ou, :lu, :cost, :price, :cat, :brand, :sk)", lote);
    }

    @Override
    public void criarItens(Long countId, List<ItemContagem> itens) {
        MapSqlParameterSource[] lote = itens.stream().map(i -> new MapSqlParameterSource("c", countId)
                .addValue("sku", i.sku())
                .addValue("kind", i.kind().name())
                .addValue("cat", i.categoryId(), Types.BIGINT)
                .addValue("sk", i.sortKey(), Types.VARCHAR)
                .addValue("lv", i.cigarro() == null ? null
                        : json(new Niveis(i.cigarro().skus(), i.cigarro().fatores())), Types.VARCHAR))
                .toArray(MapSqlParameterSource[]::new);
        named.batchUpdate("INSERT INTO stock_count_item (stock_count_id, sku, kind, category_id, sort_key,"
                + " packaging_levels, recounted, skipped, not_found)"
                + " VALUES (:c, :sku, :kind, :cat, :sk, :lv, FALSE, FALSE, FALSE)", lote);
    }

    // ── Cabeçalho ─────────────────────────────────────────────────────────────────────────────

    private static final String CABECALHO = "SELECT id, display_number, warehouse_id, status, blind, username,"
            + " created_at, snapshot_at, scope, split, assignments, paused_at, submitted_at, approved_by,"
            + " approved_at FROM stock_count";

    @Override
    @Transactional(readOnly = true)
    public Optional<ContagemCega> buscar(Long id) {
        return named.query(CABECALHO + " WHERE id = :id", new MapSqlParameterSource("id", id), this::cabecalho)
                .stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, ContagemCega> buscar(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, ContagemCega> out = new LinkedHashMap<>();
        named.query(CABECALHO + " WHERE id IN (:ids)", new MapSqlParameterSource("ids", ids), this::cabecalho)
                .forEach(c -> out.put(c.id(), c));
        return out;
    }

    private ContagemCega cabecalho(ResultSet rs, int n) throws SQLException {
        String status = rs.getString("status");
        return new ContagemCega(rs.getLong("id"), intOrNull(rs, "display_number"), rs.getLong("warehouse_id"),
                "FECHADA".equals(status) ? StockCountStatus.APROVADA : StockCountStatus.valueOf(status),
                rs.getBoolean("blind"), rs.getString("username"), instant(rs, "created_at"),
                instant(rs, "snapshot_at"), escopo(rs.getString("scope")), rs.getBoolean("split"),
                atribuicoes(rs.getString("assignments")), instant(rs, "paused_at"), instant(rs, "submitted_at"),
                rs.getString("approved_by"), instant(rs, "approved_at"));
    }

    @Override
    public void salvar(ContagemCega c, Instant agora) {
        boolean encerra = c.status() == StockCountStatus.CANCELADA || c.status() == StockCountStatus.APROVADA
                || c.status() == StockCountStatus.PARCIAL;
        named.update("UPDATE stock_count SET status = :status, paused_at = :paused, submitted_at = :submitted,"
                        + " assignments = :assignments, approved_by = :approvedBy, approved_at = :approvedAt"
                        + (encerra ? ", closed_at = COALESCE(closed_at, :agora)" : "")
                        + " WHERE id = :id",
                new MapSqlParameterSource("id", c.id())
                        .addValue("status", c.status().name())
                        .addValue("paused", ts(c.pausedAt()), Types.TIMESTAMP)
                        .addValue("submitted", ts(c.submittedAt()), Types.TIMESTAMP)
                        .addValue("assignments", c.assignments().isEmpty() ? null : json(c.assignments()),
                                Types.VARCHAR)
                        .addValue("approvedBy", c.approvedBy(), Types.VARCHAR)
                        .addValue("approvedAt", ts(c.approvedAt()), Types.TIMESTAMP)
                        .addValue("agora", ts(agora), Types.TIMESTAMP));
    }

    // ── Itens ─────────────────────────────────────────────────────────────────────────────────

    private static final String ITEM = "SELECT id, sku, kind, category_id, sort_key, counted_quantity,"
            + " counted_closed_boxes, counted_loose, counted_at, counted_by, recounted, first_attempt,"
            + " scanned_box_codes, expected_at_count, expected_closed_at_count, expected_loose_at_count, skipped,"
            + " not_found, assigned_to, packaging_levels, counted_packaging, expected_packaging, decision, reason,"
            + " reason_text, decided_by, decided_at, recount_requested_for"
            + " FROM stock_count_item WHERE stock_count_id = :c AND lot_code IS NULL";

    @Override
    @Transactional(readOnly = true)
    public List<ItemContagem> itens(Long countId) {
        return named.query(ITEM + " ORDER BY id", new MapSqlParameterSource("c", countId),
                ContagemCegaRepositoryImpl::mapearItem);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ItemContagem> item(Long countId, String sku) {
        return named.query(ITEM + " AND sku = :sku", new MapSqlParameterSource("c", countId).addValue("sku", sku),
                ContagemCegaRepositoryImpl::mapearItem).stream().findFirst();
    }

    /** Também usado pelas perdas ({@link PerdasRepositoryImpl}): lê por nome de coluna de {@code stock_count_item}. */
    static ItemContagem mapearItem(ResultSet rs, int n) throws SQLException {
        return new ItemContagem(rs.getLong("id"), rs.getString("sku"), TipoItemContagem.valueOf(rs.getString("kind")),
                longOrNull(rs, "category_id"), rs.getString("sort_key"), rs.getBigDecimal("counted_quantity"),
                intOrNull(rs, "counted_closed_boxes"), rs.getBigDecimal("counted_loose"), instant(rs, "counted_at"),
                rs.getString("counted_by"), rs.getBoolean("recounted"), rs.getBigDecimal("first_attempt"),
                codigos(rs.getString("scanned_box_codes")), rs.getBigDecimal("expected_at_count"),
                intOrNull(rs, "expected_closed_at_count"), rs.getBigDecimal("expected_loose_at_count"),
                rs.getBoolean("skipped"), rs.getBoolean("not_found"), rs.getString("assigned_to"),
                cigarro(rs), decisao(rs));
    }

    private static CigarroDoItem cigarro(ResultSet rs) throws SQLException {
        String niveis = rs.getString("packaging_levels");
        if (niveis == null || niveis.isBlank()) {
            return null;
        }
        Niveis n = ler(niveis, new TypeReference<Niveis>() { });
        return new CigarroDoItem(n.skus(), n.fatores(),
                ler(rs.getString("counted_packaging"), new TypeReference<Map<NivelCigarro, Integer>>() { }),
                ler(rs.getString("expected_packaging"), new TypeReference<Map<NivelCigarro, BigDecimal>>() { }));
    }

    private static DecisaoDoItem decisao(ResultSet rs) throws SQLException {
        String d = rs.getString("decision");
        if (d == null) {
            return null;
        }
        String motivo = rs.getString("reason");
        return new DecisaoDoItem(DecisaoContagem.valueOf(d), motivo == null ? null : MotivoDiferenca.valueOf(motivo),
                rs.getString("reason_text"), rs.getString("decided_by"), instant(rs, "decided_at"),
                rs.getString("recount_requested_for"));
    }

    /** {@code packaging_levels} (V228): SKU e fator de cada nível do cigarro. */
    record Niveis(Map<NivelCigarro, String> skus, Map<NivelCigarro, Integer> fatores) {
    }

    @Override
    public void salvarItem(Long countId, ItemContagem i) {
        DecisaoDoItem d = i.decisao();
        named.update("UPDATE stock_count_item SET counted_quantity = :q, counted_closed_boxes = :cb,"
                        + " counted_loose = :cl, counted_at = :at, counted_by = :by, recounted = :rec,"
                        + " first_attempt = :first, scanned_box_codes = :codes, expected_at_count = :exp,"
                        + " expected_closed_at_count = :expCb, expected_loose_at_count = :expCl, skipped = :skip,"
                        + " not_found = :nf, assigned_to = :to, counted_packaging = :cp, expected_packaging = :ep,"
                        + " decision = :dec, reason = :reason, reason_text = :rtext, decided_by = :dby,"
                        + " decided_at = :dat, recount_requested_for = :rfor"
                        + " WHERE stock_count_id = :c AND sku = :sku AND lot_code IS NULL",
                new MapSqlParameterSource("c", countId).addValue("sku", i.sku())
                        .addValue("q", i.countedQuantity(), Types.NUMERIC)
                        .addValue("cb", i.countedClosedBoxes(), Types.INTEGER)
                        .addValue("cl", i.countedLoose(), Types.NUMERIC)
                        .addValue("at", ts(i.countedAt()), Types.TIMESTAMP)
                        .addValue("by", i.countedBy(), Types.VARCHAR)
                        .addValue("rec", i.recounted())
                        .addValue("first", i.firstAttempt(), Types.NUMERIC)
                        .addValue("codes", i.scannedBoxCodes().isEmpty() ? null : json(i.scannedBoxCodes()),
                                Types.VARCHAR)
                        .addValue("exp", i.expectedAtCount(), Types.NUMERIC)
                        .addValue("expCb", i.expectedClosedAtCount(), Types.INTEGER)
                        .addValue("expCl", i.expectedLooseAtCount(), Types.NUMERIC)
                        .addValue("skip", i.skipped())
                        .addValue("nf", i.notFound())
                        .addValue("to", i.assignedTo(), Types.VARCHAR)
                        .addValue("cp", i.cigarro() == null || i.cigarro().contado().isEmpty() ? null
                                : json(i.cigarro().contado()), Types.VARCHAR)
                        .addValue("ep", i.cigarro() == null || i.cigarro().esperado().isEmpty() ? null
                                : json(i.cigarro().esperado()), Types.VARCHAR)
                        .addValue("dec", d == null ? null : d.decision().name(), Types.VARCHAR)
                        .addValue("reason", d == null || d.reason() == null ? null : d.reason().name(), Types.VARCHAR)
                        .addValue("rtext", d == null ? null : d.reasonText(), Types.VARCHAR)
                        .addValue("dby", d == null ? null : d.decidedBy(), Types.VARCHAR)
                        .addValue("dat", d == null ? null : ts(d.decidedAt()), Types.TIMESTAMP)
                        .addValue("rfor", d == null ? null : d.recountFor(), Types.VARCHAR));
    }

    // ── Leitura para a tela ───────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public Map<String, ProdutoDoItem> produtos(Collection<String> skus) {
        if (skus.isEmpty()) {
            return Map.of();
        }
        MapSqlParameterSource p = new MapSqlParameterSource("skus", skus);
        Map<String, ProdutoDoItem> out = new HashMap<>();
        named.query("SELECT p.sku, p.name, pb.name AS marca, pc.name AS categoria, p.barcode, p.image_url"
                        + " FROM product p LEFT JOIN product_brand pb ON pb.id = p.brand_id"
                        + " LEFT JOIN product_category pc ON pc.id = p.category_id WHERE p.sku IN (:skus)", p,
                rs -> {
                    out.put(rs.getString("sku"), new ProdutoDoItem(rs.getString("sku"), rs.getString("name"), null,
                            rs.getString("marca"), rs.getString("categoria"), rs.getString("barcode"),
                            rs.getString("image_url")));
                });
        Map<Long, String> variacoes = new HashMap<>();
        named.query("SELECT v.id, v.sku, p.name, pb.name AS marca, pc.name AS categoria, v.barcode,"
                        + " COALESCE(v.image_url, p.image_url) AS image_url"
                        + " FROM product_variant v JOIN product p ON p.id = v.product_id"
                        + " LEFT JOIN product_brand pb ON pb.id = p.brand_id"
                        + " LEFT JOIN product_category pc ON pc.id = p.category_id WHERE v.sku IN (:skus)", p,
                rs -> {
                    variacoes.put(rs.getLong("id"), rs.getString("sku"));
                    out.put(rs.getString("sku"), new ProdutoDoItem(rs.getString("sku"), rs.getString("name"), null,
                            rs.getString("marca"), rs.getString("categoria"), rs.getString("barcode"),
                            rs.getString("image_url")));
                });
        if (!variacoes.isEmpty()) {
            Map<String, List<String>> rotulos = new HashMap<>();
            named.query("SELECT variant_id, attr_value FROM product_attribute WHERE variant_id IN (:ids)"
                            + " ORDER BY variant_id, attr_type",
                    new MapSqlParameterSource("ids", variacoes.keySet()),
                    rs -> {
                        rotulos.computeIfAbsent(variacoes.get(rs.getLong("variant_id")), k -> new ArrayList<>())
                                .add(rs.getString("attr_value"));
                    });
            rotulos.forEach((sku, valores) -> {
                ProdutoDoItem d = out.get(sku);
                out.put(sku, new ProdutoDoItem(sku, d.productName(), String.join(" / ", valores), d.brand(),
                        d.category(), d.barcode(), d.imageUrl()));
            });
        }
        return out;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<String> skuPorCodigo(Long countId, String codigo) {
        return named.queryForList("SELECT i.sku FROM stock_count_item i WHERE i.stock_count_id = :c"
                        + " AND (i.sku = :code"
                        + "  OR i.sku IN (SELECT p.sku FROM product p WHERE p.barcode = :code)"
                        + "  OR i.sku IN (SELECT v.sku FROM product_variant v WHERE v.barcode = :code))"
                        + " ORDER BY i.id LIMIT 1",
                new MapSqlParameterSource("c", countId).addValue("code", codigo), String.class)
                .stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, String> nomesDasCategorias(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return Map.of();
        }
        Map<Long, String> out = new HashMap<>();
        named.query("SELECT id, name FROM product_category WHERE id IN (:ids)",
                new MapSqlParameterSource("ids", ids), rs -> {
                    out.put(rs.getLong("id"), rs.getString("name"));
                });
        return out;
    }

    // ── Revisão e aprovação (fatia C) ─────────────────────────────────────────────────────────

    @Override
    public void travar(Long countId) {
        named.queryForList("SELECT id FROM stock_count WHERE id = :id FOR UPDATE",
                new MapSqlParameterSource("id", countId), Long.class);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<String> skuDoCatalogo(String codigo) {
        return named.queryForList("SELECT p.sku FROM product p WHERE p.barcode = :code"
                        + " UNION ALL SELECT v.sku FROM product_variant v WHERE v.barcode = :code",
                new MapSqlParameterSource("code", codigo), String.class).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, PrecoDaFoto> foto(Long countId) {
        Map<String, PrecoDaFoto> out = new HashMap<>();
        named.query("SELECT sku, quantity, unit_cost, sale_price FROM stock_count_snapshot WHERE count_id = :c",
                new MapSqlParameterSource("c", countId), rs -> {
                    out.put(rs.getString("sku"), new PrecoDaFoto(rs.getBigDecimal("quantity"),
                            rs.getBigDecimal("unit_cost"), rs.getBigDecimal("sale_price")));
                });
        return out;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SaidaDeVenda> vendasDesde(Long warehouseId, Collection<String> skus, Instant desde) {
        if (skus.isEmpty()) {
            return List.of();
        }
        return named.query("SELECT sku, created_at, quantity FROM stock_movement"
                        + " WHERE warehouse_id = :wh AND sku IN (:skus) AND type = 'SAIDA'"
                        + " AND origin_type IN ('ORDER', 'COMANDA', 'RESERVATION') AND created_at > :desde",
                new MapSqlParameterSource("wh", warehouseId).addValue("skus", skus)
                        .addValue("desde", Timestamp.from(desde), Types.TIMESTAMP),
                (rs, n) -> new SaidaDeVenda(rs.getString("sku"), instant(rs, "created_at"),
                        rs.getBigDecimal("quantity")));
    }

    @Override
    @Transactional(readOnly = true)
    public List<LinhaMovimento> movimentos(Long warehouseId, Collection<String> skus, Instant desde) {
        if (skus.isEmpty()) {
            return List.of();
        }
        MapSqlParameterSource p = new MapSqlParameterSource("wh", warehouseId).addValue("skus", skus)
                .addValue("desde", Timestamp.from(desde), Types.TIMESTAMP);
        List<LinhaMovimento> out = new ArrayList<>(named.query(
                "SELECT m.id, m.sku, m.type, m.quantity, m.reason, m.username, m.created_at, so.order_number"
                        + " FROM stock_movement m"
                        + " LEFT JOIN sales_order so ON m.origin_type = 'ORDER' AND so.id = m.origin_id"
                        + " WHERE m.warehouse_id = :wh AND m.sku IN (:skus) AND m.created_at >= :desde",
                p, (rs, n) -> new LinhaMovimento(String.valueOf(rs.getLong("id")), rs.getString("sku"),
                        rs.getString("type"), rs.getBigDecimal("quantity"), rs.getString("reason"),
                        rs.getString("username"), instant(rs, "created_at"), rs.getString("order_number"), null)));
        out.addAll(named.query("SELECT b.id, b.sku, b.code, b.initial_units, b.opened_at, b.opened_by,"
                        + " b.open_reason, so.order_number FROM stock_box b"
                        + " LEFT JOIN sales_order so ON so.id = b.open_order_id"
                        + " WHERE b.warehouse_id = :wh AND b.sku IN (:skus) AND b.opened_at >= :desde",
                p, (rs, n) -> new LinhaMovimento("box-open-" + rs.getLong("id"), rs.getString("sku"),
                        "ABERTURA_CAIXA", BigDecimal.valueOf(rs.getInt("initial_units")), rs.getString("open_reason"),
                        rs.getString("opened_by"), instant(rs, "opened_at"), rs.getString("order_number"),
                        rs.getString("code"))));
        out.addAll(named.query("SELECT b.id, b.sku, b.code, b.initial_units, b.lost_at, b.lost_count_id"
                        + " FROM stock_box b"
                        + " WHERE b.warehouse_id = :wh AND b.sku IN (:skus) AND b.lost_at >= :desde",
                p, (rs, n) -> new LinhaMovimento("box-lost-" + rs.getLong("id"), rs.getString("sku"),
                        "CAIXA_PERDIDA", BigDecimal.valueOf(rs.getInt("initial_units")),
                        "Contagem " + rs.getLong("lost_count_id"), null, instant(rs, "lost_at"), null,
                        rs.getString("code"))));
        out.sort(Comparator.comparing(LinhaMovimento::createdAt, Comparator.nullsLast(Comparator.reverseOrder())));
        return out;
    }

    @Override
    public void gravarDiferenca(Long countId, String sku, BigDecimal esperado, BigDecimal diferenca) {
        named.update("UPDATE stock_count_item SET expected_quantity = :e, difference = :d"
                        + " WHERE stock_count_id = :c AND sku = :sku AND lot_code IS NULL",
                new MapSqlParameterSource("c", countId).addValue("sku", sku)
                        .addValue("e", esperado, Types.NUMERIC).addValue("d", diferenca, Types.NUMERIC));
    }

    // ── Fatia D: dashboard e última contagem por categoria ────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<ContagemCega> emRevisao() {
        return named.query(CABECALHO + " WHERE blind = TRUE AND status = 'EM_REVISAO' ORDER BY id",
                new MapSqlParameterSource(), this::cabecalho);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CategoriaContavel> categoriasContaveis() {
        // Mesma regra de contaveis(): base sem variação ou vendável, ou alguma variação ativa.
        return named.query("SELECT DISTINCT p.category_id, pc.name FROM product p"
                        + " LEFT JOIN product_category pc ON pc.id = p.category_id WHERE" + FILTRO_PRODUTO
                        + " AND (p.parent_sellable = TRUE"
                        + "  OR NOT EXISTS (SELECT 1 FROM product_variant v0 WHERE v0.product_id = p.id)"
                        + "  OR EXISTS (SELECT 1 FROM product_variant v1 WHERE v1.product_id = p.id"
                        + "   AND v1.active = TRUE))",
                new MapSqlParameterSource(),
                (rs, n) -> new CategoriaContavel(longOrNull(rs, "category_id"), rs.getString("name")));
    }

    @Override
    @Transactional(readOnly = true)
    public List<UltimaDaCategoria> ultimaPorCategoria(Long warehouseId) {
        MapSqlParameterSource p = new MapSqlParameterSource();
        String deposito = "";
        if (warehouseId != null) {
            deposito = " AND c.warehouse_id = :wh";
            p.addValue("wh", warehouseId);
        }
        return named.query("SELECT x.categoria, MAX(x.quando) AS quando FROM ("
                        + "SELECT COALESCE(i.category_id, p.category_id, pv.category_id) AS categoria,"
                        + " COALESCE(c.approved_at, c.closed_at) AS quando"
                        + " FROM stock_count_item i JOIN stock_count c ON c.id = i.stock_count_id"
                        + " LEFT JOIN product p ON p.sku = i.sku"
                        + " LEFT JOIN product_variant v ON v.sku = i.sku"
                        + " LEFT JOIN product pv ON pv.id = v.product_id"
                        + " WHERE c.status IN ('APROVADA', 'PARCIAL') AND i.counted_quantity IS NOT NULL"
                        + " AND (c.blind = FALSE OR i.decision = 'APROVADO')" + deposito
                        + ") x WHERE x.quando IS NOT NULL GROUP BY x.categoria", p,
                (rs, n) -> new UltimaDaCategoria(longOrNull(rs, "categoria"), instant(rs, "quando")));
    }

    // ── Auxiliares ────────────────────────────────────────────────────────────────────────────

    private static <T> T ler(String s, TypeReference<T> tipo) {
        if (s == null || s.isBlank()) {
            return null;
        }
        try {
            return JSON.readValue(s, tipo);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("JSON inválido na contagem", e);
        }
    }

    private static String json(Object o) {
        try {
            return JSON.writeValueAsString(o);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("JSON da contagem", e);
        }
    }

    private static EscopoContagem escopo(String s) {
        if (s == null || s.isBlank()) {
            return EscopoContagem.TUDO;
        }
        try {
            return JSON.readValue(s, EscopoContagem.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("scope inválido na contagem", e);
        }
    }

    private static List<AtribuicaoContagem> atribuicoes(String s) {
        if (s == null || s.isBlank()) {
            return List.of();
        }
        try {
            return JSON.readValue(s, new TypeReference<List<AtribuicaoContagem>>() { });
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("assignments inválido na contagem", e);
        }
    }

    private static List<String> codigos(String s) {
        if (s == null || s.isBlank()) {
            return List.of();
        }
        try {
            return JSON.readValue(s, new TypeReference<List<String>>() { });
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("scanned_box_codes inválido", e);
        }
    }

    private static Timestamp ts(Instant i) {
        return i == null ? null : Timestamp.from(i);
    }

    private static Instant instant(ResultSet rs, String col) throws SQLException {
        Timestamp t = rs.getTimestamp(col);
        return t == null ? null : t.toInstant();
    }

    private static Long longOrNull(ResultSet rs, String col) throws SQLException {
        long v = rs.getLong(col);
        return rs.wasNull() ? null : v;
    }

    private static Integer intOrNull(ResultSet rs, String col) throws SQLException {
        int v = rs.getInt(col);
        return rs.wasNull() ? null : v;
    }
}
