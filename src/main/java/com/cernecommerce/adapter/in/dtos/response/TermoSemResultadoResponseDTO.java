package com.cernecommerce.adapter.in.dtos.response;

import com.cernecommerce.core.domain.model.estoque.busca.TelaBusca;
import com.cernecommerce.core.domain.model.estoque.busca.TermoSemResultado;
import io.swagger.v3.oas.annotations.media.Schema;

import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.List;

/** Linha do relatório de buscas sem resultado (PROMPT_BACKEND_BUSCA_PRODUTOS §6.2). */
@Schema(name = "TermoSemResultado")
public record TermoSemResultadoResponseDTO(
        @Schema(description = "A forma digitada mais recente", example = "narga") String termo,
        @Schema(description = "Eventos do termo no período (sem resultado e aproximada clicada)", example = "14")
        long vezes,
        @Schema(description = "No fuso da loja") OffsetDateTime ultimaVez,
        List<TelaBusca> telas,
        long aproximadasClicadas,
        @Schema(description = "Dos APROXIMADA_CLICADA, os mais clicados primeiro") List<String> skusClicados,
        @Schema(description = "Existe sinônimo com este termo") boolean temSinonimo,
        @Schema(description = "A busca exata de hoje (com sinônimos, sem o fallback) já acha algum produto")
        boolean achaHoje) {

    private static final ZoneId ZONA_LOJA = ZoneId.of("America/Sao_Paulo");

    public static TermoSemResultadoResponseDTO de(TermoSemResultado t) {
        return new TermoSemResultadoResponseDTO(t.termo(), t.vezes(),
                t.ultimaVez() == null ? null : t.ultimaVez().atZone(ZONA_LOJA).toOffsetDateTime(), t.telas(),
                t.aproximadasClicadas(), t.skusClicados(), t.temSinonimo(), t.achaHoje());
    }
}
