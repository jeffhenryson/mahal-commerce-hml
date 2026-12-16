package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.SortDirection;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta.Atributo;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta.Canal;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta.EstoqueSituacao;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta.Faixa;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta.Situacao;
import com.cernecommerce.core.domain.model.estoque.CatalogoMetricas;
import com.cernecommerce.core.domain.model.estoque.ProductFilter;
import com.cernecommerce.core.domain.model.estoque.ProductSortField;
import com.cernecommerce.core.ports.out.estoque.CatalogoListaQuery;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Lista do catálogo no servidor contra um Postgres real (Testcontainers): as migrations V220/V221 sobem, o
 * SQL montado com <b>todos</b> os filtros e cada ordenação roda (o H2 aceita coisas que o Postgres recusa,
 * como parâmetro nulo sem tipo), e as colunas de cadastro têm DEFAULT.
 * Habilitar com: {@code ENABLE_TC=true ./mvnw test -Dtest=CatalogoListaPostgresIT}
 */
@SpringBootTest
@ActiveProfiles("dev")
@Testcontainers
@EnabledIfEnvironmentVariable(named = "ENABLE_TC", matches = "true")
class CatalogoListaPostgresIT {

    @Container
    static PostgreSQLContainer<?> pg = new PostgreSQLContainer<>("postgres:16-alpine");

    @DynamicPropertySource
    static void pgProps(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", pg::getJdbcUrl);
        r.add("spring.datasource.username", pg::getUsername);
        r.add("spring.datasource.password", pg::getPassword);
        r.add("spring.datasource.driver-class-name", () -> "org.postgresql.Driver");
        r.add("spring.flyway.enabled", () -> "true");
        r.add("spring.jpa.hibernate.ddl-auto", () -> "none");
        r.add("management.health.redis.enabled", () -> "false");
        r.add("spring.sql.init.mode", () -> "never");
    }

    @Autowired CatalogoListaJdbc query;
    @Autowired JdbcTemplate jdbc;

