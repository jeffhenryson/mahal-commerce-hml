package com.cernecommerce.core.domain.model.crm;

import java.time.LocalDateTime;

/**
 * O que qualquer operador vê de um cliente "de olho": o selo. <b>Nunca</b> inclui a descrição do ocorrido, e
 * nunca sai em rota do cliente (app, QR da mesa, autoatendimento, links de pagamento).
 *
 * @param ultimaOcorrenciaEm hora local da loja; nulo sem ocorrência registrada
 */
public record AtencaoResumo(NivelAtencao nivel, String orientacao, LocalDateTime ultimaOcorrenciaEm) {
}
