package com.cernecommerce.adapter.out.persistence.repository;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.sql.Timestamp;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * V237 com dados anteriores a ela: sobe o banco até a V236, cadastra variações com e sem movimento, e só então
 * aplica a V237. Os outros testes migram um banco vazio e não passam pelo preenchimento.
 * Habilitar com: {@code ENABLE_TC=true ./mvnw test -Dtest=VariacaoCreatedAtMigrationPostgresIT}
 */
@Testcontainers
@EnabledIfEnvironmentVariable(named = "ENABLE_TC", matches = "true")
class VariacaoCreatedAtMigrationPostgresIT {

    private static final Instant CADASTRO = Instant.parse("2026-01-01T12:00:00Z");

    @Container
    static PostgreSQLContainer<?> pg = new PostgreSQLContainer<>("postgres:16-alpine");

    private JdbcTemplate jdbc;

    @Test
    void dataEstimada_respeitaAOrdemDoId_eODocumentoDeBuscaNaoMuda() {
        DriverManagerDataSource ds = new DriverManagerDataSource(pg.getJdbcUrl(), pg.getUsername(), pg.getPassword());
        jdbc = new JdbcTemplate(ds);
        Flyway.configure().dataSource(ds).locations("classpath:db/migration").target("236").load().migrate();

        Long p1 = produto("V237-A");
        variacao(p1, "V237-A-1");
        variacao(p1, "V237-A-2");
        variacao(p1, "V237-A-3");
        variacao(p1, "V237-A-4");
        // A 1 só se moveu depois da 2: ela já existia quando a 2 apareceu. A 3 tem o último rastro; a 4, nenhum.
        movimento("V237-A-1", "2026-03-10 12:00:00");
        movimento("V237-A-2", "2026-02-10 12:00:00");
        movimento("V237-A-3", "2026-04-10 12:00:00");
        movimento("V237-A-3", "2026-05-10 12:00:00");
        Long p2 = produto("V237-B");
        variacao(p2, "V237-B-1");
        String documento = documento(p1);

        Flyway.configure().dataSource(ds).locations("classpath:db/migration").target("237").load().migrate();

        assertThat(criada("V237-A-1")).isEqualTo(criada("V237-A-2"));
        assertThat(criada("V237-A-2")).isBefore(criada("V237-A-3"));
        assertThat(criada("V237-A-4")).isEqualTo(criada("V237-A-3"));
        assertThat(criada("V237-B-1")).isEqualTo(CADASTRO);
        assertThat(documento(p1)).isEqualTo(documento);

        // Variação nova: DEFAULT do banco, e o trigger da busca voltou a valer.
        variacao(p1, "V237-A-NOVA");
        assertThat(criada("V237-A-NOVA")).isAfter(Instant.now().minusSeconds(600));
        assertThat(documento(p1)).isNotEqualTo(documento);
    }

    private Long produto(String sku) {
        return jdbc.queryForObject("INSERT INTO product (sku, name, created_at) VALUES (?, ?, ?) RETURNING id",
                Long.class, sku, "Essência " + sku, Timestamp.from(CADASTRO));
    }

    private void variacao(Long produto, String sku) {
        jdbc.update("INSERT INTO product_variant (product_id, sku) VALUES (?, ?)", produto, sku);
    }

    private void movimento(String sku, String em) {
        jdbc.update("INSERT INTO warehouse (code, name, type) VALUES ('V237-WH', 'Teste', 'LOJA')"
                + " ON CONFLICT (code) DO NOTHING");
        jdbc.update("INSERT INTO stock_movement (sku, warehouse_id, type, quantity, reason, username, created_at)"
                + " SELECT ?, id, 'ENTRADA', 1, 'teste', 'teste', CAST(? AS TIMESTAMP) FROM warehouse"
                + " WHERE code = 'V237-WH'", sku, em);
    }

    private Instant criada(String sku) {
        return jdbc.queryForObject("SELECT created_at FROM product_variant WHERE sku = ?", Timestamp.class, sku)
                .toInstant();
    }

    private String documento(Long id) {
        return jdbc.queryForObject("SELECT search_document FROM product WHERE id = ?", String.class, id);
    }
}
