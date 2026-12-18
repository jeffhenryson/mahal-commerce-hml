package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.crm.Oportunidade;
import com.cernecommerce.core.domain.model.crm.PainelOportunidades.CartaoOportunidade;
import com.cernecommerce.core.domain.model.crm.PainelOportunidades.ClienteDoCartao;
import com.cernecommerce.core.ports.in.MetricasClienteUseCase;
import com.cernecommerce.core.ports.in.OportunidadeUseCase;
import com.cernecommerce.core.ports.out.crm.CustomerRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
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
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Oportunidades do CRM (PROMPT_BACKEND_CRM_OPORTUNIDADES, fatia B) pela API. {@link OportunidadesPostgresIT} repete
 * tudo no Postgres. Desfeito pelo rollback.
 */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class OportunidadesIT {

    private static final LocalDate HOJE = LocalDate.now(ZoneId.of("America/Sao_Paulo"));
    private static final String READ = "CRM_CUSTOMER_READ";
    private static final String[] TUDO = {READ, "RECEIVABLE_READ", "CASHBACK_READ"};

    @Autowired WebApplicationContext context;
    @Autowired MetricasClienteUseCase metricas;
    @Autowired OportunidadeUseCase oportunidades;
    @Autowired CustomerRepository customers;
    @Autowired JdbcTemplate jdbc;
    @PersistenceContext EntityManager em;

    private MockMvc mvc;
    private String token;

    @BeforeEach
    void cenario() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        token = "op" + UUID.randomUUID().toString().substring(0, 8);
    }

    private Long cliente(String nome) {
        Long id = customers.save(Customer.create(nome + " " + token, null,
                UUID.randomUUID().toString().substring(0, 12) + "@teste.com", null, "Balcão")).id();
        em.flush();
        return id;
    }

    private static Timestamp ha(int dias) {
        return Timestamp.from(Instant.now().minus(Duration.ofDays(dias)));
    }

    private Long pedido(Long cliente, int diasAtras, String valor) {
        String numero = UUID.randomUUID().toString().substring(0, 20);
        jdbc.update("""
                INSERT INTO sales_order (order_number, channel, status, customer_id, warehouse_code, total_amount,
                    discount_amount, cashback_redeemed, net_amount, service_fee_amount, sold_at, version)
                VALUES (?, 'MARKETPLACE', 'CONCLUIDO', ?, 'LOJA-01', ?, 0, 0, ?, 0, ?, 0)
                """, numero, cliente, new BigDecimal(valor), new BigDecimal(valor), ha(diasAtras));
        return jdbc.queryForObject("SELECT id FROM sales_order WHERE order_number = ?", Long.class, numero);
    }

    /** Compras a cada 10 dias, a última há {@code dias}. */
    private Long deDezEmDez(String nome, int dias, String valor) {
        Long id = cliente(nome);
        for (int i = 0; i < 3; i++) {
            pedido(id, dias + 10 * i, valor);
        }
        metricas.recalcular(id);
        return id;
    }

    private void item(Long pedido, String sku, String nome, String preco) {
        jdbc.update("""
                INSERT INTO order_item (order_id, sku, product_name, quantity, unit_price, discount_amount, mode,
                    courtesy, promotion_discount_amount, benefits_excluded)
                VALUES (?, ?, ?, 1, ?, 0, 'NORMAL', FALSE, 0, FALSE)
                """, pedido, sku, nome, new BigDecimal(preco));
    }

    private void cashback(Long cliente, Long pedido, String valor, int criadoHa, int venceEm) {
        jdbc.update("INSERT INTO cashback_entry (customer_id, order_id, type, amount, available_at, expires_at,"
                + " created_at) VALUES (?, ?, 'EARNED', ?, ?, ?, ?)", cliente, pedido, new BigDecimal(valor),
                ha(criadoHa), ha(-venceEm), ha(criadoHa));
    }

    private void marcado(Long cliente, String valor, int venceuHa) {
        jdbc.update("INSERT INTO cash_register_session (operator, opened_at, opening_amount, warehouse_code, status)"
                + " VALUES (?, ?, 0, 'LOJA-01', 'OPEN')", token + cliente, ha(60));
        Long caixa = jdbc.queryForObject("SELECT id FROM cash_register_session WHERE operator = ?", Long.class,
                token + cliente);
        jdbc.update("INSERT INTO customer_receivable (customer_id, order_id, session_id, amount, amount_paid, due_date,"
                + " status, created_at, created_by, version) VALUES (?, ?, ?, ?, 0, ?, 'ABERTO', ?, 'teste', 0)",
                cliente, pedido(cliente, 50, valor), caixa, new BigDecimal(valor),
                Date.valueOf(HOJE.minusDays(venceuHa)), ha(50));
    }

    private ResultActions ler(String url, String... permissoes) throws Exception {
        em.flush();
        em.clear();
        return mvc.perform(get(url).with(user("gerente").authorities(
                Arrays.stream(permissoes).map(SimpleGrantedAuthority::new).toList())));
    }

    private JsonNode lista(String oportunidade) throws Exception {
        return new ObjectMapper().readTree(ler("/crm/customers?size=100&search=" + token + "&oportunidade="
                + oportunidade, TUDO).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8)).path("content");
    }

    private List<Long> ids(String oportunidade) throws Exception {
        List<Long> ids = new ArrayList<>();
        lista(oportunidade).forEach(c -> ids.add(c.path("id").asLong()));
        return ids;
    }

    private void nasceu(Long id, LocalDate dia) {
        jdbc.update("UPDATE customers SET aniversario_dia = ?, aniversario_mes = ? WHERE id = ?",
                dia.getDayOfMonth(), dia.getMonthValue(), id);
    }

    @Test
    void intervaloDez_quinzeDiasAtrasado_vinteECincoResgatar_noveNenhum() throws Exception {
        Long quinze = deDezEmDez("Quinze", 15, "50.00");
        Long vinteECinco = deDezEmDez("VinteECinco", 25, "60.00");
        deDezEmDez("Nove", 9, "50.00");

        assertThat(ids("atrasados")).containsExactly(quinze);
        assertThat(ids("resgatar")).containsExactly(vinteECinco);
        JsonNode bloco = lista("resgatar").get(0).path("oportunidade");
        assertThat(bloco.path("diasSemComprar").asInt()).isEqualTo(25);
        assertThat(bloco.path("diasAtraso").asInt()).isEqualTo(15);
        assertThat(bloco.path("pedidos90d").asInt()).isEqualTo(3);
        assertThat(bloco.path("gasto90d").decimalValue()).isEqualByComparingTo("180");
        // Primeira compra há 45 dias: 180 em cerca de um mês e meio.
        assertThat(bloco.path("gastoMedioMensal").decimalValue()).isBetween(new BigDecimal("121"),
                new BigDecimal("122"));
    }

    @Test
    void resgatar_ordenaPeloGastoMedio_eSortExplicitoVence() throws Exception {
        Long pouco = deDezEmDez("Ana", 25, "10.00");
        Long muito = deDezEmDez("Bia", 25, "90.00");

        assertThat(ids("resgatar")).containsExactly(muito, pouco);
        assertThat(ids("resgatar&sort=nome&direction=ASC")).containsExactly(pouco, muito);
    }

    @Test
    void primeiraCompra_porValorMinimo_eSaiNoSegundoPedido() throws Exception {
        Long caio = cliente("Caio");
        Long primeiro = pedido(caio, 10, "120.00");
        item(primeiro, "X-" + token, "Essência Ziggy 50 g", "120.00");
        pedido(cliente("Antigo"), 31, "120.00");
        Long barato = cliente("Barato");
        pedido(barato, 5, "10.00");
        // O ticket da loja decide o "ou": com ele em 5, dez reais já são o dobro.
        jdbc.update("DELETE FROM customer_rfm_cortes");
        assertThat(ids("primeira-compra")).containsExactly(caio);
        jdbc.update("INSERT INTO customer_rfm_cortes (id, ticket_medio_loja, calculado_em) VALUES (1, 5, ?)", ha(0));
        assertThat(ids("primeira-compra")).containsExactly(barato, caio);

        JsonNode compra = lista("primeira-compra").get(1).path("oportunidade").path("primeiraCompra");
        assertThat(compra.path("em").asText()).isEqualTo(HOJE.minusDays(10).toString());
        assertThat(compra.path("valor").decimalValue()).isEqualByComparingTo("120");
        assertThat(compra.path("itens").get(0).asText()).isEqualTo("Essência Ziggy 50 g");

        pedido(caio, 1, "20.00");
        assertThat(ids("primeira-compra")).containsExactly(barato);
    }

    @Test
    void produtoFavorito_maisPedidosDistintos_depoisMaiorGasto_semSessao() throws Exception {
        Long id = deDezEmDez("Ana", 25, "50.00");
        List<Long> pedidos = jdbc.queryForList("SELECT id FROM sales_order WHERE customer_id = ?", Long.class, id);
        for (Long p : pedidos) {
            item(p, "SESS-999999", "Sessão", "60.00");
            item(p, "B-" + token, "Carvão", "5.00");
            item(p, "A-" + token, "Essência", "20.00");
        }
        item(pedidos.get(0), "C-" + token, "Narguilé", "900.00");

        JsonNode favorito = lista("resgatar").get(0).path("oportunidade").path("produtoFavorito");
        assertThat(favorito.path("sku").asText()).isEqualTo("A-" + token);
        assertThat(favorito.path("nome").asText()).isEqualTo("Essência");
    }

    @Test
    void maioresCompradores_empateEntra_eQuaseVipMedeOQueFalta() throws Exception {
        Long um = cliente("Um");
        Long empatado = cliente("Empatado");
        Long quase = cliente("Quase");
        Long longe = cliente("Longe");
        pedido(um, 10, "1000000.00");
        pedido(empatado, 10, "1000000.00");
        pedido(quase, 10, "850000.00");
        pedido(longe, 10, "849999.00");
        pedido(cliente("Velho"), 91, "9000000.00");

        assertThat(ids("maiores-compradores")).containsExactlyInAnyOrder(um, empatado);
        JsonNode lista = lista("quase-vip");
        assertThat(lista).hasSize(1);
        assertThat(lista.get(0).path("id").asLong()).isEqualTo(quase);
        assertThat(lista.get(0).path("oportunidade").path("faltaParaTopo").decimalValue())
                .isEqualByComparingTo("150000");
        // O corte é da base inteira, mesmo com o export restrito a um cliente.
        String csv = ler("/crm/customers/export?oportunidade=maiores-compradores&ids=" + longe + "&ids=" + um,
                "CRM_CUSTOMER_EXPORT").andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsString(StandardCharsets.UTF_8);
        assertThat(csv).contains("Um " + token).doesNotContain("Longe " + token);
    }

    @Test
    void cashbackParado_semMovimentoOuVencendo() throws Exception {
        Long parado = cliente("Parado");
        Long vencendo = cliente("Vencendo");
        Long ativo = cliente("Ativo");
        Long pouco = cliente("Pouco");
        cashback(parado, pedido(parado, 40, "100.00"), "6.00", 40, 60);
        cashback(vencendo, pedido(vencendo, 2, "100.00"), "6.00", 2, 5);
        cashback(ativo, pedido(ativo, 2, "100.00"), "6.00", 2, 60);
        cashback(pouco, pedido(pouco, 40, "100.00"), "4.99", 40, 60);

        assertThat(ids("cashback-parado")).containsExactly(vencendo, parado);
    }

    @Test
    void fiadoVencido_oMaisAtrasadoPrimeiro() throws Exception {
        Long pouco = cliente("Pouco");
        Long muito = cliente("Muito");
        marcado(pouco, "90.00", 1);
        marcado(muito, "10.00", 20);
        marcado(cliente("EmDia"), "10.00", 0);

        assertThat(ids("fiado-vencido")).containsExactly(muito, pouco);
        assertThat(lista("fiado-vencido").get(0).path("oportunidade").path("fiadoVencidoDesde").asText())
                .isEqualTo(HOJE.minusDays(20).toString());
    }

    @Test
    void nuncaCompraram_soDepoisDeSeteDias() throws Exception {
        Long antigo = cliente("Antigo");
        Long limite = cliente("Limite");
        jdbc.update("UPDATE customers SET cadastrado_em = ? WHERE id = ?", ha(8), antigo);
        jdbc.update("UPDATE customers SET cadastrado_em = ? WHERE id = ?", ha(7), limite);

        assertThat(ids("nunca-compraram")).containsExactly(antigo);
        assertThat(lista("nunca-compraram").get(0).path("oportunidade").path("diasSemComprar").isNull()).isTrue();
    }

    @Test
    void aniversariantes_hoje_seteDias_eMes() throws Exception {
        Long hoje = cliente("Hoje");
        Long semana = cliente("Semana");
        Long depois = cliente("Depois");
        nasceu(hoje, HOJE);
        nasceu(semana, HOJE.plusDays(6));
        nasceu(depois, HOJE.plusDays(40));

        assertThat(ids("aniversariantes&aniversario=HOJE")).contains(hoje).doesNotContain(semana, depois);
        assertThat(ids("aniversariantes&aniversario=7D")).containsExactly(hoje, semana);
        assertThat(ids("aniversariantes")).contains(hoje).doesNotContain(depois);
    }

    @Test
    void quantidadeDoCartao_igualAoTotalDaLista_eMesmosTresPrimeiros() throws Exception {
        deDezEmDez("Ana", 25, "90.00");
        deDezEmDez("Bia", 15, "50.00");
        for (int i = 0; i < 4; i++) {
            pedido(cliente("Novo" + i), i + 1, "10" + i + ".00");
        }
        marcado(cliente("Devedor"), "30.00", 3);
        Long parado = cliente("Parado");
        cashback(parado, pedido(parado, 40, "100.00"), "6.00", 40, 60);
        jdbc.update("UPDATE customers SET cadastrado_em = ? WHERE id = ?", ha(9), cliente("Nunca"));
        nasceu(parado, HOJE);
        em.flush();
        em.clear();

        List<CartaoOportunidade> cartoes = oportunidades.painel(true, true).cartoes();
        assertThat(cartoes).extracting(CartaoOportunidade::oportunidade)
                .containsExactlyElementsOf(Arrays.stream(Oportunidade.values()).map(Oportunidade::codigo).toList());
        for (CartaoOportunidade c : cartoes) {
            JsonNode lista = new ObjectMapper().readTree(ler("/crm/customers?size=3&oportunidade=" + c.oportunidade(),
                    TUDO).andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
            List<Long> primeiros = new ArrayList<>();
            lista.path("content").forEach(n -> primeiros.add(n.path("id").asLong()));
            assertThat(c.quantidade()).as(c.oportunidade()).isEqualTo(lista.path("totalElements").asLong());
            // O quase VIP depende de quem mais comprou na base; o teste dele é outro.
            assertThat(c.quantidade() > 0 || c.oportunidade().equals("quase-vip")).as(c.oportunidade()).isTrue();
            assertThat(c.clientes()).as(c.oportunidade()).extracting(ClienteDoCartao::id)
                    .containsExactlyElementsOf(primeiros);
        }
    }

    @Test
    void contadorDoMenu_naoContaAMesmaPessoaDuasVezes() {
        long antes = oportunidades.painel(true, true).contadorMenu();
        Long ana = deDezEmDez("Ana", 25, "90.00");
        nasceu(ana, HOJE);
        pedido(cliente("Caio"), 3, "200.00");

        assertThat(oportunidades.painel(true, true).contadorMenu()).isEqualTo(antes + 2);
    }

    @Test
    void semPermissao_oCartaoNaoVem_eAListaVemVazia() throws Exception {
        marcado(cliente("Devedor"), "30.00", 3);

        ler("/crm/oportunidades", READ).andExpect(status().isOk())
                .andExpect(jsonPath("$.cartoes.length()").value(7))
                .andExpect(jsonPath("$.cartoes[?(@.oportunidade == 'fiado-vencido')]").isEmpty())
                .andExpect(jsonPath("$.cartoes[?(@.oportunidade == 'cashback-parado')]").isEmpty())
                .andExpect(jsonPath("$.cadastro.semTelefone").isNumber());
        ler("/crm/customers?oportunidade=fiado-vencido", READ).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        ler("/crm/customers?oportunidade=cashback-parado", READ).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(0));
        ler("/crm/oportunidades", "CRM_LEAD_CREATE").andExpect(status().isForbidden());
    }

    @Test
    void valorInvalido_400_eSemOportunidadeOBlocoNaoVem() throws Exception {
        for (String ruim : List.of("oportunidade=xpto", "oportunidade=aniversariantes&aniversario=30D",
                "oportunidade=resgatar&aniversario=HOJE", "aniversario=HOJE")) {
            ler("/crm/customers?" + ruim, TUDO).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("INVALID_FILTER"));
        }
        cliente("Ana");
        ler("/crm/customers?search=" + token, TUDO).andExpect(jsonPath("$.content[0].oportunidade").doesNotExist());
    }
}
