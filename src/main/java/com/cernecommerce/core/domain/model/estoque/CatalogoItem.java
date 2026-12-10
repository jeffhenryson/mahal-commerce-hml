package com.cernecommerce.core.domain.model.estoque;

/** Um produto da lista do catálogo com os campos calculados dele. */
public record CatalogoItem(Product product, CatalogoMetricas metricas) {
}
