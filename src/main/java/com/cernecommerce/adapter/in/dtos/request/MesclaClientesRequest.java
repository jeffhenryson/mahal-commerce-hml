package com.cernecommerce.adapter.in.dtos.request;

import com.cernecommerce.core.domain.model.crm.LadoMescla;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Map;

public record MesclaClientesRequest(
        @Schema(description = "Cliente que será absorvido") @NotNull Long origemId,
        @Schema(description = "De quem vale cada campo: nome, contato, email, cpf, origem, dataNascimento, cidade, "
                + "avatarUrl. Sem escolha, vale o destino. Lado escolhido sem o dado: entra o do outro",
                example = "{\"nome\": \"DESTINO\", \"contato\": \"ORIGEM\"}", nullable = true)
        Map<String, LadoMescla> campos,
        @NotBlank @Size(max = 300) String motivo) {
}
