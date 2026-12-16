package com.cernecommerce.adapter.in.dtos.response;

import com.cernecommerce.core.domain.model.crm.SegmentoSalvo;
import com.cernecommerce.core.ports.in.SegmentoSalvoUseCase.SegmentoContado;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

public record SegmentoSalvoResponseDTO(
        Long id,
        String nome,
        @Schema(nullable = true) String descricao,
        @Schema(description = "Prontos para virar parâmetros de GET /crm/customers: valores em texto; os que aceitam "
                + "vários, sempre em lista") Map<String, Object> criterios,
        @Schema(description = "Quantos clientes tem agora. Nulo se um critério gravado deixou de valer",
                nullable = true) Integer totalClientes,
        Instant atualizadoEm) {

    public static SegmentoSalvoResponseDTO de(SegmentoContado contado) {
        SegmentoSalvo s = contado.segmento();
        Map<String, Object> criterios = new LinkedHashMap<>();
        s.criterios().forEach((param, valores) ->
                criterios.put(param, SegmentoSalvo.lista(param) ? valores : valores.get(0)));
        return new SegmentoSalvoResponseDTO(s.id(), s.nome(), s.descricao(), criterios, contado.totalClientes(),
                s.atualizadoEm());
    }
}
