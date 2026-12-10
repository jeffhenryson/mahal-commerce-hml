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
}
