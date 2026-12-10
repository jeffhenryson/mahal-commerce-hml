package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.in.converter.ContagemCsvConverter;
import com.cernecommerce.adapter.in.converter.ContagemPdfConverter;
import com.cernecommerce.adapter.in.converter.StockCountDTOConverter;
import com.cernecommerce.adapter.in.dtos.request.ApproveRequest;
import com.cernecommerce.adapter.in.dtos.request.CountItemRequest;
import com.cernecommerce.adapter.in.dtos.response.ContagemCegaResponses;
import com.cernecommerce.adapter.in.dtos.response.StockCountResponseDTO;
import com.cernecommerce.core.domain.model.estoque.contagem.ContagemCega;
import com.cernecommerce.core.ports.in.ContagemCegaUseCase;
import com.cernecommerce.core.ports.in.EstoqueUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * Contagem cega (PROMPT_BACKEND_CAIXAS_CONTAGEM §2.3). Contar (fatia B) aceita {@code ESTOQUE_PRODUCT_READ} (quem
 * conta é o operador) ou {@code ESTOQUE_STOCK_MANAGE} (o gerente que abriu), e nenhuma dessas respostas traz
 * esperado, diferença ou vendas durante. Revisão, movimentos, aprovação, exportação e última por
 * categoria (fatias C e D) são só do gerente ({@code ESTOQUE_STOCK_MANAGE}) e são as únicas com esperado. Abrir, listar, consultar e cancelar ficam em
 * {@link EstoqueController}.
 */
@RestController
@RequestMapping("/estoque/stock-counts")
@Tag(name = "Estoque › Contagem cega", description = "Fila, contagem item a item, pausa e envio")
@Validated
public class ContagemCegaController {

    private static final String QUEM_CONTA = "hasAnyAuthority('ESTOQUE_PRODUCT_READ', 'ESTOQUE_STOCK_MANAGE')";
    private static final String GERENTE = "hasAuthority('ESTOQUE_STOCK_MANAGE')";

    private final ContagemCegaUseCase useCase;
    private final EstoqueUseCase estoque;
    private final StockCountDTOConverter converter;
    private final ContagemCsvConverter csv;
    private final ContagemPdfConverter pdf;

    public ContagemCegaController(ContagemCegaUseCase useCase, EstoqueUseCase estoque,
            StockCountDTOConverter converter, ContagemCsvConverter csv, ContagemPdfConverter pdf) {
        this.useCase = useCase;
        this.estoque = estoque;
        this.converter = converter;
        this.csv = csv;
        this.pdf = pdf;
    }

    public record AssignmentsRequest(@NotNull @Size(min = 1, max = 200) List<Long> categories) {
    }

    @Operation(summary = "Assume categorias numa contagem dividida",
            description = "Soma às que a pessoa já tinha. 409 `CATEGORY_TAKEN` (com `categories`) se alguma for de "
                    + "outra pessoa. O `/next` passa a trazer primeiro os itens destas categorias.")
    @PostMapping("/{id}/assignments")
    @PreAuthorize(QUEM_CONTA)
    public ResponseEntity<StockCountResponseDTO> atribuir(@PathVariable Long id,
            @Valid @RequestBody AssignmentsRequest request, Authentication authentication) {
        return ResponseEntity.ok(cabecalho(useCase.atribuir(id, request.categories(), authentication.getName())));
    }

    @Operation(summary = "Progresso da contagem", description = "`byCategory` traz `categoryId` (a tela de escolha "
            + "da contagem dividida usa esta lista); sem categoria vem por último, com `categoryId` nulo.")
    @GetMapping("/{id}/progress")
    @PreAuthorize(QUEM_CONTA)
    public ResponseEntity<ContagemCegaResponses.Progress> progresso(@PathVariable Long id) {
        return ResponseEntity.ok(ContagemCegaResponses.Progress.from(useCase.progresso(id)));
    }

