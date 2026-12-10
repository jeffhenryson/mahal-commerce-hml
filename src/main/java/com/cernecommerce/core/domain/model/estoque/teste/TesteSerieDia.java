package com.cernecommerce.core.domain.model.estoque.teste;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Um ponto do gráfico do teste: unidades do lote que restam e vendidas (acumulado), no fim do dia. */
public record TesteSerieDia(LocalDate dia, BigDecimal restantes, BigDecimal vendidos) {
}
