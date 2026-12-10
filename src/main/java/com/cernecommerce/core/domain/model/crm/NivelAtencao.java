package com.cernecommerce.core.domain.model.crm;

/** Grau da marcação "de olho". A ordem de declaração é a ordem de gravidade. */
public enum NivelAtencao {
    OBSERVAR,
    SUSPEITO,
    CONFIRMADO;

    public boolean acimaDe(NivelAtencao outro) {
        return compareTo(outro) > 0;
    }
}
