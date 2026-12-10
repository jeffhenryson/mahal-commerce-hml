package com.cernecommerce.core.domain.exception.estoque;

import java.util.List;

/** Contagem dividida: a categoria já é de outra pessoa (409 {@code CATEGORY_TAKEN}). */
public class CategoryTakenException extends RuntimeException {

    private final List<Long> categories;

    public CategoryTakenException(List<Long> categories) {
        super("Categoria já assumida por outra pessoa: " + categories);
        this.categories = List.copyOf(categories);
    }

    public List<Long> getCategories() {
        return categories;
    }
}
