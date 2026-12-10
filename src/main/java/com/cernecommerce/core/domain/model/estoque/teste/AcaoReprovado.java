package com.cernecommerce.core.domain.model.estoque.teste;

/**
 * O que fazer com o produto reprovado. {@code LIQUIDAR} só registra (o front abre a promoção);
 * {@code DESATIVAR_AO_ZERAR} inativa o produto quando o saldo da loja chegar a zero.
 */
public enum AcaoReprovado {
    LIQUIDAR, MANTER, DESATIVAR_AO_ZERAR
}
