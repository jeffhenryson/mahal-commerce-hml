package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.in.dtos.response.ProdutoTesteResponses;
import com.cernecommerce.core.domain.model.estoque.teste.AcaoReprovado;
import com.cernecommerce.core.domain.model.estoque.teste.EstoqueConfig;
import com.cernecommerce.core.domain.model.estoque.teste.TesteOrdem;
import com.cernecommerce.core.domain.model.estoque.teste.TesteStatus;
import com.cernecommerce.core.domain.model.estoque.teste.TesteVeredito;
import com.cernecommerce.core.domain.model.estoque.teste.TesteVisoes;
import com.cernecommerce.core.ports.in.ProdutoTesteUseCase;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Produtos em teste (PROMPT_BACKEND_PRODUTOS_EM_TESTE, V222): a aba Em teste, a página do teste, a decisão e a aba
 * Estoque › Configurações. Leitura e escrita com {@code ESTOQUE_PRODUCT_MANAGE}, o mesmo gate de quem marca o
 * produto. Marcar/desmarcar continua em {@code PUT /estoque/products/{sku}/produto-teste}.
 */
@RestController
@RequestMapping("/estoque")
@Tag(name = "Estoque › Produtos em teste", description = "Tempo até vender o lote, veredito e recompra")
@Validated
public class ProdutoTesteController {

    private static final String GATE = "hasAuthority('ESTOQUE_PRODUCT_MANAGE')";

    private final ProdutoTesteUseCase useCase;

    public ProdutoTesteController(ProdutoTesteUseCase useCase) {
        this.useCase = useCase;
    }

    @Operation(summary = "Testes de um status, com os contadores das três abas",
            description = "Sem paginação: são poucos. `status` padrão EM_TESTE; ENCERRADO traz os últimos 100 "
                    + "decididos. Sem `sort`, abertos vêm pelo prazo e encerrados pela decisão mais recente. Ler "
                    + "também passa para PARA_DECIDIR o teste vencido ou esgotado que o job ainda não pegou.")
    @GetMapping("/testes")
    @PreAuthorize(GATE)
    public ResponseEntity<ProdutoTesteResponses.Lista> listar(
            @RequestParam(required = false) TesteStatus status,
            @RequestParam(required = false) TesteOrdem sort) {
        return ResponseEntity.ok(ProdutoTesteResponses.Lista.from(useCase.listar(status, sort)));
    }

