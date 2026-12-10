package com.cernecommerce.core.domain.model.estoque.contagem;

/** Por que a diferença existe (§2.6). Fora {@link #ERRO_CONTAGEM}, entra nas perdas (fatia D). */
public enum MotivoDiferenca {
    SUMICO, QUEBRA, VENDA_NAO_REGISTRADA, ERRO_ENTRADA, CONSUMO_INTERNO, ERRO_CONTAGEM, OUTRO
}
