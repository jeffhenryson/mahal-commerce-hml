package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.ports.in.CrmUseCase;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import java.util.Arrays;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** V231 — quem vê o quê de um cliente "de olho", de ponta a ponta com banco. */
@SpringBootTest
@ActiveProfiles("dev")
class ClienteAtencaoControllerSecurityTest {

    private static final String READ = "CRM_CUSTOMER_ATENCAO_READ";
    private static final String MANAGE = "CRM_CUSTOMER_ATENCAO_MANAGE";
    private static final String CRM_READ = "CRM_CUSTOMER_READ";
    private static final String DESCRICAO = "Levou duas essências sem pagar; visto na câmera.";

    @Autowired
    private WebApplicationContext context;
    @Autowired
    private CrmUseCase crm;

    private MockMvc mockMvc;

    @BeforeEach
    void setup() {
        mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    private Customer cliente(String nome) {
        return crm.createCustomer(nome, null, "atencao_" + System.nanoTime() + "@example.com", null, null);
    }

    private ResultActions como(MockHttpServletRequestBuilder request, String... authorities) throws Exception {
        return mockMvc.perform(request.with(user("operador").authorities(
                Arrays.stream(authorities).map(SimpleGrantedAuthority::new).toList())));
    }

    private static MockHttpServletRequestBuilder json(MockHttpServletRequestBuilder request, String body) {
        return request.contentType(MediaType.APPLICATION_JSON).content(body);
    }

    private static String url(Customer c) {
        return "/crm/customers/" + c.id() + "/atencao";
    }

    private void marcar(Customer c, String nivel) throws Exception {
        como(json(put(url(c)), "{\"nivel\":\"" + nivel + "\",\"motivo\":\"FURTO\",\"descricao\":\"" + DESCRICAO
                + "\",\"orientacao\":\"Chamar o gerente\"}"), MANAGE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atual.nivel").value(nivel))
                .andExpect(jsonPath("$.atual.descricao").value(DESCRICAO));
    }

    @Test
    void semPermissao_403_masVeOResumoNaFicha() throws Exception {
        Customer c = cliente("Operador Ve Selo");
        marcar(c, "SUSPEITO");

        como(get(url(c)), CRM_READ).andExpect(status().isForbidden());
        como(json(put(url(c)), "{}"), READ).andExpect(status().isForbidden());
        como(json(post(url(c) + "/ocorrencias"), "{}"), READ).andExpect(status().isForbidden());
        como(json(post(url(c) + "/remover"), "{}"), READ).andExpect(status().isForbidden());

        como(get("/crm/customers/" + c.id()), CRM_READ)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atencao.nivel").value("SUSPEITO"))
                .andExpect(jsonPath("$.atencao.orientacao").value("Chamar o gerente"))
                .andExpect(jsonPath("$.atencao.descricao").doesNotExist());
    }

    @Test
    void semMarcacao_oCampoNaoAparece() throws Exception {
        Customer c = cliente("Sem Marcacao");

        como(get("/crm/customers/" + c.id()), CRM_READ).andExpect(status().isOk())
                .andExpect(jsonPath("$.atencao").doesNotExist());
        como(get(url(c)), READ).andExpect(status().isOk()).andExpect(jsonPath("$.atual").isEmpty());
    }

    @Test
    void soLeitura_recebeDescricoesVazias() throws Exception {
        Customer c = cliente("So Leitura");
        marcar(c, "OBSERVAR");
        como(json(post(url(c) + "/ocorrencias"), "{\"ocorridoEm\":\"2026-12-01T21:10\",\"descricao\":\"" + DESCRICAO
                + "\",\"valorEstimado\":59.8,\"novoNivel\":\"CONFIRMADO\"}"), MANAGE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atual.nivel").value("CONFIRMADO"))
                .andExpect(jsonPath("$.ocorrencias[0].ocorridoEm").value("2026-12-01T21:10:00"))
                .andExpect(jsonPath("$.ocorrencias[0].descricao").value(DESCRICAO));

        como(get(url(c)), READ).andExpect(status().isOk())
                .andExpect(jsonPath("$.atual.descricao").value(""))
                .andExpect(jsonPath("$.ocorrencias[0].descricao").value(""));
    }

    @Test
    void descricaoCurta_400ComMensagem() throws Exception {
        como(json(put(url(cliente("Curta"))),
                "{\"nivel\":\"OBSERVAR\",\"motivo\":\"OUTRO\",\"descricao\":\"curta\"}"), MANAGE)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_ATENCAO"));
    }

    @Test
    void remover_mantemOcorrenciasEEntraNoHistorico() throws Exception {
        Customer c = cliente("Removido");
        como(json(post(url(c) + "/ocorrencias"), "{\"ocorridoEm\":\"2026-12-01T21:10\",\"descricao\":\"" + DESCRICAO
                + "\"}"), MANAGE).andExpect(status().isOk()).andExpect(jsonPath("$.atual.nivel").value("OBSERVAR"));

        como(json(post(url(c) + "/remover"), "{\"motivo\":\"Era engano\"}"), MANAGE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atual").isEmpty())
                .andExpect(jsonPath("$.ocorrencias", hasSize(1)))
                .andExpect(jsonPath("$.remocoes[0].motivoRemocao").value("Era engano"));
    }

    @Test
    void filtro_valeSoParaQuemPodeVerAAtencao() throws Exception {
        // Sem busca textual: o H2 do perfil dev não tem unaccent.
        Customer marcado = cliente("Filtro Marcado");
        Customer livre = cliente("Filtro Livre");
        marcar(marcado, "CONFIRMADO");
        String lista = "/crm/customers?atencao=CONFIRMADO&size=100";

        como(get(lista), CRM_READ, READ).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.id == " + marcado.id() + ")]", hasSize(1)))
                .andExpect(jsonPath("$.content[?(@.id == " + livre.id() + ")]", hasSize(0)));
        como(get(lista), CRM_READ).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[?(@.id == " + livre.id() + ")]", hasSize(1)));
    }
}
