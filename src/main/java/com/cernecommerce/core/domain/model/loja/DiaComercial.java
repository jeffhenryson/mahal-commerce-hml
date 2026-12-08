package com.cernecommerce.core.domain.model.loja;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

/**
 * O "dia" de quem vende: começa na virada (ex.: 06:00) e vai até a virada seguinte, no fuso da loja. A loja
 * fecha depois da meia-noite, então a venda das 01:30 de quarta é da noite de terça.
 *
 * <p>Com a virada à meia-noite, é o dia do calendário — o comportamento de antes da V218.</p>
 *
 * @param virada hora em que o dia comercial começa; precisa ser antes do meio-dia
 * @param zona   fuso da loja
 */
public record DiaComercial(LocalTime virada, ZoneId zona) {

    public static final ZoneId ZONA_LOJA = ZoneId.of("America/Sao_Paulo");
    /** Default da V218: a loja abre até ~2h; às 6h ninguém está vendendo. */
    public static final LocalTime VIRADA_PADRAO = LocalTime.of(6, 0);
    /** Virada a partir do meio-dia partiria o expediente no meio. */
    public static final LocalTime VIRADA_MAXIMA = LocalTime.of(11, 59);

    public DiaComercial {
        virada = virada == null ? LocalTime.MIDNIGHT : virada.withSecond(0).withNano(0);
        zona = zona == null ? ZONA_LOJA : zona;
        if (virada.isAfter(VIRADA_MAXIMA)) {
            throw new IllegalArgumentException("a virada do dia precisa ser entre 00:00 e 11:59");
        }
    }

    public DiaComercial(LocalTime virada) {
        this(virada, ZONA_LOJA);
    }

    /** Dia do calendário, virando à meia-noite. */
    public static DiaComercial meiaNoite() {
        return new DiaComercial(LocalTime.MIDNIGHT, ZONA_LOJA);
    }

    /** O dia comercial de um instante: antes da virada, ainda é o dia anterior. */
    public LocalDate diaDe(Instant instante) {
        ZonedDateTime local = instante.atZone(zona);
        LocalDate dia = local.toLocalDate();
        return local.toLocalTime().isBefore(virada) ? dia.minusDays(1) : dia;
    }

    /** Primeiro instante do dia comercial. */
    public Instant inicio(LocalDate dia) {
        return dia.atTime(virada).atZone(zona).toInstant();
    }

    /** Último milissegundo do dia comercial (inclusivo, como os filtros {@code from/to} dos relatórios). */
    public Instant fim(LocalDate dia) {
        return inicio(dia.plusDays(1)).minusMillis(1);
    }

    /** O dia comercial em curso: às 01:30 de quarta, ainda é terça. */
    public LocalDate hoje(Clock clock) {
        return diaDe(clock.instant());
    }
}
