package com.cernecommerce.core.domain.model.estoque.contagem;

/**
 * Como o item é contado na contagem cega (PROMPT_BACKEND_CAIXAS_CONTAGEM §2.3). {@code CAIXAS}: SKU controlado por
 * caixas (V223), conta fechadas e soltas. {@code CIGARRO}: um item por modelo com os três níveis — fica para a
 * fatia C; até lá cada nível de cigarro é um item {@code UNIDADES} próprio.
 */
public enum TipoItemContagem {
    UNIDADES,
    CAIXAS,
    CIGARRO
}
