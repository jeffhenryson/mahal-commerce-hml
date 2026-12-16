package com.cernecommerce.adapter.in.dtos.response;

import com.cernecommerce.core.ports.in.MesclaClientesUseCase.Resultado;
import io.swagger.v3.oas.annotations.media.Schema;

import java.util.Map;
import java.util.TreeMap;

public record MesclaResultadoResponseDTO(
        @Schema(description = "Quem ficou: abra a ficha deste") Long customerId,
        Long origemId,
        @Schema(description = "Linhas movidas por tabela; tabela sem nada não aparece") Map<String, Integer> movidos) {

    /** Fiado, cashback e atenção ficam de fora de quem não pode vê-los: até a contagem diria que existem. */
    public static MesclaResultadoResponseDTO de(Resultado r, java.util.function.Predicate<String> podeVer) {
        Map<String, Integer> movidos = new TreeMap<>();
        r.movidos().forEach((tabela, ids) -> {
            if (podeVer.test(tabela)) {
                movidos.put(tabela, ids.size());
            }
        });
        return new MesclaResultadoResponseDTO(r.destinoId(), r.origemId(), movidos);
    }
}
