package com.cernecommerce.adapter.in.dtos.request;

import com.cernecommerce.core.domain.model.crm.CanalContato;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record RegistrarContatosRequest(
        @NotBlank @Size(max = 64) @Schema(description = "Gerada pelo front. Repetida, devolve a mesma resposta e não "
                + "grava de novo.") String chave,
        @NotBlank @Schema(example = "resgatar") String oportunidade,
        @NotNull @Schema(description = "AUTOMACAO é só do sistema e dá 400") CanalContato canal,
        @NotEmpty @Size(max = 200) List<@NotNull Long> customerIds,
        @Schema(description = "Presente de aniversário. Ausente vale false.") Boolean presente) {
}
