package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.core.ports.in.BuscaEventosUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.Random;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Registro de buscas e relatório de termos sem resultado de ponta a ponta (PROMPT_BACKEND_BUSCA_PRODUTOS §6,
 * fatia E). O MockMvc roda na thread do teste, então tudo é desfeito pelo rollback.
 */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class BuscaEventosIT {

    private static final SimpleGrantedAuthority ROLE_ADMIN = new SimpleGrantedAuthority("ROLE_ADMIN");
    private static final SimpleGrantedAuthority PRODUCT_MANAGE = new SimpleGrantedAuthority("ESTOQUE_PRODUCT_MANAGE");

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private BuscaEventosUseCase eventos;

    /** Só letras: termo e usuário únicos por teste (o limite por minuto é por usuário e fica em memória). */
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

    private void evento(MockMvc mvc, String usuario, String corpo) throws Exception {
        mvc.perform(post("/estoque/busca/eventos").contentType(MediaType.APPLICATION_JSON).content(corpo)
                        .with(user(usuario)))
                .andExpect(status().isNoContent());
    }

    private int linhas(String termoNorm) {
        Integer n = jdbc.queryForObject("SELECT COUNT(*) FROM search_log WHERE termo_norm = ?", Integer.class,
                termoNorm);
        return n == null ? 0 : n;
    }

    @Test
    void registro_qualquerLogado_eDescartesCom204() throws Exception {
        MockMvc mvc = mvc();
        String vendedor = "vend-" + token;
        evento(mvc, vendedor, "{\"termo\":\"" + token + " seda\",\"tela\":\"PDV\",\"tipo\":\"SEM_RESULTADO\","
                + "\"resultados\":0}");
        assertThat(linhas(token + " seda")).isEqualTo(1);

        // Telefone, termo curto: 204 e nada gravado.
        evento(mvc, vendedor, "{\"termo\":\"11987654321\",\"tela\":\"PDV\",\"tipo\":\"SEM_RESULTADO\"}");
        evento(mvc, vendedor, "{\"termo\":\"a\",\"tela\":\"PDV\",\"tipo\":\"SEM_RESULTADO\"}");
        assertThat(linhas("11987654321")).isZero();

        // Tela ou tipo fora da lista: 400 INVALID_FILTER.
        mvc.perform(post("/estoque/busca/eventos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"termo\":\"" + token + "\",\"tela\":\"BALCAO\",\"tipo\":\"SEM_RESULTADO\"}")
                        .with(user(vendedor)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_FILTER"));
        mvc.perform(post("/estoque/busca/eventos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"termo\":\"" + token + "\",\"tela\":\"PDV\"}")
                        .with(user(vendedor)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_FILTER"));

        // Sem login: 401.
        mvc.perform(post("/estoque/busca/eventos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"termo\":\"" + token + "\",\"tela\":\"PDV\",\"tipo\":\"SEM_RESULTADO\"}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void relatorio_agrupaPorTermo_comTelasSkusGrafiaSinonimoEAchaHoje() throws Exception {
        MockMvc mvc = mvc();
        String usuario = "rel-" + token;
        String outro = token + "b";
        // 3 eventos de token (2 no PDV, 1 no catálogo, 2 cliques), a grafia mais recente em maiúsculas.
        evento(mvc, usuario, "{\"termo\":\"" + token + "\",\"tela\":\"PDV\",\"tipo\":\"SEM_RESULTADO\"}");
        evento(mvc, usuario, "{\"termo\":\"" + token + "\",\"tela\":\"PDV\",\"tipo\":\"APROXIMADA_CLICADA\","
                + "\"resultados\":2,\"sku\":\"SKU-B\"}");
        evento(mvc, usuario, "{\"termo\":\"" + token.toUpperCase() + "\",\"tela\":\"CATALOGO\","
                + "\"tipo\":\"APROXIMADA_CLICADA\",\"resultados\":2,\"sku\":\"SKU-A\"}");
        jdbc.update("UPDATE search_log SET created_at = created_at + INTERVAL '1' SECOND WHERE termo = ?",
                token.toUpperCase());
        evento(mvc, usuario, "{\"termo\":\"" + outro + "\",\"tela\":\"KIT\",\"tipo\":\"SEM_RESULTADO\"}");

        // O termo token passa a achar um produto pelo nome; o outro ganha sinônimo para uma palavra que não existe.
        mvc.perform(post("/estoque/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"" + token.toUpperCase() + "-P\",\"name\":\"" + token + " Aladin\"}")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isCreated());
        mvc.perform(post("/estoque/busca/sinonimos").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"termo\":\"" + outro + "\",\"expandePara\":[\"" + letras(6) + "\"]}")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isCreated());

        String filtro = "$[?(@.termo == '" + token.toUpperCase() + "')]";
        mvc.perform(get("/estoque/busca/sem-resultado").param("limite", "500")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath(filtro + ".vezes", contains(3)))
                .andExpect(jsonPath(filtro + ".aproximadasClicadas", contains(2)))
                .andExpect(jsonPath(filtro + ".telas[0]", contains("PDV")))
                .andExpect(jsonPath(filtro + ".telas[1]", contains("CATALOGO")))
                .andExpect(jsonPath(filtro + ".temSinonimo", contains(false)))
                .andExpect(jsonPath(filtro + ".achaHoje", contains(true)))
                .andExpect(jsonPath("$[?(@.termo == '" + outro + "')].temSinonimo", contains(true)))
                // O sinônimo existe, mas a expansão não acha produto nenhum.
                .andExpect(jsonPath("$[?(@.termo == '" + outro + "')].achaHoje", contains(false)));

        // Filtro por tela: só o KIT.
        mvc.perform(get("/estoque/busca/sem-resultado").param("tela", "KIT").param("limite", "500")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isOk())
                .andExpect(jsonPath(filtro).isEmpty())
                .andExpect(jsonPath("$[?(@.termo == '" + outro + "')].vezes", contains(1)));

        // Sem ESTOQUE_PRODUCT_MANAGE: 403. Datas invertidas: 400.
        mvc.perform(get("/estoque/busca/sem-resultado").with(user(usuario)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/estoque/busca/sem-resultado").param("de", "2026-12-10").param("ate", "2026-12-09")
                        .with(user("gerente").authorities(ROLE_ADMIN, PRODUCT_MANAGE)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_FILTER"));
    }

    @Test
    void retencao_apagaSoOsComMaisDe180Dias() throws Exception {
        MockMvc mvc = mvc();
        String usuario = "ret-" + token;
        evento(mvc, usuario, "{\"termo\":\"" + token + " velho\",\"tela\":\"PDV\",\"tipo\":\"SEM_RESULTADO\"}");
        evento(mvc, usuario, "{\"termo\":\"" + token + " novo\",\"tela\":\"PDV\",\"tipo\":\"SEM_RESULTADO\"}");
        jdbc.update("UPDATE search_log SET created_at = created_at - INTERVAL '181' DAY WHERE termo_norm = ?",
                token + " velho");

        assertThat(eventos.aplicarRetencao(BuscaEventosUseCase.RETENCAO_DIAS)).isGreaterThanOrEqualTo(1);
        assertThat(linhas(token + " velho")).isZero();
        assertThat(linhas(token + " novo")).isEqualTo(1);
    }
}
