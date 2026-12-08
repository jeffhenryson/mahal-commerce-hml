package com.cernecommerce.adapter.in.dtos.response;

import com.cernecommerce.core.domain.model.dashboard.Atencao;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;

/** Um item do "Precisa de atenção" do dashboard. */
@Schema(name = "AtencaoItem", description = "Pendência do dashboard, com o link de onde se resolve")
public record AtencaoItemResponseDTO(
        Atencao.Tipo tipo,
        @Schema(description = "PERIGO: resolver já; ALERTA: olhar hoje") Atencao.Nivel nivel,
        @Schema(description = "Nome do Material Icon") String icone,
        String titulo,
        String detalhe,
        @Schema(description = "Quantos (produtos, marcados, caixas, pedidos)") long quantidade,
        @Schema(description = "Valor somado, quando faz sentido (marcados vencidos); senão nulo") BigDecimal total,
        String link,
        @Schema(description = "Texto do link", example = "Ver estoque") String acao) {

    public static AtencaoItemResponseDTO from(Atencao.Item i) {
        return new AtencaoItemResponseDTO(i.tipo(), i.nivel(), i.icone(), i.titulo(), i.detalhe(), i.quantidade(),
                i.total(), i.link(), i.acao());
    }
}
