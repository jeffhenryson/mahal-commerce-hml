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
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Mescla de clientes de ponta a ponta (PROMPT_BACKEND_CRM_FICHAS, fatia F). {@link MesclaClientesPostgresIT} repete
 * tudo no Postgres. Desfeito pelo rollback.
 */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class MesclaClientesIT {

    private static final String MERGE = "CRM_CUSTOMER_MERGE";
    private static final String READ = "CRM_CUSTOMER_READ";
    private static final String[] TUDO = {MERGE, READ, "RECEIVABLE_READ", "CASHBACK_READ", "CRM_CUSTOMER_ATENCAO_READ"};

    @Autowired WebApplicationContext context;
    @Autowired CustomerRepository customers;
    @Autowired JdbcTemplate jdbc;
    @Autowired com.cernecommerce.core.ports.in.MetricasClienteUseCase metricas;
    @PersistenceContext EntityManager em;

    private final Timestamp ontem = Timestamp.from(Instant.now().minus(Duration.ofDays(1)));
    private MockMvc mvc;
    private String token;
    private Long caixa;
    private Long destino;
    private Long origem;

    @BeforeEach
    void cenario() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        token = "mc" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.update("INSERT INTO cash_register_session (operator, opened_at, opening_amount, warehouse_code, status)"
                + " VALUES (?, ?, 0, 'LOJA-01', 'OPEN')", token, ontem);
        caixa = jdbc.queryForObject("SELECT id FROM cash_register_session WHERE operator = ?", Long.class, token);
        destino = cliente("Jefferson", "8391111" + (1000 + Math.floorMod(token.hashCode(), 9000)), null);
        origem = cliente("Jefferson Henrique", null, token + "@teste.com");
    }

    private Long cliente(String nome, String contato, String email) {
        Long id = customers.save(Customer.create(nome, contato, email, null, "Balcão")).id();
        em.flush();
        return id;
    }

    private Long pedido(Long cliente) {
        String numero = token + UUID.randomUUID().toString().substring(0, 6);
        jdbc.update("""
                INSERT INTO sales_order (order_number, channel, status, customer_id, warehouse_code, total_amount,
                    discount_amount, cashback_redeemed, net_amount, service_fee_amount, sold_at, version)
                VALUES (?, 'MARKETPLACE', 'CONCLUIDO', ?, 'LOJA-01', 100, 0, 0, 100, 0, ?, 0)
                """, numero, cliente, ontem);
        return jdbc.queryForObject("SELECT id FROM sales_order WHERE order_number = ?", Long.class, numero);
    }

    private void comanda(Long cliente, String status) {
        jdbc.update("INSERT INTO comanda (session_id, warehouse_code, table_or_customer_label, status, opened_by,"
                + " opened_at, closed_at, customer_id) VALUES (?, 'LOJA-01', ?, ?, 'teste', ?, ?, ?)", caixa, token,
                status, ontem, status.equals("ABERTA") ? null : ontem, cliente);
    }

    private Long marcado(Long cliente, String valor) {
        Long pedido = pedido(cliente);
        jdbc.update("INSERT INTO customer_receivable (customer_id, order_id, session_id, amount, amount_paid, due_date,"
                + " status, created_at, created_by, version) VALUES (?, ?, ?, ?, 0, ?, 'ABERTO', ?, 'teste', 0)",
                cliente, pedido, caixa, new BigDecimal(valor), Date.valueOf(LocalDate.now().plusDays(10)), ontem);
        return jdbc.queryForObject("SELECT id FROM customer_receivable WHERE order_id = ?", Long.class, pedido);
    }

    private void cashback(Long cliente, String valor) {
        jdbc.update("INSERT INTO cashback_entry (customer_id, order_id, type, amount, available_at, expires_at,"
                + " created_at) VALUES (?, ?, 'EARNED', ?, ?, ?, ?)", cliente, pedido(cliente), new BigDecimal(valor),
                ontem, Timestamp.from(Instant.now().plus(Duration.ofDays(90))), ontem);
    }

    private void limite(Long cliente, String valor) {
        jdbc.update("INSERT INTO customer_credit_limit (customer_id, channel, credit_limit, updated_by, updated_at)"
                + " VALUES (?, 'TOTAL', ?, 'teste', ?)", cliente, new BigDecimal(valor), ontem);
    }

    private void atencao(Long cliente, String nivel) {
        jdbc.update("INSERT INTO cliente_atencao (customer_id, nivel, motivo, descricao, marcado_por, marcado_em)"
                + " VALUES (?, ?, 'CALOTE', 'deixou três marcados em aberto', 'gerente', ?)", cliente, nivel, ontem);
    }

    private Long tag(String nome) {
        jdbc.update("INSERT INTO tags (nome) VALUES (?)", nome);
        return jdbc.queryForObject("SELECT id FROM tags WHERE nome = ?", Long.class, nome);
    }

    private void marcarTag(Long cliente, Long tag) {
        jdbc.update("INSERT INTO customer_tags (customer_id, tag_id) VALUES (?, ?)", cliente, tag);
    }

    /** A origem com uma linha em quase toda tabela que aponta para cliente. */
    private void historico() {
        Long pedido = pedido(origem);
        jdbc.update("INSERT INTO order_customer_link (order_id, from_customer_id, to_customer_id, username, created_at)"
                + " VALUES (?, ?, ?, 'teste', ?)", pedido, origem, destino, ontem);
        jdbc.update("INSERT INTO order_customer_link (order_id, from_customer_id, to_customer_id, username, created_at)"
                + " VALUES (?, ?, ?, 'teste', ?)", pedido, destino, origem, ontem);
        comanda(origem, "CANCELADA");
        marcado(destino, "40.00");
        Long fiado = marcado(origem, "25.00");
        jdbc.update("INSERT INTO receivable_payment_batch (customer_id, cash_session_id, change_amount, received_by,"
                + " received_at) VALUES (?, ?, 0, 'teste', ?)", origem, caixa, ontem);
        Long lote = jdbc.queryForObject("SELECT id FROM receivable_payment_batch WHERE customer_id = ?", Long.class,
                origem);
        jdbc.update("INSERT INTO receivable_payment (receivable_id, batch_id, customer_id, amount, method,"
                + " cash_session_id, received_by, received_at) VALUES (?, ?, ?, 5, 'PIX', ?, 'teste', ?)", fiado, lote,
                origem, caixa, ontem);
        cashback(destino, "3.00");
        cashback(origem, "4.50");
        limite(destino, "50.00");
        limite(origem, "500.00");
        Long comum = tag("comum " + token);
        marcarTag(destino, comum);
        marcarTag(origem, comum);
        marcarTag(origem, tag("so da origem " + token));
        jdbc.update("INSERT INTO customer_notes (customer_id, autor, texto, criado_em) VALUES (?, 'teste',"
                + " 'prefere menta', ?)", origem, ontem);
        jdbc.update("INSERT INTO customer_stage_transitions (customer_id, de, para, autor, transicionado_em)"
                + " VALUES (?, 'NOVO_LEAD', 'INATIVO', 'teste', ?)", origem, ontem);
        atencao(destino, "OBSERVAR");
        atencao(origem, "CONFIRMADO");
        jdbc.update("INSERT INTO cliente_ocorrencia (customer_id, ocorrido_em, descricao, registrado_por,"
                + " registrado_em) VALUES (?, ?, 'saiu sem pagar a conta', 'gerente', ?)", origem, ontem, ontem);
        jdbc.update("INSERT INTO cart (customer_id, created_at, updated_at) VALUES (?, ?, ?)", origem, ontem, ontem);
        jdbc.update("INSERT INTO cart_item (cart_id, sku, quantity) SELECT id, 'X', 1 FROM cart WHERE customer_id = ?",
                origem);
        jdbc.update("INSERT INTO offline_sale_rejection (session_id, client_sale_id, customer_id, payload, error_code,"
                + " created_at, created_by) VALUES (?, ?, ?, '{}', 'SALE_REJECTED', ?, 'teste')", caixa,
                UUID.randomUUID().toString(), origem, ontem);
    }

    private ResultActions como(MockHttpServletRequestBuilder request, String... permissoes) throws Exception {
        em.flush();
        em.clear();
        return mvc.perform(request.with(user("gerente").authorities(
                Arrays.stream(permissoes).map(SimpleGrantedAuthority::new).toList())));
    }

    private ResultActions mesclar(Long fica, Long sai, String campos, String... permissoes) throws Exception {
        return como(post("/crm/customers/" + fica + "/merge").contentType(MediaType.APPLICATION_JSON)
                .content("{\"origemId\":" + sai + ",\"campos\":" + campos + ",\"motivo\":\"cadastro repetido\"}"),
                permissoes);
    }

    private ResultActions previa(Long fica, Long sai, String... permissoes) throws Exception {
        return como(get("/crm/customers/" + fica + "/merge-preview").param("origemId", sai.toString()), permissoes);
    }

    private long contar(String sql, Object... args) {
        return jdbc.queryForObject("SELECT COUNT(*) FROM " + sql, Long.class, args);
    }

    /** Toda coluna que guarda id de cliente, pelo nome. */
    private Set<String> colunasDoSchema() {
        return new TreeSet<>(jdbc.queryForList("""
                SELECT LOWER(c.table_name) || '.' || LOWER(c.column_name)
                FROM information_schema.columns c
                JOIN information_schema.tables t ON t.table_schema = c.table_schema AND t.table_name = c.table_name
                WHERE LOWER(c.table_schema) = 'public' AND t.table_type = 'BASE TABLE'
                    AND (LOWER(c.column_name) LIKE '%customer_id' OR LOWER(c.column_name) LIKE '%cliente_id')
                """, String.class));
    }

    /** Tabela nova com id de cliente precisa entrar em MesclaClientesJdbc. */
    @Test
    void nenhumaColunaDeClienteFicaDeFora() {
        Set<String> cobertas = new TreeSet<>(MesclaClientesJdbc.TRATADAS);
        MesclaClientesJdbc.COLUNAS.forEach(c -> cobertas.add(c.nome()));

        assertThat(cobertas).containsAll(colunasDoSchema());
        assertThat(colunasDoSchema())
                .containsAll(MesclaClientesJdbc.COLUNAS.stream().map(MesclaClientesJdbc.Coluna::nome).toList());
    }

    @Test
    void mescla_moveTudo_somaOsSaldos_eAOrigemApontaParaQuemFicou() throws Exception {
        historico();
        metricas.recalcular(origem);
        assertThat(contar("customer_segment_history WHERE customer_id = ?", origem)).isEqualTo(1);

        mesclar(destino, origem, "{\"nome\":\"ORIGEM\"}", TUDO).andExpect(status().isOk())
                .andExpect(jsonPath("$.customerId").value(destino))
                .andExpect(jsonPath("$.movidos.customer_receivable").value(1))
                .andExpect(jsonPath("$.movidos.customer_tags").value(1));
        em.flush();
        em.clear();

        for (String coluna : colunasDoSchema()) {
            String[] partes = coluna.split("\\.");
            assertThat(contar(partes[0] + " WHERE " + partes[1] + " = ?", origem)).as(coluna).isZero();
        }
        assertThat(contar("order_customer_link WHERE from_customer_id = ? AND to_customer_id = ?", destino, destino))
                .isEqualTo(2);
        assertThat(contar("customer_tags WHERE customer_id = ?", destino)).isEqualTo(2);
        // O extrato só troca de dono: nenhum lançamento novo.
        assertThat(contar("cashback_entry WHERE customer_id = ?", destino)).isEqualTo(2);
        assertThat(jdbc.queryForList("SELECT nivel FROM cliente_atencao WHERE customer_id = ? AND removido_em IS NULL",
                String.class, destino)).containsExactly("CONFIRMADO");
        assertThat(contar("cliente_atencao WHERE customer_id = ?", destino)).isEqualTo(2);
        assertThat(contar("customer_merge WHERE origem_id = ? AND destino_id = ? AND merged_by = 'gerente'", origem,
                destino)).isEqualTo(1);

        como(get("/crm/customers/" + destino), TUDO).andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Jefferson Henrique"))
                .andExpect(jsonPath("$.email").value(token + "@teste.com"))
                .andExpect(jsonPath("$.openBalance").value(65.00))
                .andExpect(jsonPath("$.creditLimit").value(50.00))
                .andExpect(jsonPath("$.cashback").value(7.50));
        como(get("/crm/customers/" + origem), TUDO).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("CUSTOMER_NOT_FOUND"))
                .andExpect(jsonPath("$.mergedInto").value(destino));
        como(get("/crm/customers/999999999"), TUDO).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mergedInto").doesNotExist());
    }

    /** Um presente por ano: o registro repetido da origem sai, e os dois créditos ficam no extrato. */
    @Test
    void mescla_presenteDeAniversario_naoRepeteOAno() throws Exception {
        presente(destino, 2026);
        presente(origem, 2026);
        presente(origem, 2025);

        mesclar(destino, origem, "{\"nome\":\"ORIGEM\"}", TUDO).andExpect(status().isOk());

        assertThat(jdbc.queryForList("SELECT ano FROM customer_birthday_gift WHERE customer_id = ? ORDER BY ano",
                Integer.class, destino)).containsExactly(2025, 2026);
        assertThat(contar("cashback_entry WHERE customer_id = ?", destino)).isEqualTo(3);
    }

    private void presente(Long cliente, int ano) {
        cashback(cliente, "10.00");
        jdbc.update("INSERT INTO customer_birthday_gift (customer_id, ano, entry_id, criado_em)"
                + " VALUES (?, ?, (SELECT MAX(id) FROM cashback_entry WHERE customer_id = ?), ?)", cliente, ano, cliente,
                ontem);
    }

    /** A versão sobe, para a gravação de um pedido lido antes da mescla falhar em vez de devolvê-lo à origem. */
    @Test
    void pedidoMovido_temVersaoNova() throws Exception {
        Long pedido = pedido(origem);

        mesclar(destino, origem, "null", TUDO).andExpect(status().isOk());

        assertThat(jdbc.queryForObject("SELECT version FROM sales_order WHERE id = ?", Long.class, pedido))
                .isEqualTo(1);
    }

    @Test
    void mesclaEmCadeia_apontaSempreParaOAtual() throws Exception {
        Long terceiro = cliente("Jeff", null, "jeff." + token + "@teste.com");

        mesclar(destino, origem, "{}", TUDO).andExpect(status().isOk());
        mesclar(terceiro, destino, "{}", TUDO).andExpect(status().isOk());

        assertThat(customers.findMergedInto(origem)).contains(terceiro);
        assertThat(customers.findMergedInto(destino)).contains(terceiro);
        mesclar(terceiro, origem, "{}", TUDO).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.mergedInto").value(terceiro));
    }

    @Test
    void previa_mostraConflitosEAvisos_semMudarNada() throws Exception {
        historico();

        previa(destino, origem, TUDO).andExpect(status().isOk())
                .andExpect(jsonPath("$.conflitos.length()").value(1))
                .andExpect(jsonPath("$.conflitos[0].campo").value("nome"))
                .andExpect(jsonPath("$.conflitos[0].origem").value("Jefferson Henrique"))
                .andExpect(jsonPath("$.bloqueios").isEmpty())
                .andExpect(jsonPath("$.fiadoAcimaDoLimite").value(true))
                .andExpect(jsonPath("$.origem.pedidos").value(3))
                .andExpect(jsonPath("$.origem.comandas").value(1))
                .andExpect(jsonPath("$.origem.fiados").value(1))
                .andExpect(jsonPath("$.origem.notas").value(1))
                .andExpect(jsonPath("$.origem.tags.length()").value(2))
                .andExpect(jsonPath("$.origem.fiadoAberto").value(25.00))
                .andExpect(jsonPath("$.origem.cashbackDisponivel").value(4.50))
                .andExpect(jsonPath("$.origem.atencao").value("CONFIRMADO"));

        assertThat(contar("sales_order WHERE customer_id = ?", origem)).isEqualTo(3);
    }

    @Test
    void previa_semAsPermissoes_omiteFiadoCashbackEAtencao() throws Exception {
        historico();

        previa(destino, origem, MERGE).andExpect(status().isOk())
                .andExpect(jsonPath("$.fiadoAcimaDoLimite").isEmpty())
                .andExpect(jsonPath("$.origem.fiados").isEmpty())
                .andExpect(jsonPath("$.origem.fiadoAberto").isEmpty())
                .andExpect(jsonPath("$.origem.cashbackDisponivel").isEmpty())
                .andExpect(jsonPath("$.origem.atencao").isEmpty())
                .andExpect(jsonPath("$.origem.pedidos").value(3));
        mesclar(destino, origem, "{}", MERGE).andExpect(status().isOk())
                .andExpect(jsonPath("$.movidos.customer_receivable").doesNotExist())
                .andExpect(jsonPath("$.movidos.cliente_atencao").doesNotExist())
                .andExpect(jsonPath("$.movidos.sales_order").value(3));
    }

    @Test
    void comandaAbertaNaOrigem_bloqueia_eNadaMuda() throws Exception {
        comanda(origem, "ABERTA");
        pedido(origem);

        previa(destino, origem, TUDO).andExpect(status().isOk())
                .andExpect(jsonPath("$.bloqueios[0].codigo").value("MERGE_OPEN_COMANDA"));
        mesclar(destino, origem, "{}", TUDO).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("MERGE_OPEN_COMANDA"));

        assertThat(contar("sales_order WHERE customer_id = ?", origem)).isEqualTo(1);
        // No sentido contrário a comanda é de quem fica: pode.
        mesclar(origem, destino, "{}", TUDO).andExpect(status().isOk());
    }

    @Test
    void recusas() throws Exception {
        mesclar(destino, destino, "{}", TUDO).andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("MERGE_SAME_CUSTOMER"));
        mesclar(destino, origem, "{\"apelido\":\"ORIGEM\"}", TUDO).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("MERGE_INVALID_FIELD"));
        mesclar(destino, origem, "{\"nome\":\"OUTRO\"}", TUDO).andExpect(status().isBadRequest());
        como(post("/crm/customers/" + destino + "/merge").contentType(MediaType.APPLICATION_JSON)
                .content("{\"origemId\":" + origem + ",\"motivo\":\" \"}"), TUDO).andExpect(status().isBadRequest());
        mesclar(destino, origem, "{}", READ, "CRM_CUSTOMER_MANAGE").andExpect(status().isForbidden());
        previa(destino, origem, READ).andExpect(status().isForbidden());
        assertThat(List.of(destino, origem)).allSatisfy(id ->
                assertThat(customers.findById(id).orElseThrow().isAnonymized()).isFalse());
    }
}
