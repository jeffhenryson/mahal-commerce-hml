package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.ports.out.crm.CustomerRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.time.LocalDate;
import java.time.MonthDay;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Aniversário sem ano (V243) pela API. {@link AniversarioPostgresIT} repete no Postgres. */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class AniversarioIT {

    private static final LocalDate HOJE = LocalDate.now(ZoneId.of("America/Sao_Paulo"));
    private static final String MANAGE = "CRM_CUSTOMER_MANAGE";
    private static final String LEAD = "CRM_LEAD_CREATE";

    @Autowired WebApplicationContext context;
    @Autowired CustomerRepository customers;
    @PersistenceContext EntityManager em;

    private MockMvc mvc;
    private String email;

    @BeforeEach
    void cenario() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        // Só letras: a busca por três dígitos ou mais também olha o CPF dos outros.
        email = UUID.randomUUID().toString().replace("-", "").chars()
                .mapToObj(c -> String.valueOf((char) (Character.isDigit(c) ? c - '0' + 'g' : c)))
                .collect(java.util.stream.Collectors.joining()) + "@teste.com";
    }

    private Long cliente(LocalDate nascimento) {
        return customers.save(Customer.create("Ana", null, email, null, "Balcão").withDataNascimento(nascimento)).id();
    }

    private Customer lido(Long id) {
        em.flush();
        em.clear();
        return customers.findById(id).orElseThrow();
    }

    private ResultActions enviar(MockHttpServletRequestBuilder req, String corpo, String permissao) throws Exception {
        em.flush();
        em.clear();
        return mvc.perform(req.contentType(MediaType.APPLICATION_JSON).content(corpo)
                .with(user("operador").authorities(new SimpleGrantedAuthority(permissao))));
    }

    private String corpo(String extra) {
        return "{\"nome\":\"Ana\",\"email\":\"" + email + "\"" + extra + "}";
    }

    @Test
    void criar_soDiaEMes_aceita29deFevereiro() throws Exception {
        enviar(post("/crm/customers"), corpo(",\"aniversarioDia\":29,\"aniversarioMes\":2"), MANAGE)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.aniversarioDia").value(29))
                .andExpect(jsonPath("$.aniversarioMes").value(2))
                .andExpect(jsonPath("$.dataNascimento").doesNotExist());
    }

    @Test
    void criar_diaInexistente_sozinho_ouDiferenteDaData_400() throws Exception {
        for (String ruim : new String[] {",\"aniversarioDia\":30,\"aniversarioMes\":2", ",\"aniversarioDia\":12",
                ",\"aniversarioDia\":1,\"aniversarioMes\":13",
                ",\"aniversarioDia\":12,\"aniversarioMes\":3,\"dataNascimento\":\"1990-05-17\""}) {
            enviar(post("/crm/customers"), corpo(ruim), MANAGE).andExpect(status().isBadRequest());
        }
    }

    @Test
    void editar_dataCompletaMandaNosDois_eDiaNovoMantemOAno() throws Exception {
        Long id = cliente(null);
        enviar(put("/crm/customers/" + id), corpo(",\"dataNascimento\":\"1990-05-17\""), MANAGE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aniversarioDia").value(17))
                .andExpect(jsonPath("$.aniversarioMes").value(5));

        enviar(put("/crm/customers/" + id), corpo(",\"aniversarioDia\":18,\"aniversarioMes\":5"), MANAGE)
                .andExpect(jsonPath("$.dataNascimento").value("1990-05-18"));

        // 1990 não teve 29/02: fica só o dia e o mês.
        enviar(put("/crm/customers/" + id), corpo(",\"aniversarioDia\":29,\"aniversarioMes\":2"), MANAGE)
                .andExpect(jsonPath("$.dataNascimento").doesNotExist())
                .andExpect(jsonPath("$.aniversarioDia").value(29));

        enviar(put("/crm/customers/" + id), corpo(""), MANAGE).andExpect(jsonPath("$.aniversarioDia").value(29));
    }

    @Test
    void lead_soCompletaOQueEstaVazio() throws Exception {
        Long id = cliente(null);
        enviar(post("/crm/customers/lead"), corpo(",\"aniversarioDia\":12,\"aniversarioMes\":3"), LEAD)
                .andExpect(status().isOk());
        assertThat(lido(id).aniversario()).isEqualTo(MonthDay.of(3, 12));

        enviar(post("/crm/customers/lead"), corpo(",\"aniversarioDia\":1,\"aniversarioMes\":1"), LEAD);
        enviar(post("/crm/customers/lead"), corpo(",\"dataNascimento\":\"1990-01-01\""), LEAD);
        assertThat(lido(id).aniversario()).isEqualTo(MonthDay.of(3, 12));
        assertThat(lido(id).dataNascimento()).isNull();

        // O mesmo dia, agora com o ano, completa.
        enviar(post("/crm/customers/lead"), corpo(",\"dataNascimento\":\"1990-03-12\""), LEAD);
        assertThat(lido(id).dataNascimento()).isEqualTo(LocalDate.of(1990, 3, 12));
    }

    @Test
    void perguntaDoPdv_adiar_pedir_eResponder() throws Exception {
        Long id = cliente(null);
        String rota = "/crm/customers/" + id + "/aniversario";
        enviar(post(rota + "/adiar"), "{}", LEAD).andExpect(status().isNoContent());
        assertThat(lido(id).perguntarAniversarioApos()).isEqualTo(HOJE.plusDays(30));

        String pedir = "{\"customerIds\":[" + id + ",999999999]}";
        enviar(post("/crm/customers/aniversario/pedir"), pedir, LEAD).andExpect(status().isForbidden());
        enviar(post("/crm/customers/aniversario/pedir"), "{\"customerIds\":[]}", MANAGE)
                .andExpect(status().isBadRequest());
        enviar(post("/crm/customers/aniversario/pedir"), pedir, MANAGE).andExpect(status().isNoContent());
        assertThat(lido(id).perguntarAniversarioApos()).isNull();

        enviar(post(rota + "/adiar"), "{}", LEAD);
        enviar(post(rota), "{\"dia\":31,\"mes\":4}", LEAD).andExpect(status().isBadRequest());
        enviar(post(rota), "{\"dia\":12,\"mes\":3}", LEAD).andExpect(status().isOk())
                .andExpect(jsonPath("$.aniversarioDia").value(12))
                .andExpect(jsonPath("$.perguntarAniversarioApos").doesNotExist());
        enviar(post(rota), "{\"dia\":13,\"mes\":3}", LEAD).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("BIRTHDAY_ALREADY_SET"));
        enviar(post(rota + "/adiar"), "{}", LEAD).andExpect(status().isNoContent());
        assertThat(lido(id).perguntarAniversarioApos()).isNull();
    }

    @Test
    void filtroSemAniversario() throws Exception {
        cliente(null);
        enviar(get("/crm/customers?semAniversario=true&search=" + email), "", "CRM_CUSTOMER_READ")
                .andExpect(jsonPath("$.totalElements").value(1));
        customers.save(customers.findByEmail(email).orElseThrow().withAniversario(MonthDay.of(3, 12)));
        enviar(get("/crm/customers?semAniversario=true&search=" + email), "", "CRM_CUSTOMER_READ")
                .andExpect(jsonPath("$.totalElements").value(0));
    }

    @Test
    void app_cadastroComDiaEMes() throws Exception {
        em.flush();
        mvc.perform(post("/shop/register").contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"Ana\","
                + "\"email\":\"" + email + "\",\"password\":\"S3nha@forte\",\"aniversarioDia\":12,"
                + "\"aniversarioMes\":3}")).andExpect(status().isCreated());
        assertThat(customers.findByEmail(email).orElseThrow().aniversario()).isEqualTo(MonthDay.of(3, 12));
    }

    @Test
    void anonimizar_apagaOsTres() {
        Long id = cliente(LocalDate.of(1990, 3, 12));
        em.flush();
        customers.anonymize(id, Customer.NOME_ANONIMIZADO, java.time.Instant.now());
        assertThat(lido(id).aniversario()).isNull();
        assertThat(lido(id).dataNascimento()).isNull();
    }
}
