package com.cernecommerce.adapter.out.persistence.repository;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class ClienteListaAniversariosTest {

    @Test
    void atravessaOAno() {
        assertThat(ClienteListaJdbc.aniversarios(LocalDate.of(2026, 12, 30), 3)).containsExactly(1230, 1231, 101, 102);
    }

    @Test
    void nascidoEm29DeFevereiro_entraNoDia28SoForaDoBissexto() {
        assertThat(ClienteListaJdbc.aniversarios(LocalDate.of(2027, 2, 28), 0)).containsExactly(228, 229);
        assertThat(ClienteListaJdbc.aniversarios(LocalDate.of(2028, 2, 28), 0)).containsExactly(228);
        assertThat(ClienteListaJdbc.aniversarios(LocalDate.of(2028, 2, 28), 1)).containsExactly(228, 229);
    }
}
