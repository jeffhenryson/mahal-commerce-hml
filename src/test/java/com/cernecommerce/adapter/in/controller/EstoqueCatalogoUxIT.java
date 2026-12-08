package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.core.domain.exception.estoque.ProductNotForSaleException;
import com.cernecommerce.core.ports.in.EstoqueUseCase;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Catálogo UX (EST-F055 a EST-F060), de ponta a ponta contra banco real: item do salão, foto e
 * código de barras da variação, mesclagem de categoria/marca, disponibilidade de SKU/código de
 * barras e busca/marcação de categoria.
 */
@SpringBootTest
@ActiveProfiles("dev")
class EstoqueCatalogoUxIT {

    private static final SimpleGrantedAuthority ROLE_ADMIN = new SimpleGrantedAuthority("ROLE_ADMIN");
    private static final SimpleGrantedAuthority PRODUCT_READ = new SimpleGrantedAuthority("ESTOQUE_PRODUCT_READ");
    private static final SimpleGrantedAuthority PRODUCT_MANAGE = new SimpleGrantedAuthority("ESTOQUE_PRODUCT_MANAGE");
    private static final SimpleGrantedAuthority CATEGORY_MANAGE = new SimpleGrantedAuthority("ESTOQUE_CATEGORY_MANAGE");
    private static final SimpleGrantedAuthority BRAND_MANAGE = new SimpleGrantedAuthority("ESTOQUE_BRAND_MANAGE");
    private static final SimpleGrantedAuthority WAREHOUSE_READ = new SimpleGrantedAuthority("ESTOQUE_WAREHOUSE_READ");

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private EstoqueUseCase estoqueUseCase;

    @Autowired
    private JdbcTemplate jdbc;

    private final ObjectMapper json = new ObjectMapper();

    private MockMvc mvc() {
        return MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private void createProduct(MockMvc mvc, String body) throws Exception {
        mvc.perform(post("/estoque/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isCreated());
    }

    private long createCategory(MockMvc mvc, String body) throws Exception {
        String response = mvc.perform(post("/estoque/categories")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body)
                        .with(user("gerente").authorities(ROLE_ADMIN, CATEGORY_MANAGE)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("id").asLong();
    }

    private long createBrand(MockMvc mvc, String name) throws Exception {
        String response = mvc.perform(post("/estoque/brands")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\"}")
                        .with(user("gerente").authorities(ROLE_ADMIN, BRAND_MANAGE)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(response).get("id").asLong();
    }

    private long summaryField(MockMvc mvc, String field) throws Exception {
        String response = mvc.perform(get("/estoque/summary")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_READ, WAREHOUSE_READ)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        JsonNode node = json.readTree(response);
        return node.get(field).asLong();
    }

    // ── EST-F055: item do salão ──────────────────────────────────────────────

    @Test
    void usoSalao_naCriacao_forcaFlagsDeCanalEDeKitAFalse() throws Exception {
        MockMvc mvc = mvc();
        String sku = "SALAO_PINCA_" + System.nanoTime();
        createProduct(mvc, "{\"sku\":\"" + sku + "\",\"name\":\"Pinça\",\"type\":\"USO_SALAO\","
                + "\"visibleInPos\":true,\"visibleInMarketplace\":true,\"kitComponentEligible\":true,"
                + "\"availableForTable\":true}");

        mvc.perform(get("/estoque/products/" + sku).with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_READ)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("USO_SALAO"))
                .andExpect(jsonPath("$.visibleInPos").value(false))
                .andExpect(jsonPath("$.visibleInMarketplace").value(false))
                .andExpect(jsonPath("$.kitComponentEligible").value(false))
                .andExpect(jsonPath("$.availableForTable").value(false));

        mvc.perform(get("/estoque/products").param("type", "USO_SALAO").param("search", sku)
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_READ)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1));
    }

    @Test
    void usoSalao_recusadoNaVenda_comProductNotForSale() throws Exception {
        String sku = "SALAO_PRATO_" + System.nanoTime();
        createProduct(mvc(), "{\"sku\":\"" + sku + "\",\"name\":\"Prato\",\"type\":\"USO_SALAO\"}");

        // resolveSaleInfo é o ponto único de PDV, mesa, checkout do app e troca.
        assertThatThrownBy(() -> estoqueUseCase.resolveSaleInfo(sku))
                .isInstanceOf(ProductNotForSaleException.class);
    }

    @Test
    void usoSalao_saiDoTotalDeProdutosEEntraNoTotalProprio() throws Exception {
        MockMvc mvc = mvc();
        long produtosAntes = summaryField(mvc, "totalProdutos");
        long salaoAntes = summaryField(mvc, "totalItensSalao");

        createProduct(mvc, "{\"sku\":\"SALAO_FILTRO_" + System.nanoTime()
                + "\",\"name\":\"Filtro\",\"type\":\"USO_SALAO\"}");

        assertThat(summaryField(mvc, "totalProdutos")).isEqualTo(produtosAntes);
        assertThat(summaryField(mvc, "totalItensSalao")).isEqualTo(salaoAntes + 1);
    }

    @Test
    void patchType_reclassificaSimplesParaUsoSalaoEDeVolta() throws Exception {
        MockMvc mvc = mvc();
        String sku = "SALAO_CARVAO_" + System.nanoTime();
        createProduct(mvc, "{\"sku\":\"" + sku + "\",\"name\":\"Carvão da casa\",\"visibleInPos\":true}");

        mvc.perform(patch("/estoque/products/" + sku)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"USO_SALAO\",\"visibleInPos\":true}")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("USO_SALAO"))
                .andExpect(jsonPath("$.visibleInPos").value(false));

        mvc.perform(patch("/estoque/products/" + sku)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"SIMPLES\",\"visibleInPos\":true}")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("SIMPLES"))
                .andExpect(jsonPath("$.visibleInPos").value(true));
    }

