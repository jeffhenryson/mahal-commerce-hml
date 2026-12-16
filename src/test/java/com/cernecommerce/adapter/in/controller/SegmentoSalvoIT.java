package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.core.domain.model.crm.AutomationDelivery;
import com.cernecommerce.core.domain.model.crm.CampaignAutomation;
import com.cernecommerce.core.domain.model.crm.CampaignChannel;
import com.cernecommerce.core.domain.model.crm.CampaignTrigger;
import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.ports.in.SegmentoSalvoUseCase;
import com.cernecommerce.core.ports.out.crm.CampaignAutomationRepository;
import com.cernecommerce.core.ports.out.crm.CustomerRepository;
import com.jayway.jsonpath.JsonPath;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Segmentos salvos de ponta a ponta (PROMPT_BACKEND_CRM_FICHAS, fatia E). Desfeito pelo rollback. */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class SegmentoSalvoIT {

    private static final String READ = "CRM_CUSTOMER_READ";
    private static final String MANAGE = "CRM_SEGMENT_MANAGE";
    private static final String URL = "/crm/segmentos-salvos";

    @Autowired WebApplicationContext context;
    @Autowired CustomerRepository customers;
    @Autowired CampaignAutomationRepository automations;
    @Autowired SegmentoSalvoUseCase segmentos;
    @Autowired JdbcTemplate jdbc;
    @PersistenceContext EntityManager em;

    private MockMvc mvc;
    private String token;
    private Customer ana;
    private Customer bia;
    private Customer caio;

    /** Ana e Bia são de Olinda; Caio não. */
    @BeforeEach
    void cenario() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        token = "sg" + UUID.randomUUID().toString().substring(0, 8);
        ana = cliente("Ana");
        bia = cliente("Bia");
        caio = cliente("Caio");
        jdbc.update("UPDATE customers SET cidade = 'Olinda' WHERE id IN (?, ?)", ana.id(), bia.id());
        em.clear();
    }

    private Customer cliente(String nome) {
        Customer c = customers.save(Customer.create(nome + " " + token, null,
                nome.toLowerCase() + "." + token + "@teste.com", null, "Balcão"));
        em.flush();
        return c;
    }

    private ResultActions como(MockHttpServletRequestBuilder request, String... permissoes) throws Exception {
        em.flush();
        em.clear();
        return mvc.perform(request.with(user("gerente").authorities(
                Arrays.stream(permissoes).map(SimpleGrantedAuthority::new).toList())));
    }

    private static MockHttpServletRequestBuilder corpo(MockHttpServletRequestBuilder request, String nome,
            String criterios) {
        return request.contentType(MediaType.APPLICATION_JSON)
                .content("{\"nome\":\"" + nome + "\",\"criterios\":" + criterios + "}");
    }

    private Long criar(String nome, String criterios) throws Exception {
        String json = como(corpo(post(URL), nome, criterios), MANAGE).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private String deOlinda() {
        return "{\"search\":\"" + token + "\",\"cidade\":\"olinda\"}";
    }

    @Test
    void criaListaEdita_eApaga() throws Exception {
        Long id = criar("Olinda " + token, "{\"search\":\"" + token + "\",\"vip\":true,\"canal\":\"BALCAO\"}");
        String item = "$[?(@.id == " + id + ")]";
        como(get(URL), READ).andExpect(status().isOk())
                .andExpect(jsonPath(item + ".nome").value("Olinda " + token))
                .andExpect(jsonPath(item + ".criterios.vip").value("true"))
                .andExpect(jsonPath(item + ".criterios.canal[0]").value("BALCAO"))
                .andExpect(jsonPath(item + ".totalClientes").value(0));

        como(corpo(put(URL + "/" + id), "olinda " + token, deOlinda()), MANAGE).andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("olinda " + token))
                .andExpect(jsonPath("$.totalClientes").value(2))
                .andExpect(jsonPath("$.atualizadoEm").exists());

        como(delete(URL + "/" + id), MANAGE).andExpect(status().isNoContent());
        como(delete(URL + "/" + id), MANAGE).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("SEGMENT_NOT_FOUND"));
    }

    @Test
    void nomeRepetidoSemCaixa_409_eCriterioInvalido_400() throws Exception {
        criar("Sumidos " + token, deOlinda());
        Long outro = criar("Outro " + token, deOlinda());

        como(corpo(post(URL), "SUMIDOS " + token, deOlinda()), MANAGE).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("SEGMENT_NAME_TAKEN"));
        como(corpo(put(URL + "/" + outro), "sumidos " + token, deOlinda()), MANAGE).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("SEGMENT_NAME_TAKEN"));
        for (String criterios : List.of("{}", "{\"page\":1,\"vip\":true}", "{\"semComprarDias\":\"x\"}")) {
            como(corpo(post(URL), "Ruim " + token, criterios), MANAGE).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("INVALID_FILTER"));
        }
        como(corpo(post(URL), " ", deOlinda()), MANAGE).andExpect(status().isBadRequest());
    }

    @Test
    void semPermissao_403() throws Exception {
        Long id = criar("Meu " + token, deOlinda());

        como(get(URL), MANAGE).andExpect(status().isForbidden());
        como(corpo(post(URL), "X " + token, deOlinda()), READ).andExpect(status().isForbidden());
        como(corpo(put(URL + "/" + id), "X " + token, deOlinda()), READ).andExpect(status().isForbidden());
        como(delete(URL + "/" + id), READ).andExpect(status().isForbidden());
    }

    @Test
    void listaEExport_combinamPorE() throws Exception {
        String id = String.valueOf(criar("Olinda " + token, deOlinda()));

        como(get("/crm/customers").param("segmentoSalvoId", id).param("sort", "nome").param("direction", "ASC"), READ)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(ana.id()))
                .andExpect(jsonPath("$.content[1].id").value(bia.id()));
        como(get("/crm/customers").param("segmentoSalvoId", id).param("search", "bia " + token), READ)
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].id").value(bia.id()));
        como(get("/crm/customers").param("segmentoSalvoId", id).param("search", "caio " + token), READ)
                .andExpect(jsonPath("$.totalElements").value(0));
        como(get("/crm/customers").param("segmentoSalvoId", "-1"), READ).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_FILTER"));

        como(get("/crm/customers/export").param("segmentoSalvoId", id)
                .param("ids", String.valueOf(ana.id()), String.valueOf(caio.id())), "CRM_CUSTOMER_EXPORT")
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Ana " + token)))
                .andExpect(content().string(not(containsString("Bia " + token))))
                .andExpect(content().string(not(containsString("Caio " + token))));
    }

    /** Igual à lista: sem ver o fiado, o critério dele é ignorado, na conta e nos clientes. */
    @Test
    void criterioQueOUsuarioNaoPodeVer_eIgnorado() throws Exception {
        Long id = criar("Devendo " + token, "{\"search\":\"" + token + "\",\"fiadoAberto\":true}");
        String total = "$[?(@.id == " + id + ")].totalClientes";

        como(get(URL), READ).andExpect(jsonPath(total).value(3));
        como(get(URL), READ, "RECEIVABLE_READ").andExpect(jsonPath(total).value(0));
        como(get("/crm/customers").param("segmentoSalvoId", String.valueOf(id)), READ)
                .andExpect(jsonPath("$.totalElements").value(3));
        // A automação usa o segmento inteiro: ninguém deve.
        assertThat(segmentos.clientes(id, f -> f)).hasValue(List.of());
    }

    @Test
    void eDinamico_eContemOlhaUmCliente() throws Exception {
        Long id = criar("Olinda " + token, deOlinda());
        assertThat(segmentos.contem(id, ana.id())).isTrue();
        assertThat(segmentos.contem(id, caio.id())).isFalse();
        assertThat(segmentos.contem(-1L, ana.id())).isFalse();

        jdbc.update("UPDATE customers SET cidade = 'Olinda' WHERE id = ?", caio.id());
        assertThat(segmentos.contem(id, caio.id())).isTrue();
        assertThat(segmentos.clientes(id, f -> f).orElseThrow())
                .containsExactlyInAnyOrder(ana.id(), bia.id(), caio.id());
    }

    @Test
    void segmentoDeAutomacao_naoSeApaga() throws Exception {
        Long id = criar("Olinda " + token, deOlinda());
        CampaignAutomation salva = automations.save(new CampaignAutomation(null, "Promo " + token,
                CampaignTrigger.MANUAL, null, null, CampaignChannel.WHATSAPP, "Oi", true, Instant.now(),
                AutomationDelivery.webhook("https://n8n.x.com/hook", Map.of()), List.of(), id));
        em.flush();
        em.clear();
        assertThat(automations.findById(salva.id()).orElseThrow().segmentoSalvoId()).isEqualTo(id);

        como(delete(URL + "/" + id), MANAGE).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("SEGMENT_IN_USE"))
                .andExpect(jsonPath("$.message").value(containsString("Promo " + token)));

        automations.deleteById(salva.id());
        como(delete(URL + "/" + id), MANAGE).andExpect(status().isNoContent());
    }

    @Test
    void automacaoPelaApi_guardaOSegmento_eRecusaOQueNaoExiste() throws Exception {
        Long id = criar("Olinda " + token, deOlinda());
        String corpo = "{\"nome\":\"Promo\",\"gatilho\":\"MANUAL\",\"canal\":\"WHATSAPP\",\"template\":\"Oi\","
                + "\"webhookUrl\":\"https://n8n.x.com/hook\",\"segmentoSalvoId\":%s}";

        como(post("/crm/automacoes").contentType(MediaType.APPLICATION_JSON).content(corpo.formatted(id)),
                "AUTOMATION_MANAGE").andExpect(status().isCreated())
                .andExpect(jsonPath("$.segmentoSalvoId").value(id));
        como(post("/crm/automacoes").contentType(MediaType.APPLICATION_JSON).content(corpo.formatted(-1)),
                "AUTOMATION_MANAGE").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_AUTOMATION"))
                .andExpect(jsonPath("$.message").value(containsString("segmento salvo -1")));
    }
}
