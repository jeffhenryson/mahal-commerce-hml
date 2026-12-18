package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.config.WhatsappConnectionStatus;
import com.cernecommerce.core.domain.model.config.WhatsappCredentials;
import com.cernecommerce.core.domain.model.config.WhatsappSendResult;
import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.crm.PadraoDeCompra;
import com.cernecommerce.core.ports.in.CashbackUseCase;
import com.cernecommerce.core.ports.in.CustomerDeletionUseCase;
import com.cernecommerce.core.ports.in.WhatsappIntegrationUseCase;
import com.cernecommerce.core.ports.out.crm.CustomerRepository;
import com.cernecommerce.core.ports.out.notification.WhatsappPort;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.CacheManager;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Configuração, presente e envio pela API (PROMPT_BACKEND_CRM_OPORTUNIDADES, fatia E).
 * {@link OportunidadeConfigPostgresIT} repete tudo no Postgres.
 */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class OportunidadeConfigIT {

    private static final String[] TUDO = {"CRM_CUSTOMER_READ", "CRM_CONTACT_SEND", "CRM_OPORTUNIDADES_MANAGE",
            "CASHBACK_READ", "RECEIVABLE_READ", "CRM_CUSTOMER_ATENCAO_READ"};
    private static final ObjectMapper JSON = new ObjectMapper();

    @Autowired WebApplicationContext context;
    @Autowired CustomerRepository customers;
    @Autowired CashbackUseCase cashback;
    @Autowired CustomerDeletionUseCase exclusao;
    @Autowired CacheManager caches;
    @Autowired JdbcTemplate jdbc;
    @PersistenceContext EntityManager em;
    @MockitoBean WhatsappPort whatsapp;
    @MockitoBean WhatsappIntegrationUseCase integracao;

    private MockMvc mvc;
    private String token;

    @BeforeEach
    void cenario() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        token = "oc" + UUID.randomUUID().toString().substring(0, 8);
        when(integracao.connectionStatus()).thenReturn(WhatsappConnectionStatus.up());
        when(integracao.activeCredentials()).thenReturn(Optional.of(new WhatsappCredentials("123", "segredo")));
        when(whatsapp.sendTemplate(any(), any(), any(), any(), any(), any())).thenReturn(WhatsappSendResult.ok("w"));
    }

    /** O rollback não desfaz o cache de system_config. */
    @AfterEach
    void limparCache() {
        caches.getCacheNames().forEach(nome -> caches.getCache(nome).clear());
    }

    private Long cliente(String nome, boolean comCpf, MonthDay aniversario) {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        Long id = customers.save(Customer.create(nome + " " + token, "859" + r.nextLong(10_000_000L, 99_999_999L),
                null, comCpf ? String.valueOf(r.nextLong(10_000_000_000L, 99_999_999_999L)) : null, "Balcão")
                .withAniversario(aniversario)).id();
        em.flush();
        return id;
    }

    private static MonthDay hoje() {
        return MonthDay.from(LocalDate.now(PadraoDeCompra.ZONA_LOJA));
    }

    private ResultActions chamar(MockHttpServletRequestBuilder request, String... permissoes) throws Exception {
        em.flush();
        em.clear();
        return mvc.perform(request.with(user("maria").authorities(
                Arrays.stream(permissoes).map(SimpleGrantedAuthority::new).toList())));
    }

    private static ObjectNode json(ResultActions r) throws Exception {
        return (ObjectNode) JSON.readTree(r.andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
    }

    private ObjectNode config() throws Exception {
        return json(chamar(get("/crm/oportunidades/config"), TUDO));
    }

    private ResultActions salvar(JsonNode config, String... permissoes) throws Exception {
        return chamar(put("/crm/oportunidades/config").contentType(MediaType.APPLICATION_JSON)
                .content(config.toString()), permissoes);
    }

    private void presenteAtivo() throws Exception {
        ObjectNode c = config();
        ((ObjectNode) c.get("presente")).put("ativo", true).put("valor", 12.5).put("validadeDias", 10);
        salvar(c, TUDO).andExpect(status().isOk());
    }

    private void template(String oportunidade, String texto) throws Exception {
        ObjectNode c = config();
        ((ArrayNode) c.withArray("modelos")).removeAll().addObject().put("oportunidade", oportunidade)
                .put("texto", texto).put("templateMeta", "loja_mensagem");
        salvar(c, TUDO).andExpect(status().isOk());
    }

    private ResultActions registrar(String chave, String oportunidade, String canal, boolean presente, Long... ids)
            throws Exception {
        return chamar(post("/crm/contatos").contentType(MediaType.APPLICATION_JSON).content("""
                {"chave": "%s", "oportunidade": "%s", "canal": "%s", "customerIds": %s, "presente": %s}
                """.formatted(chave, oportunidade, canal, Arrays.toString(ids), presente)), TUDO);
    }

    private JsonNode parabens(Long... ids) throws Exception {
        return json(registrar(UUID.randomUUID().toString(), "aniversariantes", "WHATSAPP_LINK", true, ids));
    }

    private BigDecimal saldo(Long cliente) {
        return cashback.getCustomerBalance(cliente).available();
    }

    private long contar(String deOnde, Object... args) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + deOnde, Long.class, args);
    }

    // ------------------------------------------------------------------------------------------------
    // Configuração
    // ------------------------------------------------------------------------------------------------

    @Test
    void config_padrao_salvaELeDeVolta_eMudaAsListas() throws Exception {
        Long ana = cliente("Ana", false, null);
        jdbc.update("UPDATE customers SET cadastrado_em = ? WHERE id = ?",
                Timestamp.from(Instant.now().minus(Duration.ofDays(5))), ana);
        ObjectNode c = config();
        assertThat(c.at("/limites/resgatarDiasMin").asInt()).isEqualTo(15);
        assertThat(c.at("/presente/ativo").asBoolean()).isFalse();
        assertThat(nuncaCompraram()).isZero();

        ((ObjectNode) c.get("limites")).put("nuncaCompraramDias", 2).put("resgatarFatorIntervalo", 2.5);
        ((ArrayNode) c.withArray("modelos")).addObject().put("oportunidade", "resgatar").put("texto", " Oi, {nome}! ")
                .putNull("templateMeta");
        salvar(c, TUDO).andExpect(status().isOk());

        ObjectNode depois = config();
        assertThat(depois.at("/limites/resgatarFatorIntervalo").decimalValue()).isEqualByComparingTo("2.5");
        assertThat(depois.at("/modelos/0/texto").asText()).isEqualTo("Oi, {nome}!");
        assertThat(depois.at("/modelos/0/templateIdioma").asText()).isEqualTo("pt_BR");
        assertThat(nuncaCompraram()).isEqualTo(1);

        // Modelo ausente continua como estava.
        depois.withArray("modelos").removeAll();
        salvar(depois, TUDO).andExpect(status().isOk()).andExpect(jsonPath("$.modelos.length()").value(1));
    }

    private int nuncaCompraram() throws Exception {
        return json(chamar(get("/crm/customers?oportunidade=nunca-compraram&search=" + token), TUDO))
                .path("totalElements").asInt();
    }

    @Test
    void config_foraDaFaixa_variavelDesconhecida_eSemPermissao() throws Exception {
        ObjectNode c = config();
        salvar(c, "CRM_CUSTOMER_READ").andExpect(status().isForbidden());

        ObjectNode percentual = c.deepCopy();
        ((ObjectNode) percentual.get("limites")).put("quaseVipPercent", 51);
        salvar(percentual, TUDO).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("VALIDATION_ERROR"))
                .andExpect(jsonPath("$.message", containsString("quaseVipPercent")));
    }

    /** Recusado já na leitura do JSON: ausente não pode virar 0. */
    @Test
    void config_campoAusente_400() throws Exception {
        ObjectNode c = config();
        ((ObjectNode) c.get("limites")).remove("retornoDias");
        salvar(c, TUDO).andExpect(status().isBadRequest());
    }

    @Test
    void config_variavelDesconhecida_400() throws Exception {
        ObjectNode c = config();
        ((ArrayNode) c.withArray("modelos")).addObject().put("oportunidade", "resgatar").put("texto", "Use {cupom}");
        salvar(c, TUDO).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message", containsString("{cupom}")));
    }

    // ------------------------------------------------------------------------------------------------
    // Presente
    // ------------------------------------------------------------------------------------------------

    @Test
    void presente_umPorAno_soComCpf_eNaData() throws Exception {
        presenteAtivo();
        Long ana = cliente("Ana", true, hoje());
        Long semCpf = cliente("Bia", false, hoje());
        Long outraData = cliente("Caio", true, MonthDay.from(LocalDate.now().plusMonths(3)));
        String chave = UUID.randomUUID().toString();

        JsonNode r = json(registrar(chave, "aniversariantes", "COPIADO", true, ana, semCpf, outraData));
        assertThat(r.findValuesAsText("presente")).containsExactly("CONCEDIDO", "SEM_CPF", "FORA_DA_DATA");
        assertThat(saldo(ana)).isEqualByComparingTo("12.50");

        // A mesma chave não credita de novo; outra chave também não.
        assertThat(json(registrar(chave, "aniversariantes", "COPIADO", true, ana, semCpf, outraData))).isEqualTo(r);
        assertThat(parabens(ana).at("/registrados/0/presente").asText()).isEqualTo("JA_RECEBEU");
        assertThat(saldo(ana)).isEqualByComparingTo("12.50");
        assertThat(contar("cashback_entry WHERE customer_id IN (?, ?, ?)", ana, semCpf, outraData)).isEqualTo(1);
    }

    @Test
    void presente_noExtrato_eNaLinhaDoTempo() throws Exception {
        presenteAtivo();
        Long ana = cliente("Ana", true, hoje());
        parabens(ana);

        chamar(get("/crm/customers/" + ana + "/cashback/por-pedido"), TUDO)
                .andExpect(jsonPath("$.content[0].motivo").value("Presente de aniversário"))
                .andExpect(jsonPath("$.content[0].orderId").isEmpty())
                .andExpect(jsonPath("$.content[0].expiraEm").isNotEmpty());
        chamar(get("/crm/customers/" + ana + "/timeline?tipo=CASHBACK"), TUDO)
                .andExpect(jsonPath("$.itens[0].titulo").value("Ganhou presente de aniversário"));
        chamar(get("/cashback/customers/" + ana + "/entries"), TUDO)
                .andExpect(jsonPath("$.content[0].reason").value("BIRTHDAY_GIFT"));
    }

    @Test
    void desfazer_estornaOPresente_eLiberaOAno() throws Exception {
        presenteAtivo();
        Long ana = cliente("Ana", true, hoje());
        long contato = parabens(ana).at("/registrados/0/contatoId").asLong();

        chamar(delete("/crm/contatos/" + contato), TUDO).andExpect(status().isNoContent());
        em.flush();
        assertThat(saldo(ana)).isEqualByComparingTo("0");
        chamar(get("/crm/customers/" + ana + "/timeline?tipo=CASHBACK"), TUDO)
                .andExpect(jsonPath("$.itens.length()").value(2));
        assertThat(parabens(ana).at("/registrados/0/presente").asText()).isEqualTo("CONCEDIDO");
    }

    @Test
    void desfazer_comPresenteUsado_oPresenteFica() throws Exception {
        presenteAtivo();
        Long ana = cliente("Ana", true, hoje());
        long contato = parabens(ana).at("/registrados/0/contatoId").asLong();
        Long presente = jdbc.queryForObject("SELECT presente_entry_id FROM customer_contact WHERE id = ?", Long.class,
                contato);
        // Só a alocação interessa; entry_id seria o do resgate.
        jdbc.update("INSERT INTO cashback_redemption_allocation (entry_id, earned_entry_id, amount, created_at)"
                + " VALUES (?, ?, 5, ?)", presente, presente, Timestamp.from(Instant.now()));

        chamar(delete("/crm/contatos/" + contato), TUDO).andExpect(status().isNoContent());
        assertThat(contar("cashback_entry WHERE reverses_entry_id = ?", presente)).isZero();
        assertThat(parabens(ana).at("/registrados/0/presente").asText()).isEqualTo("JA_RECEBEU");
    }

    @Test
    void presente_inativo_409() throws Exception {
        registrar(UUID.randomUUID().toString(), "aniversariantes", "WHATSAPP_LINK", true, cliente("Ana", true, hoje()))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("GIFT_NOT_AVAILABLE"));
    }

    @Test
    void presente_emOutraOportunidade_400() throws Exception {
        registrar(UUID.randomUUID().toString(), "resgatar", "WHATSAPP_LINK", true, cliente("Ana", true, hoje()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void exclusaoDoPerfil_zeraOPresente() throws Exception {
        presenteAtivo();
        Long ana = cliente("Ana", true, hoje());
        parabens(ana);
        em.flush();
        em.clear();

        exclusao.deleteCustomer(ana);
        em.flush();
        assertThat(saldo(ana)).isEqualByComparingTo("0");
        assertThat(contar("customer_birthday_gift WHERE customer_id = ?", ana)).isZero();
    }

    // ------------------------------------------------------------------------------------------------
    // Envio pela API
    // ------------------------------------------------------------------------------------------------

    @Test
    void api_enviaOTextoDaLoja_eRepetirAChaveNaoReenvia() throws Exception {
        template("aniversariantes", "Parabéns, {nome}!\nVocê tem {saldo_cashback}.");
        presenteAtivo();
        Long ana = cliente("ana", true, hoje());
        String numero = "55" + customers.findById(ana).orElseThrow().contato();
        String chave = UUID.randomUUID().toString();

        JsonNode r = json(registrar(chave, "aniversariantes", "WHATSAPP_API", true, ana));
        assertThat(r.path("registrados")).hasSize(1);
        assertThat(json(registrar(chave, "aniversariantes", "WHATSAPP_API", true, ana))).isEqualTo(r);
        // O presente já entra no saldo da mensagem.
        verify(whatsapp, times(1)).sendTemplate("123", "segredo", numero, "loja_mensagem", "pt_BR",
                List.of("Parabéns, Ana! Você tem R$ 12,50."));
    }

    @Test
    void api_quemFalhou_naoFicaContatado_nemComOPresente() throws Exception {
        template("aniversariantes", "Parabéns, {nome}!");
        presenteAtivo();
        Long ana = cliente("Ana", true, hoje());
        Long bia = cliente("Bia", true, hoje());
        when(whatsapp.sendTemplate(any(), any(), any(), any(), any(), eq(List.of("Parabéns, Bia!"))))
                .thenReturn(WhatsappSendResult.failed("número inválido"));

        JsonNode r = json(registrar(UUID.randomUUID().toString(), "aniversariantes", "WHATSAPP_API", true, ana, bia));
        assertThat(r.at("/registrados/0/customerId").asLong()).isEqualTo(ana);
        assertThat(r.at("/ignorados/0/customerId").asLong()).isEqualTo(bia);
        assertThat(r.at("/ignorados/0/motivo").asText()).isEqualTo("FALHA_ENVIO");
        em.flush();
        assertThat(contar("customer_contact WHERE customer_id = ?", bia)).isZero();
        assertThat(contar("customer_birthday_gift WHERE customer_id = ?", bia)).isZero();
        assertThat(saldo(bia)).isEqualByComparingTo("0");
        assertThat(saldo(ana)).isEqualByComparingTo("12.50");
    }

    @Test
    void api_canalDesconectado_409() throws Exception {
        template("resgatar", "Oi, {nome}!");
        when(integracao.connectionStatus()).thenReturn(WhatsappConnectionStatus.disconnected("token vencido"));
        registrar(UUID.randomUUID().toString(), "resgatar", "WHATSAPP_API", false, cliente("Ana", false, null))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("CHANNEL_OFFLINE"));
    }
}