    @Operation(summary = "O teste do produto: o aberto (com variantes, série e sugestões) e o histórico",
            description = "Aceita o SKU do pai ou de uma variação. Produto que nunca foi testado: "
                    + "`{ atual: null, historico: [] }`.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "404", description = "SKU não encontrado", content = @Content)
    })
    @GetMapping("/products/{sku}/teste")
    @PreAuthorize(GATE)
    public ResponseEntity<ProdutoTesteResponses.DoProduto> doProduto(
            @PathVariable @NotBlank @Size(min = 3, max = 50) String sku) {
        return ResponseEntity.ok(ProdutoTesteResponses.DoProduto.from(useCase.doProduto(sku)));
    }

    public record DecisaoRequest(
            @NotNull TesteVeredito veredito,
            @Size(max = 2000) String observacao,
            BigDecimal estoqueMinimo,
            BigDecimal recompraQtd,
            Integer estenderDias,
            AcaoReprovado acaoReprovado) {
    }

    @Operation(summary = "Decide o teste: Aprovar, Observar ou Reprovar",
            description = "Uma transação, auditada (`PRODUTO_TESTE_DECIDIDO`). **APROVADO**: desmarca o teste, grava "
                    + "o ponto de reposição com `estoqueMinimo` (obrigatório no produto simples) no depósito padrão "
                    + "e, com `recompraQtd > 0`, põe na Lista de reposição (substitui a linha do SKU) com a nota "
                    + "\"Recompra após teste\". Com variações, mínimo e recompra ficam para a ficha. **OBSERVAR**: "
                    + "`estenderDias` 15 ou 30, mantém o lote original e volta para EM_TESTE. **REPROVADO**: "
                    + "`acaoReprovado` LIQUIDAR (só registra), MANTER ou DESATIVAR_AO_ZERAR (inativa quando o saldo "
                    + "zerar); desmarca o teste. Resposta: o mesmo corpo de GET …/teste.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Decidido"),
            @ApiResponse(responseCode = "400", description = "Campo obrigatório ausente", content = @Content),
            @ApiResponse(responseCode = "404", description = "Sem teste aberto", content = @Content),
            @ApiResponse(responseCode = "409", description = "Teste já decidido", content = @Content)
    })
    @PostMapping("/products/{sku}/teste/decisao")
    @PreAuthorize(GATE)
    public ResponseEntity<ProdutoTesteResponses.DoProduto> decidir(
            @PathVariable @NotBlank @Size(min = 3, max = 50) String sku,
            @Valid @RequestBody DecisaoRequest request, Authentication authentication) {
        TesteVisoes.Decisao decisao = new TesteVisoes.Decisao(request.veredito(), request.observacao(),
                request.estoqueMinimo(), request.recompraQtd(), request.estenderDias(), request.acaoReprovado());
        return ResponseEntity.ok(ProdutoTesteResponses.DoProduto.from(
                useCase.decidir(sku, decisao, authentication.getName())));
    }

    public record ReprogramarRequest(Instant inicioEm, Integer prazoDias) {
    }

    @Operation(summary = "Troca o início e/ou o prazo do teste aberto",
            description = "Recalcula o lote e o status (prazo novo já vencido vai para PARA_DECIDIR). Auditado "
                    + "(`PRODUTO_TESTE_ALTERADO`, valor antigo e novo).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "400", description = "prazoDias < 1, inicioEm no futuro ou corpo vazio",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "Sem teste aberto", content = @Content),
            @ApiResponse(responseCode = "409", description = "Teste já decidido", content = @Content)
    })
    @PatchMapping("/products/{sku}/teste")
    @PreAuthorize(GATE)
    public ResponseEntity<ProdutoTesteResponses.Detalhe> reprogramar(
            @PathVariable @NotBlank @Size(min = 3, max = 50) String sku,
            @RequestBody ReprogramarRequest request, Authentication authentication) {
        return ResponseEntity.ok(ProdutoTesteResponses.Detalhe.from(useCase.reprogramar(sku, request.inicioEm(),
                request.prazoDias(), authentication.getName())));
    }

    @Operation(summary = "Configuração do estoque (prazo e limites dos testes, semanas de reposição e recompra)")
    @GetMapping("/config")
    @PreAuthorize(GATE)
    public ResponseEntity<ProdutoTesteResponses.Config> config() {
        return ResponseEntity.ok(ProdutoTesteResponses.Config.from(useCase.config()));
    }

    public record ConfigRequest(@NotNull Integer testePrazoDias, @NotNull Integer testeAprovarPercent,
            @NotNull Integer testeReprovarPercent, @NotNull Integer reposicaoSemanas,
            @NotNull Integer recompraSemanas,
            /** V224 — opcional: ausente mantém o valor atual. */
            Integer boxIdleDays,
            /** V225 — opcional: ausente mantém o valor atual. */
            Boolean countAutoRecount) {
    }

    @Operation(summary = "Salva a configuração do estoque",
            description = "Validação: reprovar < aprovar, percentuais entre 0 e 100, prazo ≥ 1, semanas ≥ 1. "
                    + "`boxIdleDays` (V224, caixas) é opcional: ausente mantém o atual; presente, ≥ 1. "
                    + "`countAutoRecount` (V225, contagem cega) é opcional: ausente mantém o atual. "
                    + "Auditado (`ESTOQUE_CONFIG_UPDATED`).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "400", description = "Valor fora da regra", content = @Content)
    })
    @PutMapping("/config")
    @PreAuthorize(GATE)
    public ResponseEntity<ProdutoTesteResponses.Config> salvarConfig(@Valid @RequestBody ConfigRequest request,
            Authentication authentication) {
        EstoqueConfig atual = useCase.config();
        int boxIdleDays = request.boxIdleDays() != null ? request.boxIdleDays() : atual.caixaParadaDias();
        boolean recontagem = request.countAutoRecount() != null ? request.countAutoRecount()
                : atual.recontagemAutomatica();
        EstoqueConfig config = new EstoqueConfig(request.testePrazoDias(), request.testeAprovarPercent(),
                request.testeReprovarPercent(), request.reposicaoSemanas(), request.recompraSemanas(), boxIdleDays,
                recontagem);
        return ResponseEntity.ok(ProdutoTesteResponses.Config.from(
                useCase.salvarConfig(config, authentication.getName())));
    }
}
