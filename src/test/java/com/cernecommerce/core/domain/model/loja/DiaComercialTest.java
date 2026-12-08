package com.cernecommerce.core.domain.model.loja;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Virada do dia comercial (V218). São Paulo é UTC−3 o ano todo (sem horário de verão desde 2019). */
class DiaComercialTest {

    private final DiaComercial seisHoras = new DiaComercial(LocalTime.of(6, 0));

    @Test
    void madrugadaDeQuartaEhTerca() {
        // 2026-11-25 (quarta) 01:30 em São Paulo
        assertThat(seisHoras.diaDe(Instant.parse("2026-11-25T04:30:00Z"))).isEqualTo(LocalDate.parse("2026-11-24"));
    }

    @Test
    void naViradaJaEhODiaNovo() {
        assertThat(seisHoras.diaDe(Instant.parse("2026-11-25T09:00:00Z"))).isEqualTo(LocalDate.parse("2026-11-25"));
        assertThat(seisHoras.diaDe(Instant.parse("2026-11-25T08:59:59Z"))).isEqualTo(LocalDate.parse("2026-11-24"));
    }

    @Test
    void madrugadaDoDiaPrimeiroEhDoMesEAnoAnteriores() {
        assertThat(seisHoras.diaDe(Instant.parse("2026-12-01T05:00:00Z"))).isEqualTo(LocalDate.parse("2026-11-30"));
        assertThat(seisHoras.diaDe(Instant.parse("2027-01-01T04:00:00Z"))).isEqualTo(LocalDate.parse("2026-12-31"));
    }

    @Test
    void inicioEFimCobremAViradaSeguinte() {
        LocalDate terca = LocalDate.parse("2026-11-24");
        assertThat(seisHoras.inicio(terca)).isEqualTo(Instant.parse("2026-11-24T09:00:00Z"));
        assertThat(seisHoras.fim(terca)).isEqualTo(Instant.parse("2026-11-25T08:59:59.999Z"));
    }

    @Test
    void hojeAntesDaViradaAindaEhOntem() {
        Clock umaEMeia = Clock.fixed(Instant.parse("2026-11-25T04:30:00Z"), ZoneOffset.UTC);
        assertThat(seisHoras.hoje(umaEMeia)).isEqualTo(LocalDate.parse("2026-11-24"));
    }

    @Test
    void meiaNoiteEhODiaDoCalendario() {
        DiaComercial calendario = DiaComercial.meiaNoite();
        assertThat(calendario.diaDe(Instant.parse("2026-11-25T04:30:00Z"))).isEqualTo(LocalDate.parse("2026-11-25"));
        assertThat(new DiaComercial(null).virada()).isEqualTo(LocalTime.MIDNIGHT);
    }

    @Test
    void viradaAoMeioDiaOuDepoisERejeitada() {
        assertThatThrownBy(() -> new DiaComercial(LocalTime.NOON)).isInstanceOf(IllegalArgumentException.class);
        assertThat(new DiaComercial(LocalTime.of(11, 59, 30)).virada()).isEqualTo(LocalTime.of(11, 59));
    }
}