    @Test
    void patchType_paraKit_returns_422() throws Exception {
        MockMvc mvc = mvc();
        String sku = "SALAO_KIT_" + System.nanoTime();
        createProduct(mvc, "{\"sku\":\"" + sku + "\",\"name\":\"Produto\"}");

        mvc.perform(patch("/estoque/products/" + sku)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"KIT\"}")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("PRODUCT_TYPE_CHANGE_INVALID"));
    }

    @Test
    void patchType_componenteDeKitParaUsoSalao_returns_409() throws Exception {
        MockMvc mvc = mvc();
        long nonce = System.nanoTime();
        String componente = "UX_COMP_" + nonce;
        createProduct(mvc, "{\"sku\":\"" + componente + "\",\"name\":\"Componente\",\"kitComponentEligible\":true}");
        createProduct(mvc, "{\"sku\":\"UX_KIT_" + nonce + "\",\"name\":\"Kit\",\"type\":\"KIT\","
                + "\"components\":[{\"componentSku\":\"" + componente + "\",\"quantity\":1}]}");

        mvc.perform(patch("/estoque/products/" + componente)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"type\":\"USO_SALAO\"}")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("PRODUCT_IS_KIT_COMPONENT"));
    }

    // ── EST-F056 / EST-F059: foto e código de barras da variação ───────────────

    @Test
    void variante_fotoEBarcode_gravamEApagamComVazio() throws Exception {
        MockMvc mvc = mvc();
        long nonce = System.nanoTime();
        String sku = "UX_VAR_" + nonce;
        String barcode = String.valueOf(nonce).substring(0, 13);
        createProduct(mvc, "{\"sku\":\"" + sku + "\",\"name\":\"Essência\",\"variants\":[{\"sku\":\"" + sku
                + "-A\",\"barcode\":\"" + barcode + "\",\"imageUrl\":\"https://cdn/a.png\"}]}");

        mvc.perform(get("/estoque/products/" + sku).with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_READ)))
                .andExpect(jsonPath("$.variants[0].imageUrl").value("https://cdn/a.png"))
                .andExpect(jsonPath("$.variants[0].barcode").value(barcode));

        mvc.perform(patch("/estoque/products/" + sku + "/variants/" + sku + "-A")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"barcode\":\"\",\"imageUrl\":\"\"}")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.variants[0].barcode").doesNotExist())
                .andExpect(jsonPath("$.variants[0].imageUrl").doesNotExist());
    }

    // ── EST-F058: disponibilidade ─────────────────────────────────────────────

    @Test
    void availability_enxergaVariacaoEArquivado() throws Exception {
        MockMvc mvc = mvc();
        long nonce = System.nanoTime();
        String sku = "UX_AV_" + nonce;
        String barcode = String.valueOf(nonce).substring(1, 13);
        createProduct(mvc, "{\"sku\":\"" + sku + "\",\"name\":\"Arquivado\",\"variants\":[{\"sku\":\"" + sku
                + "-A\",\"barcode\":\"" + barcode + "\"}]}");
        mvc.perform(post("/estoque/products/" + sku + "/archive")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isNoContent());

        mvc.perform(get("/estoque/products/availability").param("sku", sku + "-A").param("barcode", barcode)
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_READ)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku.livre").value(false))
                .andExpect(jsonPath("$.sku.usadoPor.sku").value(sku + "-A"))
                .andExpect(jsonPath("$.sku.usadoPor.nome").value("Arquivado"))
                .andExpect(jsonPath("$.sku.usadoPor.arquivado").value(true))
                .andExpect(jsonPath("$.barcode.livre").value(false))
                .andExpect(jsonPath("$.barcode.usadoPor.sku").value(sku + "-A"));

        mvc.perform(get("/estoque/products/availability").param("sku", "UX_LIVRE_" + nonce)
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_READ)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku.livre").value(true))
                .andExpect(jsonPath("$.sku.usadoPor").doesNotExist())
                .andExpect(jsonPath("$.barcode").doesNotExist());
    }

    @Test
    void availability_semParametro_returns_400() throws Exception {
        mvc().perform(get("/estoque/products/availability")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_READ)))
                .andExpect(status().isBadRequest());
    }

    // ── EST-F057: mesclagem ──────────────────────────────────────────────────

    @Test
    void mergeCategory_moveVinculadosELegadosEApagaOrigem() throws Exception {
        MockMvc mvc = mvc();
        long nonce = System.nanoTime();
        String origem = "Essências UX " + nonce;
        String alvo = "Essência UX " + nonce;
        long origemId = createCategory(mvc, "{\"name\":\"" + origem + "\"}");
        long alvoId = createCategory(mvc, "{\"name\":\"" + alvo + "\"}");
        String vinculado = "UX_MC_V_" + nonce;
        String legado = "UX_MC_L_" + nonce;
        createProduct(mvc, "{\"sku\":\"" + vinculado + "\",\"name\":\"Vinculado\",\"categoryId\":" + origemId + "}");
        createProduct(mvc, "{\"sku\":\"" + legado + "\",\"name\":\"Legado\",\"categoryId\":" + origemId + "}");
        // Produto legado: só o texto, sem o vínculo (anterior à V90), com outra caixa.
        jdbc.update("UPDATE product SET category_id = NULL, category = ? WHERE sku = ?",
                origem.toUpperCase(), legado);

        mvc.perform(post("/estoque/categories/" + origemId + "/merge-into/" + alvoId)
                        .with(user("gerente").authorities(ROLE_ADMIN, CATEGORY_MANAGE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.produtosMovidos").value(2));

        for (String sku : new String[] {vinculado, legado}) {
            mvc.perform(get("/estoque/products/" + sku).with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_READ)))
                    .andExpect(jsonPath("$.categoryId").value(alvoId))
                    .andExpect(jsonPath("$.category").value(alvo));
        }
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM product_category WHERE id = ?", Long.class, origemId))
                .isZero();
    }

    @Test
    void mergeCategory_nelaMesma_returns_409() throws Exception {
        MockMvc mvc = mvc();
        long id = createCategory(mvc, "{\"name\":\"UX Mesma " + System.nanoTime() + "\"}");
        mvc.perform(post("/estoque/categories/" + id + "/merge-into/" + id)
                        .with(user("gerente").authorities(ROLE_ADMIN, CATEGORY_MANAGE)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CATEGORY_MERGE_SAME"));
    }

    @Test
    void mergeCategory_alvoInexistente_returns_404() throws Exception {
        MockMvc mvc = mvc();
        long id = createCategory(mvc, "{\"name\":\"UX Sem Alvo " + System.nanoTime() + "\"}");
        mvc.perform(post("/estoque/categories/" + id + "/merge-into/999999999")
                        .with(user("gerente").authorities(ROLE_ADMIN, CATEGORY_MANAGE)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("CATEGORY_NOT_FOUND"));
    }

    @Test
    void mergeBrand_moveProdutosEApagaOrigem() throws Exception {
        MockMvc mvc = mvc();
        long nonce = System.nanoTime();
        long origemId = createBrand(mvc, "zigy " + nonce);
        long alvoId = createBrand(mvc, "Ziggy " + nonce);
        String sku = "UX_MB_" + nonce;
        createProduct(mvc, "{\"sku\":\"" + sku + "\",\"name\":\"Com marca\",\"brandId\":" + origemId + "}");

        mvc.perform(post("/estoque/brands/" + origemId + "/merge-into/" + alvoId)
                        .with(user("gerente").authorities(ROLE_ADMIN, BRAND_MANAGE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.produtosMovidos").value(1));

        mvc.perform(get("/estoque/products/" + sku).with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_READ)))
                .andExpect(jsonPath("$.brandId").value(alvoId))
                .andExpect(jsonPath("$.brand").value("Ziggy " + nonce));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM product_brand WHERE id = ?", Long.class, origemId))
                .isZero();
    }

    // ── EST-F060: busca e marcação de categoria ─────────────────────────────

    @Test
    void categorias_buscaPorNomeEMarcacaoDeEssencia() throws Exception {
        MockMvc mvc = mvc();
        String nome = "UX Busca Essência " + System.nanoTime();
        createCategory(mvc, "{\"name\":\"" + nome + "\",\"essencia\":true}");

        mvc.perform(get("/estoque/categories").param("search", nome.toLowerCase())
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_READ)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(1))
                .andExpect(jsonPath("$.content[0].name").value(nome))
                .andExpect(jsonPath("$.content[0].essencia").value(true));
    }
}
