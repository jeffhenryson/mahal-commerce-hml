package com.cernecommerce.adapter.in.dtos.request;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

@Data
public class RemoverAtencaoRequest {

    @Schema(description = "5 caracteres ou mais. Fica no histórico.", example = "Era engano",
            requiredMode = Schema.RequiredMode.REQUIRED)
    private String motivo;
}
