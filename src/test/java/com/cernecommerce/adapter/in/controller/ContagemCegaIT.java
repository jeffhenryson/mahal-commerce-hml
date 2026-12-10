package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.out.persistence.entity.ProductCategoryEntity;
import com.cernecommerce.adapter.out.persistence.entity.ProductEntity;
import com.cernecommerce.adapter.out.persistence.entity.WarehouseEntity;
import com.cernecommerce.adapter.out.persistence.repository.ProductCategoryJpaRepository;
import com.cernecommerce.adapter.out.persistence.repository.ProductJpaRepository;
import com.cernecommerce.adapter.out.persistence.repository.WarehouseJpaRepository;
import com.cernecommerce.core.domain.model.estoque.MovementType;
import com.cernecommerce.core.domain.model.estoque.WarehouseType;
import com.cernecommerce.core.domain.model.estoque.caixa.BoxComposition;
import com.cernecommerce.core.ports.in.CaixaUseCase;
import com.cernecommerce.core.ports.in.EstoqueUseCase;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contagem cega pela HTTP contra o banco (perfil dev, H2), na transação do teste (MockMvc roda na mesma thread).
 * QA 2 (pausa e retomada pelo {@code /next}), QA 3 (venda entre o início e a contagem entra no esperado), QA 5 (quem
 * só tem {@code ESTOQUE_PRODUCT_READ} nunca recebe esperado/diferença), recontagem automática, sobreposição de escopo
 * e o {@code /close} recusado.
 */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class ContagemCegaIT {

    private static final SimpleGrantedAuthority ROLE_ADMIN = new SimpleGrantedAuthority("ROLE_ADMIN");
    private static final SimpleGrantedAuthority PRODUCT_READ = new SimpleGrantedAuthority("ESTOQUE_PRODUCT_READ");
    private static final SimpleGrantedAuthority STOCK_MANAGE = new SimpleGrantedAuthority("ESTOQUE_STOCK_MANAGE");
    /** Nenhuma chave de esperado/diferença em nada que quem conta recebe (QA 5). */
    private static final Pattern PROIBIDO = Pattern.compile("\"(expected|difference|diff|salesDuring)",
            Pattern.CASE_INSENSITIVE);

    @Autowired WebApplicationContext context;
    @Autowired EstoqueUseCase estoque;
    @Autowired CaixaUseCase caixas;
    @Autowired ProductJpaRepository products;
    @Autowired ProductCategoryJpaRepository categories;
    @Autowired WarehouseJpaRepository warehouses;
    @Autowired JdbcTemplate jdbc;
    @PersistenceContext EntityManager em;

    private final ObjectMapper om = new ObjectMapper();
    private MockMvc mvc;
    private String token;
    private String wh;
    private Long categoria;

    @BeforeEach
    void cenario() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        token = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        WarehouseEntity w = new WarehouseEntity();
        w.setCode("CC-" + token);
        w.setName("Contagem");
        w.setType(WarehouseType.LOJA_FISICA);
        w.setActive(true);
        wh = warehouses.save(w).getCode();

        ProductCategoryEntity c = new ProductCategoryEntity();
        c.setName("Contagem " + token);
        c.setActive(true);
        categoria = categories.save(c).getId();
        em.flush();
    }

    private String produto(String sufixo, String barcode) {
        String sku = "CC-" + token + "-" + sufixo;
        ProductEntity p = new ProductEntity();
        p.setSku(sku);
        p.setName("Produto " + sufixo + " " + token);
        p.setType("SIMPLES");
        p.setUnit("UN");
        p.setStatus("ATIVO");
        p.setActive(true);
        p.setSalePrice(new BigDecimal("5.00"));
        p.setCategoryId(categoria);
        p.setBarcode(barcode);
        products.save(p);
        em.flush();
        return sku;
    }

    /** Quem conta: só leitura de produto. */
    private MockHttpServletRequestBuilder comoOperador(MockHttpServletRequestBuilder r) {
        return r.with(user("bob").authorities(ROLE_ADMIN, PRODUCT_READ));
    }

    private JsonNode cego(MockHttpServletRequestBuilder r, int status) throws Exception {
        return cegoComo("bob", r, status);
    }

    /** Como {@link #cego}, com outra pessoa que só conta. */
    private JsonNode cegoComo(String quem, MockHttpServletRequestBuilder r, int status) throws Exception {
        MvcResult res = mvc.perform(r.with(user(quem).authorities(ROLE_ADMIN, PRODUCT_READ)))
                .andExpect(status().is(status)).andReturn();
        String body = res.getResponse().getContentAsString();
        assertThat(PROIBIDO.matcher(body).find()).as("resposta sem esperado: %s", body).isFalse();
        return body.isEmpty() ? null : om.readTree(body);
    }

    private long iniciar() throws Exception {
        return cego(post("/estoque/stock-counts").contentType(MediaType.APPLICATION_JSON)
                .content("{\"warehouseCode\":\"" + wh + "\",\"blind\":true,\"scope\":{\"categories\":[" + categoria
                        + "]}}"), 201).get("id").asLong();
    }

    private JsonNode contar(long id, String sku, String corpo) throws Exception {
        return cego(put("/estoque/stock-counts/" + id + "/items/" + sku).contentType(MediaType.APPLICATION_JSON)
                .content(corpo), 200);
    }

    @Test
    void fluxoInteiro_semEsperadoParaQuemConta() throws Exception {
        String a = produto("A", "7890000000011");
        String b = produto("B", null);
        String c = produto("C", null);
        estoque.adjustStock(a, wh, MovementType.ENTRADA, new BigDecimal("10"), "carga", "gerente");
        estoque.adjustStock(b, wh, MovementType.ENTRADA, new BigDecimal("4"), "carga", "gerente");

        long id = iniciar();

        // A foto foi tirada no POST, um item por SKU do escopo.
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM stock_count_snapshot WHERE count_id = ?",
                Integer.class, id)).isEqualTo(3);
        JsonNode cab = cego(get("/estoque/stock-counts/" + id), 200);
        assertThat(cab.get("blind").asBoolean()).isTrue();
        assertThat(cab.get("displayNumber").isNumber()).isTrue();

        // QA 3: vendeu 2 de A depois do início; contar 8 bate com o esperado de agora.
        estoque.adjustStock(a, wh, MovementType.SAIDA, new BigDecimal("2"), "venda", "caixa");
        JsonNode primeiro = cego(get("/estoque/stock-counts/" + id + "/next"), 200);
        assertThat(primeiro.get("sku").asText()).isEqualTo(a);
        assertThat(primeiro.get("position").asInt()).isEqualTo(1);
        assertThat(primeiro.get("total").asInt()).isEqualTo(3);
        assertThat(contar(id, a, "{\"units\": 8}").get("status").asText()).isEqualTo("ACCEPTED");
        assertThat(jdbc.queryForObject("SELECT expected_at_count FROM stock_count_item WHERE stock_count_id = ?"
                + " AND sku = ?", BigDecimal.class, id, a)).isEqualByComparingTo("8");

        // Recontagem automática: B tem 4; contar 3 pede de novo e o item volta para a fila.
        assertThat(contar(id, b, "{\"units\": 3}").get("status").asText()).isEqualTo("RECOUNT_REQUESTED");
        assertThat(cego(get("/estoque/stock-counts/" + id + "/next"), 200).get("sku").asText()).isEqualTo(b);
        assertThat(contar(id, b, "{\"units\": 3}").get("status").asText()).isEqualTo("ACCEPTED");

        // QA 2: pausou; outro aparelho retoma e o /next traz o que falta (C).
        cego(post("/estoque/stock-counts/" + id + "/pause"), 200);
        cego(post("/estoque/stock-counts/" + id + "/resume"), 200);
        assertThat(cego(get("/estoque/stock-counts/" + id + "/next"), 200).get("sku").asText()).isEqualTo(c);

        // Bip e "Voltar": só o que a pessoa digitou.
        JsonNode bipado = cego(get("/estoque/stock-counts/" + id + "/items/by-barcode/7890000000011"), 200);
        assertThat(bipado.get("sku").asText()).isEqualTo(a);
        assertThat(bipado.get("counted").get("units").decimalValue()).isEqualByComparingTo("8");
        cego(get("/estoque/stock-counts/" + id + "/items/by-barcode/000"), 404);

        cego(post("/estoque/stock-counts/" + id + "/items/" + c + "/skip"), 204);
        JsonNode progresso = cego(get("/estoque/stock-counts/" + id + "/progress"), 200);
        assertThat(progresso.get("counted").asInt()).isEqualTo(2);
        assertThat(progresso.get("skipped").asInt()).isEqualTo(1);
        assertThat(progresso.get("byCategory").get(0).get("categoryId").asLong()).isEqualTo(categoria);

        cego(get("/estoque/stock-counts").param("warehouseCode", wh).param("status", "ABERTA"), 200);

        JsonNode envio = cego(post("/estoque/stock-counts/" + id + "/submit"), 200);
        assertThat(envio.get("counted").asInt()).isEqualTo(2);
        assertThat(envio.get("skipped").asInt()).isEqualTo(1);
        assertThat(cego(get("/estoque/stock-counts/" + id), 200).get("status").asText()).isEqualTo("EM_REVISAO");
        cego(put("/estoque/stock-counts/" + id + "/items/" + c).contentType(MediaType.APPLICATION_JSON)
                .content("{\"units\": 1}"), 409);
    }

    @Test
    void caixas_comparaFechadasESoltas() throws Exception {
        String p = produto("CX", null);
        caixas.setBoxControlled(p, true, "gerente");
        estoque.adjustStockWithBoxes(p, wh, new BigDecimal("32"),
                new BoxComposition(List.of(12, 12, 8), BigDecimal.ZERO), "Compra", "gerente", null, null);
        long id = iniciar();

        assertThat(cego(get("/estoque/stock-counts/" + id + "/items/" + p), 200).get("kind").asText())
                .isEqualTo("CAIXAS");
        // Total certo (32) com uma caixa a menos: diverge e pede de novo.
        assertThat(contar(id, p, "{\"closedBoxes\": 2, \"loose\": 12}").get("status").asText())
                .isEqualTo("RECOUNT_REQUESTED");
        assertThat(contar(id, p, "{\"closedBoxes\": 3, \"loose\": 0}").get("status").asText())
                .isEqualTo("ACCEPTED");
        cego(put("/estoque/stock-counts/" + id + "/items/" + p).contentType(MediaType.APPLICATION_JSON)
                .content("{\"units\": 32}"), 400);
    }

    @Test
    void escopoSobreposto_409_eCloseNaCega_409() throws Exception {
        produto("S", null);
        long id = iniciar();
        Integer numero = jdbc.queryForObject("SELECT display_number FROM stock_count WHERE id = ?", Integer.class, id);

        mvc.perform(comoOperador(post("/estoque/stock-counts").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"warehouseCode\":\"" + wh + "\",\"blind\":true}")))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("STOCK_COUNT_SCOPE_OVERLAP"))
                .andExpect(jsonPath("$.countId").value(id))
                .andExpect(jsonPath("$.displayNumber").value(numero));

        mvc.perform(post("/estoque/stock-counts/" + id + "/close")
                        .with(user("gerente").authorities(ROLE_ADMIN, STOCK_MANAGE)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("USE_APPROVE"));

        // O balanço antigo continua exigindo o gerente de estoque.
        mvc.perform(comoOperador(post("/estoque/stock-counts").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"warehouseCode\":\"" + wh + "\"}")))
                .andExpect(status().isForbidden());

        // Quem iniciou cancela a própria.
        assertThat(cego(post("/estoque/stock-counts/" + id + "/cancel"), 200).get("status").asText())
                .isEqualTo("CANCELADA");
    }

    // ── Fatia C: revisão e aprovação ──────────────────────────────────────────────────────────

    /** O gerente: o único que vê a revisão e aprova. */
    private JsonNode gerente(MockHttpServletRequestBuilder r, int status) throws Exception {
        String body = mvc.perform(r.with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_READ, STOCK_MANAGE)))
                .andExpect(status().is(status)).andReturn().getResponse().getContentAsString();
        return body.isEmpty() ? null : om.readTree(body);
    }

    private JsonNode aprovar(long id, String corpo) throws Exception {
        return gerente(post("/estoque/stock-counts/" + id + "/approve").contentType(MediaType.APPLICATION_JSON)
                .content(corpo), 200);
    }

    private BigDecimal saldo(String sku) {
        em.flush();
        return jdbc.queryForObject("SELECT sb.quantity FROM stock_balance sb JOIN warehouse w ON w.id = sb.warehouse_id"
                + " WHERE sb.sku = ? AND w.code = ?", BigDecimal.class, sku, wh);
    }

    @Test
    void qa4_caixaFechadaFaltando_aprovarComSumico_perdeACaixa_eOSaldoCai() throws Exception {
        String p = produto("Q4", null);
        caixas.setBoxControlled(p, true, "gerente");
        estoque.adjustStockWithBoxes(p, wh, new BigDecimal("28"),
                new BoxComposition(List.of(12, 8), new BigDecimal("8")), "Compra", "gerente", null, null);
        em.flush();
        long id = iniciar();

        // Uma fechada a menos, duas vezes: a segunda vale.
        assertThat(contar(id, p, "{\"closedBoxes\": 1, \"loose\": 8}").get("status").asText())
                .isEqualTo("RECOUNT_REQUESTED");
        assertThat(contar(id, p, "{\"closedBoxes\": 1, \"loose\": 8}").get("status").asText())
                .isEqualTo("ACCEPTED");
        cego(post("/estoque/stock-counts/" + id + "/submit"), 200);

        // QA 5: a revisão é só do gerente.
        mvc.perform(comoOperador(get("/estoque/stock-counts/" + id + "/review"))).andExpect(status().isForbidden());
        mvc.perform(comoOperador(post("/estoque/stock-counts/" + id + "/approve")
                .contentType(MediaType.APPLICATION_JSON).content("{\"finish\": true}")))
                .andExpect(status().isForbidden());

        JsonNode rev = gerente(get("/estoque/stock-counts/" + id + "/review"), 200);
        JsonNode item = rev.get("items").get(0);
        assertThat(rev.get("totals").get("closedBoxesMissing").asInt()).isEqualTo(1);
        assertThat(item.get("flags").toString()).contains("CAIXA_FECHADA_FALTANDO");
        assertThat(item.get("diffUnits").decimalValue()).isEqualByComparingTo("-8");
        assertThat(item.get("expected").get("closedBoxes").asInt()).isEqualTo(2);
        assertThat(item.get("recounted").asBoolean()).isTrue();

        JsonNode fim = aprovar(id, "{\"items\": [{\"sku\": \"" + p + "\", \"decision\": \"APROVADO\", "
                + "\"reason\": \"SUMICO\"}], \"finish\": true}");
        assertThat(fim.get("status").asText()).isEqualTo("APROVADA");
        assertThat(fim.get("approvedBy").asText()).isEqualTo("gerente");
        assertThat(fim.get("items").get(0).get("decision").asText()).isEqualTo("APROVADO");

        // A caixa mais recente (a de 8) virou PERDIDA; o saldo caiu o valor dela.
        assertThat(saldo(p)).isEqualByComparingTo("20");
        assertThat(jdbc.queryForObject("SELECT status FROM stock_box WHERE sku = ? AND initial_units = 8",
                String.class, p)).isEqualTo("PERDIDA");
        assertThat(jdbc.queryForObject("SELECT lost_count_id FROM stock_box WHERE sku = ? AND initial_units = 8",
                Long.class, p)).isEqualTo(id);
        assertThat(jdbc.queryForObject("SELECT status FROM stock_box WHERE sku = ? AND initial_units = 12",
                String.class, p)).isEqualTo("FECHADA");
        assertThat(jdbc.queryForObject("SELECT origin_type || ':' || origin_id FROM stock_movement"
                + " WHERE sku = ? AND type = 'SAIDA'", String.class, p)).isEqualTo("STOCK_COUNT:" + id);
        // A movimentação lista a perda da caixa.
        JsonNode movs = gerente(get("/estoque/stock-counts/" + id + "/items/" + p + "/movements"), 200);
        assertThat(movs.toString()).contains("CAIXA_PERDIDA").contains("SAIDA");

        // Aprovada não aceita mais decisão.
        gerente(post("/estoque/stock-counts/" + id + "/approve").contentType(MediaType.APPLICATION_JSON)
                .content("{\"finish\": true}"), 409);
    }

    @Test
    void cigarro_umItemPorModelo_bipDeQualquerNivel_eAjusteNivelANivel() throws Exception {
        String un = produto("UN", "7891111111111");
        String maco = produto("MC", "7892222222222");
        estoque.definePackaging(un, maco, 20);
        estoque.adjustStock(maco, wh, MovementType.ENTRADA, new BigDecimal("3"), "carga", "gerente");
        estoque.adjustStock(un, wh, MovementType.ENTRADA, new BigDecimal("5"), "carga", "gerente");
        em.flush();
        long id = iniciar();

        JsonNode item = cego(get("/estoque/stock-counts/" + id + "/items/by-barcode/7892222222222"), 200);
        assertThat(item.get("sku").asText()).isEqualTo(un);
        assertThat(item.get("kind").asText()).isEqualTo("CIGARRO");
        assertThat(item.get("cigarro").get("skus").get("MACO").asText()).isEqualTo(maco);
        assertThat(item.get("total").asInt()).isEqualTo(1);

        String corpo = "{\"packaging\": {\"MACO\": 2, \"UNIDADE\": 5}}";
        assertThat(contar(id, un, corpo).get("status").asText()).isEqualTo("RECOUNT_REQUESTED");
        assertThat(contar(id, un, corpo).get("status").asText()).isEqualTo("ACCEPTED");
        assertThat(cego(get("/estoque/stock-counts/" + id + "/items/" + un), 200).get("counted").get("packaging")
                .get("MACO").asInt()).isEqualTo(2);
        cego(post("/estoque/stock-counts/" + id + "/submit"), 200);

        JsonNode rev = gerente(get("/estoque/stock-counts/" + id + "/review"), 200);
        assertThat(rev.get("items").get(0).get("diffUnits").decimalValue()).isEqualByComparingTo("-20");
        assertThat(aprovar(id, "{\"items\": [{\"sku\": \"" + un + "\", \"decision\": \"APROVADO\", "
                + "\"reason\": \"QUEBRA\"}], \"finish\": true}").get("status").asText()).isEqualTo("APROVADA");
        assertThat(saldo(maco)).isEqualByComparingTo("2");
        assertThat(saldo(un)).isEqualByComparingTo("5");
    }

    @Test
    void recontagem_voltaAFilaDaPessoa_eAContagemVoltaSozinhaParaRevisao() throws Exception {
        String a = produto("RA", null);
        String b = produto("RB", null);
        estoque.adjustStock(a, wh, MovementType.ENTRADA, new BigDecimal("5"), "carga", "gerente");
        estoque.adjustStock(b, wh, MovementType.ENTRADA, new BigDecimal("5"), "carga", "gerente");
        em.flush();
        long id = iniciar();
        contar(id, a, "{\"units\": 5}");
        contar(id, b, "{\"units\": 5}");
        cego(post("/estoque/stock-counts/" + id + "/submit"), 200);

        JsonNode rev = aprovar(id, "{\"items\": [{\"sku\": \"" + b + "\", \"decision\": \"RECONTAGEM\", "
                + "\"recountBy\": \"joao\"}]}");
        assertThat(rev.get("status").asText()).isEqualTo("ABERTA");
        JsonNode itemB = null;
        for (JsonNode i : rev.get("items")) {
            if (i.get("sku").asText().equals(b)) {
                itemB = i;
            }
        }
        assertThat(itemB).isNotNull();
        assertThat(itemB.get("recountBy").asText()).isEqualTo("joao");

        assertThat(cegoComo("joao", get("/estoque/stock-counts/" + id + "/next"), 200).get("sku").asText())
                .isEqualTo(b);
        assertThat(cegoComo("joao", put("/estoque/stock-counts/" + id + "/items/" + b)
                .contentType(MediaType.APPLICATION_JSON).content("{\"units\": 5}"), 200).get("status").asText())
                .isEqualTo("ACCEPTED");
        assertThat(cego(get("/estoque/stock-counts/" + id), 200).get("status").asText()).isEqualTo("EM_REVISAO");

        // Nenhuma diferença: encerra APROVADA sem movimento.
        assertThat(aprovar(id, "{\"finish\": true}").get("status").asText()).isEqualTo("APROVADA");
        em.flush();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM stock_movement WHERE origin_type = 'STOCK_COUNT'"
                + " AND origin_id = ?", Integer.class, id)).isZero();
    }

    // ── Fatia D: dashboard, exportação e última por categoria ─────────────────────────────────

    private String atencao(SimpleGrantedAuthority... permissoes) throws Exception {
        return mvc.perform(get("/dashboard/atencao").with(user("alguem").authorities(permissoes)))
                .andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
    }

    @Test
    void emRevisao_avisaSoOGerente_eExportacaoEUltimaPorCategoriaSao403ParaQuemConta() throws Exception {
        String a = produto("DA", null);
        estoque.adjustStock(a, wh, MovementType.ENTRADA, new BigDecimal("5"), "carga", "gerente");
        em.flush();
        long id = iniciar();
        contar(id, a, "{\"units\": 3}");
        contar(id, a, "{\"units\": 3}");
        cego(post("/estoque/stock-counts/" + id + "/submit"), 200);

        SimpleGrantedAuthority orderRead = new SimpleGrantedAuthority("ORDER_READ");
        String link = "/app/estoque/contagem?id=" + id + "\"";
        assertThat(atencao(ROLE_ADMIN, orderRead, STOCK_MANAGE)).contains("CONTAGEM_REVISAO").contains(link);
        assertThat(atencao(ROLE_ADMIN, orderRead, PRODUCT_READ)).doesNotContain("CONTAGEM_REVISAO");

        mvc.perform(comoOperador(get("/estoque/stock-counts/" + id + "/export").param("format", "csv")))
                .andExpect(status().isForbidden());
        mvc.perform(comoOperador(get("/estoque/stock-counts/last-by-category"))).andExpect(status().isForbidden());
        mvc.perform(comoOperador(get("/estoque/losses"))).andExpect(status().isForbidden());

        assertThat(diasDaCategoria().isNull()).isTrue();
        aprovar(id, "{\"items\": [{\"sku\": \"" + a + "\", \"decision\": \"APROVADO\", "
                + "\"reason\": \"QUEBRA\"}], \"finish\": true}");
        assertThat(diasDaCategoria().asLong()).isZero();
        assertThat(atencao(ROLE_ADMIN, orderRead, STOCK_MANAGE)).doesNotContain(link);
    }

    private JsonNode diasDaCategoria() throws Exception {
        for (JsonNode c : gerente(get("/estoque/stock-counts/last-by-category").param("warehouseCode", wh), 200)) {
            if (c.get("categoryId").asLong() == categoria) {
                return c.get("days");
            }
        }
        throw new AssertionError("categoria do teste ausente");
    }
}
