package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.core.domain.exception.estoque.InvalidCatalogFilterException;
import com.cernecommerce.core.domain.model.estoque.ficha.CategoriaMovimento;
import com.cernecommerce.core.domain.model.estoque.ficha.MovimentosProduto;
import com.cernecommerce.core.domain.model.estoque.ficha.ResumoProduto;
import com.cernecommerce.core.domain.model.estoque.ficha.VendasProduto;
import com.cernecommerce.core.ports.in.FichaProdutoUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Ficha rápida do produto (PROMPT_BACKEND_CRM_FICHAS, fatia D). */
@RestController
@Validated
@RequestMapping("/estoque/products/{sku}")
@Tag(name = "Ficha do produto", description = "Ficha rápida do produto, da variação ou da sessão")
public class FichaProdutoController {

    static final String VER_CUSTO = "ESTOQUE_COST_READ";
    static final String VER_CLIENTE = "CRM_CUSTOMER_READ";

    private final FichaProdutoUseCase ficha;

    public FichaProdutoController(FichaProdutoUseCase ficha) {
        this.ficha = ficha;
    }

    @Operation(summary = "Resumo da ficha do produto (fatia D1)",
            description = "`sku` do produto (soma as variações), de uma variação (só ela) ou de sessão (`SESS-*`, "
                    + "`ADIC-*`: `tipo` SESSAO, sem estoque nem custo). `warehouseCode` vale para estoque, caixas e "
                    + "ponto de reposição; sem ele, o armazém padrão da loja. `giro` usa os últimos 30 dias, já sem "
                    + "os itens reembolsados. `sugestaoCompra` é a conta da lista de reposição (mínimo − saldo), SKU "
                    + "a SKU. Sem ESTOQUE_COST_READ, `custo` e `margemPercent` vêm nulos.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "400", description = "`INVALID_FILTER`: armazém inexistente",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "SKU não encontrado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/resumo")
    @PreAuthorize("hasAuthority('ESTOQUE_PRODUCT_READ')")
    public ResponseEntity<ResumoProduto> resumo(@PathVariable String sku,
            @RequestParam(required = false) String warehouseCode, Authentication authentication) {
        ResumoProduto resumo = ficha.resumo(sku, warehouseCode);
        return ResponseEntity.ok(AuthUtils.hasAuthority(authentication, VER_CUSTO) ? resumo : resumo.semCusto());
    }

    @Operation(summary = "Vendas do produto na janela (fatia D2)",
            description = "`de` e `ate` (`yyyy-MM-dd`, inclusivos) pelo dia comercial da loja; padrão, os últimos 30 "
                    + "dias; até 366 dias. `anterior` é a janela de mesmo tamanho logo antes. Tudo sem os itens "
                    + "reembolsados. `serie`: por dia até 31 dias, por semana (segunda) até 13 semanas, por mês acima "
                    + "disso. `lucro` usa o custo congelado em cada venda; o que não tinha custo fica em "
                    + "`receitaSemCusto`. `clienteId` só preenche `cliente`, com a história inteira. Sem "
                    + "ESTOQUE_COST_READ, `lucro`, `margemPercent` e `receitaSemCusto` nulos; sem CRM_CUSTOMER_READ, "
                    + "`topClientes` vazio e `cliente` nulo.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "400", description = "`INVALID_FILTER`: data inválida, `ate` antes de `de` ou "
                    + "janela maior que 366 dias", content = @Content),
            @ApiResponse(responseCode = "404", description = "SKU não encontrado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/vendas")
    @PreAuthorize("hasAuthority('ESTOQUE_PRODUCT_READ')")
    public ResponseEntity<VendasProduto> vendas(@PathVariable String sku,
            @RequestParam(required = false) String de, @RequestParam(required = false) String ate,
            @RequestParam(required = false) Long clienteId, Authentication authentication) {
        boolean verCliente = AuthUtils.hasAuthority(authentication, VER_CLIENTE);
        VendasProduto vendas = ficha.vendas(sku, data("de", de), data("ate", ate), verCliente ? clienteId : null);
        if (!verCliente) {
            vendas = vendas.semClientes();
        }
        return ResponseEntity.ok(AuthUtils.hasAuthority(authentication, VER_CUSTO) ? vendas : vendas.semCusto());
    }

    @Operation(summary = "Movimentações do produto (fatia D3)",
            description = "Da mais nova para a mais antiga, com os campos de `GET /estoque/movements` mais a "
                    + "categoria, o pedido, o cliente e as caixas de onde saiu. `de`/`ate` (`yyyy-MM-dd`, inclusivos) "
                    + "pelo dia comercial; sem eles, a história toda. `tipo` é a categoria e pode repetir. "
                    + "`destacarPedidoId` devolve a página com o primeiro movimento do pedido, ignorando `page`, e "
                    + "`destaque` com as posições; se ele não aparece com estes filtros, vem a página pedida e "
                    + "`destaque` nulo. Sem `warehouseCode`, todos os armazéns. Na sessão, as linhas são as vendas "
                    + "(`id` `venda-…`, saldos nulos). Sem ESTOQUE_COST_READ, `unitCost` nulo; sem "
                    + "CRM_CUSTOMER_READ, `customerName` nulo.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "400", description = "`INVALID_FILTER`: data, `tipo` ou armazém inválido; "
                    + "`VALIDATION_ERROR`: paginação", content = @Content),
            @ApiResponse(responseCode = "404", description = "SKU não encontrado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/movimentos")
    @PreAuthorize("hasAuthority('ESTOQUE_PRODUCT_READ')")
    public ResponseEntity<MovimentosProduto> movimentos(@PathVariable String sku,
            @RequestParam(required = false) String de, @RequestParam(required = false) String ate,
            @io.swagger.v3.oas.annotations.Parameter(description = "ENTRADA, VENDA, AJUSTE, DEVOLUCAO, "
                    + "ABERTURA_CAIXA, CONTAGEM, TRANSFERENCIA, OUTRO; repetível")
            @RequestParam(required = false) List<String> tipo, @RequestParam(required = false) Long clienteId,
            @RequestParam(required = false) Long destacarPedidoId,
            @RequestParam(required = false) String warehouseCode,
            @RequestParam(defaultValue = "0") @Min(0) @Max(1_000_000) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size, Authentication authentication) {
        MovimentosProduto movimentos = ficha.movimentos(sku, new FichaProdutoUseCase.ConsultaMovimentos(
                data("de", de), data("ate", ate), categorias(tipo), clienteId, destacarPedidoId, warehouseCode, page,
                size));
        return ResponseEntity.ok(movimentos.visivel(AuthUtils.hasAuthority(authentication, VER_CUSTO),
                AuthUtils.hasAuthority(authentication, VER_CLIENTE)));
    }

    private static Set<CategoriaMovimento> categorias(List<String> valores) {
        Set<CategoriaMovimento> out = EnumSet.noneOf(CategoriaMovimento.class);
        for (String v : valores == null ? List.<String>of() : valores) {
            if (v == null || v.isBlank()) {
                continue;
            }
            try {
                out.add(CategoriaMovimento.valueOf(v.trim().toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                throw new InvalidCatalogFilterException("tipo", "use um de "
                        + Arrays.toString(CategoriaMovimento.values()));
            }
        }
        return out;
    }

    private static LocalDate data(String param, String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(valor.trim());
        } catch (DateTimeParseException e) {
            throw new InvalidCatalogFilterException(param, "use yyyy-MM-dd");
        }
    }
}
