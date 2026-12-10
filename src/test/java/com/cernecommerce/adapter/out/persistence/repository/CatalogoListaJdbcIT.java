package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.ProductEntity;
import com.cernecommerce.adapter.out.persistence.entity.StockBalanceEntity;
import com.cernecommerce.adapter.out.persistence.entity.WarehouseEntity;
import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.SortDirection;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta.Atributo;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta.EstoqueSituacao;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta.Situacao;
import com.cernecommerce.core.domain.model.estoque.CatalogoMetricas;
import com.cernecommerce.core.domain.model.estoque.Pricing;
import com.cernecommerce.core.domain.model.estoque.ProductFilter;
import com.cernecommerce.core.domain.model.estoque.ProductSortField;
import com.cernecommerce.core.domain.model.estoque.WarehouseType;
import com.cernecommerce.core.domain.model.pedido.Order;
import com.cernecommerce.core.domain.model.pedido.OrderItem;
import com.cernecommerce.core.ports.out.estoque.CatalogoListaQuery;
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
import java.time.Instant;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lista do catálogo no servidor (PROMPT_BACKEND_CATALOGO_LISTA) contra banco (perfil dev, H2): vendas na
 * janela e na anterior, variação no pai, reembolsado fora, venda de produto teste contando (V222), saldo,
 * cobertura, ordenação com
 * nulos no fim e os filtros calculados. Cada teste busca pelo próprio prefixo, para não ver dado de outro.
 */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class CatalogoListaJdbcIT {

    @Autowired CatalogoListaJdbc query;
    @Autowired OrderRepositoryImpl orderRepository;
    @Autowired ProductJpaRepository productJpaRepository;
    @Autowired WarehouseJpaRepository warehouseJpaRepository;
    @Autowired StockBalanceJpaRepository stockBalanceJpaRepository;
    @Autowired JdbcTemplate jdbc;
    @PersistenceContext EntityManager em;

    /** Venda no meio da janela de março. */
    private static final Instant T = Instant.parse("2031-03-14T18:00:00Z");
    private static final Instant JANELA_DE = Instant.parse("2031-03-01T03:00:00Z");
    private static final Instant JANELA_ATE = Instant.parse("2031-03-31T03:00:00Z");
    private static final Instant ANTERIOR_DE = Instant.parse("2031-01-30T03:00:00Z");
    private static final Pricing PRECO_VENDA = Pricing.of(new BigDecimal("5.00"), null, new BigDecimal("10.00"));

    private String token;
    private String wh;
    private Long whId;
    private final Map<String, Long> ids = new HashMap<>();

    @BeforeEach
    void cenario() {
        token = "CL" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        WarehouseEntity w = new WarehouseEntity();
        w.setCode("CL-" + UUID.randomUUID().toString().substring(0, 6));
        w.setName("Catálogo lista");
        w.setType(WarehouseType.LOJA_FISICA);
        w.setActive(true);
        w = warehouseJpaRepository.save(w);
        wh = w.getCode();
        whId = w.getId();

        // A: custo 5, preço 10, saldo 10; vende 5 na janela e 2 na anterior.
        produto("A", "Alpha", "5.00", "10.00", "ATIVO", "/img/a.webp");
        saldo(sku("A"), "10");
        venda(sku("A"), "5", T);
        venda(sku("A"), "2", Instant.parse("2031-02-12T18:00:00Z"));

        // B: sem custo, saldo zero, vende 1; uma venda de 100 foi reembolsada e não conta.
        produto("B", "Bravo", null, "20.00", "ATIVO", "/img/b.webp");
        venda(sku("B"), "1", T);
        Long reembolsado = venda(sku("B"), "100", T);
        jdbc.update("UPDATE sales_order SET status = 'REEMBOLSADO' WHERE id = ?", reembolsado);

        // C: margem 12,5%, saldo negativo, sem foto, nunca vendido.
        produto("C", "Charlie", "3.50", "4.00", "ATIVO", null);
        saldo(sku("C"), "-2");

        // V: duas variações (Sabor:Uva sem EAN, Sabor:Menta com EAN); a venda da variação conta no pai.
        produto("V", "Variado", "2.00", "10.00", "ATIVO", "/img/v.webp");
        jdbc.update("UPDATE product SET barcode = NULL WHERE id = ?", ids.get("V"));
        variacao("V", sku("V") + "-UVA", "Sabor", "Uva", null);
        variacao("V", sku("V") + "-MEN", "Sabor", "Menta", "7890000000017");
        saldo(sku("V") + "-UVA", "3");
        saldo(sku("V") + "-MEN", "4");
        venda(sku("V") + "-UVA", "2", T);

        // TST: produto teste (V222: em avaliação de compra); a venda dele é real e conta.
        produto("TST", "Teste", "1.00", "10.00", "ATIVO", "/img/t.webp");
        jdbc.update("UPDATE product SET test_product = TRUE WHERE id = ?", ids.get("TST"));
        venda(sku("TST"), "50", T);

        // X: arquivado.
        produto("X", "Xadrez", "1.00", "2.00", "ARQUIVADO", "/img/x.webp");

        jdbc.update("UPDATE product SET created_at = ? WHERE name LIKE ?",
                Timestamp.from(Instant.parse("2031-01-01T12:00:00Z")), token + "%");
        em.flush();
    }

    // ------------------------------------------------------------------------------------------------

    @Test
    void maisVendidos_somaVariacaoNoPai_tiraReembolsado_eContaProdutoTeste() {
        PageResult<CatalogoMetricas> r = listar(q -> { }, ProductSortField.VENDIDOS_PERIODO, SortDirection.DESC,
                0, 20, true);

        assertThat(ordem(r)).containsExactly("TST", "A", "V", "B", "C");
        assertThat(r.totalElements()).isEqualTo(5);

        CatalogoMetricas a = de(r, "A");
        assertThat(a.vendidosPeriodo()).isEqualByComparingTo("5");
        assertThat(a.vendidosPeriodoAnterior()).isEqualByComparingTo("2");
        assertThat(a.faturamentoPeriodo()).isEqualByComparingTo("50.00");
        assertThat(a.estoqueAtual()).isEqualByComparingTo("10");
        assertThat(a.coberturaDias()).isEqualByComparingTo("60.0");
        assertThat(a.lucroUnidade()).isEqualByComparingTo("5.00");
        assertThat(a.valorEstoque()).isEqualByComparingTo("50.00");
        assertThat(a.ultimaVendaEm()).isEqualTo(T);
        assertThat(a.createdAt()).isEqualTo(Instant.parse("2031-01-01T12:00:00Z"));

        CatalogoMetricas b = de(r, "B");
        assertThat(b.vendidosPeriodo()).isEqualByComparingTo("1");
        assertThat(b.lucroUnidade()).isNull();
        assertThat(b.valorEstoque()).isEqualByComparingTo("0");
        assertThat(b.coberturaDias()).isEqualByComparingTo("0");

        CatalogoMetricas c = de(r, "C");
        assertThat(c.estoqueAtual()).isEqualByComparingTo("-2");
        assertThat(c.coberturaDias()).isEqualByComparingTo("0");
        assertThat(c.valorEstoque()).isEqualByComparingTo("0");

        CatalogoMetricas v = de(r, "V");
        assertThat(v.estoqueAtual()).isEqualByComparingTo("7");
        assertThat(v.vendidosPeriodo()).isEqualByComparingTo("2");

        CatalogoMetricas t = de(r, "TST");
        assertThat(t.vendidosPeriodo()).isEqualByComparingTo("50");
        assertThat(t.ultimaVendaEm()).isEqualTo(T);
        assertThat(t.testProduct()).isTrue();
    }

    @Test
    void semJanela_camposDeVendaNulos_masUltimaVendaVem() {
        PageResult<CatalogoMetricas> r = listar(q -> { }, ProductSortField.NAME, SortDirection.ASC, 0, 20, false);

        assertThat(ordem(r)).containsExactly("A", "B", "C", "TST", "V");
        CatalogoMetricas a = de(r, "A");
        assertThat(a.vendidosPeriodo()).isNull();
        assertThat(a.faturamentoPeriodo()).isNull();
        assertThat(a.coberturaDias()).isNull();
        assertThat(a.ultimaVendaEm()).isEqualTo(T);
    }

    @Test
    void ordenaPorCusto_comSemCustoNoFim_nosDoisSentidos() {
        assertThat(ordem(listar(q -> { }, ProductSortField.PRECO_CUSTO, SortDirection.ASC, 0, 20, true)))
                .containsExactly("TST", "V", "C", "A", "B");
        assertThat(ordem(listar(q -> { }, ProductSortField.PRECO_CUSTO, SortDirection.DESC, 0, 20, true)))
                .containsExactly("A", "C", "V", "TST", "B");
    }

    @Test
    void paginacao_eTotal_mesmoAlemDaUltimaPagina() {
        PageResult<CatalogoMetricas> terceira = listar(q -> { }, ProductSortField.NAME, SortDirection.ASC, 2, 2,
                true);
        assertThat(ordem(terceira)).containsExactly("V");
        assertThat(terceira.totalElements()).isEqualTo(5);
        assertThat(terceira.totalPages()).isEqualTo(3);

        PageResult<CatalogoMetricas> alem = listar(q -> { }, ProductSortField.NAME, SortDirection.ASC, 10, 2, true);
        assertThat(alem.content()).isEmpty();
        assertThat(alem.totalElements()).isEqualTo(5);
    }

    @Test
    void filtros() {
        assertThat(filtra(q -> q.nuncaVendido = true)).containsExactly("C");
        assertThat(filtra(q -> q.semCusto = true)).containsExactly("B");
        assertThat(filtra(q -> q.semFoto = true)).containsExactly("C");
        assertThat(filtra(q -> q.semEan = true)).containsExactly("V");
        assertThat(filtra(q -> q.comVariacoes = true)).containsExactly("V");
        assertThat(filtra(q -> q.produtoTeste = true)).containsExactly("TST");
        assertThat(filtra(q -> q.emAlta = true)).containsExactly("A", "TST");
        assertThat(filtra(q -> q.margemBaixa = true)).containsExactly("C");
        assertThat(filtra(q -> q.atributo = new Atributo("SABOR", "uva"))).containsExactly("V");
        assertThat(filtra(q -> q.estoqueSituacao = EnumSet.of(EstoqueSituacao.NEGATIVO))).containsExactly("C");
        assertThat(filtra(q -> q.estoqueSituacao = EnumSet.of(EstoqueSituacao.ZERADO, EstoqueSituacao.NEGATIVO)))
                .containsExactlyInAnyOrder("B", "C", "TST");
        assertThat(filtra(q -> q.situacao = EnumSet.of(Situacao.EXCLUIDO))).containsExactly("X");
        assertThat(filtra(q -> q.situacao = EnumSet.of(Situacao.ATIVO, Situacao.EXCLUIDO)))
                .containsExactlyInAnyOrder("A", "V", "X");
        assertThat(filtra(q -> q.situacao = EnumSet.of(Situacao.SEM_ESTOQUE)))
                .containsExactlyInAnyOrder("B", "C", "TST");
        assertThat(filtra(q -> q.vendidos = new CatalogoConsulta.Faixa(new BigDecimal("2"), null)))
                .containsExactlyInAnyOrder("A", "V", "TST");
        assertThat(filtra(q -> q.custo = new CatalogoConsulta.Faixa(new BigDecimal("2"), new BigDecimal("4"))))
                .containsExactlyInAnyOrder("V", "C");
    }

    @Test
    void semVendaHaNDias_contaNuncaVendidoCadastradoAntes() {
        // agora = 20/03: corte em 18/02. A, B, V e TST venderam em 14/03; C nunca vendeu.
        CatalogoListaQuery.Pedido pedido = pedido(q -> q.semVendaDias = 30, ProductSortField.NAME,
                SortDirection.ASC, 0, 20, true, Instant.parse("2031-03-20T12:00:00Z"));
        assertThat(ordem(query.listar(pedido))).containsExactly("C");
    }

    // ------------------------------------------------------------------------------------------------

    private List<String> filtra(Consumer<Q> ajuste) {
        return ordem(listar(ajuste, ProductSortField.NAME, SortDirection.ASC, 0, 20, true));
    }

    private PageResult<CatalogoMetricas> listar(Consumer<Q> ajuste, ProductSortField sort, SortDirection dir,
            int page, int size, boolean janela) {
        return query.listar(pedido(ajuste, sort, dir, page, size, janela, Instant.parse("2031-03-31T12:00:00Z")));
    }

    private CatalogoListaQuery.Pedido pedido(Consumer<Q> ajuste, ProductSortField sort, SortDirection dir,
            int page, int size, boolean janela, Instant agora) {
        Q q = new Q();
        q.base = new ProductFilter(token.toLowerCase(), null, null, null);
        ajuste.accept(q);
        return new CatalogoListaQuery.Pedido(q.build(), whId,
                janela ? JANELA_DE : null, janela ? JANELA_ATE : null, janela ? ANTERIOR_DE : null,
                janela ? 30 : 0, null, null, null, null, agora, new BigDecimal("20"), page, size, sort, dir);
    }

    private List<String> ordem(PageResult<CatalogoMetricas> r) {
        Map<Long, String> porId = new HashMap<>();
        ids.forEach((k, v) -> porId.put(v, k));
        return r.content().stream().map(m -> porId.get(m.productId())).toList();
    }

    private CatalogoMetricas de(PageResult<CatalogoMetricas> r, String chave) {
        return r.content().stream().filter(m -> m.productId() == ids.get(chave)).findFirst().orElseThrow();
    }

    private String sku(String chave) {
        return token + "-" + chave;
    }

    private void produto(String chave, String nome, String custo, String preco, String status, String imagem) {
        ProductEntity p = new ProductEntity();
        p.setSku(sku(chave));
        p.setName(token + " " + nome);
        p.setType("SIMPLES");
        p.setUnit("UN");
        p.setStatus(status);
        p.setActive(true);
        p.setCostPrice(custo == null ? null : new BigDecimal(custo));
        p.setSalePrice(new BigDecimal(preco));
        p.setImageUrl(imagem);
        p.setBarcode("789" + Math.abs(chave.hashCode() % 1_000_000_000));
        ids.put(chave, productJpaRepository.save(p).getId());
    }

    private void variacao(String chavePai, String sku, String atributo, String valor, String barcode) {
        jdbc.update("INSERT INTO product_variant (product_id, sku, active, barcode) VALUES (?, ?, TRUE, ?)",
                ids.get(chavePai), sku, barcode);
        Long id = jdbc.queryForObject("SELECT id FROM product_variant WHERE sku = ?", Long.class, sku);
        jdbc.update("INSERT INTO product_attribute (variant_id, attr_type, attr_value) VALUES (?, ?, ?)",
                id, atributo, valor);
    }

    private void saldo(String sku, String quantidade) {
        StockBalanceEntity b = new StockBalanceEntity();
        b.setSku(sku);
        b.setWarehouseId(whId);
        b.setQuantity(new BigDecimal(quantidade));
        b.setReservedQuantity(BigDecimal.ZERO);
        stockBalanceJpaRepository.save(b);
    }

    private Long venda(String sku, String qty, Instant quando) {
        Order saved = orderRepository.save(Order.openBalcao(1L, wh, null,
                        List.of(OrderItem.fromCatalog(sku, new BigDecimal(qty), PRECO_VENDA, null)))
                .concluded(orderRepository.nextOrderNumber(), null, Instant.now()));
        em.flush();
        jdbc.update("UPDATE sales_order SET sold_at = ? WHERE id = ?", Timestamp.from(quando), saved.id());
        return saved.id();
    }

    /** Montador da consulta: só os campos que o teste mexe. */
    private static final class Q {
        ProductFilter base;
        Set<Situacao> situacao;
        Set<EstoqueSituacao> estoqueSituacao;
        Integer semVendaDias;
        boolean nuncaVendido, emAlta, semFoto, semCusto, semEan, margemBaixa, comVariacoes, produtoTeste;
        CatalogoConsulta.Faixa custo, vendidos;
        Atributo atributo;

        CatalogoConsulta build() {
            return new CatalogoConsulta(base, null, null, situacao, estoqueSituacao, semVendaDias, nuncaVendido,
                    emAlta, semFoto, semCusto, semEan, false, false, margemBaixa, false, false, false, null,
                    comVariacoes, false, false, produtoTeste, null, custo, null, null, null, vendidos, null, null,
                    null, null, null, null, null, null, atributo);
        }
    }
}
