package com.cernecommerce.adapter.in.dtos.response;

import com.cernecommerce.core.domain.model.dashboard.Atividade;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;

/** Um item da "Atividade recente" do dashboard, já em frase. */
@Schema(name = "AtividadeItem", description = "Item do feed de atividade recente do dashboard")
public record AtividadeItemResponseDTO(
        Atividade.Tipo tipo,
        @Schema(description = "Nome do Material Icon") String icone,
        @Schema(description = "Frase pronta para exibir", example = "Venda de R$ 52,57 no balcão") String frase,
        BigDecimal valor,
        Instant quando,
        @Schema(description = "Rota do admin onde se age sobre o item") String link,
        @Schema(description = "Quantos acontecimentos o item junta (1 = sozinho)") int agrupados) {

    public static AtividadeItemResponseDTO from(Atividade.Item i) {
        return new AtividadeItemResponseDTO(i.tipo(), i.icone(), i.frase(), i.valor(), i.quando(), i.link(),
                i.agrupados());
    }
}
