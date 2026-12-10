package com.cernecommerce.core.domain.model.estoque.contagem;

import java.time.LocalTime;

/** Turno de seis horas no fuso da loja: madrugada 0–6h, manhã 6–12h, tarde 12–18h, noite 18–24h. */
public enum Turno {
    MANHA, TARDE, NOITE, MADRUGADA;

    static final int HORAS = 6;

    public static Turno de(LocalTime hora) {
        return switch (hora.getHour() / HORAS) {
            case 0 -> MADRUGADA;
            case 1 -> MANHA;
            case 2 -> TARDE;
            default -> NOITE;
        };
    }
}
