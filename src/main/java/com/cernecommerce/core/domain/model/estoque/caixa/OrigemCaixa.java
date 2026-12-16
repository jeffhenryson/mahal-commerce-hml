package com.cernecommerce.core.domain.model.estoque.caixa;

import java.math.BigDecimal;

/** Parte de uma SAIDA já gravada (V238): a caixa de onde saiu ({@code code} nulo = avulsa) e quantas unidades. */
public record OrigemCaixa(String code, BigDecimal unidades) {
}
