package com.cernecommerce.adapter.in.dtos.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;

public record AniversarioRequest(@NotNull @Schema(example = "12") Integer dia,
        @NotNull @Schema(example = "3") Integer mes) {
}
