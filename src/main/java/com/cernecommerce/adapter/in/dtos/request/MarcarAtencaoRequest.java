package com.cernecommerce.adapter.in.dtos.request;

import com.cernecommerce.core.domain.model.crm.MotivoAtencao;
import com.cernecommerce.core.domain.model.crm.NivelAtencao;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDate;

/** Cria ou altera a marcação "de olho" (V231). As regras de tamanho ficam no serviço, com mensagem legível. */
@Data
public class MarcarAtencaoRequest {

    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    private NivelAtencao nivel;

    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    private MotivoAtencao motivo;

    @Schema(description = "Relato factual, de 20 caracteres ou mais. Só quem gerencia vê.",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String descricao;

    @Schema(description = "O que a equipe deve fazer, até 280 caracteres. Todo operador vê. Ausente apaga.")
    private String orientacao;

    @Schema(description = "Ausente: hoje + 90 dias ao criar; mantém a data atual ao editar.", example = "2027-03-09")
    private LocalDate revisarEm;
}
