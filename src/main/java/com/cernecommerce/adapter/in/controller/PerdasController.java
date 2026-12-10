package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.in.dtos.response.PerdasResponseDTO;
import com.cernecommerce.core.ports.in.PerdasUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

/** Indicadores › Estoque › Perdas (PROMPT_BACKEND_CAIXAS_CONTAGEM §2.7). */
@RestController
@RequestMapping("/estoque/losses")
@Tag(name = "Estoque › Perdas", description = "O que as contagens aprovadas tiraram do estoque")
public class PerdasController {

    private final PerdasUseCase useCase;

    public PerdasController(PerdasUseCase useCase) {
        this.useCase = useCase;
    }

    @Operation(summary = "Perdas do período",
            description = "Ajustes APROVADOS de contagem cega com falta e motivo diferente de `ERRO_CONTAGEM`, a custo "
                    + "e a preço de venda da foto. Valores positivos; sobra não abate perda. `from`/`to`: instantes ISO "
                    + "da aprovação (`from` ausente = desde sempre); `warehouseCode` ausente = todos os depósitos. "
                    + "`byPeriod`: dia do calendário da loja, sem os dias sem perda. `byShift`/`byOperator`: a perda "
                    + "dividida pelo tempo de cada sessão de caixa entre a contagem anterior do SKU e esta; a primeira "
                    + "contagem de um SKU não entra neles. 404 `WAREHOUSE_NOT_FOUND`.")
    @GetMapping
    @PreAuthorize("hasAuthority('ESTOQUE_STOCK_MANAGE')")
    public PerdasResponseDTO perdas(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) String warehouseCode) {
        return PerdasResponseDTO.from(useCase.perdas(from, to, warehouseCode));
    }
}
