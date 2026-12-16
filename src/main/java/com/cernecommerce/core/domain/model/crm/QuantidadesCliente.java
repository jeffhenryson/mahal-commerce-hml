package com.cernecommerce.core.domain.model.crm;

/** Quantas linhas de cada coisa um cliente tem. {@code cashback}: lançamentos no extrato. */
public record QuantidadesCliente(long pedidos, long comandas, long fiados, long cashback, long tags, long notas) {
}
