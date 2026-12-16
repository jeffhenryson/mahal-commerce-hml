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
import com.cernecommerce.core.domain.model.estoque.busca.BuscaDoItem;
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
    @Autowired com.cernecommerce.core.ports.in.ApelidosProdutoUseCase apelidos;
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
    // Busca de produtos (PROMPT_BACKEND_BUSCA_PRODUTOS, fatia A). O token do teste vai junto no termo, para
    // não ver produto de outro teste.
    // ------------------------------------------------------------------------------------------------

    @Test
    void busca_palavrasEmQualquerOrdem() {
        produto("TM", "Tangiers Melancia", "1.00", "10.00", "ATIVO", null);
        produto("TU", "Tangiers Uva", "1.00", "10.00", "ATIVO", null);
        em.flush();

        assertThat(busca("melancia tangiers")).containsExactly("TM");
        assertThat(busca("tangiers")).containsExactlyInAnyOrder("TM", "TU");
    }

    @Test
    void busca_achaPelaVariacao_ePeloNome() {
        produto("LK", "Luky Essência 50 g", "1.00", "10.00", "ATIVO", null);
        variacao("LK", sku("LK") + "-LAR", "Sabor", "Laranja", null);
        produto("ZL", "Zigy Laranja", "1.00", "10.00", "ATIVO", null);
        em.flush();

        assertThat(busca("laranja")).containsExactlyInAnyOrder("LK", "ZL");
        // A variação fora do ar também entra no documento.
        jdbc.update("UPDATE product_variant SET active = FALSE WHERE sku = ?", sku("LK") + "-LAR");
        assertThat(busca("laranja")).containsExactlyInAnyOrder("LK", "ZL");
    }

    @Test
    void busca_pluralViraSingular_eMedidaNasDuasGrafias() {
        produto("LK", "Luky Essência 50 g", "1.00", "10.00", "ATIVO", null);
        produto("CV", "Carvão de Coco", "1.00", "10.00", "ATIVO", null);
        em.flush();

        assertThat(busca("essencias")).containsExactly("LK");
        assertThat(busca("ESSÊNCIA")).containsExactly("LK");
        assertThat(busca("carvoes")).containsExactly("CV");
        assertThat(busca("50g")).containsExactly("LK");
        assertThat(busca("50 g")).containsExactly("LK");
    }

    @Test
    void busca_codigoExato_doProdutoEDaVariacao() {
        String eanProduto = ean();
        String eanVariacao = ean();
        produto("PM", "Piteira Murano", "1.00", "10.00", "ATIVO", null);
        jdbc.update("UPDATE product SET barcode = ? WHERE id = ?", eanProduto, ids.get("PM"));
        variacao("PM", sku("PM") + "-AZ", "Cor", "Azul #0000ff", eanVariacao);
        em.flush();

        assertThat(buscaSemToken(eanProduto)).containsExactly("PM");
        assertThat(buscaSemToken(eanVariacao)).containsExactly("PM");
        assertThat(buscaSemToken(sku("PM").toLowerCase() + "-az")).containsExactly("PM");
        // O hex da cor não entra no documento; o nome da cor, sim.
        assertThat(busca("azul")).containsExactly("PM");
        assertThat(busca("0000ff")).isEmpty();
    }

    @Test
    void busca_oTriggerRemontaODocumento() {
        jdbc.update("UPDATE product SET name = ? WHERE id = ?", token + " Kiwi", ids.get("A"));
        jdbc.update("UPDATE product_attribute SET attr_value = 'Abacaxi' WHERE attr_value = 'Uva'"
                + " AND variant_id = (SELECT id FROM product_variant WHERE sku = ?)", sku("V") + "-UVA");

        assertThat(busca("kiwi")).containsExactly("A");
        assertThat(busca("alpha")).isEmpty();
        assertThat(busca("abacaxi")).containsExactly("V");
    }

    @Test
    void busca_incluirInativos_trazInativoEArquivado_masSituacaoManda() {
        produto("IN", "Inativo Kiwi", "1.00", "10.00", "ATIVO", null);
        jdbc.update("UPDATE product SET active = FALSE WHERE id = ?", ids.get("IN"));
        em.flush();

        assertThat(filtra(q -> q.base = filtroDeBusca("kiwi", true))).isEmpty();
        assertThat(filtra(q -> {
            q.base = filtroDeBusca("kiwi", true);
            q.incluirInativos = true;
        })).containsExactly("IN");
        assertThat(filtra(q -> q.base = filtroDeBusca("xadrez", null))).isEmpty();
        assertThat(filtra(q -> {
            q.base = filtroDeBusca("xadrez", null);
            q.incluirInativos = true;
        })).containsExactly("X");
        assertThat(filtra(q -> {
            q.base = filtroDeBusca("xadrez", null);
            q.incluirInativos = true;
            q.situacao = EnumSet.of(Situacao.ATIVO);
        })).isEmpty();
    }

    // Fatia B: nota, ordem por relevância, variação e termos casados, passada aproximada.

    @Test
    void busca_notaEOrdemPorRelevancia_comVendas30dNoDesempate() {
        produto("LT", "Laranja Tangiers", "1.00", "10.00", "ATIVO", null);
        produto("FR", "provisorio", "1.00", "10.00", "ATIVO", null);
        jdbc.update("UPDATE product SET name = ? WHERE id = ?", "Essência " + token + " Laranja", ids.get("FR"));
        produto("ZL", "Zigy Laranja", "1.00", "10.00", "ATIVO", null);
        produto("Z2", "Zulu Laranja", "1.00", "10.00", "ATIVO", null);
        venda(sku("Z2"), "5", T);
        produto("LK", "Luky Essência 50 g", "1.00", "10.00", "ATIVO", null);
        variacao("LK", sku("LK") + "-LAR", "Sabor", "Laranja", null);
        saldo(sku("LK") + "-LAR", "9");
        em.flush();

        PageResult<CatalogoMetricas> r = listar(q -> q.base = filtroDeBusca("laranja", null),
                ProductSortField.RELEVANCIA, SortDirection.DESC, 0, 20, false);

        // 5 começa com o termo, 4 contém a frase, 3 todas as palavras no nome (Zulu vendeu e vem antes), 2 variação.
        assertThat(ordem(r)).containsExactly("LT", "FR", "Z2", "ZL", "LK");
        assertThat(r.content()).extracting(m -> m.busca().nota()).containsExactly(5, 4, 3, 3, 2);
        BuscaDoItem luky = de(r, "LK").busca();
        assertThat(luky.variacaoCasada().sku()).isEqualTo(sku("LK") + "-LAR");
        assertThat(luky.variacaoCasada().rotulo()).isEqualTo("Laranja");
        assertThat(luky.variacaoCasada().estoque()).isEqualByComparingTo("9");
        assertThat(luky.termosCasados()).containsExactly(token.toLowerCase(), "laranja");
        assertThat(de(r, "ZL").busca().variacaoCasada()).isNull();
    }

    @Test
    void busca_codigoDaVariacao_nota6_comAVariacao() {
        String ean = ean();
        produto("PM", "Piteira Murano", "1.00", "10.00", "ATIVO", null);
        variacao("PM", sku("PM") + "-AZ", "Cor", "Azul #0000ff", ean);
        em.flush();

        PageResult<CatalogoMetricas> r = listar(q -> q.base = new ProductFilter(ean, null, null, null),
                ProductSortField.RELEVANCIA, SortDirection.ASC, 0, 20, false);

        assertThat(ordem(r)).containsExactly("PM");
        BuscaDoItem b = r.content().get(0).busca();
        assertThat(b.nota()).isEqualTo(6);
        assertThat(b.variacaoCasada().sku()).isEqualTo(sku("PM") + "-AZ");
        assertThat(b.variacaoCasada().rotulo()).isEqualTo("Azul");
    }

    @Test
    void busca_semSearch_naoTemBusca() {
        PageResult<CatalogoMetricas> r = listar(q -> {
                    q.base = ProductFilter.EMPTY;
                    q.situacao = EnumSet.of(Situacao.EXCLUIDO);
                },
                ProductSortField.NAME, SortDirection.ASC, 0, 100, false);
        assertThat(r.content()).isNotEmpty().allSatisfy(m -> assertThat(m.busca()).isNull());
    }

    @Test
    void busca_passadaAproximada_achaComErroDeDigitacao_nota1() {
        produto("PM", "Piteira Murano", "1.00", "10.00", "ATIVO", null);
        jdbc.update("UPDATE product SET brand = 'Gorila' WHERE id = ?", ids.get("PM"));
        em.flush();

        assertThat(busca("piteira gorrila")).isEmpty();

        CatalogoListaQuery.Pedido exato = pedido(q -> q.base = filtroDeBusca("piteira gorrila", null),
                ProductSortField.RELEVANCIA, SortDirection.ASC, 0, 20, false, Instant.parse("2031-03-31T12:00:00Z"));
        PageResult<CatalogoMetricas> r = query.listar(exato.aproximado());

        assertThat(ordem(r)).containsExactly("PM");
        assertThat(r.content().get(0).busca().nota()).isEqualTo(1);
        assertThat(r.content().get(0).busca().termosCasados()).contains("piteira", "gorila");
    }

    // Fatia C: apelidos no documento e contando como nome na nota.

    @Test
    void busca_apelidoContaComoNome_nota5_eDoisProdutosComOMesmoApelido() {
        produto("FA", "Fornilho Alumínio", "1.00", "10.00", "ATIVO", null);
        produto("FC", "Fornilho Cerâmica", "1.00", "10.00", "ATIVO", null);
        produto("CV", "Carvão de coco", "1.00", "10.00", "ATIVO", null);
        em.flush();
        assertThat(busca("rosh")).isEmpty();

        apelidos.definir(sku("FA"), List.of(token + " Rosh"));
        apelidos.definir(sku("FC"), List.of(token + " rosh", "cerâmica"));
        em.flush();

        PageResult<CatalogoMetricas> r = listar(q -> q.base = filtroDeBusca("rosh", null),
                ProductSortField.RELEVANCIA, SortDirection.DESC, 0, 20, false);
        assertThat(ordem(r)).containsExactlyInAnyOrder("FA", "FC");
        // O apelido começa com o termo: nota 5, como se fosse o nome.
        assertThat(r.content()).extracting(m -> m.busca().nota()).containsOnly(5);
    }

    @Test
    void busca_trocarOsApelidos_atualizaODocumento_eOIgualAoNomeEDescartado() {
        produto("FA", "Fornilho Alumínio", "1.00", "10.00", "ATIVO", null);
        em.flush();

        List<String> gravados = apelidos.definir(sku("FA"), List.of("Rosh", "ROSH", " " + token + " fornilho aluminio "));
        assertThat(gravados).containsExactly("Rosh");
        em.flush();
        assertThat(busca("rosh")).containsExactly("FA");

        apelidos.definir(sku("FA"), List.of("bowl"));
        em.flush();
        assertThat(busca("rosh")).isEmpty();
        assertThat(busca("bowl")).containsExactly("FA");
        assertThat(apelidos.porProduto(List.of(ids.get("FA")))).containsEntry(ids.get("FA"), List.of("bowl"));

        apelidos.definir(sku("FA"), List.of());
        em.flush();
        assertThat(busca("bowl")).isEmpty();
        assertThat(apelidos.porProduto(List.of(ids.get("FA")))).isEmpty();
    }

    // Fatia D: sinônimos (o serviço os resolve; aqui eles chegam prontos no pedido).

    @Test
    void busca_sinonimo_expandeAPalavra_eARaiz_numSentidoSo() {
        produto("NA", "Narguilé Aladin", "1.00", "10.00", "ATIVO", null);
        produto("NG", "Fornilho Narga", "1.00", "10.00", "ATIVO", null);
        em.flush();
        com.cernecommerce.core.domain.model.estoque.busca.Sinonimos s =
                new com.cernecommerce.core.domain.model.estoque.busca.Sinonimos(
                        Map.of("narga", List.of("narguile")));

        assertThat(busca("narga")).containsExactly("NG");
        PageResult<CatalogoMetricas> r = query.listar(pedido(q -> q.base = filtroDeBusca("nargas", null),
                ProductSortField.RELEVANCIA, SortDirection.DESC, 0, 20, false, Instant.parse("2031-03-31T12:00:00Z"))
                .comSinonimos(s));
        assertThat(ordem(r)).containsExactlyInAnyOrder("NA", "NG");
        // Todas as palavras no nome, uma delas pelo sinônimo: nota 3.
        assertThat(de(r, "NA").busca().nota()).isEqualTo(3);
        assertThat(de(r, "NA").busca().termosCasados()).containsExactly(token.toLowerCase(), "nargas", "narguile");

        // Num sentido só: buscar "narguile" não acha o "Fornilho Narga".
        assertThat(query.listar(pedido(q -> q.base = filtroDeBusca("narguile", null),
                ProductSortField.NAME, SortDirection.ASC, 0, 20, false, Instant.parse("2031-03-31T12:00:00Z"))
                .comSinonimos(s)).content()).extracting(CatalogoMetricas::productId).containsExactly(ids.get("NA"));
    }

    private List<String> busca(String termo) {
        return filtra(q -> q.base = filtroDeBusca(termo, null));
    }

    private List<String> buscaSemToken(String termo) {
        return filtra(q -> q.base = new ProductFilter(termo, null, null, null));
    }

    private ProductFilter filtroDeBusca(String termo, Boolean ativo) {
        return new ProductFilter(token + " " + termo, null, null, ativo);
    }

    private static String ean() {
        return String.valueOf(7_000_000_000_000L + (long) (Math.random() * 999_999_999_999L));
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

    /** Busca de produtos, fatia F: cadastro e vendas em 30 dias de cada variação. */
    @Test
    void dadosDaVariacao_contaSoVendaValidaDentroDaJanela() {
        Instant desde = T.minus(java.time.Duration.ofDays(30));
        produto("F", "Essência Grade", "1.00", "10.00", "ATIVO", null);
        variacao("F", sku("F") + "-UVA", "Sabor", "Uva", null);
        variacao("F", sku("F") + "-KIWI", "Sabor", "Kiwi", null);
        venda(sku("F") + "-UVA", "3", T);
        venda(sku("F") + "-UVA", "2", desde);
        venda(sku("F") + "-UVA", "40", desde.minusSeconds(1));
        Long reembolsado = venda(sku("F") + "-UVA", "100", T);
        jdbc.update("UPDATE sales_order SET status = 'REEMBOLSADO' WHERE id = ?", reembolsado);
        // Venda pelo SKU do pai não é de nenhuma variação.
        venda(sku("F"), "7", T);

        var dados = dadosVariacao.porProdutos(List.of(ids.get("F")), desde);

        Long uva = jdbc.queryForObject("SELECT id FROM product_variant WHERE sku = ?", Long.class, sku("F") + "-UVA");
        Long kiwi = jdbc.queryForObject("SELECT id FROM product_variant WHERE sku = ?", Long.class,
                sku("F") + "-KIWI");
        assertThat(dados).containsOnlyKeys(uva, kiwi);
        assertThat(dados.get(uva).vendidos30d()).isEqualByComparingTo("5");
        assertThat(dados.get(kiwi).vendidos30d()).isEqualByComparingTo("0");
        assertThat(dados.get(kiwi).createdAt()).isNotNull();
    }

    @Autowired
    private DadosVariacaoJdbc dadosVariacao;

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
        boolean incluirInativos;
        CatalogoConsulta.Faixa custo, vendidos;
        Atributo atributo;

        CatalogoConsulta build() {
            return new CatalogoConsulta(base, null, null, situacao, estoqueSituacao, semVendaDias, nuncaVendido,
                    emAlta, semFoto, semCusto, semEan, false, false, margemBaixa, false, false, false, null,
                    comVariacoes, false, false, produtoTeste, null, custo, null, null, null, vendidos, null, null,
                    null, null, null, null, null, null, atributo, incluirInativos);
        }
    }
}
