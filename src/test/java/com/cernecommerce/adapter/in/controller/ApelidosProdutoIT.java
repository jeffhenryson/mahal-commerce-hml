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
import static org.hamcrest.Matchers.empty;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Apelidos do produto de ponta a ponta (PROMPT_BACKEND_BUSCA_PRODUTOS §4, fatia C): cadastro, PATCH, detalhe, lista
 * e a busca pelo apelido. O MockMvc roda na thread do teste, então tudo é desfeito pelo rollback.
 */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class ApelidosProdutoIT {

    private static final SimpleGrantedAuthority ROLE_ADMIN = new SimpleGrantedAuthority("ROLE_ADMIN");
    private static final SimpleGrantedAuthority PRODUCT_READ = new SimpleGrantedAuthority("ESTOQUE_PRODUCT_READ");
    private static final SimpleGrantedAuthority PRODUCT_MANAGE = new SimpleGrantedAuthority("ESTOQUE_PRODUCT_MANAGE");

    @Autowired
    private WebApplicationContext context;

    private final String token = "AP" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

    private MockMvc mvc() {
        return MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    @Test
    void cadastro_comApelidos_devolveNaRespostaNoDetalheENaBusca() throws Exception {
        MockMvc mvc = mvc();
        String sku = token + "-F";
        mvc.perform(post("/estoque/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"" + sku + "\",\"name\":\"" + token + " Fornilho Alumínio\","
                                + "\"aliases\":[\" " + token + " Rosh \",\"" + token.toLowerCase() + " ROSH\","
                                + "\"" + token + " fornilho aluminio\"]}")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.aliases", contains(token + " Rosh")));

        mvc.perform(get("/estoque/products/" + sku).with(user("caixa").authorities(PRODUCT_READ)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aliases", contains(token + " Rosh")));

        mvc.perform(get("/estoque/products").param("search", token + " rosh").param("sort", "RELEVANCIA")
                        .with(user("caixa").authorities(PRODUCT_READ)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].sku").value(sku))
                .andExpect(jsonPath("$.content[0].aliases", contains(token + " Rosh")))
                .andExpect(jsonPath("$.content[0].busca.nota").value(5));
    }

    @Test
    void patch_substituiQuandoVem_eMantemQuandoNaoVem() throws Exception {
        MockMvc mvc = mvc();
        String sku = token + "-P";
        mvc.perform(post("/estoque/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"" + sku + "\",\"name\":\"" + token + " Piteira\",\"aliases\":[\"bocal\"]}")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isCreated());

        mvc.perform(patch("/estoque/products/" + sku).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + token + " Piteira Murano\"}")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aliases", contains("bocal")));

        mvc.perform(patch("/estoque/products/" + sku).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"aliases\":[\"boquilha\",\"ponteira\"]}")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aliases", contains("boquilha", "ponteira")));

        mvc.perform(patch("/estoque/products/" + sku).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"aliases\":[]}")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aliases", empty()));
    }

    @Test
    void apelidoInvalido_400_eNadaEGravado() throws Exception {
        MockMvc mvc = mvc();
        String sku = token + "-X";
        mvc.perform(post("/estoque/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"" + sku + "\",\"name\":\"" + token + " Carvão\",\"aliases\":[\"ok\",\"  \"]}")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("ALIAS_INVALIDO"));
        mvc.perform(get("/estoque/products/" + sku).with(user("caixa").authorities(PRODUCT_READ)))
                .andExpect(status().isNotFound());

        mvc.perform(post("/estoque/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"" + sku + "\",\"name\":\"" + token + " Carvão\",\"aliases\":[\"coco\"]}")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isCreated());
        mvc.perform(patch("/estoque/products/" + sku).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + token + " Carvão Novo\",\"aliases\":[\"" + "x".repeat(61) + "\"]}")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("ALIAS_INVALIDO"));
        mvc.perform(get("/estoque/products/" + sku).with(user("caixa").authorities(PRODUCT_READ)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(token + " Carvão"))
                .andExpect(jsonPath("$.aliases", contains("coco")));
    }
}