    @Operation(summary = "Próximo item da fila de quem pede",
            description = "Ordem: categorias da pessoa, sem dono, dos outros; dentro, categoria → marca → nome; "
                    + "pulados no fim. `after` (\"Voltar\"/\"Pular\") devolve o pendente seguinte a ele. 204 quando "
                    + "não falta nenhum.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Item"),
            @ApiResponse(responseCode = "204", description = "Acabou", content = @Content)
    })
    @GetMapping("/{id}/next")
    @PreAuthorize(QUEM_CONTA)
    public ResponseEntity<ContagemCegaResponses.BlindItem> proximo(@PathVariable Long id,
            @RequestParam(required = false) @Size(max = 50) String after, Authentication authentication) {
        return useCase.proximo(id, after, authentication.getName())
                .map(i -> ResponseEntity.ok(ContagemCegaResponses.BlindItem.from(i)))
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @Operation(summary = "Item pelo código de barras (bip)",
            description = "Código do produto ou da variação. 404 `NOT_IN_SCOPE` quando não é item desta contagem.")
    @GetMapping("/{id}/items/by-barcode/{code}")
    @PreAuthorize(QUEM_CONTA)
    public ResponseEntity<ContagemCegaResponses.BlindItem> porCodigo(@PathVariable Long id,
            @PathVariable @NotBlank @Size(max = 50) String code, Authentication authentication) {
        return ResponseEntity.ok(ContagemCegaResponses.BlindItem.from(
                useCase.porCodigo(id, code, authentication.getName())));
    }

    @Operation(summary = "Item pelo SKU (\"Voltar\")", description = "`counted` é só o que já foi digitado.")
    @GetMapping("/{id}/items/{sku}")
    @PreAuthorize(QUEM_CONTA)
    public ResponseEntity<ContagemCegaResponses.BlindItem> item(@PathVariable Long id,
            @PathVariable @NotBlank @Size(max = 50) String sku, Authentication authentication) {
        return ResponseEntity.ok(ContagemCegaResponses.BlindItem.from(useCase.item(id, sku, authentication.getName())));
    }

    @Operation(summary = "Registra a contagem do item",
            description = "`units` (UNIDADES), `closedBoxes` + `loose` (CAIXAS) ou `notFound: true`. Diferente do "
                    + "esperado de agora, na primeira vez e com `countAutoRecount` ligado: `RECOUNT_REQUESTED` (sem "
                    + "dizer acima ou abaixo) e o item volta a ficar pendente; na segunda, vale o que vier. "
                    + "Caixas comparam fechadas e soltas. 400 `INVALID_COUNT_ITEM`, 404 `NOT_IN_SCOPE`, 409 se a "
                    + "contagem não está aberta.")
    @PutMapping("/{id}/items/{sku}")
    @PreAuthorize(QUEM_CONTA)
    public ResponseEntity<ContagemCegaResponses.ItemResult> contar(@PathVariable Long id,
            @PathVariable @NotBlank @Size(max = 50) String sku, @Valid @RequestBody CountItemRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(new ContagemCegaResponses.ItemResult(
                useCase.contar(id, sku, request.toDomain(), authentication.getName())));
    }

    @Operation(summary = "Pula o item", description = "Vai para o fim da fila. Item já contado não muda.")
    @PostMapping("/{id}/items/{sku}/skip")
    @PreAuthorize(QUEM_CONTA)
    public ResponseEntity<Void> pular(@PathVariable Long id, @PathVariable @NotBlank @Size(max = 50) String sku,
            Authentication authentication) {
        useCase.pular(id, sku, authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Pausa a contagem", description = "Marca `pausedAt`; outro aparelho retoma com `/resume`.")
    @PostMapping("/{id}/pause")
    @PreAuthorize(QUEM_CONTA)
    public ResponseEntity<StockCountResponseDTO> pausar(@PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(cabecalho(useCase.pausar(id, authentication.getName())));
    }

    @Operation(summary = "Retoma a contagem")
    @PostMapping("/{id}/resume")
    @PreAuthorize(QUEM_CONTA)
    public ResponseEntity<StockCountResponseDTO> retomar(@PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(cabecalho(useCase.retomar(id, authentication.getName())));
    }

    @Operation(summary = "Envia para revisão", description = "ABERTA → EM_REVISAO. Devolve o resumo cego "
            + "`{counted, skipped, notFound}`; pendentes contam como `skipped`.")
    @PostMapping("/{id}/submit")
    @PreAuthorize(QUEM_CONTA)
    public ResponseEntity<ContagemCegaResponses.SubmitSummary> enviar(@PathVariable Long id,
            Authentication authentication) {
        return ResponseEntity.ok(ContagemCegaResponses.SubmitSummary.from(
                useCase.enviar(id, authentication.getName())));
    }

    @Operation(summary = "Revisão da contagem (gerente)",
            description = "Esperado no momento da contagem, contado, diferença em unidades e em R$ (custo e venda da "
                    + "foto), vendas entre a foto e a contagem, flags (CAIXA_FECHADA_FALTANDO, SOLTAS_ABAIXO, SOBRA) "
                    + "e a decisão de cada item. Item não contado vem com `counted` nulo e o esperado da foto.")
    @GetMapping("/{id}/review")
    @PreAuthorize(GERENTE)
    public ResponseEntity<ContagemCegaResponses.Review> revisao(@PathVariable Long id) {
        return ResponseEntity.ok(ContagemCegaResponses.Review.from(useCase.revisao(id)));
    }

    @Operation(summary = "Movimentos do item na janela da revisão",
            description = "De 7 dias antes da foto até agora, mais recentes primeiro: movimentações (com o número do "
                    + "pedido na venda), aberturas e perdas de caixa. No cigarro, todos os níveis do modelo.")
    @GetMapping("/{id}/items/{sku}/movements")
    @PreAuthorize(GERENTE)
    public ResponseEntity<List<ContagemCegaResponses.Movement>> movimentos(@PathVariable Long id,
            @PathVariable @NotBlank @Size(max = 50) String sku) {
        return ResponseEntity.ok(useCase.movimentos(id, sku).stream().map(ContagemCegaResponses.Movement::from)
                .toList());
    }

    @Operation(summary = "Decide itens e/ou encerra a revisão",
            description = "APROVADO (exige `reason`; OUTRO exige `reasonText`) lança na hora o ajuste contado − "
                    + "esperado no momento, com origem STOCK_COUNT; caixas fechadas a menos viram PERDIDA (as mais "
                    + "recentes) e as a mais viram caixas novas. IGNORADO não mexe no estoque. RECONTAGEM devolve o "
                    + "item à fila (de `recountBy`, se vier) e a contagem volta a ABERTA até ele ser contado. "
                    + "`finish`: sem diferença vira aprovado; com diferença sem decisão vira IGNORADO; fica APROVADA, "
                    + "ou PARCIAL com ignorado ou recontagem pendente. 400 `INVALID_COUNT_DECISION`, 404 "
                    + "`NOT_IN_SCOPE`, 409 `COUNT_ITEM_ALREADY_APPROVED`, 409 `STOCK_COUNT_NOT_OPEN`.")
    @PostMapping("/{id}/approve")
    @PreAuthorize(GERENTE)
    public ResponseEntity<ContagemCegaResponses.Review> aprovar(@PathVariable Long id,
            @Valid @RequestBody ApproveRequest request, Authentication authentication) {
        return ResponseEntity.ok(ContagemCegaResponses.Review.from(useCase.aprovar(id, request.toDomain(),
                request.finalizar(), authentication.getName())));
    }

    @Operation(summary = "Exporta a revisão (gerente)",
            description = "`format=csv`: todos os itens, com `;` e vírgula decimal (abre direto no Excel em "
                    + "português). `format=pdf`: totais, itens com diferença e linhas de assinatura. 400 "
                    + "`BAD_REQUEST` com outro formato.")
    @GetMapping("/{id}/export")
    @PreAuthorize(GERENTE)
    public ResponseEntity<byte[]> exportar(@PathVariable Long id, @RequestParam String format) {
        if (!"csv".equals(format) && !"pdf".equals(format)) {
            throw new IllegalArgumentException("format deve ser csv ou pdf");
        }
        ContagemCegaUseCase.Revisao r = useCase.revisao(id);
        boolean emCsv = "csv".equals(format);
        String nome = "contagem-" + (r.displayNumber() == null ? r.id() : r.displayNumber()) + "." + format;
        return ResponseEntity.ok()
                .contentType(emCsv ? new MediaType("text", "csv", StandardCharsets.UTF_8) : MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(nome, StandardCharsets.UTF_8).build().toString())
                .body(emCsv ? csv.toCsv(r) : pdf.toPdf(r));
    }

    @Operation(summary = "Última contagem de cada categoria (gerente)",
            description = "Categorias com produto contável e quando um item delas foi contado e aceito pela última vez "
                    + "numa contagem encerrada. As nunca contadas vêm primeiro, com `lastApprovedAt` e `days` nulos. "
                    + "`warehouseCode` ausente = todos os depósitos. 404 `WAREHOUSE_NOT_FOUND`.")
    @GetMapping("/last-by-category")
    @PreAuthorize(GERENTE)
    public List<ContagemCegaResponses.LastByCategory> ultimaPorCategoria(
            @RequestParam(required = false) String warehouseCode) {
        return useCase.ultimaPorCategoria(warehouseCode).stream().map(ContagemCegaResponses.LastByCategory::from)
                .toList();
    }

    private StockCountResponseDTO cabecalho(ContagemCega c) {
        return converter.doCabecalho(c, estoque.getWarehouse(c.warehouseId()).code());
    }
}
