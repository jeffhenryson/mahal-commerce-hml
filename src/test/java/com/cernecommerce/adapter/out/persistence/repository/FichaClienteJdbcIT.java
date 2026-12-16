package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.ProductEntity;
import com.cernecommerce.core.domain.exception.crm.CustomerNotFoundException;
import com.cernecommerce.core.domain.exception.crm.InvalidCustomerFilterException;
import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.crm.CustomerFilter;
import com.cernecommerce.core.domain.model.crm.CustomerSummary;
import com.cernecommerce.core.domain.model.crm.EventoTimeline;
import com.cernecommerce.core.domain.model.crm.EventoTimeline.Tipo;
import com.cernecommerce.core.domain.model.crm.ResumoCliente;
import com.cernecommerce.core.domain.model.estoque.Brand;
import com.cernecommerce.core.domain.model.estoque.Category;
import com.cernecommerce.core.domain.model.pedido.Order;
import com.cernecommerce.core.domain.model.pedido.OrderFilter;
import com.cernecommerce.core.ports.in.CrmUseCase;
import com.cernecommerce.core.ports.out.crm.CustomerRepository;
import com.cernecommerce.core.ports.out.estoque.BrandRepository;
import com.cernecommerce.core.ports.out.estoque.CategoryRepository;
import com.cernecommerce.core.ports.out.pedido.OrderRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Ficha do cliente (PROMPT_BACKEND_CRM_FICHAS, fatia B) contra banco (perfil dev, H2): resumo, linha do tempo e
 * {@code GET /orders?produto=}. {@link FichaClientePostgresIT} repete tudo no Postgres.
 */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class FichaClienteJdbcIT {

    /** O resumo usa o relógio de verdade: os pedidos ficam nos últimos dias. */
    private static final Instant AGORA = Instant.now().truncatedTo(ChronoUnit.SECONDS);

    @Autowired CrmUseCase crm;
    @Autowired com.cernecommerce.core.ports.in.CashbackUseCase cashbackUseCase;
    @Autowired CustomerRepository customerRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired BrandRepository brandRepository;
    @Autowired ProductJpaRepository productJpaRepository;
    @Autowired OrderRepository orderRepository;
    @Autowired JdbcTemplate jdbc;
    @PersistenceContext EntityManager em;

    private String token;
    private Long sessaoCaixa;
    private final Map<String, Long> ids = new HashMap<>();

    @BeforeEach
    void caixa() {
        token = "fc" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.update("INSERT INTO cash_register_session (operator, opened_at, opening_amount, warehouse_code, status)"
                + " VALUES (?, ?, 0, 'LOJA-01', 'OPEN')", token, Timestamp.from(AGORA));
        sessaoCaixa = jdbc.queryForObject("SELECT id FROM cash_register_session WHERE operator = ?", Long.class, token);
    }

    // ------------------------------------------------------------------------------------------------
    // Resumo
    // ------------------------------------------------------------------------------------------------

    @Test
    void resumo_bateComALista_descontaReembolso_eVariacaoContaNoPai() {
        cliente("A", "Ana");
        Long categoria = categoryRepository.save(Category.create("Categoria " + token)).id();
        Long marca = brandRepository.save(Brand.create("Marca " + token)).id();
        produto("PAI-" + token, "VAR-" + token, categoria, marca);

        Long p1 = pedido("A", "BALCAO", "100.00", "0", diasAtras(20));
        item(p1, "VAR-" + token, "Essência Menta", "2", "50.00");
        Long p2 = pedido("A", "MARKETPLACE", "100.00", "0", diasAtras(10));
        Long devolvido = item(p2, "VAR-" + token, "Essência Menta", "2", "50.00");
        reembolso(p2, devolvido, "VAR-" + token, "1", "50.00");
        Long p3 = pedido("A", "BALCAO", "60.00", "0", diasAtras(2));
        item(p3, "OUTRO-" + token, "Carvão", "3", "20.00");

        ResumoCliente r = crm.getCustomerResumo(ids.get("A"));
        CustomerSummary lista = crm.listCustomerSummaries(CustomerFilter.searchOnly("ana " + token), 0, 20)
                .content().get(0);

        assertThat(r.ltv()).isEqualByComparingTo("210.00");
        assertThat(r.ltv()).isEqualByComparingTo(lista.ltv());
        assertThat(r.ticketMedio()).isEqualByComparingTo(lista.ticketMedio());
        assertThat(r.pedidos()).isEqualTo(lista.pedidosCount()).isEqualTo(3);
        assertThat(r.contadores().pedidos()).isEqualTo(3);
        assertThat(r.comprasPorMes()).hasSize(12);
        assertThat(r.comprasPorMes().stream().mapToLong(ResumoCliente.Mes::pedidos).sum()).isEqualTo(3);

        // A variação vendida (3 unidades líquidas, R$ 150) entra na categoria e na marca do pai.
        assertThat(r.topCategorias()).singleElement().satisfies(c -> {
            assertThat(c.id()).isEqualTo(categoria);
            assertThat(c.quantidade()).isEqualByComparingTo("3");
            assertThat(c.total()).isEqualByComparingTo("150.00");
        });
        assertThat(r.topMarcas()).extracting(ResumoCliente.TopGrupo::id).containsExactly(marca);
        assertThat(r.topProdutos()).extracting(ResumoCliente.TopProduto::sku)
                .containsExactly("VAR-" + token, "OUTRO-" + token);
        assertThat(r.canais()).extracting(ResumoCliente.Canal::canal).containsExactly("BALCAO", "MARKETPLACE");
        assertThat(r.diaSemana()).isNotNull();
        assertThat(r.faixaHoraria()).isNotNull();
    }

    @Test
    void resumo_sessaoLevaONomeDaFaixa_nuncaOSku() {
        cliente("A", "Ana");
        Long faixa = faixa("Premium " + token);
        Long p = pedido("A", "MESA", "50.00", "0", diasAtras(1));
        item(p, "SESS-" + faixa, "SESS-" + faixa, "1", "50.00");

        ResumoCliente.TopProduto sessao = crm.getCustomerResumo(ids.get("A")).topProdutos().get(0);

        assertThat(sessao.tipo()).isEqualTo("SESSAO");
        assertThat(sessao.nome()).isEqualTo("Sessão de narguilé · Premium " + token);
    }

    @Test
    void resumo_extras_vencidoDesdeCashbackPendenteENotas() {
        cliente("A", "Ana");
        Long p = pedido("A", "BALCAO", "40.00", "0", diasAtras(30));
        marcado("A", p, "40.00", "10.00", diasAtras(5));
        cashback("A", p, "EARNED", "2.00", AGORA.plus(Duration.ofDays(3)), AGORA.plus(Duration.ofDays(90)), null);
        Long anulado = cashback("A", p, "EARNED", "1.00", AGORA.plus(Duration.ofDays(3)),
                AGORA.plus(Duration.ofDays(90)), null);
        cashback("A", p, "REVERSED", "-1.00", AGORA, null, anulado);
        nota("A", "primeira", AGORA);

        ResumoCliente r = crm.getCustomerResumo(ids.get("A"));

        assertThat(r.fiado().aberto()).isEqualByComparingTo("30.00");
        assertThat(r.fiado().vencidoDesde()).isNotNull();
        // O ganho anulado não conta como pendente.
        assertThat(r.cashback().pendente()).isEqualByComparingTo("2.00");
        assertThat(r.contadores().marcadosAbertos()).isEqualTo(1);
        assertThat(r.contadores().notas()).isEqualTo(1);
        assertThat(r.semFiado().fiado()).isNull();
        assertThat(r.semFiado().contadores().marcadosAbertos()).isNull();
        assertThat(r.semCashback().cashback()).isNull();
    }

    @Test
    void resumo_clienteExcluido_404() {
        cliente("A", "Ana");
        jdbc.update("UPDATE customers SET anonymized_at = ? WHERE id = ?", Timestamp.from(AGORA), ids.get("A"));
        em.clear(); // o UPDATE foi por JDBC: sem isso o requireCustomer acha o cliente antigo no cache

        assertThatThrownBy(() -> crm.getCustomerResumo(ids.get("A"))).isInstanceOf(CustomerNotFoundException.class);
        assertThatThrownBy(() -> crm.getCustomerTimeline(ids.get("A"), EnumSet.allOf(Tipo.class), null, 20, true))
                .isInstanceOf(CustomerNotFoundException.class);
    }

    // ------------------------------------------------------------------------------------------------
    // Fatia C — cashback por pedido
    // ------------------------------------------------------------------------------------------------

    /** Teste mínimo 5 do prompt: duas sessões de R$ 0,75 viram uma linha; o estorno zera as duas ou nenhuma. */
    @Test
    void cashbackPorPedido_duasSessoes_umaLinha_eARevogacaoAnulaAsDuas() {
        cliente("A", "Ana");
        Long p = pedido("A", "MESA", "50.00", "0", diasAtras(1));
        ganhoNoItem("A", p, item(p, "SESS-1", "Sessão Tradicional", "1", "25.00"), "0.75");
        ganhoNoItem("A", p, item(p, "SESS-1", "Sessão Tradicional", "1", "25.00"), "0.75");

        List<com.cernecommerce.core.domain.model.crm.CashbackPorPedido> antes =
                crm.getCashbackPorPedido(ids.get("A"), Set.of(), 0, 20).content();
        assertThat(antes).singleElement().satisfies(l -> {
            assertThat(l.chave()).isEqualTo(p + ":EARNED");
            assertThat(l.total()).isEqualByComparingTo("1.50");
            assertThat(l.revogavel()).isTrue();
            assertThat(l.itens()).hasSize(2).allSatisfy(i -> {
                assertThat(i.sku()).isEqualTo("SESS-1");
                assertThat(i.nome()).isEqualTo("Sessão Tradicional");
                assertThat(i.anulado()).isFalse();
            });
        });

        var revogado = cashbackUseCase.revokeOrder(ids.get("A"), p, "Venda cancelada");
        em.flush();

        assertThat(revogado.total()).isEqualByComparingTo("1.50");
        List<com.cernecommerce.core.domain.model.crm.CashbackPorPedido> depois =
                crm.getCashbackPorPedido(ids.get("A"), Set.of(), 0, 20).content();
        assertThat(depois).extracting(com.cernecommerce.core.domain.model.crm.CashbackPorPedido::tipo)
                .containsExactlyInAnyOrder("EARNED", "REVERSED");
        assertThat(depois).filteredOn(l -> l.tipo().equals("REVERSED")).singleElement().satisfies(l -> {
            assertThat(l.total()).isEqualByComparingTo("-1.50");
            assertThat(l.motivo()).isEqualTo("Venda cancelada");
        });
        assertThat(depois).filteredOn(l -> l.tipo().equals("EARNED")).singleElement().satisfies(l -> {
            assertThat(l.revogavel()).isFalse();
            assertThat(l.itens()).allSatisfy(i -> assertThat(i.anulado()).isTrue());
        });
        assertThat(crm.getCashbackPorPedido(ids.get("A"), Set.of("REVERSED"), 0, 20).content()).hasSize(1);

        assertThatThrownBy(() -> cashbackUseCase.revokeOrder(ids.get("A"), p, "De novo"))
                .isInstanceOf(com.cernecommerce.core.domain.exception.cashback.CashbackEntryNotRevocableException.class);
    }

    @Test
    void cashbackPorMes_oEstornoNaoEntra() {
        cliente("A", "Ana");
        Long p = pedido("A", "MESA", "50.00", "0", diasAtras(1));
        ganhoNoItem("A", p, item(p, "SESS-1", "Sessão Tradicional", "1", "25.00"), "0.75");
        cashbackUseCase.revokeOrder(ids.get("A"), p, "Venda cancelada");
        em.flush();

        List<com.cernecommerce.core.domain.model.crm.CashbackPorMes> meses = crm.getCashbackPorMes(ids.get("A"), 3);

        assertThat(meses).hasSize(3);
        assertThat(meses.get(2).ganho()).isEqualByComparingTo("0.75");
        assertThat(meses.get(2).usado()).isEqualByComparingTo("0");
        assertThat(meses.get(2).expirado()).isEqualByComparingTo("0");
    }

    @Test
    void cashbackPorPedido_clienteExcluido_404() {
        cliente("A", "Ana");
        jdbc.update("UPDATE customers SET anonymized_at = ? WHERE id = ?", Timestamp.from(AGORA), ids.get("A"));
        em.clear();

        assertThatThrownBy(() -> crm.getCashbackPorPedido(ids.get("A"), Set.of(), 0, 20))
                .isInstanceOf(CustomerNotFoundException.class);
        assertThatThrownBy(() -> cashbackUseCase.revokeOrder(ids.get("A"), 1L, "Venda cancelada"))
                .isInstanceOf(CustomerNotFoundException.class);
    }

    // ------------------------------------------------------------------------------------------------
    // Linha do tempo
    // ------------------------------------------------------------------------------------------------

    @Test
    void timeline_cashbackDeDuasSessoes_umaLinhaSo() {
        cliente("A", "Ana");
        Long p = pedido("A", "MESA", "50.00", "0", diasAtras(1));
        cashback("A", p, "EARNED", "0.75", AGORA, AGORA.plus(Duration.ofDays(90)), null);
        cashback("A", p, "EARNED", "0.75", AGORA, AGORA.plus(Duration.ofDays(90)), null);

        List<EventoTimeline> itens = crm.getCustomerTimeline(ids.get("A"), EnumSet.of(Tipo.CASHBACK), null, 20, true)
                .itens();

        assertThat(itens).singleElement().satisfies(e -> {
            assertThat(e.valor()).isEqualByComparingTo("1.50");
            assertThat(e.orderId()).isEqualTo(p);
            assertThat(e.titulo()).startsWith("Ganhou cashback").endsWith("(2 itens)");
        });
    }

    @Test
    void timeline_paginaSemRepetirNemPular_noMesmoInstante() {
        cliente("A", "Ana");
        Instant mesmo = AGORA.minus(Duration.ofHours(1));
        for (int i = 0; i < 5; i++) {
            nota("A", "nota " + i, mesmo);
        }
        pedido("A", "BALCAO", "10.00", "0", mesmo);

        List<String> vistos = new ArrayList<>();
        String cursor = null;
        int paginas = 0;
        do {
            EventoTimeline.Pagina pagina = crm.getCustomerTimeline(ids.get("A"), EnumSet.allOf(Tipo.class), cursor,
                    2, true);
            pagina.itens().forEach(e -> vistos.add(e.id()));
            cursor = pagina.proximoCursor();
            paginas++;
        } while (cursor != null && paginas < 10);

        assertThat(vistos).hasSize(6).doesNotHaveDuplicates();
        assertThat(paginas).isEqualTo(3);
        // Mesmo instante: PEDIDO vem antes de NOTA (tipo DESC).
        assertThat(vistos.get(0)).startsWith("PEDIDO:");
    }

    @Test
    void timeline_atencao_marcacaoERemocao_descricaoSoParaQuemGerencia() {
        cliente("A", "Ana");
        jdbc.update("INSERT INTO cliente_atencao (customer_id, nivel, motivo, descricao, marcado_por, marcado_em,"
                + " removido_em, removido_por, motivo_remocao) VALUES (?, 'SUSPEITO', 'CALOTE', 'deixou 3 marcados',"
                + " 'gerente', ?, ?, 'dono', 'pagou tudo')", ids.get("A"),
                Timestamp.from(AGORA.minus(Duration.ofDays(3))), Timestamp.from(AGORA.minus(Duration.ofDays(1))));

        List<EventoTimeline> gerente = crm.getCustomerTimeline(ids.get("A"), EnumSet.of(Tipo.ATENCAO), null, 20,
                true).itens();
        List<EventoTimeline> operador = crm.getCustomerTimeline(ids.get("A"), EnumSet.of(Tipo.ATENCAO), null, 20,
                false).itens();

        assertThat(gerente).extracting(EventoTimeline::titulo).containsExactly(
                "Marcação de atenção removida: pagou tudo", "Marcado como suspeito · calote: deixou 3 marcados");
        assertThat(operador).extracting(EventoTimeline::titulo).containsExactly(
                "Marcação de atenção removida", "Marcado como suspeito · calote");
        assertThat(gerente).extracting(EventoTimeline::autor).containsExactly("dono", "gerente");
    }

    @Test
    void timeline_semTipos_vazia_eCursorLixo_400() {
        cliente("A", "Ana");
        pedido("A", "BALCAO", "10.00", "0", diasAtras(1));

        assertThat(crm.getCustomerTimeline(ids.get("A"), Set.of(), null, 20, true).itens()).isEmpty();
        assertThatThrownBy(() -> crm.getCustomerTimeline(ids.get("A"), EnumSet.allOf(Tipo.class), "lixo!", 20, true))
                .isInstanceOf(InvalidCustomerFilterException.class);
    }

    // ------------------------------------------------------------------------------------------------
    // GET /orders?produto=
    // ------------------------------------------------------------------------------------------------

    @Test
    void pedidosPorProduto_nomeDoItemSemAcento_sku_nomeAtual_eFaixa() {
        cliente("A", "Ana");
        produto("PAI-" + token, "VAR-" + token, null, null);
        jdbc.update("UPDATE product SET name = ? WHERE sku = ?", "Zomo Uva " + token, "PAI-" + token);
        Long faixa = faixa("Ouro " + token);

        Long porNome = pedido("A", "BALCAO", "10.00", "0", diasAtras(1));
        item(porNome, "Y-" + token, "Essência Maçã " + token, "1", "10.00");
        Long porVariacao = pedido("A", "BALCAO", "10.00", "0", diasAtras(1));
        item(porVariacao, "VAR-" + token, "nome antigo", "1", "10.00");
        Long porFaixa = pedido("A", "MESA", "10.00", "0", diasAtras(1));
        item(porFaixa, "SESS-" + faixa, "Sessão", "1", "10.00");

        assertThat(pedidosCom("essencia maca " + token)).containsExactly(porNome);
        assertThat(pedidosCom("y-" + token)).containsExactly(porNome);
        assertThat(pedidosCom("zomo uva " + token)).containsExactly(porVariacao);
        assertThat(pedidosCom("ouro " + token)).containsExactly(porFaixa);
        assertThat(pedidosCom(token)).containsExactlyInAnyOrder(porNome, porVariacao, porFaixa);
    }

    // ------------------------------------------------------------------------------------------------

    private List<Long> pedidosCom(String produto) {
        PageResult<Order> r = orderRepository.findAll(new OrderFilter(null, null, ids.get("A"), null, null, null,
                null, null, produto), 0, 50);
        return r.content().stream().map(Order::id).toList();
    }

    private static Instant diasAtras(int dias) {
        return AGORA.minus(Duration.ofDays(dias));
    }

    private void cliente(String chave, String nome) {
        Customer c = customerRepository.save(Customer.create(nome + " " + token, null,
                chave.toLowerCase() + "." + token + "@teste.com", null, "Balcão"));
        em.flush();
        ids.put(chave, c.id());
    }

    private Long pedido(String chave, String canal, String total, String resgatado, Instant quando) {
        String numero = UUID.randomUUID().toString().substring(0, 20);
        BigDecimal bruto = new BigDecimal(total);
        BigDecimal cashback = new BigDecimal(resgatado);
        boolean mesa = canal.equals("MESA");
        jdbc.update("""
                INSERT INTO sales_order (order_number, channel, status, customer_id, session_id, warehouse_code,
                    total_amount, discount_amount, cashback_redeemed, net_amount, service_fee_amount, comanda_id,
                    table_label, sold_at, version)
                VALUES (?, ?, 'CONCLUIDO', ?, ?, 'LOJA-01', ?, 0, ?, ?, 0, ?, ?, ?, 0)
                """, numero, canal, ids.get(chave), canal.equals("MARKETPLACE") ? null : sessaoCaixa, bruto, cashback,
                bruto.subtract(cashback), mesa ? comanda() : null, mesa ? "Mesa 1" : null, Timestamp.from(quando));
        return jdbc.queryForObject("SELECT id FROM sales_order WHERE order_number = ?", Long.class, numero);
    }

    private Long comanda() {
        String mesa = "Mesa " + UUID.randomUUID();
        jdbc.update("INSERT INTO comanda (session_id, warehouse_code, table_or_customer_label, status, opened_by,"
                + " opened_at) VALUES (?, 'LOJA-01', ?, 'ABERTA', 'teste', ?)", sessaoCaixa, mesa,
                Timestamp.from(AGORA));
        return jdbc.queryForObject("SELECT id FROM comanda WHERE table_or_customer_label = ?", Long.class, mesa);
    }

    private Long item(Long pedido, String sku, String nome, String quantidade, String preco) {
        jdbc.update("""
                INSERT INTO order_item (order_id, sku, product_name, quantity, unit_price, discount_amount, mode,
                    courtesy, promotion_discount_amount, benefits_excluded)
                VALUES (?, ?, ?, ?, ?, 0, 'NORMAL', FALSE, 0, FALSE)
                """, pedido, sku, nome, new BigDecimal(quantidade), new BigDecimal(preco));
        return jdbc.queryForObject("SELECT MAX(id) FROM order_item WHERE order_id = ?", Long.class, pedido);
    }

    private void reembolso(Long pedido, Long item, String sku, String quantidade, String valor) {
        jdbc.update("INSERT INTO order_item_refund (order_id, order_item_id, sku, quantity, destination, amount,"
                + " created_by, created_at) VALUES (?, ?, ?, ?, 'RESTOCK', ?, 'teste', ?)", pedido, item, sku,
                new BigDecimal(quantidade), new BigDecimal(valor), Timestamp.from(AGORA));
    }

    private void marcado(String chave, Long pedido, String valor, String pago, Instant vencimento) {
        jdbc.update("INSERT INTO customer_receivable (customer_id, order_id, session_id, amount, amount_paid, due_date,"
                + " status, created_at, created_by, version) VALUES (?, ?, ?, ?, ?, ?, 'PARCIAL', ?, 'teste', 0)",
                ids.get(chave), pedido, sessaoCaixa, new BigDecimal(valor), new BigDecimal(pago),
                java.sql.Date.valueOf(vencimento.atZone(java.time.ZoneId.of("America/Sao_Paulo")).toLocalDate()),
                Timestamp.from(AGORA));
    }

    private Long cashback(String chave, Long pedido, String tipo, String valor, Instant libera, Instant vence,
            Long anula) {
        jdbc.update("INSERT INTO cashback_entry (customer_id, order_id, type, amount, available_at, expires_at,"
                + " reverses_entry_id, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)", ids.get(chave), pedido, tipo,
                new BigDecimal(valor), Timestamp.from(libera), vence == null ? null : Timestamp.from(vence), anula,
                Timestamp.from(AGORA));
        return jdbc.queryForObject("SELECT MAX(id) FROM cashback_entry WHERE customer_id = ?", Long.class,
                ids.get(chave));
    }

    private Long ganhoNoItem(String chave, Long pedido, Long item, String valor) {
        jdbc.update("INSERT INTO cashback_entry (customer_id, order_id, order_item_id, type, amount, available_at,"
                + " expires_at, created_at) VALUES (?, ?, ?, 'EARNED', ?, ?, ?, ?)", ids.get(chave), pedido, item,
                new BigDecimal(valor), Timestamp.from(AGORA.minus(Duration.ofHours(1))),
                Timestamp.from(AGORA.plus(Duration.ofDays(90))), Timestamp.from(AGORA));
        return jdbc.queryForObject("SELECT MAX(id) FROM cashback_entry WHERE customer_id = ?", Long.class,
                ids.get(chave));
    }

    private void nota(String chave, String texto, Instant quando) {
        jdbc.update("INSERT INTO customer_notes (customer_id, autor, texto, criado_em) VALUES (?, 'teste', ?, ?)",
                ids.get(chave), texto, Timestamp.from(quando));
    }

    private Long faixa(String nome) {
        jdbc.update("INSERT INTO session_tier (nome, preco, ordem, ativo) VALUES (?, 50.00, 0, TRUE)", nome);
        return jdbc.queryForObject("SELECT id FROM session_tier WHERE nome = ?", Long.class, nome);
    }

    private void produto(String sku, String variacao, Long categoria, Long marca) {
        ProductEntity p = new ProductEntity();
        p.setSku(sku);
        p.setName("Produto " + token);
        p.setType("SIMPLES");
        p.setUnit("UN");
        p.setStatus("ATIVO");
        p.setActive(true);
        p.setSalePrice(new BigDecimal("50.00"));
        p.setCategoryId(categoria);
        p.setBrandId(marca);
        Long id = productJpaRepository.save(p).getId();
        em.flush();
        jdbc.update("INSERT INTO product_variant (product_id, sku, active) VALUES (?, ?, TRUE)", id, variacao);
    }
}
