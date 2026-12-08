package com.cernecommerce.core.domain.model.loja;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class HorarioLojaTest {

    private static final LocalDate SEGUNDA = LocalDate.parse("2026-11-23");
    private static final LocalDate TERCA = LocalDate.parse("2026-11-24");
    private static final LocalDate NATAL = LocalDate.parse("2026-12-25");

    @Test
    void semCadastro_tudoAberto() {
        HorarioLoja h = HorarioLoja.semCadastro();
        assertThat(h.configurado()).isFalse();
        assertThat(h.abertaEm(SEGUNDA)).isTrue();
        assertThat(h.motivoFechado(SEGUNDA)).isEmpty();
    }

    @Test
    void semanaPadraoEDiaFechado() {
        HorarioLoja h = new HorarioLoja(
                List.of(new HorarioLoja.DiaSemana(1, false, null, null),
                        new HorarioLoja.DiaSemana(2, true, LocalTime.of(14, 0), LocalTime.of(2, 0))),
                List.of(new HorarioLoja.DiaFechado(NATAL, "Natal", "dono", Instant.now())));

        assertThat(h.configurado()).isTrue();
        assertThat(h.motivoFechado(SEGUNDA)).contains("Fechado às segundas");
        assertThat(h.abertaEm(TERCA)).isTrue();
        assertThat(h.motivoFechado(NATAL)).contains("Natal");
        // Dia sem linha na semana conta como aberto.
        assertThat(h.abertaEm(LocalDate.parse("2026-11-26"))).isTrue();
    }

    @Test
    void diaFechadoSemMotivo() {
        HorarioLoja h = new HorarioLoja(List.of(), List.of(new HorarioLoja.DiaFechado(TERCA, "  ", "dono", null)));
        assertThat(h.motivoFechado(TERCA)).contains("Loja fechada");
    }

    @Test
    void validacoes() {
        assertThatThrownBy(() -> new HorarioLoja.DiaSemana(0, false, null, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new HorarioLoja.DiaSemana(1, true, LocalTime.NOON, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new HorarioLoja.DiaSemana(1, true, LocalTime.NOON, LocalTime.NOON))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new HorarioLoja.DiaFechado(TERCA, "x".repeat(121), "dono", null))
                .isInstanceOf(IllegalArgumentException.class);
        // Dia fechado descarta horários.
        assertThat(new HorarioLoja.DiaSemana(1, false, LocalTime.NOON, LocalTime.MIDNIGHT).abre()).isNull();
    }
}
