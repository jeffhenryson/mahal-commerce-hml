package com.cernecommerce.adapter.in.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@code createdAt}, {@code vendidos30d} e {@code imageUrl} da variação nas respostas de produto
 * (PROMPT_BACKEND_BUSCA_PRODUTOS §7, fatia F). A conta das vendas está em {@code CatalogoListaJdbcIT}.
 */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class DadosVariacaoIT {

    private static final SimpleGrantedAuthority ROLE_ADMIN = new SimpleGrantedAuthority("ROLE_ADMIN");
    private static final SimpleGrantedAuthority PRODUCT_READ = new SimpleGrantedAuthority("ESTOQUE_PRODUCT_READ");
    private static final SimpleGrantedAuthority PRODUCT_MANAGE = new SimpleGrantedAuthority("ESTOQUE_PRODUCT_MANAGE");

    @Autowired
    private WebApplicationContext context;

    private final String token = "DV" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

    @Test
    void camposDaVariacao_noCadastroNoPatchNoDetalheENaLista() throws Exception {
        MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        String sku = token + "-P";
        mvc.perform(post("/estoque/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"" + sku + "\",\"name\":\"" + token + " Essência\",\"variants\":["
                                + "{\"sku\":\"" + sku + "-UVA\",\"attributes\":[{\"type\":\"Sabor\",\"value\":\"Uva\"}]},"
                                + "{\"sku\":\"" + sku + "-KIWI\",\"attributes\":[{\"type\":\"Sabor\",\"value\":\"Kiwi\"}]}"
                                + "]}")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.variants", hasSize(2)))
                .andExpect(jsonPath("$.variants[*].createdAt", everyItem(notNullValue())))
                .andExpect(jsonPath("$.variants[0].vendidos30d").isNumber());

        mvc.perform(patch("/estoque/products/" + sku + "/variants/" + sku + "-UVA")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"imageUrl\":\"https://img/uva.png\"}")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.variants[0].createdAt").isNotEmpty())
                .andExpect(jsonPath("$.variants[1].createdAt").isNotEmpty());

        mvc.perform(get("/estoque/products/" + sku).with(user("caixa").authorities(PRODUCT_READ)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.variants[?(@.sku == '" + sku + "-UVA')].imageUrl",
                        contains("https://img/uva.png")))
                .andExpect(jsonPath("$.variants[0].createdAt").isNotEmpty())
                .andExpect(jsonPath("$.variants[1].vendidos30d").isNumber());

        // A lista pelo motor do catálogo (com busca).
        mvc.perform(get("/estoque/products").param("search", token).param("sort", "RELEVANCIA")
                        .with(user("caixa").authorities(PRODUCT_READ)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].variants", hasSize(2)))
                .andExpect(jsonPath("$.content[0].variants[0].createdAt").isNotEmpty())
                .andExpect(jsonPath("$.content[0].variants[0].vendidos30d").isNumber());
    }
}
