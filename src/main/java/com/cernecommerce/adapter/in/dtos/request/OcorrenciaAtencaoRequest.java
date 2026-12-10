package com.cernecommerce.adapter.in.dtos.request;

import com.cernecommerce.core.domain.model.crm.NivelAtencao;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Um fato sobre um cliente "de olho" (V231). */
@Data
public class OcorrenciaAtencaoRequest {

    @Schema(description = "Hora local da loja, sem fuso.", example = "2026-12-01T21:10",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private LocalDateTime ocorridoEm;

    @Schema(description = "20 caracteres ou mais. Só quem gerencia vê.", requiredMode = Schema.RequiredMode.REQUIRED)
    private String descricao;

    @Schema(description = "Até 500 caracteres.", example = "Zomo Menta 50g x2")
    private String produtos;

    @Digits(integer = 10, fraction = 2)
    private BigDecimal valorEstimado;

    private Long orderId;

    @Schema(description = "Só sobe o nível; igual ou menor que o atual é ignorado. Sem marcação ativa, é o nível da "
            + "marcação criada (padrão OBSERVAR).")
    private NivelAtencao novoNivel;
}
