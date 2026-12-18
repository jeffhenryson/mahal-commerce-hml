package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.ProductEntity;
import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.crm.ClienteMetricas;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Cadastro;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Cashback;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Compra;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Faixa;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Fiado;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Recencia;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Valores;
import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.crm.CustomerFilter;
import com.cernecommerce.core.domain.model.crm.CustomerSummary;
import com.cernecommerce.core.domain.model.crm.DetectorDuplicados.Motivo;
import com.cernecommerce.core.domain.model.crm.FiltroOportunidade;
import com.cernecommerce.core.domain.model.crm.Oportunidade;
import com.cernecommerce.core.domain.model.crm.Tag;
import com.cernecommerce.core.domain.model.crm.TagEmLoteResultado;
import com.cernecommerce.core.domain.model.estoque.Brand;
import com.cernecommerce.core.domain.model.estoque.Category;
import com.cernecommerce.core.ports.in.CrmUseCase;
import com.cernecommerce.core.ports.out.crm.ClienteListaQuery;
import com.cernecommerce.core.ports.out.crm.CustomerRepository;
import com.cernecommerce.core.ports.out.crm.CustomerTagRepository;
import com.cernecommerce.core.ports.out.crm.TagRepository;
import com.cernecommerce.core.ports.out.estoque.BrandRepository;
import com.cernecommerce.core.ports.out.estoque.CategoryRepository;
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
import java.sql.Date;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Base de clientes (PROMPT_BACKEND_CRM_FICHAS, fatia A) contra banco (perfil dev, H2). Cada teste busca pelo
 * próprio sufixo, para não ver cliente de outro. {@link ClienteListaPostgresIT} repete tudo no Postgres.
 */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class ClienteListaJdbcIT {

    /** 20/03/2031, meio-dia na loja. */
    static final Instant AGORA = Instant.parse("2031-03-20T15:00:00Z");
    private static final BigDecimal CEM = new BigDecimal("100.00");

    @Autowired ClienteListaQuery query;
    @Autowired CrmUseCase crm;
    @Autowired CustomerRepository customerRepository;
    @Autowired TagRepository tagRepository;
    @Autowired CustomerTagRepository customerTagRepository;
    @Autowired CategoryRepository categoryRepository;
    @Autowired BrandRepository brandRepository;
    @Autowired ProductJpaRepository productJpaRepository;
    @Autowired JdbcTemplate jdbc;
    @PersistenceContext EntityManager em;

    private String token;
    private Long sessaoCaixa;
    private final Map<String, Long> ids = new HashMap<>();

    @BeforeEach
    void caixa() {
        token = "cl" + UUID.randomUUID().toString().substring(0, 8);
        jdbc.update("INSERT INTO cash_register_session (operator, opened_at, opening_amount, warehouse_code, status)"
                + " VALUES (?, ?, 0, 'LOJA-01', 'OPEN')", token, Timestamp.from(AGORA));
        sessaoCaixa = jdbc.queryForObject("SELECT id FROM cash_register_session WHERE operator = ?", Long.class, token);
    }

    // ------------------------------------------------------------------------------------------------
    // Pedidos: LTV, ticket, frequência, canal, período
    // ------------------------------------------------------------------------------------------------

    /**
     * A: 4 pedidos em 3 dias da loja (o último às 22h, já dia seguinte em UTC), com reembolso parcial.
     * B: um pedido antigo, pago em parte com cashback e reembolsado pela metade. C: só um pedido não pago.
     */
    private void pedidos() {
        cliente("A", "Ana");
        cliente("B", "Bia");
        cliente("C", "Caio");
        pedido("A", "BALCAO", "100.00", "0", "2031-01-10T15:00:00Z");
        pedido("A", "BALCAO", "100.00", "0", "2031-01-20T15:00:00Z");
        pedido("A", "MARKETPLACE", "100.00", "0", "2031-01-30T15:00:00Z");
        Long ultimo = pedido("A", "MARKETPLACE", "100.00", "0", "2031-01-31T01:00:00Z");
        reembolso(ultimo, item(ultimo, "X-" + token, "2", "50.00"), "X-" + token, "1", "40.00");
        Long antigo = pedido("B", "BALCAO", "250.00", "50.00", "2029-06-01T15:00:00Z");
        reembolso(antigo, item(antigo, "X-" + token, "2", "125.00"), "X-" + token, "1", "125.00");
        Long aberto = pedido("C", "MARKETPLACE", "999.00", "0", "2031-03-01T15:00:00Z");
        jdbc.update("UPDATE sales_order SET status = 'AGUARDANDO_PAGAMENTO' WHERE id = ?", aberto);
    }

    @Test
    void numeros_descontamReembolso_eContamODiaDaLoja() {
        pedidos();

        ClienteMetricas a = um("A");
        assertThat(a.ltv()).isEqualByComparingTo("360.00");
        assertThat(a.pedidos()).isEqualTo(4);
        assertThat(a.ticketMedio()).isEqualByComparingTo("90.00");
        assertThat(a.ultimaCompraEm()).isEqualTo(Instant.parse("2031-01-31T01:00:00Z"));
        assertThat(a.frequenciaDias()).isEqualTo(10);
        // Dois pedidos em cada canal: vale o mais recente.
        assertThat(a.canalPreferido()).isEqualTo("MARKETPLACE");

        // Pagou 200 em dinheiro de 250: a metade devolvida desconta 100, não 125.
        ClienteMetricas b = um("B");
        assertThat(b.ltv()).isEqualByComparingTo("100.00");
        assertThat(b.frequenciaDias()).isNull();

        ClienteMetricas c = um("C");
        assertThat(c.ltv()).isEqualByComparingTo("0");
        assertThat(c.pedidos()).isZero();
        assertThat(c.ultimaCompraEm()).isNull();
        assertThat(c.canalPreferido()).isNull();
    }

    @Test
    void ltvIgualNaListaENaFicha() {
        pedidos();

        CustomerSummary ficha = crm.getCustomerSummary(ids.get("A"));
        CustomerSummary lista = crm.listCustomerSummaries(CustomerFilter.searchOnly("ana " + token), 0, 20)
                .content().get(0);

        assertThat(ficha.ltv()).isEqualByComparingTo("360.00");
        assertThat(lista.ltv()).isEqualByComparingTo(ficha.ltv());
        assertThat(lista.ticketMedio()).isEqualByComparingTo(ficha.ticketMedio());
        assertThat(lista.pedidosCount()).isEqualTo(ficha.pedidosCount());
    }

    @Test
    void trocarOClienteDoPedido_mudaOsDois() {
        pedidos();
        jdbc.update("UPDATE sales_order SET customer_id = ? WHERE customer_id = ?", ids.get("C"), ids.get("B"));

        assertThat(um("B").pedidos()).isZero();
        assertThat(um("C").ltv()).isEqualByComparingTo("100.00");
    }

    @Test
    void periodo12M_mudaFiltroCampoEOrdem_masNaoAUltimaCompra() {
        pedidos();

        ClienteMetricas b = de("B", listar(criterios(true, null, null), "nome", true));
        assertThat(b.pedidos()).isZero();
        assertThat(b.ltv()).isEqualByComparingTo("0");
        assertThat(b.ticketMedio()).isEqualByComparingTo("0");
        assertThat(b.ultimaCompraEm()).isEqualTo(Instant.parse("2029-06-01T15:00:00Z"));

        Valores gastou = new Valores(null, new Faixa(new BigDecimal("1"), null), null);
        assertThat(chaves(listar(criterios(false, null, gastou), "nome", true))).containsExactly("A", "B");
        assertThat(chaves(listar(criterios(true, null, gastou), "nome", true))).containsExactly("A");
    }

    @Test
    void recencia_contaPeloDiaDaLoja_eQuemNuncaComprouFicaFora() {
        pedidos();

        // A última de A foi em 30/01 na loja: 49 dias antes de 20/03.
        assertThat(recencia(new Recencia(49, null, null, null))).containsExactly("A", "B");
        assertThat(recencia(new Recencia(50, null, null, null))).containsExactly("B");
        assertThat(recencia(new Recencia(null, 49, null, null))).containsExactly("A");
        assertThat(recencia(new Recencia(null, 48, null, null))).isEmpty();
        LocalDate dia = LocalDate.parse("2031-01-30");
        assertThat(recencia(new Recencia(null, null, dia, dia))).containsExactly("A");
    }

    @Test
    void faixas_saoInclusivas() {
        pedidos();

        assertThat(chaves(listar(criterios(false, null, new Valores(faixa("4", null), null, null)), "nome", true)))
                .containsExactly("A");
        assertThat(chaves(listar(criterios(false, null, new Valores(null, faixa("100", "360"), null)), "nome", true)))
                .containsExactly("A", "B");
        assertThat(chaves(listar(criterios(false, null, new Valores(null, null, faixa(null, "90"))), "nome", true)))
                .containsExactly("A", "C");
    }

    @Test
    void ordem_nulosNoFimNosDoisSentidos_ePaginaComTotal() {
        pedidos();

        assertThat(chaves(listar(CriteriosCliente.NENHUM, "ultimaCompraEm", false))).containsExactly("A", "B", "C");
        assertThat(chaves(listar(CriteriosCliente.NENHUM, "ultimaCompraEm", true))).containsExactly("B", "A", "C");
        assertThat(chaves(listar(CriteriosCliente.NENHUM, "ltv", false))).containsExactly("A", "B", "C");

        PageResult<ClienteMetricas> segunda = query.listar(consulta(CriteriosCliente.NENHUM, "nome", true), 1, 2);
        assertThat(chaves(segunda.content())).containsExactly("C");
        assertThat(segunda.totalElements()).isEqualTo(3);
        assertThat(segunda.totalPages()).isEqualTo(2);
        PageResult<ClienteMetricas> alem = query.listar(consulta(CriteriosCliente.NENHUM, "nome", true), 9, 2);
        assertThat(alem.content()).isEmpty();
        assertThat(alem.totalElements()).isEqualTo(3);
    }

    @Test
    void todaOrdemAceitaRodaNosDoisSentidos() {
        pedidos();
        for (String sort : CustomerFilter.SORTABLE) {
            assertThat(listar(CriteriosCliente.NENHUM, sort, true)).as(sort).hasSize(3);
            assertThat(listar(CriteriosCliente.NENHUM, sort, false)).as(sort).hasSize(3);
        }
    }

    // ------------------------------------------------------------------------------------------------
    // Fiado e cashback
    // ------------------------------------------------------------------------------------------------

    @Test
    void fiado_vencidoAntesDeHoje_eLimiteEfetivo() {
        pedidos();
        marcado("A", "60.00", "10.00", "2031-03-19", "PARCIAL");
        marcado("B", "30.00", "0", "2031-03-20", "ABERTO");
        limite("A", "TOTAL", "40.00");
        limite("B", "BALCAO", "10.00");

        assertThat(um("A").fiadoAberto()).isEqualByComparingTo("50.00");
        assertThat(um("A").fiadoVencido()).isEqualByComparingTo("50.00");
        assertThat(um("A").limite()).isEqualByComparingTo("40.00");
        assertThat(um("B").fiadoVencido()).isEqualByComparingTo("0");
        // Balcão próprio mais o padrão da mesa; sem linha nenhuma, os dois padrões.
        assertThat(um("B").limite()).isEqualByComparingTo("110.00");
        assertThat(um("C").limite()).isEqualByComparingTo("200.00");

        assertThat(fiado(new Fiado(true, false, false))).containsExactly("A", "B");
        assertThat(fiado(new Fiado(false, true, false))).containsExactly("A");
        assertThat(fiado(new Fiado(false, false, true))).containsExactly("A");
    }

    @Test
    void cashback_proximoVencimentoSoContaASobraLiberadaENaoAnulada() {
        pedidos();
        Long pedido = pedido("A", "MARKETPLACE", "10.00", "0", "2031-03-01T15:00:00Z");
        Long outro = pedido("A", "MARKETPLACE", "10.00", "0", "2031-03-02T15:00:00Z");
        // Vence às 23h de 25/03 na loja, já dia 26 em UTC.
        Long usado = cashback("A", pedido, "EARNED", "10.00", "2031-03-01T15:00:00Z", "2031-03-26T02:00:00Z", null);
        cashback("A", pedido, "EARNED", "3.00", "2031-03-01T15:00:00Z", "2031-03-25T15:00:00Z", null);
        cashback("A", pedido, "EARNED", "7.00", "2031-03-01T15:00:00Z", "2031-04-30T15:00:00Z", null);
        Long anulado = cashback("A", pedido, "EARNED", "5.00", "2031-03-01T15:00:00Z", "2031-03-22T15:00:00Z", null);
        cashback("A", pedido, "REVERSED", "-5.00", "2031-03-02T15:00:00Z", null, anulado);
        cashback("A", pedido, "EARNED", "90.00", "2031-05-01T15:00:00Z", "2031-03-21T15:00:00Z", null);
        Long resgate = cashback("A", outro, "REDEEMED", "-4.00", "2031-03-02T15:00:00Z", null, null);
        jdbc.update("INSERT INTO cashback_redemption_allocation (entry_id, earned_entry_id, amount, created_at)"
                + " VALUES (?, ?, 4.00, ?)", resgate, usado, Timestamp.from(AGORA));

        ClienteMetricas a = um("A");
        assertThat(a.cashback()).isEqualByComparingTo("16.00");
        assertThat(a.cashbackExpiraEm()).isEqualTo(LocalDate.parse("2031-03-25"));
        assertThat(a.cashbackExpiraValor()).isEqualByComparingTo("9.00");

        assertThat(cashback(new Cashback(null, 5))).containsExactly("A");
        assertThat(cashback(new Cashback(null, 4))).isEmpty();
        assertThat(cashback(new Cashback(new BigDecimal("16"), null))).containsExactly("A");
        assertThat(cashback(new Cashback(new BigDecimal("16.01"), null))).isEmpty();
    }

    // ------------------------------------------------------------------------------------------------
    // O que compra
    // ------------------------------------------------------------------------------------------------

    @Test
    void compra_variacaoContaNoPai_eItemTodoDevolvidoNaoConta() {
        Long categoria = categoryRepository.save(Category.create("Categoria " + token)).id();
        Long marca = brandRepository.save(Brand.create("Marca " + token)).id();
        String pai = "P-" + token;
        String variacao = "P-" + token + "-UVA";
        produto(pai, variacao, categoria, marca);
        cliente("A", "Ana");
        cliente("B", "Bia");
        cliente("D", "Davi");
        Long comprou = pedido("A", "MARKETPLACE", "100.00", "0", "2031-03-10T15:00:00Z");
        reembolso(comprou, item(comprou, variacao, "2", "50.00"), variacao, "1", "50.00");
        Long devolveu = pedido("B", "BALCAO", "50.00", "0", "2031-03-10T15:00:00Z");
        reembolso(devolveu, item(devolveu, pai, "1", "50.00"), pai, "1", "50.00");
        Long mesa = pedido("D", "MESA", "30.00", "0", "2031-03-12T15:00:00Z");
        Long sessao = item(mesa, "SESS-1", "1", "30.00");
        jdbc.update("INSERT INTO essence_package_usage (customer_id, order_id, order_item_id, comanda_item_id, used_at)"
                + " VALUES (?, ?, ?, 1, ?)", ids.get("D"), mesa, sessao, Timestamp.from(AGORA));

        assertThat(compra(de(List.of(pai), null, null, null, null, null, null))).containsExactly("A");
        assertThat(compra(de(List.of(variacao), null, null, null, null, null, null))).containsExactly("A");
        assertThat(compra(de(null, List.of(categoria), null, null, null, null, null))).containsExactly("A");
        assertThat(compra(de(null, null, List.of(marca), null, null, null, null))).containsExactly("A");
        assertThat(compra(de(null, null, null, List.of("BALCAO", "MARKETPLACE"), null, null, null)))
                .containsExactly("A", "B");
        // Janela: dez dias antes de 20/03 é o próprio dia 10.
        assertThat(compra(de(List.of(pai), null, null, null, 10, null, null))).containsExactly("A");
        assertThat(compra(de(List.of(pai), null, null, null, 9, null, null))).isEmpty();
        assertThat(compra(de(List.of(pai), null, null, null, null, null, LocalDate.parse("2031-03-09")))).isEmpty();

        LocalDate dia = LocalDate.parse("2031-03-12");
        assertThat(compra(new Compra(null, null, null, null, null, null, null, true, dia, dia, false)))
                .containsExactly("D");
        assertThat(compra(new Compra(null, null, null, null, null, null, null, true, dia.plusDays(1), null, false)))
                .isEmpty();
        assertThat(compra(new Compra(null, null, null, null, null, null, null, false, null, null, true)))
                .containsExactly("D");
    }

    // ------------------------------------------------------------------------------------------------
    // Cadastro, busca, ids
    // ------------------------------------------------------------------------------------------------

    @Test
    void cadastro() {
        Customer ana = cliente("A", "Ana");
        cliente("B", "Bia");
        customerRepository.save(ana.withDataNascimento(LocalDate.parse("1990-03-25")).withCidadeEAvatar(
                "São Luís " + token, null));
        Tag vip = tagRepository.findByNome("VIP").orElseGet(() -> tagRepository.save(Tag.create("VIP")));
        customerTagRepository.associate(ids.get("B"), vip.id());
        em.flush();

        assertThat(cadastro(c -> c.aniversarioMes = 3)).containsExactly("A");
        assertThat(cadastro(c -> c.aniversarioDias = 5)).containsExactly("A");
        assertThat(cadastro(c -> c.aniversarioDias = 4)).isEmpty();
        assertThat(cadastro(c -> c.cidades = List.of("SAO LUIS " + token))).containsExactly("A");
        assertThat(cadastro(c -> c.semTagIds = List.of(vip.id()))).containsExactly("A");
        assertThat(cadastro(c -> c.vip = true)).containsExactly("B");
        assertThat(cadastro(c -> c.deOlho = true)).isEmpty();
        assertThat(cadastro(c -> c.semTelefone = true)).containsExactly("A", "B");
        assertThat(cadastro(c -> c.semEmail = true)).isEmpty();
        assertThat(cadastro(c -> c.semCpf = true)).containsExactly("A", "B");
        LocalDate hoje = LocalDate.now(java.time.ZoneId.of("America/Sao_Paulo"));
        assertThat(cadastro(c -> c.de = hoje)).containsExactly("A", "B");
        assertThat(cadastro(c -> c.ate = hoje.minusDays(1))).isEmpty();
        assertThat(query.cidades()).contains("São Luís " + token);
        assertThat(query.origens()).contains("Balcão");
    }

    @Test
    void busca_ids_eAnonimizadoFora() {
        cliente("A", "João");
        cliente("B", "Bia");
        em.flush();

        assertThat(chaves(query.listar(new ClienteListaQuery.Consulta(CustomerFilter.searchOnly("joao " + token),
                AGORA, CEM, CEM), 0, 20).content())).containsExactly("A");
        assertThat(chaves(listar(CriteriosCliente.NENHUM.comIds(List.of(ids.get("B"))), "nome", true)))
                .containsExactly("B");
        assertThat(listar(CriteriosCliente.NENHUM.comIds(List.of()), "nome", true)).isEmpty();

        customerRepository.anonymize(ids.get("B"), "Cliente excluído " + token, AGORA);
        em.flush();
        assertThat(chaves(listar(CriteriosCliente.NENHUM, "nome", true))).containsExactly("A");
        assertThat(query.identidades()).noneMatch(i -> i.id().equals(ids.get("B")));
    }

    /** Um segmento salvo grande passa de mil ids (e, no Postgres, do teto de parâmetros). */
    @Test
    void muitosIds_naoEstouramAConsulta() {
        cliente("A", "Ana");
        cliente("B", "Bia");
        List<Long> muitos = new java.util.ArrayList<>(java.util.stream.LongStream.rangeClosed(1, 40_000)
                .map(i -> -i).boxed().toList());
        muitos.add(ids.get("A"));

        assertThat(chaves(listar(CriteriosCliente.NENHUM.comIds(muitos), "nome", true))).containsExactly("A");
    }

    // ------------------------------------------------------------------------------------------------
    // Pelo caso de uso: duplicados e tag em lote
    // ------------------------------------------------------------------------------------------------

    @Test
    void possiveisDuplicados_vemJuntos_eSozinhoSai() {
        cliente("J1", "Jefferson Henrique");
        cliente("O", "Otávio Albuquerque Sampaio");
        cliente("M", "Mariana de Vasconcelos");
        cliente("J2", "Jeferson  Henrique");
        em.flush();

        CustomerFilter filtro = new CustomerFilter(token, null, null, null, null, "nome", true)
                .comCriterios(new CriteriosCliente(false, null, null, null, null, null, null, true, null));
        PageResult<CustomerSummary> pagina = crm.listCustomerSummaries(filtro, 0, 20);

        assertThat(pagina.content()).extracting(s -> s.customer().id())
                .containsExactlyInAnyOrder(ids.get("J1"), ids.get("J2"));
        assertThat(pagina.totalElements()).isEqualTo(2);
        assertThat(pagina.content()).allSatisfy(s -> {
            assertThat(s.duplicado().grupo()).isEqualTo(ids.get("J1"));
            assertThat(s.duplicado().motivos()).containsExactly(Motivo.NOME);
        });
        assertThat(crm.listCustomersForExport(filtro)).hasSize(2);

        // Com o filtro deixando só um do grupo, o grupo sai.
        assertThat(crm.listCustomerSummaries(filtro.comCriterios(filtro.criterios().comIds(List.of(ids.get("J1")))),
                0, 20).content()).isEmpty();
    }

    @Test
    void tagEmLote_idempotente_eRecalculaOSegmento() {
        cliente("A", "Ana");
        cliente("B", "Bia");
        Tag vip = tagRepository.findByNome("VIP").orElseGet(() -> tagRepository.save(Tag.create("VIP")));
        em.flush();
        List<Long> alvo = List.of(ids.get("A"), ids.get("B"), 999_999_999L);

        assertThat(crm.changeTagInBulk(alvo, vip.id(), true, true)).isEqualTo(new TagEmLoteResultado(2, 1));
        assertThat(crm.changeTagInBulk(alvo, vip.id(), true, true)).isEqualTo(new TagEmLoteResultado(0, 3));
        em.clear();
        assertThat(customerRepository.findById(ids.get("A")).orElseThrow().segmento()).isEqualTo("VIP");

        assertThat(crm.changeTagInBulk(alvo, vip.id(), false, true)).isEqualTo(new TagEmLoteResultado(2, 1));
        em.clear();
        assertThat(customerRepository.findById(ids.get("A")).orElseThrow().segmento()).isEqualTo("Novo");
    }

    // ------------------------------------------------------------------------------------------------

    private ClienteListaQuery.Consulta consulta(CriteriosCliente criterios, String sort, boolean asc) {
        return new ClienteListaQuery.Consulta(new CustomerFilter(token, null, null, null, null, sort, asc)
                .comCriterios(criterios), AGORA, CEM, CEM);
    }

    private List<ClienteMetricas> listar(CriteriosCliente criterios, String sort, boolean asc) {
        List<ClienteMetricas> pagina = query.listar(consulta(criterios, sort, asc), 0, 50).content();
        assertThat(query.listarTodos(consulta(criterios, sort, asc))).isEqualTo(pagina);
        return pagina;
    }

    /** Testes mínimos, 8: 29/02 em ano comum cai em 28/02, e o 7D atravessa a virada do ano em ordem. */
    @Test
    void aniversario_semAno_29deFevereiro_eViradaDoAno() {
        aniversario("Bissexto", 29, 2);
        aniversario("Reveillon", 31, 12);
        aniversario("Janeiro", 2, 1);
        cliente("SemData", "SemData");

        assertThat(aniversariantes("2031-02-28T15:00:00Z", Oportunidade.Aniversario.HOJE)).containsExactly("Bissexto");
        assertThat(aniversariantes("2032-02-28T15:00:00Z", Oportunidade.Aniversario.HOJE)).isEmpty();
        assertThat(aniversariantes("2032-02-29T15:00:00Z", Oportunidade.Aniversario.HOJE)).containsExactly("Bissexto");
        assertThat(aniversariantes("2031-12-29T15:00:00Z", Oportunidade.Aniversario.SETE_DIAS))
                .containsExactly("Reveillon", "Janeiro");
        assertThat(cadastro(k -> k.aniversarioMes = 12)).containsExactly("Reveillon");
        assertThat(cadastro(k -> k.semAniversario = true)).containsExactly("SemData");
    }

    private void aniversario(String nome, int dia, int mes) {
        Customer c = cliente(nome, nome);
        customerRepository.save(c.withAniversario(java.time.MonthDay.of(mes, dia)));
        em.flush();
    }

    private List<String> aniversariantes(String agora, Oportunidade.Aniversario quando) {
        return chaves(query.listar(new ClienteListaQuery.Consulta(CustomerFilter.searchOnly(token).comOportunidade(
                new FiltroOportunidade(Oportunidade.ANIVERSARIANTES, quando, true)), Instant.parse(agora), CEM, CEM),
                0, 20).content());
    }

    private static CriteriosCliente criterios(boolean doze, Recencia recencia, Valores valores) {
        return new CriteriosCliente(doze, recencia, valores, null, null, null, null, false, null);
    }

    private List<String> recencia(Recencia r) {
        return chaves(listar(criterios(false, r, null), "nome", true));
    }

    private List<String> fiado(Fiado f) {
        return chaves(listar(new CriteriosCliente(false, null, null, f, null, null, null, false, null), "nome", true));
    }

    private List<String> cashback(Cashback c) {
        return chaves(listar(new CriteriosCliente(false, null, null, null, c, null, null, false, null), "nome", true));
    }

    private List<String> compra(Compra c) {
        return chaves(listar(new CriteriosCliente(false, null, null, null, null, c, null, false, null), "nome", true));
    }

    private static Compra de(List<String> skus, List<Long> categorias, List<Long> marcas, List<String> canais,
            Integer nosDias, LocalDate de, LocalDate ate) {
        return new Compra(skus, categorias, marcas, canais, nosDias, de, ate, false, null, null, false);
    }

    private List<String> cadastro(java.util.function.Consumer<K> ajuste) {
        K k = new K();
        ajuste.accept(k);
        return chaves(listar(new CriteriosCliente(false, null, null, null, null, null,
                new Cadastro(k.aniversarioMes, k.aniversarioDias, k.de, k.ate, k.cidades, k.semTagIds, k.vip, k.deOlho,
                        k.semTelefone, k.semEmail, k.semCpf, k.semAniversario), false, null), "nome", true));
    }

    private static final class K {
        Integer aniversarioMes;
        Integer aniversarioDias;
        LocalDate de;
        LocalDate ate;
        List<String> cidades;
        List<Long> semTagIds;
        boolean vip, deOlho, semTelefone, semEmail, semCpf;
        boolean semAniversario;
    }

    private static Faixa faixa(String min, String max) {
        return new Faixa(min == null ? null : new BigDecimal(min), max == null ? null : new BigDecimal(max));
    }

    private ClienteMetricas um(String chave) {
        return de(chave, listar(CriteriosCliente.NENHUM, "nome", true));
    }

    private ClienteMetricas de(String chave, List<ClienteMetricas> linhas) {
        return linhas.stream().filter(m -> m.customerId().equals(ids.get(chave))).findFirst().orElseThrow();
    }

    private List<String> chaves(List<ClienteMetricas> linhas) {
        Map<Long, String> porId = new HashMap<>();
        ids.forEach((k, v) -> porId.put(v, k));
        return linhas.stream().map(m -> porId.get(m.customerId())).toList();
    }

    private Customer cliente(String chave, String nome) {
        Customer c = customerRepository.save(Customer.create(nome + " " + token, null,
                chave.toLowerCase() + "." + token + "@teste.com", null, "Balcão"));
        em.flush();
        ids.put(chave, c.id());
        return c;
    }

    /** Pedido pago; o líquido é o total menos o cashback resgatado. */
    private Long pedido(String chave, String canal, String total, String resgatado, String quando) {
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
                bruto.subtract(cashback), mesa ? comanda() : null, mesa ? "Mesa 1" : null,
                Timestamp.from(Instant.parse(quando)));
        return jdbc.queryForObject("SELECT id FROM sales_order WHERE order_number = ?", Long.class, numero);
    }

    private Long comanda() {
        String mesa = "Mesa " + UUID.randomUUID();
        jdbc.update("INSERT INTO comanda (session_id, warehouse_code, table_or_customer_label, status, opened_by,"
                + " opened_at) VALUES (?, 'LOJA-01', ?, 'ABERTA', 'teste', ?)", sessaoCaixa, mesa,
                Timestamp.from(AGORA));
        return jdbc.queryForObject("SELECT id FROM comanda WHERE table_or_customer_label = ?", Long.class, mesa);
    }

    private Long item(Long pedido, String sku, String quantidade, String preco) {
        jdbc.update("""
                INSERT INTO order_item (order_id, sku, quantity, unit_price, discount_amount, mode, courtesy,
                    promotion_discount_amount, benefits_excluded)
                VALUES (?, ?, ?, ?, 0, 'NORMAL', FALSE, 0, FALSE)
                """, pedido, sku, new BigDecimal(quantidade), new BigDecimal(preco));
        return jdbc.queryForObject("SELECT MAX(id) FROM order_item WHERE order_id = ?", Long.class, pedido);
    }

    private void reembolso(Long pedido, Long item, String sku, String quantidade, String valor) {
        jdbc.update("INSERT INTO order_item_refund (order_id, order_item_id, sku, quantity, destination, amount,"
                + " created_by, created_at) VALUES (?, ?, ?, ?, 'RESTOCK', ?, 'teste', ?)", pedido, item, sku,
                new BigDecimal(quantidade), new BigDecimal(valor), Timestamp.from(AGORA));
    }

    private void marcado(String chave, String valor, String pago, String vencimento, String status) {
        Long pedido = pedido(chave, "BALCAO", valor, "0", "2031-03-01T15:00:00Z");
        jdbc.update("INSERT INTO customer_receivable (customer_id, order_id, session_id, amount, amount_paid, due_date,"
                + " status, created_at, created_by, version) VALUES (?, ?, ?, ?, ?, ?, ?, ?, 'teste', 0)",
                ids.get(chave), pedido, sessaoCaixa, new BigDecimal(valor), new BigDecimal(pago),
                Date.valueOf(vencimento), status, Timestamp.from(AGORA));
    }

    private void limite(String chave, String canal, String valor) {
        jdbc.update("INSERT INTO customer_credit_limit (customer_id, channel, credit_limit, updated_by, updated_at)"
                + " VALUES (?, ?, ?, 'teste', ?)", ids.get(chave), canal, new BigDecimal(valor),
                Timestamp.from(AGORA));
    }

    private Long cashback(String chave, Long pedido, String tipo, String valor, String libera, String vence,
            Long anula) {
        jdbc.update("INSERT INTO cashback_entry (customer_id, order_id, type, amount, available_at, expires_at,"
                + " reverses_entry_id, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)", ids.get(chave), pedido, tipo,
                new BigDecimal(valor), Timestamp.from(Instant.parse(libera)),
                vence == null ? null : Timestamp.from(Instant.parse(vence)), anula, Timestamp.from(AGORA));
        return jdbc.queryForObject("SELECT MAX(id) FROM cashback_entry WHERE customer_id = ?", Long.class,
                ids.get(chave));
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
