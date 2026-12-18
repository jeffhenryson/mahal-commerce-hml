package com.cernecommerce.core.domain.model.crm;

import java.time.Instant;

/**
 * O contato mais recente com o cliente, sem os desfeitos.
 *
 * @param oportunidade nula em {@link CanalContato#AUTOMACAO}
 * @param por          nulo em {@link CanalContato#AUTOMACAO}
 */
public record UltimoContato(Long id, Instant em, String oportunidade, CanalContato canal, String por) {

    /** Dizer que a conversa foi sobre fiado vencido revela o fiado. */
    public UltimoContato semFiado() {
        return Oportunidade.FIADO_VENCIDO.codigo().equals(oportunidade)
                ? new UltimoContato(id, em, null, canal, por) : this;
    }
}
