package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.crm.PainelOportunidades.RetornoDoCartao;
import com.cernecommerce.core.ports.in.CustomerDeletionUseCase;
import com.cernecommerce.core.ports.in.OportunidadeUseCase;
import com.cernecommerce.core.ports.in.RetornoContatoUseCase;
import com.cernecommerce.core.ports.out.crm.CustomerRepository;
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
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contatos e retorno (PROMPT_BACKEND_CRM_OPORTUNIDADES, fatia D) pela API. {@link ContatosPostgresIT} repete tudo no
 * Postgres. As compras "de volta" ficam no futuro, para os contatos serem sempre do mês corrente.
 */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class ContatosIT {

    private static final String READ = "CRM_CUSTOMER_READ";
    private static final String SEND = "CRM_CONTACT_SEND";
    private static final String[] TUDO = {READ, SEND, "CRM_CUSTOMER_MANAGE", "RECEIVABLE_READ", "CASHBACK_READ",
            "CRM_CUSTOMER_ATENCAO_READ"};

    @Autowired WebApplicationContext context;
    @Autowired RetornoContatoUseCase retornos;
    @Autowired OportunidadeUseCase oportunidades;
    @Autowired CustomerDeletionUseCase exclusao;
    @Autowired CustomerRepository customers;
    @Autowired JdbcTemplate jdbc;
    @PersistenceContext EntityManager em;

    private MockMvc mvc;
    private String token;

    @BeforeEach
    void cenario() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        token = "ct" + UUID.randomUUID().toString().substring(0, 8);
    }

    private Long cliente(String nome) {
        Long id = customers.save(Customer.create(nome + " " + token,
                "859" + ThreadLocalRandom.current().nextLong(10_000_000L, 99_999_999L), null, null, "Balcão")).id();
        em.flush();
        return id;
    }

    private static Timestamp daquiA(int dias) {
        return Timestamp.from(Instant.now().plus(Duration.ofDays(dias)));
    }

    private Long pedido(Long cliente, int daquiA, String valor) {
        String numero = UUID.randomUUID().toString().substring(0, 20);
        jdbc.update("""
                INSERT INTO sales_order (order_number, channel, status, customer_id, warehouse_code, total_amount,
                    discount_amount, cashback_redeemed, net_amount, service_fee_amount, sold_at, version)
                VALUES (?, 'MARKETPLACE', 'CONCLUIDO', ?, 'LOJA-01', ?, 0, 0, ?, 0, ?, 0)
                """, numero, cliente, new BigDecimal(valor), new BigDecimal(valor), daquiA(daquiA));
        return jdbc.queryForObject("SELECT id FROM sales_order WHERE order_number = ?", Long.class, numero);
    }

    private ResultActions chamar(MockHttpServletRequestBuilder request, String... permissoes) throws Exception {
        em.flush();
        em.clear();
        return mvc.perform(request.with(user("maria").authorities(
                Arrays.stream(permissoes).map(SimpleGrantedAuthority::new).toList())));
    }

    private ResultActions registrar(String chave, String oportunidade, String canal, List<Long> ids,
            String... permissoes) throws Exception {
        return chamar(post("/crm/contatos").contentType(MediaType.APPLICATION_JSON).content("""
                {"chave": "%s", "oportunidade": "%s", "canal": "%s", "customerIds": %s, "presente": false}
                """.formatted(chave, oportunidade, canal, ids)), permissoes);
    }

    private static JsonNode json(ResultActions r) throws Exception {
        return new ObjectMapper().readTree(r.andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8));
    }

    private Long contatar(Long cliente, String oportunidade) throws Exception {
        return json(registrar(UUID.randomUUID().toString(), oportunidade, "WHATSAPP_LINK", List.of(cliente), TUDO))
                .path("registrados").get(0).path("contatoId").asLong();
    }

    private RetornoDoCartao retorno(String oportunidade) {
        return oportunidades.painel(true, true).cartoes().stream()
                .filter(c -> c.oportunidade().equals(oportunidade)).findFirst().orElseThrow().retorno();
    }

    private BigDecimal valorDeRetorno(Long contato) {
        return jdbc.queryForObject("SELECT valor_retorno FROM customer_contact WHERE id = ?", BigDecimal.class, contato);
    }

    @Test
    void tresContatos_umaCompra_umRetorno() throws Exception {
        RetornoDoCartao antes = retorno("resgatar");
        Long caio = cliente("Caio");
        for (Long id : List.of(caio, cliente("Ana"), cliente("Bia"))) {
            contatar(id, "resgatar");
        }
        pedido(caio, 5, "120.00");
        retornos.recalcular(caio);

        RetornoDoCartao depois = retorno("resgatar");
        assertThat(depois.contatados() - antes.contatados()).isEqualTo(3);
        assertThat(depois.voltaram() - antes.voltaram()).isEqualTo(1);
        assertThat(depois.valor().subtract(antes.valor())).isEqualByComparingTo("120");
    }

    @Test
    void mesmoPedido_naoContaEmDoisContatos_eAutomacaoTambemDisputa() throws Exception {
        Long caio = cliente("Caio");
        Long primeiro = contatar(caio, "resgatar");
        Long segundo = contatar(caio, "atrasados");
        pedido(caio, 5, "120.00");
        retornos.recalcular(caio);

        assertThat(valorDeRetorno(primeiro)).isNull();
        assertThat(valorDeRetorno(segundo)).isEqualByComparingTo("120");

        retornos.registrarAutomacao(caio);
        retornos.recalcular(caio);
        assertThat(valorDeRetorno(segundo)).isNull();
    }

    @Test
    void reembolsoParcialAjusta_eCancelamentoDesfaz() throws Exception {
        Long caio = cliente("Caio");
        Long contato = contatar(caio, "resgatar");
        Long pedido = pedido(caio, 2, "120.00");
        jdbc.update("""
                INSERT INTO order_item (order_id, sku, product_name, quantity, unit_price, discount_amount, mode,
                    courtesy, promotion_discount_amount, benefits_excluded)
                VALUES (?, ?, 'Essência', 3, 40, 0, 'NORMAL', FALSE, 0, FALSE)
                """, pedido, token);
        Long item = jdbc.queryForObject("SELECT id FROM order_item WHERE order_id = ?", Long.class, pedido);
        jdbc.update("INSERT INTO order_item_refund (order_id, order_item_id, sku, quantity, destination, amount,"
                + " created_by, created_at) VALUES (?, ?, ?, 1, 'RESTOCK', 40, 'teste', ?)", pedido, item, token,
                daquiA(3));
        retornos.recalcular(caio);
        assertThat(valorDeRetorno(contato)).isEqualByComparingTo("80");

        jdbc.update("UPDATE sales_order SET status = 'CANCELADO', cancelled_at = ? WHERE id = ?", daquiA(3), pedido);
        retornos.recalcular(caio);
        assertThat(valorDeRetorno(contato)).isNull();
    }

    @Test
    void fiadoVencido_medeOPagamento_eOEstornoDesfaz() throws Exception {
        Long caio = cliente("Caio");
        jdbc.update("INSERT INTO cash_register_session (operator, opened_at, opening_amount, warehouse_code, status)"
                + " VALUES (?, ?, 0, 'LOJA-01', 'OPEN')", token, daquiA(-60));
        Long caixa = jdbc.queryForObject("SELECT id FROM cash_register_session WHERE operator = ?", Long.class, token);
        jdbc.update("INSERT INTO customer_receivable (customer_id, order_id, session_id, amount, amount_paid, due_date,"
                + " status, created_at, created_by, version) VALUES (?, ?, ?, 90, 0, ?, 'ABERTO', ?, 'teste', 0)",
                caio, pedido(caio, -50, "90.00"), caixa, Date.valueOf(LocalDate.now().minusDays(5)), daquiA(-50));
        Long fiado = jdbc.queryForObject("SELECT id FROM customer_receivable WHERE customer_id = ?", Long.class, caio);
        Long contato = contatar(caio, "fiado-vencido");

        pedido(caio, 1, "500.00");
        retornos.recalcular(caio);
        assertThat(valorDeRetorno(contato)).isNull();

        jdbc.update("INSERT INTO receivable_payment_batch (customer_id, cash_session_id, change_amount, received_by,"
                + " received_at) VALUES (?, ?, 0, 'teste', ?)", caio, caixa, daquiA(2));
        Long lote = jdbc.queryForObject("SELECT id FROM receivable_payment_batch WHERE customer_id = ?", Long.class,
                caio);
        for (String valor : List.of("30", "20")) {
            jdbc.update("INSERT INTO receivable_payment (receivable_id, batch_id, customer_id, amount, method,"
                    + " cash_session_id, received_by, received_at) VALUES (?, ?, ?, ?, 'PIX', ?, 'teste', ?)", fiado,
                    lote, caio, new BigDecimal(valor), caixa, daquiA(2));
        }
        retornos.recalcular(caio);
        assertThat(valorDeRetorno(contato)).isEqualByComparingTo("50");

        jdbc.update("INSERT INTO receivable_payment_batch_reversal (batch_id, reason, reversed_by, reversed_at,"
                + " session_open_at_reversal) VALUES (?, 'engano', 'teste', ?, TRUE)", lote, daquiA(2));
        retornos.recalcular(caio);
        assertThat(valorDeRetorno(contato)).isNull();
    }

    @Test
    void chaveRepetida_devolveAMesmaResposta_semGravarDeNovo() throws Exception {
        Long ana = cliente("Ana");
        Long bia = cliente("Bia");
        String chave = UUID.randomUUID().toString();

        JsonNode primeira = json(registrar(chave, "resgatar", "WHATSAPP_LINK", List.of(ana, ana, -1L), TUDO));
        JsonNode segunda = json(registrar(chave, "resgatar", "WHATSAPP_LINK", List.of(ana, bia), TUDO));

        assertThat(segunda).isEqualTo(primeira);
        assertThat(primeira.path("registrados")).hasSize(1);
        assertThat(primeira.path("ignorados").get(0).path("motivo").asText()).isEqualTo("NAO_ENCONTRADO");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM customer_contact WHERE customer_id IN (?, ?)",
                Long.class, ana, bia)).isEqualTo(1);
    }

    @Test
    void quemNaoPodeReceber_ficaDeFora_semRevelarAMarcacao() throws Exception {
        Long semMensagens = cliente("Ana");
        customers.save(customers.findById(semMensagens).orElseThrow().withAceitaMensagens(false));
        Long deOlho = cliente("Bia");
        jdbc.update("INSERT INTO cliente_atencao (customer_id, nivel, motivo, descricao, marcado_por, marcado_em)"
                + " VALUES (?, 'SUSPEITO', 'CALOTE', 'deixou três marcados', 'gerente', ?)", deOlho, daquiA(-1));
        Long semTelefone = customers.save(Customer.create("Caio " + token, null, token + "@teste.com", null,
                "Balcão")).id();
        List<Long> ids = List.of(semMensagens, deOlho, semTelefone);
        String chave = UUID.randomUUID().toString();

        JsonNode r = json(registrar(chave, "resgatar", "WHATSAPP_LINK", ids, TUDO));
        assertThat(r.path("registrados")).isEmpty();
        assertThat(motivos(r)).containsExactly("OPT_OUT", "DE_OLHO", "SEM_TELEFONE");
        assertThat(motivos(json(registrar(chave, "resgatar", "WHATSAPP_LINK", ids, SEND))))
                .containsExactly("OPT_OUT", "BLOQUEADO", "SEM_TELEFONE");
        // O texto copiado pode ir por outro lugar.
        assertThat(json(registrar(UUID.randomUUID().toString(), "resgatar", "COPIADO", List.of(semTelefone), TUDO))
                .path("registrados")).hasSize(1);
    }

    private static List<String> motivos(JsonNode r) {
        List<String> motivos = new ArrayList<>();
        r.path("ignorados").forEach(i -> motivos.add(i.path("motivo").asText()));
        return motivos;
    }

    @Test
    void pedidoInvalido_eSemPermissao() throws Exception {
        List<Long> ana = List.of(cliente("Ana"));
        String chave = UUID.randomUUID().toString();
        registrar(chave, "resgatar", "WHATSAPP_LINK", ana, READ).andExpect(status().isForbidden());
        registrar(chave, "xpto", "WHATSAPP_LINK", ana, TUDO).andExpect(status().isBadRequest());
        registrar(chave, "resgatar", "WHATSAPP_LINK", List.of(), TUDO).andExpect(status().isBadRequest());
    }

    /** Separados do anterior: a exceção marca a transação do teste para rollback. */
    @Test
    void apiSemTemplate_409() throws Exception {
        registrar(UUID.randomUUID().toString(), "resgatar", "WHATSAPP_API", List.of(cliente("Ana")), TUDO)
                .andExpect(status().isConflict()).andExpect(jsonPath("$.errorCode").value("TEMPLATE_NOT_CONFIGURED"));
    }

    @Test
    void contatado_vaiParaOFim_eSaiDoMenu_ateOPrazo() throws Exception {
        Long ana = cliente("Ana");
        Long bia = cliente("Bia");
        pedido(bia, -3, "200.00");
        pedido(ana, -2, "200.00");
        assertThat(primeiraCompra()).containsExactly(ana, bia);
        long menu = oportunidades.painel(true, true).contadorMenu();

        Long contato = contatar(ana, "primeira-compra");
        assertThat(primeiraCompra()).containsExactly(bia, ana);
        assertThat(oportunidades.painel(true, true).contadorMenu()).isEqualTo(menu - 1);

        jdbc.update("UPDATE customer_contact SET enviado_em = ? WHERE id = ?", daquiA(-15), contato);
        assertThat(primeiraCompra()).containsExactly(ana, bia);
        assertThat(oportunidades.painel(true, true).contadorMenu()).isEqualTo(menu);
    }

    private List<Long> primeiraCompra() throws Exception {
        List<Long> ids = new ArrayList<>();
        json(chamar(get("/crm/customers?oportunidade=primeira-compra&search=" + token), TUDO)).path("content")
                .forEach(c -> ids.add(c.path("id").asLong()));
        return ids;
    }

    @Test
    void ultimoContato_naListaENaFicha_eODesfeitoSome() throws Exception {
        Long ana = cliente("Ana");
        chamar(get("/crm/customers/" + ana), TUDO).andExpect(jsonPath("$.aceitaMensagens").value(true))
                .andExpect(jsonPath("$.ultimoContato").isEmpty());
        Long primeiro = contatar(ana, "resgatar");
        Long segundo = contatar(ana, "fiado-vencido");

        chamar(get("/crm/customers/" + ana), TUDO).andExpect(jsonPath("$.ultimoContato.id").value(segundo))
                .andExpect(jsonPath("$.ultimoContato.oportunidade").value("fiado-vencido"))
                .andExpect(jsonPath("$.ultimoContato.canal").value("WHATSAPP_LINK"))
                .andExpect(jsonPath("$.ultimoContato.em").isString())
                .andExpect(jsonPath("$.ultimoContato.por").value("maria"));
        // O assunto revelaria o fiado.
        chamar(get("/crm/customers?search=" + token), READ)
                .andExpect(jsonPath("$.content[0].ultimoContato.id").value(segundo))
                .andExpect(jsonPath("$.content[0].ultimoContato.oportunidade").isEmpty());
        chamar(get("/crm/customers/" + ana + "/timeline?tipo=MENSAGEM"), READ)
                .andExpect(jsonPath("$.itens.length()").value(2))
                .andExpect(jsonPath("$.itens[0].titulo").value("Mensagem enviada · whatsapp"))
                .andExpect(jsonPath("$.itens[1].titulo").value("Mensagem enviada: resgatar · whatsapp"))
                .andExpect(jsonPath("$.itens[1].autor").value("maria"));

        chamar(delete("/crm/contatos/" + segundo), READ).andExpect(status().isForbidden());
        chamar(delete("/crm/contatos/" + segundo), SEND).andExpect(status().isNoContent());
        chamar(delete("/crm/contatos/" + segundo), SEND).andExpect(status().isNoContent());
        chamar(get("/crm/customers/" + ana), TUDO).andExpect(jsonPath("$.ultimoContato.id").value(primeiro));
    }

    private void naoDesfaz(Long contato, int status, String errorCode) throws Exception {
        chamar(delete("/crm/contatos/" + contato), SEND).andExpect(status().is(status))
                .andExpect(jsonPath("$.errorCode").value(errorCode));
    }

    @Test
    void desfazer_depoisDe24h_409() throws Exception {
        Long contato = contatar(cliente("Ana"), "resgatar");
        jdbc.update("UPDATE customer_contact SET enviado_em = ? WHERE id = ?", daquiA(-2), contato);
        naoDesfaz(contato, 409, "CONTACT_UNDO_EXPIRED");
    }

    /** Mesmo que o recálculo da venda ainda não tenha passado. */
    @Test
    void desfazer_comRetorno_409() throws Exception {
        Long ana = cliente("Ana");
        Long contato = contatar(ana, "resgatar");
        pedido(ana, 1, "50.00");
        naoDesfaz(contato, 409, "CONTACT_HAS_RETURN");
    }

    @Test
    void desfazer_automacao_409() throws Exception {
        Long ana = cliente("Ana");
        retornos.registrarAutomacao(ana);
        Long contato = jdbc.queryForObject("SELECT id FROM customer_contact WHERE customer_id = ?", Long.class, ana);
        naoDesfaz(contato, 409, "CONTACT_NOT_UNDOABLE");
    }

    @Test
    void desfazer_inexistente_404() throws Exception {
        naoDesfaz(-1L, 404, "CONTACT_NOT_FOUND");
    }

    @Test
    void aceitaMensagens_noPut_ausenteMantem() throws Exception {
        Long ana = cliente("Ana");
        String contato = customers.findById(ana).orElseThrow().contato();
        String corpo = "{\"nome\": \"Ana " + token + "\", \"contato\": \"" + contato + "\"%s}";

        chamar(put("/crm/customers/" + ana).contentType(MediaType.APPLICATION_JSON)
                .content(corpo.formatted(", \"aceitaMensagens\": false")), TUDO).andExpect(status().isOk())
                .andExpect(jsonPath("$.aceitaMensagens").value(false));
        chamar(put("/crm/customers/" + ana).contentType(MediaType.APPLICATION_JSON).content(corpo.formatted("")), TUDO)
                .andExpect(status().isOk()).andExpect(jsonPath("$.aceitaMensagens").value(false));
    }

    @Test
    void exclusaoDoPerfil_apagaOsContatos() throws Exception {
        Long ana = cliente("Ana");
        contatar(ana, "resgatar");
        em.flush();
        em.clear();

        exclusao.deleteCustomer(ana);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM customer_contact WHERE customer_id = ?", Long.class, ana))
                .isZero();
    }
}
