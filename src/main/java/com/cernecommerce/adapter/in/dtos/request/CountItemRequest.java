package com.cernecommerce.adapter.in.dtos.request;

import com.cernecommerce.core.domain.model.estoque.contagem.ValoresContados;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * {@code PUT /estoque/stock-counts/{id}/items/{sku}} (§2.3): {@code units} no item UNIDADES; {@code closedBoxes} +
 * {@code loose} no item CAIXAS; {@code packaging} ({@code CARTEIRA}/{@code MACO}/{@code UNIDADE} → quantidade) no item
 * CIGARRO; {@code notFound: true} = zero em tudo.
 */
@Schema(name = "CountItemRequest")
public record CountItemRequest(@DecimalMin("0") BigDecimal units, @Min(0) Integer closedBoxes,
        @DecimalMin("0") BigDecimal loose, @Size(max = 200) List<String> scannedBoxCodes,
        Map<String, Integer> packaging, Boolean notFound) {

    public ValoresContados toDomain() {
        return new ValoresContados(units, closedBoxes, loose, scannedBoxCodes, packaging,
                Boolean.TRUE.equals(notFound));
    }
}
