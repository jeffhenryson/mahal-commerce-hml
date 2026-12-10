package com.cernecommerce.core.domain.model.estoque.contagem;

import java.util.List;

/** "Dividir entre pessoas": as categorias que uma pessoa assumiu (V225 {@code stock_count.assignments}). */
public record AtribuicaoContagem(String username, List<Long> categories) {

    public AtribuicaoContagem {
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("username é obrigatório");
        }
        categories = categories == null ? List.of() : List.copyOf(categories);
    }
}
