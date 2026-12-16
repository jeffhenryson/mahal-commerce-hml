package com.cernecommerce.adapter.out.persistence.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.util.Set;
import java.util.TreeSet;

import static org.assertj.core.api.Assertions.assertThat;

/** {@link MesclaClientesIT} no Postgres com o schema do Flyway. Habilitar com {@code ENABLE_TC=true}. */
@Testcontainers
@EnabledIfEnvironmentVariable(named = "ENABLE_TC", matches = "true")
class MesclaClientesPostgresIT extends MesclaClientesIT {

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

    @Autowired JdbcTemplate banco;

    /** Pela chave estrangeira, e não pelo nome: pega a coluna que aponta para cliente com outro nome. */
    @Test
    void todaChaveEstrangeiraParaCliente_estaCoberta() {
        Set<String> cobertas = new TreeSet<>(MesclaClientesJdbc.TRATADAS);
        MesclaClientesJdbc.COLUNAS.forEach(c -> cobertas.add(c.nome()));

        assertThat(banco.queryForList("""
                SELECT c.conrelid::regclass::text || '.' || a.attname
                FROM pg_constraint c
                JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attnum = ANY (c.conkey)
                WHERE c.contype = 'f' AND c.confrelid = 'customers'::regclass
                """, String.class)).isNotEmpty().allMatch(cobertas::contains);
    }

    @Test
    void permissaoDaMigracao_soAdminEDev() {
        assertThat(banco.queryForList("SELECT r.name FROM role_permissions rp"
                + " JOIN permissions p ON p.id = rp.permission_id JOIN roles r ON r.id = rp.role_id"
                + " WHERE p.name = 'CRM_CUSTOMER_MERGE'", String.class))
                .contains("ROLE_ADMIN").isSubsetOf("ROLE_ADMIN", "ROLE_DEV");
    }
}
