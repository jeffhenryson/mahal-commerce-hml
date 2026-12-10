package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.in.dtos.response.StockBoxResponses;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBoxStatus;
import com.cernecommerce.core.ports.in.CaixaUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Caixas (PROMPT_BACKEND_CAIXAS_CONTAGEM §1, V223/V224): o interruptor por SKU, a leitura, abrir à mão, a última
 * composição e os alertas. A entrada com composição vai por {@code POST /estoque/movements}, pelo recebimento e pela
 * NF-e; o consumo acontece em toda SAIDA.
 */
@RestController
@RequestMapping("/estoque")
@Tag(name = "Estoque › Caixas", description = "Caixas fechadas e abertas de um SKU, subdivisão do saldo")
@Validated
public class CaixaController {

    private final CaixaUseCase useCase;

    public CaixaController(CaixaUseCase useCase) {
        this.useCase = useCase;
    }

    public record BoxControlRequest(@NotNull Boolean enabled) {
    }

    @Operation(summary = "Liga ou desliga \"Controlar por caixas\" no SKU (base sem variações ou variação)",
            description = "Ligar não cria caixa: o saldo inteiro vira soltas. Desligar com caixas fechadas/abertas "
                    + "esvazia todas (`VAZIA`, `closeReason = CONTROLE_DESLIGADO`) e as unidades viram soltas; o "
                    + "saldo não muda e o histórico das caixas fica. Auditado (`STOCK_BOX_CONTROL_CHANGED`).")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Gravado"),
            @ApiResponse(responseCode = "404", description = "SKU não encontrado", content = @Content),
            @ApiResponse(responseCode = "422", description = "BOX_CONTROL_NOT_ALLOWED com `reason`: CIGARRO, KIT, "
                    + "SO_ESTRUTURA, SESSAO ou LOTE", content = @Content)
    })
    @PutMapping("/products/{sku}/box-controlled")
    @PreAuthorize("hasAuthority('ESTOQUE_PRODUCT_MANAGE')")
    public ResponseEntity<Void> setBoxControlled(@PathVariable @NotBlank @Size(max = 50) String sku,
            @Valid @RequestBody BoxControlRequest request, Authentication authentication) {
        useCase.setBoxControlled(sku, request.enabled(), authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Caixas do SKU",
            description = "`warehouseCode` ausente = todos os depósitos. `status` é lista separada por vírgula "
                    + "(FECHADA, ABERTA, VAZIA, PERDIDA); ausente = todos. Ordem: recebimento mais antigo primeiro.")
    @GetMapping("/products/{sku}/boxes")
    @PreAuthorize("hasAuthority('ESTOQUE_PRODUCT_READ')")
    public ResponseEntity<List<StockBoxResponses.Box>> listar(@PathVariable @NotBlank @Size(max = 50) String sku,
            @RequestParam(required = false) @Size(max = 20) String warehouseCode,
            @RequestParam(required = false) List<StockBoxStatus> status) {
        Set<StockBoxStatus> statuses = status == null || status.isEmpty() ? Set.of() : EnumSet.copyOf(status);
        return ResponseEntity.ok(useCase.listar(sku, warehouseCode, statuses).stream()
                .map(StockBoxResponses.Box::from).toList());
    }

    @Operation(summary = "Abre a caixa fechada à mão",
            description = "Motivo `MANUAL` e o operador. O saldo não muda. Auditado (`STOCK_BOX_OPENED`). "
                    + "Permissão de leitura: o operador do PDV pode abrir.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Aberta"),
            @ApiResponse(responseCode = "404", description = "STOCK_BOX_NOT_FOUND (outro SKU, outro depósito ou "
                    + "inexistente) ou WAREHOUSE_NOT_FOUND", content = @Content),
            @ApiResponse(responseCode = "409", description = "BOX_NOT_CLOSED", content = @Content)
    })
    @PostMapping("/products/{sku}/boxes/{id}/open")
    @PreAuthorize("hasAuthority('ESTOQUE_PRODUCT_READ')")
    public ResponseEntity<StockBoxResponses.Box> abrir(@PathVariable @NotBlank @Size(max = 50) String sku,
            @PathVariable Long id, @RequestParam @NotBlank @Size(max = 20) String warehouseCode,
            Authentication authentication) {
        return ResponseEntity.ok(StockBoxResponses.Box.from(
                useCase.abrir(sku, id, warehouseCode, authentication.getName())));
    }

    @Operation(summary = "Abre a caixa fechada mais antiga (recebimento) do SKU no depósito")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Aberta"),
            @ApiResponse(responseCode = "409", description = "NO_CLOSED_BOX", content = @Content)
    })
    @PostMapping("/products/{sku}/boxes/open-oldest")
    @PreAuthorize("hasAuthority('ESTOQUE_PRODUCT_READ')")
    public ResponseEntity<StockBoxResponses.Box> abrirMaisAntiga(@PathVariable @NotBlank @Size(max = 50) String sku,
            @RequestParam @NotBlank @Size(max = 20) String warehouseCode, Authentication authentication) {
        return ResponseEntity.ok(StockBoxResponses.Box.from(
                useCase.abrirMaisAntiga(sku, warehouseCode, authentication.getName())));
    }

    @Operation(summary = "Composição da última entrada com caixas do SKU (sugestão para a próxima)",
            description = "204 quando o SKU nunca entrou com caixas.")
    @GetMapping("/products/{sku}/boxes/last-composition")
    @PreAuthorize("hasAuthority('ESTOQUE_PRODUCT_READ')")
    public ResponseEntity<StockBoxResponses.Composition> ultimaComposicao(
            @PathVariable @NotBlank @Size(max = 50) String sku) {
        return useCase.ultimaComposicao(sku)
                .map(c -> ResponseEntity.ok(StockBoxResponses.Composition.from(c)))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @Operation(summary = "Alertas de caixas",
            description = "`CAIXA_ABERTA_PARADA`: caixa aberta sem venda do SKU há mais de `boxIdleDays` dias "
                    + "(`/estoque/config`, padrão 7), contando da abertura quando ela é mais recente que a venda. "
                    + "`CAIXAS_ABERTAS_MULTIPLAS`: mais de uma caixa aberta do mesmo SKU no mesmo depósito. "
                    + "`warehouseCode` ausente = todos os depósitos.")
    @GetMapping("/boxes/alerts")
    @PreAuthorize("hasAuthority('ESTOQUE_PRODUCT_MANAGE')")
    public ResponseEntity<List<StockBoxResponses.Alert>> alertas(
            @RequestParam(required = false) @Size(max = 20) String warehouseCode) {
        return ResponseEntity.ok(useCase.alertas(warehouseCode).stream().map(StockBoxResponses.Alert::from).toList());
    }
}
