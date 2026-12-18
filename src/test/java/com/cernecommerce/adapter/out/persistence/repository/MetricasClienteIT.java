package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.crm.SegmentoRfm;
import com.cernecommerce.core.domain.model.crm.Tag;
import com.cernecommerce.core.ports.in.CustomerDeletionUseCase;
import com.cernecommerce.core.ports.in.MetricasClienteUseCase;
import com.cernecommerce.core.ports.in.ReceivableUseCase;
import com.cernecommerce.core.ports.out.crm.CustomerRepository;
import com.cernecommerce.core.ports.out.crm.CustomerTagRepository;
import com.cernecommerce.core.ports.out.crm.TagRepository;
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
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * RFM gravado (PROMPT_BACKEND_CRM_OPORTUNIDADES, fatia A) contra banco e pela API. {@link MetricasClientePostgresIT}
 * repete tudo no Postgres. Desfeito pelo rollback.
 */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class MetricasClienteIT {

    private static final LocalDate HOJE = LocalDate.now(ZoneId.of("America/Sao_Paulo"));

    @Autowired WebApplicationContext context;
    @Autowired MetricasClienteUseCase metricas;
    @Autowired CustomerDeletionUseCase exclusao;
    @Autowired ReceivableUseCase fiado;
    @Autowired CustomerRepository customers;
    @Autowired TagRepository tags;
    @Autowired CustomerTagRepository customerTags;
    @Autowired JdbcTemplate jdbc;
    @PersistenceContext EntityManager em;

    private MockMvc mvc;
    private String token;

    @BeforeEach
    void cenario() {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        token = "rf" + UUID.randomUUID().toString().substring(0, 8);
    }

    private Long cliente(String nome) {
        Long id = customers.save(Customer.create(nome + " " + token, null,
                UUID.randomUUID().toString().substring(0, 12) + "@teste.com", null, "Balcão")).id();
        em.flush();
        return id;
    }

    private Long pedido(Long cliente, int diasAtras, String valor) {
        String numero = UUID.randomUUID().toString().substring(0, 20);
        jdbc.update("""
                INSERT INTO sales_order (order_number, channel, status, customer_id, warehouse_code, total_amount,
                    discount_amount, cashback_redeemed, net_amount, service_fee_amount, sold_at, version)
                VALUES (?, 'MARKETPLACE', 'CONCLUIDO', ?, 'LOJA-01', ?, 0, 0, ?, 0, ?, 0)
                """, numero, cliente, new BigDecimal(valor), new BigDecimal(valor),
                Timestamp.from(Instant.now().minus(Duration.ofDays(diasAtras))));
        return jdbc.queryForObject("SELECT id FROM sales_order WHERE order_number = ?", Long.class, numero);
    }

    private void etiquetaVip(Long cliente) {
        Tag vip = tags.findByNome("VIP").orElseGet(() -> tags.save(Tag.create("VIP")));
        customerTags.associate(cliente, vip.id());
        em.flush();
    }

    private String segmento(Long cliente) {
        return jdbc.queryForObject("SELECT segmento_rfm FROM customer_metrics WHERE customer_id = ?", String.class,
                cliente);
    }

    private ResultActions ler(String url, Object... params) throws Exception {
        em.flush();
        em.clear();
        return mvc.perform(get(url, params).with(user("gerente").authorities(
                new SimpleGrantedAuthority("CRM_CUSTOMER_READ"))));
    }

    @Test
    void vipSemPedido_nivelVip_semCompras_eContinuaPodendoMarcar() throws Exception {
        Long id = cliente("Vera");
        etiquetaVip(id);
        metricas.recalcularTodos();

        ler("/crm/customers/{id}", id).andExpect(status().isOk())
                .andExpect(jsonPath("$.nivel").value("VIP"))
                .andExpect(jsonPath("$.rfm.segmento").value("SEM_COMPRAS"))
                .andExpect(jsonPath("$.rfm.r").value(nullValue()));
        assertThat(fiado.eligibility(id, null, true).reasons()).doesNotContain("CUSTOMER_NOT_ELIGIBLE");
    }

    @Test
    void segmentoVipFixadoAMao_semAEtiqueta_eRegular() throws Exception {
        Long id = cliente("Rui");
        customers.save(customers.findById(id).orElseThrow().withSegmentoManual("VIP"));

        ler("/crm/customers/{id}", id).andExpect(jsonPath("$.segmento").value("VIP"))
                .andExpect(jsonPath("$.nivel").value("REGULAR"));
    }

    @Test
    void lista_filtraPorNivelSegmentoENota_eRecusaValorInvalido() throws Exception {
        Long novo = cliente("Nina");
        Long vip = cliente("Vera");
        pedido(novo, 3, "80.00");
        etiquetaVip(vip);
        metricas.recalcularTodos();
        String url = "/crm/customers?search=" + token;

        ler(url + "&segmentoRfm=NOVOS&segmentoRfm=PERDIDOS").andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(novo))
                .andExpect(jsonPath("$.content[0].rfm.segmento").value("NOVOS"))
                .andExpect(jsonPath("$.content[0].rfm.desde").value(HOJE.toString()))
                .andExpect(jsonPath("$.content[0].nivel").value("REGULAR"));
        ler(url + "&nivel=VIP").andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].id").value(vip));
        ler(url + "&nivel=REGULAR").andExpect(jsonPath("$.content[0].id").value(novo));
        Integer r = jdbc.queryForObject("SELECT nota_r FROM customer_metrics WHERE customer_id = ?", Integer.class,
                novo);
        ler(url + "&rfmR=" + r).andExpect(jsonPath("$.content", hasSize(1)));
        ler(url + "&rfmR=" + (r == 5 ? 1 : r + 1)).andExpect(jsonPath("$.content", hasSize(0)));
        for (String ruim : new String[] {"nivel=OURO", "segmentoRfm=VIP", "rfmR=0", "rfmF=6"}) {
            ler(url + "&" + ruim).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("INVALID_FILTER"));
        }
    }

    @Test
    void recalcularUm_refleteCancelamentoETrocaDeCliente() {
        Long ana = cliente("Ana");
        Long bia = cliente("Bia");
        Long pedido = pedido(ana, 5, "100.00");
        metricas.recalcularTodos();
        assertThat(segmento(ana)).isEqualTo("NOVOS");

        jdbc.update("UPDATE sales_order SET customer_id = ? WHERE id = ?", bia, pedido);
        metricas.recalcular(ana);
        metricas.recalcular(bia);
        assertThat(segmento(ana)).isEqualTo("SEM_COMPRAS");
        assertThat(segmento(bia)).isEqualTo("NOVOS");

        jdbc.update("UPDATE sales_order SET status = 'CANCELADO', cancelled_at = sold_at WHERE id = ?", pedido);
        metricas.recalcular(bia);
        assertThat(segmento(bia)).isEqualTo("SEM_COMPRAS");
    }

    @Test
    void desde_soMudaQuandoOSegmentoMuda() {
        Long id = cliente("Ana");
        pedido(id, 5, "100.00");
        metricas.recalcular(id);
        jdbc.update("UPDATE customer_metrics SET segmento_desde = ? WHERE customer_id = ?",
                Date.valueOf(HOJE.minusDays(4)), id);

        metricas.recalcular(id);
        assertThat(desde(id)).isEqualTo(HOJE.minusDays(4));

        jdbc.update("UPDATE sales_order SET status = 'CANCELADO', cancelled_at = sold_at WHERE customer_id = ?", id);
        metricas.recalcular(id);
        assertThat(desde(id)).isEqualTo(HOJE);
    }

    private LocalDate desde(Long id) {
        return jdbc.queryForObject("SELECT segmento_desde FROM customer_metrics WHERE customer_id = ?", Date.class, id)
                .toLocalDate();
    }

    @Test
    void historico_umaLinhaPorMes_comOAtualNoFim() throws Exception {
        Long id = cliente("Ana");
        pedido(id, 5, "100.00");
        metricas.recalcular(id);
        metricas.recalcularTodos();
        YearMonth mes = YearMonth.from(HOJE);
        jdbc.update("INSERT INTO customer_segment_history (customer_id, mes, segmento) VALUES (?, ?, 'EM_RISCO')", id,
                mes.minusMonths(1).toString());
        jdbc.update("INSERT INTO customer_segment_history (customer_id, mes, segmento) VALUES (?, ?, 'FIEIS')", id,
                mes.minusMonths(12).toString());

        ler("/crm/customers/{id}/rfm/historico?meses=12", id).andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].segmento").value("EM_RISCO"))
                .andExpect(jsonPath("$[1].mes").value(mes.toString()))
                .andExpect(jsonPath("$[1].segmento").value("NOVOS"));
        ler("/crm/customers/{id}/rfm/historico?meses=0", id).andExpect(status().isBadRequest());
        ler("/crm/customers/999999999/rfm/historico").andExpect(status().isNotFound());
    }

    @Test
    void matriz_25Celulas_eSegmentosSomamABase() throws Exception {
        pedido(cliente("Nova"), 1, "50.00");
        pedido(cliente("Perdida"), 500, "50.00");
        cliente("Nunca");
        Long antiga = cliente("Antiga");
        pedido(antiga, 100, "30.00");
        pedido(antiga, 40, "30.00");
        metricas.recalcularTodos();
        // Cadastrado depois da rodada: ainda sem linha, mas conta.
        cliente("Recente");

        var matriz = metricas.matriz();
        assertThat(matriz.celulas()).hasSize(25);
        assertThat(matriz.atualizadoEm()).isNotNull();
        long nasCelulas = matriz.celulas().stream().mapToLong(c -> c.clientes()).sum();
        long foraDelas = matriz.segmentos().stream().filter(s -> s.segmento() == SegmentoRfm.NOVOS
                || s.segmento() == SegmentoRfm.PERDIDOS || s.segmento() == SegmentoRfm.SEM_COMPRAS)
                .mapToLong(s -> s.clientes()).sum();
        assertThat(nasCelulas).isPositive();
        assertThat(nasCelulas + foraDelas).isEqualTo(jdbc.queryForObject(
                "SELECT COUNT(*) FROM customers WHERE anonymized_at IS NULL", Long.class));

        ler("/crm/rfm/matriz").andExpect(status().isOk()).andExpect(jsonPath("$.celulas", hasSize(25)))
                .andExpect(jsonPath("$.segmentos", hasSize(9)));
        ler("/crm/dashboard/overview").andExpect(jsonPath("$.porSegmentoRfm.CAMPEOES").isNumber())
                .andExpect(jsonPath("$.porSegmento").exists());
    }

    @Test
    void exclusaoDoPerfil_apagaAsMetricas_eNaoVoltam() {
        Long id = cliente("Ana");
        pedido(id, 5, "100.00");
        metricas.recalcular(id);

        exclusao.deleteCustomer(id);
        em.flush();
        metricas.recalcular(id);
        metricas.recalcularTodos();

        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM customer_metrics WHERE customer_id = ?", Long.class, id))
                .isZero();
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM customer_segment_history WHERE customer_id = ?",
                Long.class, id)).isZero();
    }
}
