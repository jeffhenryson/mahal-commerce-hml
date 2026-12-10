package com.cernecommerce.core.domain.model.estoque.contagem;

import java.util.List;

/**
 * O que a contagem cobre (V225 {@code stock_count.scope}). Listas vazias = sem filtro; tudo vazio = todos os
 * produtos contáveis. {@code onlyLastDiff}: só os SKUs que tiveram diferença na última contagem fechada do depósito.
 */
public record EscopoContagem(List<Long> categories, List<Long> brands, boolean onlyLastDiff) {

    public static final EscopoContagem TUDO = new EscopoContagem(List.of(), List.of(), false);

    public EscopoContagem {
        categories = categories == null ? List.of() : List.copyOf(categories);
        brands = brands == null ? List.of() : List.copyOf(brands);
    }
}
