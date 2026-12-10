package com.cernecommerce.core.domain.model.estoque;

/**
 * Situação de um balanço de inventário (EST-F006, ampliada na V225 para a contagem cega).
 *
 * <p>{@code ABERTA} conta; {@code EM_REVISAO} foi enviada e espera o gerente; {@code APROVADA} e {@code PARCIAL}
 * são os fins com ajuste (todo ou em parte); {@code CANCELADA} não ajusta nada. {@code FECHADA} é o nome antigo de
 * {@code APROVADA}: a V225 migra as antigas e nada grava mais {@code FECHADA}; fica no enum só para ler linha que
 * escape da migração.</p>
 */
public enum StockCountStatus {
    ABERTA,
    EM_REVISAO,
    APROVADA,
    PARCIAL,
    CANCELADA,
    /** @deprecated nome antigo de {@link #APROVADA} (antes da V225). */
    @Deprecated
    FECHADA
}
