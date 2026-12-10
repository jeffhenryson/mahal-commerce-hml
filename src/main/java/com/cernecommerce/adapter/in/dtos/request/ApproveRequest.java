package com.cernecommerce.adapter.in.dtos.request;

import com.cernecommerce.core.domain.model.estoque.contagem.DecisaoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.MotivoDiferenca;
import com.cernecommerce.core.ports.in.ContagemCegaUseCase;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * {@code POST /estoque/stock-counts/{id}/approve} (§2.6). {@code items} pode vir vazio com {@code finish: true}: o
 * front manda as decisões na hora, uma a uma ou em lote, e encerra depois.
 */
@Schema(name = "ApproveRequest")
public record ApproveRequest(@Valid @Size(max = 2000) List<Decision> items, Boolean finish) {

    @Schema(name = "ApproveDecision", description = "APROVADO exige `reason` (e `reasonText` com OUTRO). "
            + "`recountBy`: quem deve recontar. `extraBoxUnits`: unidades de cada caixa fechada a mais, quando a "
            + "contagem não tinha fechada para medir")
    public record Decision(@NotBlank @Size(max = 50) String sku, @NotNull DecisaoContagem decision,
            MotivoDiferenca reason, @Size(max = 500) String reasonText, @Size(max = 80) String recountBy,
            @Min(1) @Max(100000) Integer extraBoxUnits) {
    }

    public List<ContagemCegaUseCase.PedidoDecisao> toDomain() {
        return items == null ? List.of() : items.stream()
                .map(d -> new ContagemCegaUseCase.PedidoDecisao(d.sku(), d.decision(), d.reason(), d.reasonText(),
                        d.recountBy(), d.extraBoxUnits()))
                .toList();
    }

    public boolean finalizar() {
        return Boolean.TRUE.equals(finish);
    }
}
