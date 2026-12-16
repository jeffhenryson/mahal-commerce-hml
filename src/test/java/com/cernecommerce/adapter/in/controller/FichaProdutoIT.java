package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.out.persistence.entity.WarehouseEntity;
import com.cernecommerce.adapter.out.persistence.repository.WarehouseJpaRepository;
import com.cernecommerce.core.domain.model.estoque.MovementType;
import com.cernecommerce.core.domain.model.estoque.StockMovementOrigin;
import com.cernecommerce.core.domain.model.estoque.StockMovementOriginContext;
import com.cernecommerce.core.domain.model.estoque.StockMovementOriginType;
import com.cernecommerce.core.domain.model.estoque.WarehouseType;
import com.cernecommerce.core.domain.model.estoque.caixa.BoxComposition;
import com.cernecommerce.core.ports.in.CaixaUseCase;
import com.cernecommerce.core.ports.in.EstoqueUseCase;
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
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Ficha rápida do produto de ponta a ponta (PROMPT_BACKEND_CRM_FICHAS, fatia D1). Desfeito pelo rollback. */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class FichaProdutoIT {

    private static final SimpleGrantedAuthority READ = new SimpleGrantedAuthority("ESTOQUE_PRODUCT_READ");
    private static final SimpleGrantedAuthority CUSTO = new SimpleGrantedAuthority("ESTOQUE_COST_READ");
    private static final SimpleGrantedAuthority CLIENTE = new SimpleGrantedAuthority("CRM_CUSTOMER_READ");
    private static final SimpleGrantedAuthority MANAGE = new SimpleGrantedAuthority("ESTOQUE_PRODUCT_MANAGE");
    private static final SimpleGrantedAuthority PRECO = new SimpleGrantedAuthority("ESTOQUE_PRODUCT_PRICE_MANAGE");

    @Autowired WebApplicationContext context;
    @Autowired EstoqueUseCase estoque;
    @Autowired CaixaUseCase caixas;
    @Autowired WarehouseJpaRepository warehouses;
    @Autowired JdbcTemplate jdbc;
    @PersistenceContext EntityManager em;

    private MockMvc mvc;
    private String token;
    private String wh;
    private Long whId;
    private Long sessaoCaixa;
    private String pai;

    @BeforeEach
    void cenario() throws Exception {
        mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        token = "FP" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        WarehouseEntity w = new WarehouseEntity();
        w.setCode("W-" + token);
        w.setName("Ficha");
        w.setType(WarehouseType.LOJA_FISICA);
        w.setActive(true);
        w = warehouses.save(w);
        wh = w.getCode();
        whId = w.getId();
        jdbc.update("INSERT INTO cash_register_session (operator, opened_at, opening_amount, warehouse_code, status)"
                + " VALUES (?, ?, 0, ?, 'OPEN')", token, Timestamp.from(Instant.now()), wh);
        sessaoCaixa = jdbc.queryForObject("SELECT id FROM cash_register_session WHERE operator = ?", Long.class, token);

        // Pai a R$ 40 (custo 10); a 100 g tem preço próprio de R$ 80 e herda o custo.
        pai = token + "-P";
        mvc.perform(post("/estoque/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"" + pai + "\",\"name\":\"Essência " + token + "\",\"brand\":\"Zomo\","
                                + "\"pricing\":{\"costPrice\":10,\"salePrice\":40},\"variants\":["
                                + "{\"sku\":\"" + pai + "-50\",\"attributes\":[{\"type\":\"Cor\",\"value\":\"Roxa #800080\"},"
                                + "{\"type\":\"Tamanho\",\"value\":\"50 g\"}]},"
                                + "{\"sku\":\"" + pai + "-100\",\"pricing\":{\"salePrice\":80},"
                                + "\"attributes\":[{\"type\":\"Tamanho\",\"value\":\"100 g\"}]}]}")
                        .with(user("gerente").authorities(MANAGE, PRECO)))
                .andExpect(status().isCreated());
        estoque.adjustStock(pai + "-50", wh, MovementType.ENTRADA, new BigDecimal("12"), "Compra", "ana");
        estoque.adjustStock(pai + "-100", wh, MovementType.ENTRADA, new BigDecimal("3"), "Compra", "ana");
        em.flush();
        jdbc.update("INSERT INTO stock_reorder_point (sku, warehouse_id, min_quantity) VALUES (?, ?, 10)",
                pai + "-50", whId);
        jdbc.update("INSERT INTO stock_reorder_point (sku, warehouse_id, min_quantity) VALUES (?, ?, 5)",
                pai + "-100", whId);
    }

    private ResultActions resumo(String sku, SimpleGrantedAuthority... permissoes) throws Exception {
        em.flush();
        em.clear();
        return mvc.perform(get("/estoque/products/" + sku + "/resumo").param("warehouseCode", wh)
                .with(user("ana").authorities(permissoes)));
    }

    /** Venda de balcão já paga; devolve o id do item. */
    private Long venda(String sku, String nome, int quantidade, int diasAtras) {
        Instant quando = Instant.now().minus(Duration.ofDays(diasAtras));
        String numero = "F" + UUID.randomUUID().toString().substring(0, 12);
        BigDecimal total = BigDecimal.valueOf(40L * quantidade);
        jdbc.update("INSERT INTO sales_order (order_number, channel, status, session_id, warehouse_code,"
                + " total_amount, discount_amount, cashback_redeemed, net_amount, service_fee_amount, sold_at, version)"
                + " VALUES (?, 'BALCAO', 'CONCLUIDO', ?, ?, ?, 0, 0, ?, 0, ?, 0)", numero, sessaoCaixa, wh, total, total,
                Timestamp.from(quando));
        Long pedido = jdbc.queryForObject("SELECT id FROM sales_order WHERE order_number = ?", Long.class, numero);
        jdbc.update("INSERT INTO order_item (order_id, sku, product_name, quantity, unit_price, discount_amount,"
                + " mode, courtesy, promotion_discount_amount, benefits_excluded)"
                + " VALUES (?, ?, ?, ?, 40, 0, 'NORMAL', FALSE, 0, FALSE)", pedido, sku, nome, quantidade);
        return jdbc.queryForObject("SELECT MAX(id) FROM order_item WHERE order_id = ?", Long.class, pedido);
    }

    private void reembolso(Long item, String sku, int quantidade) {
        Long pedido = jdbc.queryForObject("SELECT order_id FROM order_item WHERE id = ?", Long.class, item);
        jdbc.update("INSERT INTO order_item_refund (order_id, order_item_id, sku, quantity, destination, amount,"
                + " created_by, created_at) VALUES (?, ?, ?, ?, 'RESTOCK', 40, 'teste', ?)", pedido, item, sku,
                quantidade, Timestamp.from(Instant.now()));
    }

    @Test
    void pai_somaAsVariacoes_descontaReembolso_eSugereSkuASku() throws Exception {
        Long item = venda(pai + "-50", "Essência", 5, 3);
        reembolso(item, pai + "-50", 2);
        venda(pai + "-100", "Essência", 3, 10);
        venda(pai + "-50", "Essência", 50, 45);

        resumo(pai, READ, CUSTO).andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("PRODUTO"))
                .andExpect(jsonPath("$.marca").value("Zomo"))
                .andExpect(jsonPath("$.preco").value(40.0))
                .andExpect(jsonPath("$.custo").value(10.0))
                .andExpect(jsonPath("$.margemPercent").value(75.0))
                .andExpect(jsonPath("$.status.ativo").value(true))
                .andExpect(jsonPath("$.status.emTeste").value(false))
                .andExpect(jsonPath("$.teste").isEmpty())
                .andExpect(jsonPath("$.estoque.saldo").value(15))
                .andExpect(jsonPath("$.estoque.disponivel").value(15))
                .andExpect(jsonPath("$.estoque.caixas").isEmpty())
                .andExpect(jsonPath("$.variantes", hasSize(2)))
                .andExpect(jsonPath("$.variantes[?(@.sku == '" + pai + "-50')].rotulo", contains("Roxa · 50 g")))
                .andExpect(jsonPath("$.variantes[?(@.sku == '" + pai + "-100')].saldo", contains(3)))
                // 6 vendidas em 30 dias (5 − 2 reembolsadas + 3): 15 × 30 ÷ 6 = 75 dias; 6 × 7 ÷ 30 = 1,4.
                .andExpect(jsonPath("$.giro.coberturaDias").value(75.0))
                .andExpect(jsonPath("$.giro.ritmoSemanal").value(1.4))
                // Mínimos 10 + 5. A sobra da 50 g (12) não cobre a falta da 100 g (3 de 5).
                .andExpect(jsonPath("$.giro.pontoReposicao").value(15))
                .andExpect(jsonPath("$.giro.sugestaoCompra").value(2))
                .andExpect(jsonPath("$.ultimaVendaEm").isNotEmpty())
                .andExpect(jsonPath("$.ultimaEntradaEm").isNotEmpty());
    }

    private void itemNoMesmoPedido(Long item, String sku, String nome) {
        jdbc.update("INSERT INTO order_item (order_id, sku, product_name, quantity, unit_price, discount_amount,"
                + " mode, courtesy, promotion_discount_amount, benefits_excluded)"
                + " SELECT order_id, ?, ?, 1, 5, 0, 'NORMAL', FALSE, 0, FALSE FROM order_item WHERE id = ?", sku, nome,
                item);
    }

    private Long cliente(String nome, Long item) {
        jdbc.update("INSERT INTO customers (nome, email, cadastrado_em, estagio, segmento, segmento_manual)"
                + " VALUES (?, ?, ?, 'CLIENTE_ATIVO', 'Novo', FALSE)", nome + " " + token, nome + token + "@teste.com", Timestamp.from(Instant.now()));
        Long id = jdbc.queryForObject("SELECT id FROM customers WHERE email = ?", Long.class,
                nome + token + "@teste.com");
        jdbc.update("UPDATE sales_order SET customer_id = ? WHERE id = (SELECT order_id FROM order_item WHERE id = ?)",
                id, item);
        return id;
    }

    private ResultActions vendas(String sku, Long clienteId, SimpleGrantedAuthority... permissoes) throws Exception {
        em.flush();
        em.clear();
        return mvc.perform(get("/estoque/products/" + sku + "/vendas")
                .param("clienteId", clienteId == null ? "" : clienteId.toString())
                .with(user("ana").authorities(permissoes)));
    }

    @Test
    void vendas_totaisComparacaoClientesEJuntos() throws Exception {
        // R$ 40 cada. Janela: 5 (2 reembolsadas, R$ 40 devolvidos) com custo 10, e 3 sem custo. Anterior: 4.
        Long a = venda(pai + "-50", "Essência", 5, 3);
        jdbc.update("UPDATE order_item SET cost_price = 10 WHERE id = ?", a);
        reembolso(a, pai + "-50", 2);
        Long b = venda(pai + "-100", "Essência", 3, 10);
        Long c = venda(pai, "Essência", 4, 45);
        Long ana = cliente("Ana", a);
        jdbc.update("UPDATE sales_order SET customer_id = ? WHERE id = (SELECT order_id FROM order_item WHERE id = ?)",
                ana, c);
        // Nos dois pedidos da janela, um carvão; num deles, uma sessão.
        itemNoMesmoPedido(a, "CARV-" + token, "Carvão");
        itemNoMesmoPedido(b, "CARV-" + token, "Carvão");
        itemNoMesmoPedido(a, "SESS-PESSOAL", "SESS-PESSOAL");

        vendas(pai, ana, READ, CUSTO, CLIENTE).andExpect(status().isOk())
                .andExpect(jsonPath("$.totais.unidades").value(6))
                .andExpect(jsonPath("$.totais.faturamento").value(280.0))
                .andExpect(jsonPath("$.totais.lucro").value(130.0))
                .andExpect(jsonPath("$.totais.margemPercent").value(81.25))
                .andExpect(jsonPath("$.totais.receitaSemCusto").value(120.0))
                .andExpect(jsonPath("$.totais.pedidos").value(2))
                .andExpect(jsonPath("$.anterior.unidades").value(4))
                .andExpect(jsonPath("$.serie.granularidade").value("DIA"))
                .andExpect(jsonPath("$.serie.pontos", hasSize(30)))
                .andExpect(jsonPath("$.horarios", hasSize(24)))
                .andExpect(jsonPath("$.canais", hasSize(1)))
                .andExpect(jsonPath("$.canais[0].canal").value("BALCAO"))
                .andExpect(jsonPath("$.semCadastroPercent").value(50.0))
                .andExpect(jsonPath("$.topClientes", hasSize(1)))
                .andExpect(jsonPath("$.topClientes[0].nome").value("Ana " + token))
                .andExpect(jsonPath("$.topClientes[0].unidades").value(3))
                .andExpect(jsonPath("$.compradoJunto", hasSize(2)))
                .andExpect(jsonPath("$.compradoJunto[0].nome").value("Carvão"))
                .andExpect(jsonPath("$.compradoJunto[0].pedidos").value(2))
                .andExpect(jsonPath("$.compradoJunto[0].percentual").value(100.0))
                .andExpect(jsonPath("$.compradoJunto[1].tipo").value("SESSAO"))
                // O bloco do cliente soma a história inteira, inclusive a venda de 45 dias atrás.
                .andExpect(jsonPath("$.cliente.vezes").value(2))
                .andExpect(jsonPath("$.cliente.unidades").value(7));

        vendas(pai + "-100", null, READ, CUSTO, CLIENTE).andExpect(status().isOk())
                .andExpect(jsonPath("$.totais.unidades").value(3))
                .andExpect(jsonPath("$.totais.lucro").isEmpty())
                .andExpect(jsonPath("$.cliente").isEmpty());

        vendas(pai, ana, READ).andExpect(status().isOk())
                .andExpect(jsonPath("$.totais.faturamento").value(280.0))
                .andExpect(jsonPath("$.totais.lucro").isEmpty())
                .andExpect(jsonPath("$.totais.receitaSemCusto").isEmpty())
                .andExpect(jsonPath("$.topClientes", hasSize(0)))
                .andExpect(jsonPath("$.cliente").isEmpty())
                .andExpect(jsonPath("$.semCadastroPercent").value(50.0));

        // Outra variação do mesmo produto no pedido não é "comprado junto".
        itemNoMesmoPedido(b, pai + "-50", "Essência");
        vendas(pai + "-100", null, READ).andExpect(status().isOk())
                .andExpect(jsonPath("$.compradoJunto", hasSize(1)))
                .andExpect(jsonPath("$.compradoJunto[0].sku").value("CARV-" + token));
    }

    @Test
    void vendas_sessaoEFiltrosInvalidos() throws Exception {
        venda("SESS-PESSOAL", "Sessão", 2, 1);
        vendas("SESS-PESSOAL", null, READ, CUSTO).andExpect(status().isOk())
                .andExpect(jsonPath("$.totais.lucro").isEmpty());
        vendas(token + "-NAO-EXISTE", null, READ).andExpect(status().isNotFound());
        for (String[] f : new String[][] {{"2026-01-10", "2026-01-09"}, {"2025-01-01", "2026-01-02"},
                {"ontem", "2026-01-09"}}) {
            mvc.perform(get("/estoque/products/" + pai + "/vendas").param("de", f[0]).param("ate", f[1])
                            .with(user("ana").authorities(READ)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("INVALID_FILTER"));
        }
    }

    private Long pedidoDo(Long item) {
        return jdbc.queryForObject("SELECT order_id FROM order_item WHERE id = ?", Long.class, item);
    }

    private void saida(String sku, int quantidade, String motivo, StockMovementOrigin origem) {
        movimento(sku, MovementType.SAIDA, quantidade, motivo, origem);
    }

    private void movimento(String sku, MovementType tipo, int quantidade, String motivo, StockMovementOrigin origem) {
        try (var escopo = StockMovementOriginContext.open(origem)) {
            estoque.adjustStock(sku, wh, tipo, BigDecimal.valueOf(quantidade), motivo, "ana");
        }
        em.flush();
    }

    private Long comanda(String status, Long... pedidos) {
        String mesa = "Mesa " + UUID.randomUUID();
        jdbc.update("INSERT INTO comanda (session_id, warehouse_code, table_or_customer_label, status, opened_by,"
                + " opened_at) VALUES (?, ?, ?, ?, 'ana', ?)", sessaoCaixa, wh, mesa, status,
                Timestamp.from(Instant.now()));
        Long id = jdbc.queryForObject("SELECT id FROM comanda WHERE table_or_customer_label = ?", Long.class, mesa);
        for (Long pedido : pedidos) {
            jdbc.update("UPDATE sales_order SET comanda_id = ? WHERE id = ?", id, pedido);
        }
        return id;
    }

    private void linhaDaComanda(Long comanda, String sku, String essencia, Long pedido) {
        jdbc.update("INSERT INTO comanda_item (comanda_id, sku, essence_sku, closed_in_order_id, quantity, unit_price,"
                + " added_at, mode, courtesy, essence2_package, compra_na_loja, promotion_discount_amount, pay_later,"
                + " vaso_grande, carvao_cortesia, benefits_excluded) VALUES (?, ?, ?, ?, 1, 40, ?, 'NORMAL', FALSE,"
                + " FALSE, FALSE, 0, FALSE, FALSE, FALSE, FALSE)", comanda, sku, essencia, pedido,
                Timestamp.from(Instant.now()));
    }

    private ResultActions movimentos(String sku, String query, SimpleGrantedAuthority... permissoes) throws Exception {
        em.flush();
        em.clear();
        return mvc.perform(get("/estoque/products/" + sku + "/movimentos?" + query)
                .with(user("ana").authorities(permissoes)));
    }

    @Test
    void movimentos_categoriaPedidoEClienteNosTresCasos() throws Exception {
        Long balcao = pedidoDo(venda(pai + "-50", "Essência", 1, 0));
        saida(pai + "-50", 1, "Venda balcão", StockMovementOrigin.order(balcao));
        Long app = pedidoDo(venda(pai + "-50", "Essência", 1, 0));
        jdbc.update("INSERT INTO stock_reservation (sku, warehouse_id, quantity, owner_reference, status, expires_at,"
                + " created_at, username) VALUES (?, ?, 1, ?, 'CONSUMED', ?, ?, 'ana')", pai + "-50", whId,
                "ORDER:" + app, Timestamp.from(Instant.now()), Timestamp.from(Instant.now()));
        Long reserva = jdbc.queryForObject("SELECT MAX(id) FROM stock_reservation WHERE owner_reference = ?",
                Long.class, "ORDER:" + app);
        saida(pai + "-50", 1, "Consumo da reserva", new StockMovementOrigin(StockMovementOriginType.RESERVATION,
                reserva));
        Long itemMesa = venda("SESS-PESSOAL", "Sessão", 1, 0);
        Long mesa = pedidoDo(itemMesa);
        saida(pai + "-50", 1, "Uso da loja", StockMovementOrigin.comanda(comanda("FECHADA", mesa)));
        Long ana = cliente("Ana", itemMesa);
        movimento(pai + "-50", MovementType.ENTRADA, 1, "Reembolso do pedido", StockMovementOrigin.order(balcao));
        movimento(pai + "-50", MovementType.AJUSTE, 8, "Contagem #9",
                new StockMovementOrigin(StockMovementOriginType.STOCK_COUNT, 9L));

        movimentos(pai, "", READ, CUSTO, CLIENTE).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(7))
                .andExpect(jsonPath("$.destaque").isEmpty())
                .andExpect(jsonPath("$.content[*].categoria",
                        contains("CONTAGEM", "DEVOLUCAO", "VENDA", "VENDA", "VENDA", "ENTRADA", "ENTRADA")))
                .andExpect(jsonPath("$.content[0].id").isNumber())
                .andExpect(jsonPath("$.content[1].orderId").value(balcao))
                .andExpect(jsonPath("$.content[2].orderId").value(mesa))
                .andExpect(jsonPath("$.content[2].customerName").value("Ana " + token))
                .andExpect(jsonPath("$.content[2].variantLabel").value("Cor: Roxa #800080 · Tamanho: 50 g"))
                .andExpect(jsonPath("$.content[3].orderId").value(app))
                .andExpect(jsonPath("$.content[4].orderId").value(balcao))
                .andExpect(jsonPath("$.content[4].origemCaixas").isEmpty())
                .andExpect(jsonPath("$.content[5].orderId").isEmpty())
                .andExpect(jsonPath("$.content[5].warehouseCode").value(wh));

        movimentos(pai, "tipo=VENDA&tipo=DEVOLUCAO", READ).andExpect(jsonPath("$.totalElements").value(4));
        movimentos(pai + "-100", "", READ).andExpect(jsonPath("$.totalElements").value(1));
        movimentos(pai, "clienteId=" + ana, READ).andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].customerId").value(ana))
                .andExpect(jsonPath("$.content[0].customerName").isEmpty());
        movimentos(pai, "warehouseCode=NAO-EXISTE", READ).andExpect(status().isBadRequest());
        movimentos(pai, "tipo=XPTO", READ).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_FILTER"));
        movimentos(pai, "size=0", READ).andExpect(status().isBadRequest());
        movimentos(token + "-NAO-EXISTE", "", READ).andExpect(status().isNotFound());
        movimentos(pai, "", CUSTO).andExpect(status().isForbidden());
    }

    @Test
    void movimentos_contaDividida_casaPorSku_eNaoChuta() throws Exception {
        Long p1 = pedidoDo(venda(pai + "-50", "Essência", 1, 0));
        Long p2 = pedidoDo(venda(pai + "-100", "Essência", 1, 0));
        Long mesa = comanda("FECHADA", p1, p2);
        // A 50 g só no primeiro pedido, como essência da sessão; a 100 g nos dois.
        linhaDaComanda(mesa, "SESS-PESSOAL", pai + "-50", p1);
        linhaDaComanda(mesa, pai + "-100", null, p1);
        linhaDaComanda(mesa, pai + "-100", null, p2);
        saida(pai + "-50", 1, "Uso da loja", StockMovementOrigin.comanda(mesa));
        saida(pai + "-100", 1, "Comanda", StockMovementOrigin.comanda(mesa));

        movimentos(pai, "tipo=VENDA", READ).andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].originType").value("COMANDA"))
                .andExpect(jsonPath("$.content[0].orderId").isEmpty())
                .andExpect(jsonPath("$.content[1].orderId").value(p1));
        // O pedido 2 só teria a linha ambígua: não é destacado.
        movimentos(pai, "destacarPedidoId=" + p2, READ).andExpect(jsonPath("$.destaque").isEmpty())
                .andExpect(jsonPath("$.page").value(0));
    }

    @Test
    void movimentos_destacaAPaginaDoPedido() throws Exception {
        Long item = venda(pai + "-50", "Essência", 2, 0);
        Long pedido = pedidoDo(item);
        Long ana = cliente("Ana", item);
        saida(pai + "-50", 1, "Venda balcão", StockMovementOrigin.order(pedido));
        saida(pai + "-50", 1, "Venda balcão", StockMovementOrigin.order(pedido));
        for (int i = 0; i < 3; i++) {
            saida(pai + "-50", 1, "Perda", StockMovementOrigin.manual());
        }
        // Do mais novo: 3 perdas, 2 do pedido, 2 entradas. De dois em dois, o pedido começa na página 1, posição 1.
        movimentos(pai, "size=2&page=0&destacarPedidoId=" + pedido, READ).andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.totalPages").value(4))
                .andExpect(jsonPath("$.destaque.page").value(1))
                .andExpect(jsonPath("$.destaque.indices", contains(1)))
                .andExpect(jsonPath("$.content[0].categoria").value("AJUSTE"));
        // Com o cliente, a lista é só dele e o pedido vai para a primeira página.
        movimentos(pai, "size=2&page=3&clienteId=" + ana + "&destacarPedidoId=" + pedido, READ)
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.destaque.page").value(0))
                .andExpect(jsonPath("$.destaque.indices", contains(0, 1)));
        // O filtro tira o pedido da lista: vem a página pedida.
        movimentos(pai, "size=1&page=1&tipo=ENTRADA&destacarPedidoId=" + pedido, READ)
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.destaque").isEmpty());
    }

    @Test
    void movimentos_sessao_vemDasVendas() throws Exception {
        jdbc.update("INSERT INTO session_tier (nome, preco, ordem, ativo) VALUES (?, 50.00, 0, TRUE)", "Ouro " + token);
        String sess = "SESS-" + jdbc.queryForObject("SELECT id FROM session_tier WHERE nome = ?", Long.class,
                "Ouro " + token);
        Long velha = venda(sess, "Sessão", 1, 5);
        Long nova = venda(sess, "Sessão", 2, 1);

        movimentos(sess, "size=1&destacarPedidoId=" + pedidoDo(velha), READ).andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.destaque.page").value(1))
                .andExpect(jsonPath("$.content[0].id").value("venda-" + velha))
                .andExpect(jsonPath("$.content[0].categoria").value("VENDA"))
                .andExpect(jsonPath("$.content[0].productName").value("Sessão de narguilé · Ouro " + token))
                .andExpect(jsonPath("$.content[0].balanceAfter").isEmpty())
                .andExpect(jsonPath("$.content[0].origemCaixas").isEmpty());
        movimentos(sess, "clienteId=" + cliente("Bia", nova), READ)
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].quantity").value(2));
        movimentos(sess, "tipo=ENTRADA", READ).andExpect(jsonPath("$.totalElements").value(0));
    }

    /** Antes da V181 a origem não era gravada: a categoria sai do começo do motivo. */
    @Test
    void movimentos_historicoSemOrigem_classificaPeloMotivo() throws Exception {
        String[][] casos = {{"SAIDA", "Venda balcão sessão #12", "VENDA"}, {"SAIDA", "Comanda #40", "VENDA"},
                {"ENTRADA", "Remoção de item da comanda #40", "DEVOLUCAO"}, {"SAIDA", "Quebrou no balcão", "AJUSTE"},
                {"SAIDA", "Abertura de lata (5 sessões)", "OUTRO"}, {"SAIDA", "Conversão para X — erro", "OUTRO"},
                {"AJUSTE", "Balanço de inventário #3", "CONTAGEM"},
                {"SAIDA", "Quebra automática de embalagem → X", "ABERTURA_CAIXA"}};
        for (int i = 0; i < casos.length; i++) {
            jdbc.update("INSERT INTO stock_movement (sku, warehouse_id, type, quantity, reason, username, created_at)"
                    + " VALUES (?, ?, ?, 1, ?, 'ana', ?)", pai + "-100", whId, casos[i][0], casos[i][1],
                    Timestamp.from(Instant.now().minus(Duration.ofDays(30 + i))));
        }
        String ate = java.time.LocalDate.now().minusDays(20).toString();
        movimentos(pai + "-100", "ate=" + ate, READ).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].categoria", contains(java.util.Arrays.stream(casos)
                        .map(c -> c[2]).toArray())));
    }

    @Test
    void variacao_mostraSoEla() throws Exception {
        venda(pai + "-50", "Essência", 5, 3);

        resumo(pai + "-100", READ, CUSTO).andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value(pai + "-100"))
                .andExpect(jsonPath("$.produtoSku").value(pai))
                .andExpect(jsonPath("$.rotulo").value("100 g"))
                .andExpect(jsonPath("$.preco").value(80.0))
                .andExpect(jsonPath("$.custo").value(10.0))
                .andExpect(jsonPath("$.estoque.saldo").value(3))
                .andExpect(jsonPath("$.variantes", hasSize(1)))
                .andExpect(jsonPath("$.giro.coberturaDias").isEmpty())
                .andExpect(jsonPath("$.giro.sugestaoCompra").value(2))
                .andExpect(jsonPath("$.ultimaVendaEm").isEmpty());
    }

    @Test
    void semPermissaoDeCusto_200ComCustoNulo_eSemLeitura_403() throws Exception {
        resumo(pai, READ).andExpect(status().isOk())
                .andExpect(jsonPath("$.preco").value(40.0))
                .andExpect(jsonPath("$.custo").isEmpty())
                .andExpect(jsonPath("$.margemPercent").isEmpty());
        resumo(pai, CUSTO).andExpect(status().isForbidden());
    }

    @Test
    void caixas_fechadasAbertasEAvulsas() throws Exception {
        String sku = token + "-S";
        mvc.perform(post("/estoque/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"" + sku + "\",\"name\":\"Seda " + token + "\"}")
                        .with(user("gerente").authorities(MANAGE)))
                .andExpect(status().isCreated());
        em.flush();
        caixas.setBoxControlled(sku, true, "ana");
        estoque.adjustStockWithBoxes(sku, wh, new BigDecimal("25"),
                new BoxComposition(List.of(12, 12), BigDecimal.ONE), "Compra", "ana", null, null);
        estoque.adjustStock(sku, wh, MovementType.SAIDA, new BigDecimal("3"), "Venda", "ana");

        resumo(sku, READ).andExpect(status().isOk())
                .andExpect(jsonPath("$.estoque.saldo").value(22))
                .andExpect(jsonPath("$.estoque.caixas.fechadas").value(1))
                .andExpect(jsonPath("$.estoque.caixas.abertas", hasSize(1)))
                .andExpect(jsonPath("$.estoque.caixas.abertas[0].restantes").value(10))
                .andExpect(jsonPath("$.estoque.caixas.abertas[0].inicial").value(12))
                .andExpect(jsonPath("$.estoque.caixas.avulsas").value(0))
                .andExpect(jsonPath("$.giro.pontoReposicao").isEmpty())
                .andExpect(jsonPath("$.giro.sugestaoCompra").isEmpty());

        // D3: a saída de 3 tirou a avulsa e 2 da caixa que abriu; a entrada não tem origem de caixa.
        movimentos(sku, "", READ).andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].origemCaixas", hasSize(2)))
                .andExpect(jsonPath("$.content[0].origemCaixas[0].code").isEmpty())
                .andExpect(jsonPath("$.content[0].origemCaixas[0].unidades").value(1.0))
                .andExpect(jsonPath("$.content[0].origemCaixas[1].code").isNotEmpty())
                .andExpect(jsonPath("$.content[0].origemCaixas[1].unidades").value(2.0))
                .andExpect(jsonPath("$.content[1].origemCaixas").isEmpty());
    }

    @Test
    void kitDeReceita_saldoEQuantosDaParaMontar() throws Exception {
        String kit = token + "-K";
        mvc.perform(post("/estoque/products").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"sku\":\"" + kit + "\",\"name\":\"Kit " + token + "\"}")
                        .with(user("gerente").authorities(MANAGE)))
                .andExpect(status().isCreated());
        em.flush();
        jdbc.update("UPDATE product SET type = 'KIT', kit_mode = 'LOJA' WHERE sku = ?", kit);
        jdbc.update("INSERT INTO product_kit_component (kit_sku, component_sku, quantity) VALUES (?, ?, 5)", kit,
                pai + "-50");

        resumo(kit, READ).andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("KIT"))
                .andExpect(jsonPath("$.estoque.saldo").value(2))
                .andExpect(jsonPath("$.estoque.disponivel").value(2));
    }

    @Test
    void sessao_temNomeEGiro_semEstoqueNemCusto_eInexistente_404() throws Exception {
        jdbc.update("INSERT INTO session_tier (nome, preco, marcas, ordem, ativo) VALUES (?, 50.00, 'Zomo', 0, TRUE)",
                "Premium " + token);
        Long faixa = jdbc.queryForObject("SELECT id FROM session_tier WHERE nome = ?", Long.class, "Premium " + token);
        venda("SESS-" + faixa, "Sessão Premium", 30, 2);

        resumo("SESS-" + faixa, READ, CUSTO).andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("SESSAO"))
                .andExpect(jsonPath("$.nome").value("Sessão de narguilé · Premium " + token))
                .andExpect(jsonPath("$.preco").value(50.0))
                .andExpect(jsonPath("$.estoque").isEmpty())
                .andExpect(jsonPath("$.custo").isEmpty())
                .andExpect(jsonPath("$.giro.ritmoSemanal").value(7.0))
                .andExpect(jsonPath("$.giro.coberturaDias").isEmpty())
                .andExpect(jsonPath("$.ultimaVendaEm").isNotEmpty());

        resumo("SESS-999999999", READ).andExpect(status().isNotFound());
        resumo(token + "-NAO-EXISTE", READ).andExpect(status().isNotFound());
        mvc.perform(get("/estoque/products/" + pai + "/resumo").param("warehouseCode", "NAO-EXISTE")
                        .with(user("ana").authorities(READ)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_FILTER"));
    }
}