    @Test
    void migrations_eSeedDoLimiteDeMargem() {
        assertThat(jdbc.queryForObject(
                "SELECT config_value FROM system_config WHERE config_key = 'precificacao.margem.baixa-percent'",
                String.class)).isEqualTo("20");
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM information_schema.columns WHERE table_name = 'product'"
                + " AND column_name IN ('created_at', 'updated_at') AND is_nullable = 'NO'"
                + " AND column_default IS NOT NULL", Integer.class)).isEqualTo(2);
    }

    @Test
    void todosOsFiltros_eTodasAsOrdens_rodam() {
        CatalogoConsulta tudo = new CatalogoConsulta(
                new ProductFilter("clpg", null, null, true, null, null, null, null, null, null),
                java.util.List.of("essências", "carvão"), java.util.List.of("zomo"),
                EnumSet.allOf(Situacao.class), EnumSet.allOf(EstoqueSituacao.class), 60,
                true, true, true, true, true, true, true, true, true, true, true,
                EnumSet.allOf(Canal.class), true, true, true, true,
                new Faixa(BigDecimal.ONE, BigDecimal.TEN), new Faixa(BigDecimal.ONE, BigDecimal.TEN),
                new Faixa(BigDecimal.ONE, BigDecimal.TEN), new Faixa(BigDecimal.ONE, BigDecimal.TEN),
                new Faixa(BigDecimal.ONE, BigDecimal.TEN), new Faixa(BigDecimal.ONE, BigDecimal.TEN),
                1L, null, LocalDate.of(2031, 3, 1), LocalDate.of(2031, 3, 30),
                LocalDate.of(2031, 1, 1), LocalDate.of(2031, 3, 30), LocalDate.of(2031, 1, 1),
                LocalDate.of(2031, 3, 30), new Atributo("Sabor", "Uva"));
        Instant de = Instant.parse("2031-03-01T03:00:00Z");
        Instant ate = Instant.parse("2031-03-31T03:00:00Z");

        PageResult<CatalogoMetricas> r = query.listar(new CatalogoListaQuery.Pedido(tudo, 1L, de, ate,
                Instant.parse("2031-01-30T03:00:00Z"), 30, de, ate, de, ate, ate, new BigDecimal("20"), 0, 25,
                ProductSortField.VENDIDOS_PERIODO, SortDirection.DESC));
        assertThat(r.content()).isEmpty();

        CatalogoConsulta nada = new CatalogoConsulta(ProductFilter.EMPTY, null, null, null, null, null, false,
                false, false, false, false, false, false, false, false, false, false, null, false, false, false,
                false, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null);
        for (ProductSortField sort : ProductSortField.values()) {
            for (boolean janela : new boolean[] {true, false}) {
                query.listar(new CatalogoListaQuery.Pedido(nada, null, janela ? de : null, janela ? ate : null,
                        janela ? Instant.parse("2031-01-30T03:00:00Z") : null, janela ? 30 : 0, null, null, null,
                        null, ate, new BigDecimal("20"), 1, 10, sort, SortDirection.ASC));
            }
        }
    }

    // Busca de produtos (fatia A): o documento montado pelo plpgsql da V233 tem de ser o mesmo do BuscaTexto (o
    // H2 usa o Java), e a busca por palavras, raiz, medida e EAN da variação roda no Postgres.
    @Test
    void busca_documentoDoTriggerBateComOJava_eABuscaAcha() {
        String token = "PG" + java.util.UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        String eanProduto = "7" + (System.nanoTime() % 1_000_000_000_000L + 1_000_000_000_000L);
        String eanVariacao = "8" + (System.nanoTime() % 1_000_000_000_000L + 1_000_000_000_000L);
        com.cernecommerce.adapter.out.persistence.entity.ProductEntity p =
                new com.cernecommerce.adapter.out.persistence.entity.ProductEntity();
        p.setSku(token + "-1");
        p.setName(token + " Essência Laranja 50 g");
        p.setType("SIMPLES");
        p.setUnit("UN");
        p.setStatus("ATIVO");
        p.setActive(true);
        p.setSalePrice(new BigDecimal("10.00"));
        p.setBarcode(eanProduto);
        Long id = productJpaRepository.save(p).getId();
        jdbc.update("INSERT INTO product_variant (product_id, sku, active, barcode) VALUES (?, ?, TRUE, ?)",
                id, token + "-1-PRE", eanVariacao);
        Long variante = jdbc.queryForObject("SELECT id FROM product_variant WHERE sku = ?", Long.class,
                token + "-1-PRE");
        jdbc.update("INSERT INTO product_attribute (variant_id, attr_type, attr_value) VALUES (?, 'Cor', ?)",
                variante, "Preta #000000");

        String doc = jdbc.queryForObject("SELECT search_document FROM product WHERE id = ?", String.class, id);
        assertThat(doc).isEqualTo(com.cernecommerce.core.domain.model.estoque.busca.BuscaTexto.documento(
                java.util.Arrays.asList(token + "-1", token + " Essência Laranja 50 g", null, null, eanProduto,
                        token + "-1-PRE", eanVariacao, "Preta #000000")));

        assertThat(busca(token.toLowerCase() + " essencias 50g laranja preta")).containsExactly(id);
        assertThat(busca(eanVariacao)).containsExactly(id);
        assertThat(busca(token.toLowerCase() + " 000000")).isEmpty();

        // Fatia B: nota com busca_normalizar e a passada aproximada com word_similarity do pg_trgm.
        CatalogoListaQuery.Pedido laranja = pedido(token.toLowerCase() + " laranja");
        assertThat(query.listar(laranja).content()).singleElement()
                .satisfies(m -> assertThat(m.busca().nota()).isEqualTo(3));
        CatalogoListaQuery.Pedido errado = pedido(token.toLowerCase() + " laranjaa");
        assertThat(query.listar(errado).content()).isEmpty();
        assertThat(query.listar(errado.aproximado()).content()).singleElement()
                .satisfies(m -> {
                    assertThat(m.productId()).isEqualTo(id);
                    assertThat(m.busca().nota()).isEqualTo(1);
                    assertThat(m.busca().termosCasados()).contains("laranja");
                });
    }

    // Fatia C: o trigger de product_alias (V234) põe os apelidos no fim do documento, como o Java, e o apelido conta
    // como nome na nota.
    @Test
    void busca_apelidos_entramNoDocumento_eContamComoNome() {
        String token = "PG" + java.util.UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        com.cernecommerce.adapter.out.persistence.entity.ProductEntity p =
                new com.cernecommerce.adapter.out.persistence.entity.ProductEntity();
        p.setSku(token + "-F");
        p.setName(token + " Fornilho Alumínio");
        p.setType("SIMPLES");
        p.setUnit("UN");
        p.setStatus("ATIVO");
        p.setActive(true);
        p.setSalePrice(new BigDecimal("10.00"));
        Long id = productJpaRepository.save(p).getId();

        apelidos.definir(token + "-F", java.util.List.of(token + " Rosh", "bowl"));

        String doc = jdbc.queryForObject("SELECT search_document FROM product WHERE id = ?", String.class, id);
        assertThat(doc).isEqualTo(com.cernecommerce.core.domain.model.estoque.busca.BuscaTexto.documento(
                java.util.Arrays.asList(token + "-F", token + " Fornilho Alumínio", null, null, null,
                        token + " Rosh", "bowl")));
        assertThat(query.listar(pedido(token.toLowerCase() + " rosh")).content()).singleElement()
                .satisfies(m -> assertThat(m.busca().nota()).isEqualTo(5));

        apelidos.definir(token + "-F", java.util.List.of());
        assertThat(busca(token.toLowerCase() + " rosh")).isEmpty();
    }

    // Fatia D: as tabelas da V235, as expansões na ordem e a busca expandida no Postgres.
    @Test
    void busca_sinonimos_daV235_expandemABusca() {
        String token = "pg" + letras() + "x";
        String alvo = "alvo" + letras() + "x";
        com.cernecommerce.adapter.out.persistence.entity.ProductEntity p =
                new com.cernecommerce.adapter.out.persistence.entity.ProductEntity();
        p.setSku(alvo.toUpperCase() + "-S");
        p.setName(alvo + " Aladin");
        p.setType("SIMPLES");
        p.setUnit("UN");
        p.setStatus("ATIVO");
        p.setActive(true);
        p.setSalePrice(new BigDecimal("10.00"));
        Long id = productJpaRepository.save(p).getId();

        sinonimosCadastro.criar(token, java.util.List.of(alvo, "Narguilé Egípcio"), "teste");
        java.util.Map<String, java.util.List<String>> expansoes = sinonimoRepository.expansoes(
                com.cernecommerce.core.domain.model.estoque.busca.Sinonimos.chavesDe(token));
        assertThat(expansoes).containsEntry(token, java.util.List.of(alvo, "narguile egipcio"));

        com.cernecommerce.core.domain.model.estoque.busca.Sinonimos s =
                new com.cernecommerce.core.domain.model.estoque.busca.Sinonimos(expansoes);
        assertThat(busca(token)).isEmpty();
        assertThat(query.listar(pedido(token).comSinonimos(s)).content()).singleElement().satisfies(m -> {
            assertThat(m.productId()).isEqualTo(id);
            assertThat(m.busca().nota()).isEqualTo(3);
            assertThat(m.busca().termosCasados()).containsExactly(token, alvo);
        });
    }

    // Ficha do produto (CRM, fatia D1): o SQL de produto, kit de receita e sessão no Postgres, e a permissão da V239.
    @Test
    void resumoDaFichaDoProduto_rodaNoPostgres() {
        String token = "RF" + java.util.UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        jdbc.update("INSERT INTO product (sku, name) VALUES (?, ?)", token, token);
        jdbc.update("INSERT INTO product (sku, name, type, kit_mode) VALUES (?, ?, 'KIT', 'LOJA')", token + "-K", token);
        jdbc.update("INSERT INTO product_kit_component (kit_sku, component_sku, quantity) VALUES (?, ?, 1)",
                token + "-K", token);
        Long faixa = jdbc.queryForObject("INSERT INTO session_tier (nome, preco) VALUES (?, 50) RETURNING id",
                Long.class, token);

        assertThat(ficha.resumo(token, null).estoque().saldo()).isEqualByComparingTo("0");
        assertThat(ficha.resumo(token + "-K", null).estoque().saldo()).isEqualByComparingTo("0");
        assertThat(ficha.resumo("SESS-" + faixa, null).estoque()).isNull();
        // D2: linhas, comprado junto e cliente, com as janelas de dia, semana e mês.
        LocalDate hoje = LocalDate.now();
        for (int dias : new int[] {29, 80, 365}) {
            assertThat(ficha.vendas(token, hoje.minusDays(dias), hoje, 1L).totais().pedidos()).isZero();
        }
        assertThat(fichaQuery.compradoJunto(java.util.List.of(token), java.util.List.of(token), Instant.EPOCH,
                Instant.now(), 5)).isEmpty();
        // D3: lista, contagem, posição e candidatos, nas movimentações e nas vendas da sessão.
        for (String sku : new String[] {token, "SESS-" + faixa}) {
            var tudo = new com.cernecommerce.core.ports.in.FichaProdutoUseCase.ConsultaMovimentos(hoje, hoje,
                    java.util.Set.of(com.cernecommerce.core.domain.model.estoque.ficha.CategoriaMovimento.VENDA), null,
                    1L, null, 0, 20);
            assertThat(ficha.movimentos(sku, tudo).content()).isEmpty();
            assertThat(ficha.movimentos(sku, new com.cernecommerce.core.ports.in.FichaProdutoUseCase
                    .ConsultaMovimentos(null, null, java.util.Set.of(), 1L, null, null, 0, 20)).content()).isEmpty();
        }
        Long cliente = jdbc.queryForObject("INSERT INTO customers (nome, email, cadastrado_em) VALUES (?, ?, now())"
                + " RETURNING id", Long.class, token, token + "@teste.com");
        Long armazem = jdbc.queryForObject("INSERT INTO warehouse (code, name, type) VALUES (?, ?, 'LOJA_FISICA')"
                + " RETURNING id", Long.class, token, token);
        Long pedido = jdbc.queryForObject("INSERT INTO sales_order (order_number, channel, status, warehouse_code,"
                + " total_amount, discount_amount, cashback_redeemed, net_amount, service_fee_amount, sold_at, version,"
                + " customer_id) VALUES (?, 'MARKETPLACE', 'CONCLUIDO', ?, 40, 0, 0, 40, 0, now(), 0, ?)"
                + " RETURNING id", Long.class, token, token, cliente);
        jdbc.update("INSERT INTO stock_movement (sku, warehouse_id, type, quantity, reason, username, created_at,"
                + " origin_type, origin_id) VALUES (?, ?, 'SAIDA', 1, 'Venda', 'ana', now(), 'ORDER', ?)", token,
                armazem, pedido);
        var doPedido = ficha.movimentos(token, new com.cernecommerce.core.ports.in.FichaProdutoUseCase
                .ConsultaMovimentos(null, null, java.util.Set.of(), null, pedido, token, 0, 20));
        assertThat(doPedido.destaque().indices()).containsExactly(0);
        assertThat(doPedido.content().get(0).orderNumber()).isEqualTo(token);
        assertThat(fichaQuery.cliente(java.util.List.of(token), cliente)).get()
                .satisfies(c -> assertThat(c.vezes()).isZero());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM role_permissions rp JOIN permissions p"
                + " ON p.id = rp.permission_id JOIN roles r ON r.id = rp.role_id"
                + " WHERE p.name = 'ESTOQUE_COST_READ' AND r.name = 'ROLE_ADMIN'", Integer.class)).isEqualTo(1);
    }

    @Autowired com.cernecommerce.core.ports.in.FichaProdutoUseCase ficha;
    @Autowired com.cernecommerce.core.ports.out.estoque.FichaProdutoQuery fichaQuery;

    // Fatia F: a consulta das variações no Postgres.
    @Test
    void dadosDaVariacao_rodaNoPostgres() {
        String token = "VR" + java.util.UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        Long produto = jdbc.queryForObject("INSERT INTO product (sku, name) VALUES (?, ?) RETURNING id", Long.class,
                token, token);
        Long variacao = jdbc.queryForObject("INSERT INTO product_variant (product_id, sku) VALUES (?, ?)"
                + " RETURNING id", Long.class, produto, token + "-1");
        var dados = dadosVariacao.porProdutos(java.util.List.of(produto), Instant.now().minusSeconds(60));
        assertThat(dados).containsOnlyKeys(variacao);
        assertThat(dados.get(variacao).vendidos30d()).isEqualByComparingTo("0");
        assertThat(dados.get(variacao).createdAt()).isNotNull();
    }

    @Autowired DadosVariacaoJdbc dadosVariacao;

    // Fatia E: o registro da V236, o relatório agrupado (ROW_NUMBER, TIMESTAMPTZ) e a retenção no Postgres.
    @Test
    void registroDeBuscas_daV236_relatorioERetencao() {
        String token = "pg" + letras() + "x";
        String usuario = "pg-" + token;
        com.cernecommerce.core.domain.model.estoque.busca.TelaBusca pdv =
                com.cernecommerce.core.domain.model.estoque.busca.TelaBusca.PDV;
        com.cernecommerce.core.domain.model.estoque.busca.TipoEventoBusca sem =
                com.cernecommerce.core.domain.model.estoque.busca.TipoEventoBusca.SEM_RESULTADO;
        com.cernecommerce.core.domain.model.estoque.busca.TipoEventoBusca clicada =
                com.cernecommerce.core.domain.model.estoque.busca.TipoEventoBusca.APROXIMADA_CLICADA;
        assertThat(eventos.registrar(token, pdv, sem, 0, null, usuario)).isTrue();
        assertThat(eventos.registrar(token.toUpperCase(), pdv, clicada, 1, "SKU-X", usuario)).isTrue();
        jdbc.update("UPDATE search_log SET created_at = created_at + INTERVAL '1 second' WHERE termo = ?",
                token.toUpperCase());

        assertThat(eventos.semResultado(null, null, null, 500)).filteredOn(t -> t.termoNorm().equals(token))
                .singleElement().satisfies(t -> {
                    assertThat(t.termo()).isEqualTo(token.toUpperCase());
                    assertThat(t.vezes()).isEqualTo(2);
                    assertThat(t.aproximadasClicadas()).isEqualTo(1);
                    assertThat(t.skusClicados()).containsExactly("SKU-X");
                    assertThat(t.achaHoje()).isFalse();
                });

        jdbc.update("UPDATE search_log SET created_at = created_at - INTERVAL '181 days' WHERE termo_norm = ?", token);
        eventos.aplicarRetencao(com.cernecommerce.core.ports.in.BuscaEventosUseCase.RETENCAO_DIAS);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM search_log WHERE termo_norm = ?", Integer.class, token))
                .isZero();
    }

    @Autowired com.cernecommerce.core.ports.in.BuscaEventosUseCase eventos;

    private static String letras() {
        java.util.Random r = new java.util.Random();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 6; i++) {
            sb.append((char) ('a' + r.nextInt(26)));
        }
        return sb.toString();
    }

    @Autowired com.cernecommerce.core.ports.in.SinonimosBuscaUseCase sinonimosCadastro;
    @Autowired com.cernecommerce.core.ports.out.estoque.SinonimoBuscaRepository sinonimoRepository;
    @Autowired com.cernecommerce.core.ports.in.ApelidosProdutoUseCase apelidos;
    @Autowired com.cernecommerce.adapter.out.persistence.repository.ProductJpaRepository productJpaRepository;

    private java.util.List<Long> busca(String termo) {
        return query.listar(pedido(termo)).content().stream().map(CatalogoMetricas::productId).toList();
    }

    private static CatalogoListaQuery.Pedido pedido(String termo) {
        CatalogoConsulta consulta = new CatalogoConsulta(new ProductFilter(termo, null, null, null), null, null,
                null, null, null, false, false, false, false, false, false, false, false, false, false, false, null,
                false, false, false, false, null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null);
        return new CatalogoListaQuery.Pedido(consulta, null, null, null, null, 0, null, null, null, null,
                Instant.now(), new BigDecimal("20"), 0, 20, ProductSortField.RELEVANCIA, SortDirection.ASC);
    }
}
