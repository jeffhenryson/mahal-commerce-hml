package com.cernecommerce.adapter.in.dtos.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record BulkTagRequest(
        @NotEmpty @Size(max = 500) @Schema(description = "Até 500 clientes") List<@NotNull Long> customerIds,
        @NotNull Long tagId,
        @NotNull Acao acao) {

    public enum Acao { ADICIONAR, REMOVER }
}
