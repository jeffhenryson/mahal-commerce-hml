package com.cernecommerce.adapter.in.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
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

import java.util.Random;

import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Sinônimos de busca de ponta a ponta (PROMPT_BACKEND_BUSCA_PRODUTOS §5, fatia D): o cadastro, as permissões e a
 * busca do catálogo usando o sinônimo. O MockMvc roda na thread do teste, então tudo é desfeito pelo rollback.
 */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class BuscaSinonimosIT {

    private static final SimpleGrantedAuthority ROLE_ADMIN = new SimpleGrantedAuthority("ROLE_ADMIN");
    private static final SimpleGrantedAuthority PRODUCT_READ = new SimpleGrantedAuthority("ESTOQUE_PRODUCT_READ");
    private static final SimpleGrantedAuthority PRODUCT_MANAGE = new SimpleGrantedAuthority("ESTOQUE_PRODUCT_MANAGE");

    @Autowired
    private WebApplicationContext context;

    private final ObjectMapper json = new ObjectMapper();

    /** Só letras: o termo do sinônimo é uma palavra, e a raiz não pode cortar o fim. */
    private final String token = letras(8);

    private static String letras(int n) {
        Random r = new Random();
        StringBuilder sb = new StringBuilder("zq");
        for (int i = 0; i < n; i++) {
            sb.append((char) ('a' + r.nextInt(26)));
        }
        return sb.append('x').toString();
    }

    private MockMvc mvc() {
        return MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private long criar(MockMvc mvc, String corpo) throws Exception {
        String r = mvc.perform(post("/estoque/busca/sinonimos").contentType(MediaType.APPLICATION_JSON).content(corpo)
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return json.readTree(r).get("id").asLong();
    }

    @Test
    void crud_eRegras() throws Exception {
        MockMvc mvc = mvc();
        long id = criar(mvc, "{\"termo\":\" " + token.toUpperCase() + " \",\"expandePara\":[\"Narguilé\",\"NARGUILE\"]}");

        // GET: qualquer usuário logado, sem permissão de estoque.
        mvc.perform(get("/estoque/busca/sinonimos").with(user("vendedor")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + id + ")].termo", contains(token.toUpperCase())))
                .andExpect(jsonPath("$[?(@.id == " + id + ")].expandePara[0]", contains("narguile")))
                .andExpect(jsonPath("$[?(@.id == " + id + ")].criadoPor", contains("gerente")));

        // Mesmo termo normalizado: 409.
        mvc.perform(post("/estoque/busca/sinonimos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"termo\":\"" + token + "\",\"expandePara\":[\"outro\"]}")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("SINONIMO_DUPLICADO"));

        // Expansão igual ao termo: 400.
        mvc.perform(post("/estoque/busca/sinonimos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"termo\":\"" + token + "b\",\"expandePara\":[\"" + token + "B\"]}")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("SINONIMO_INVALIDO"));

        // Escrita sem ESTOQUE_PRODUCT_MANAGE: 403.
        mvc.perform(post("/estoque/busca/sinonimos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"termo\":\"" + token + "c\",\"expandePara\":[\"x\"]}")
                        .with(user("vendedor").authorities(PRODUCT_READ)))
                .andExpect(status().isForbidden());

        mvc.perform(put("/estoque/busca/sinonimos/" + id).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"termo\":\"" + token + "\",\"expandePara\":[\"fornilho\",\"rosh\"]}")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.expandePara", contains("fornilho", "rosh")));

        mvc.perform(delete("/estoque/busca/sinonimos/" + id)
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/estoque/busca/sinonimos/" + id)
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("SINONIMO_NAO_ENCONTRADO"));
    }

    @Test
    void buscaDoCatalogo_usaOSinonimo_eDevolveSinonimosAplicados() throws Exception {
        MockMvc mvc = mvc();
        // O produto não tem o termo em lugar nenhum: só acha pelo sinônimo.
        String alvo = letras(8);
        String sku = alvo.toUpperCase() + "-N";
        String nome = alvo + " Aladin";
        mvc.perform(post("/estoque/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"" + sku + "\",\"name\":\"" + nome + "\"}")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isCreated());

        mvc.perform(get("/estoque/products").param("search", token).param("sort", "RELEVANCIA")
                        .param("aproximada", "false")
                        .with(user("caixa").authorities(PRODUCT_READ)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));

        criar(mvc, "{\"termo\":\"" + token + "\",\"expandePara\":[\"" + alvo + "\"]}");

        mvc.perform(get("/estoque/products").param("search", token).param("sort", "RELEVANCIA")
                        .with(user("caixa").authorities(PRODUCT_READ)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].sku").value(sku))
                .andExpect(jsonPath("$.content[0].busca.termosCasados", contains(token, alvo)))
                .andExpect(jsonPath("$.content[0].busca.nota").value(3))
                .andExpect(jsonPath("$.sinonimosAplicados[0].termo").value(token))
                .andExpect(jsonPath("$.sinonimosAplicados[0].expandiuPara", contains(alvo)));
    }
}
