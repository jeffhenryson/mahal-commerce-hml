package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.in.dtos.response.AtencaoItemResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.AtividadeItemResponseDTO;
import com.cernecommerce.core.ports.in.DashboardUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Dashboard geral do admin: atividade recente em frases e o que precisa de atenção. */
@RestController
@RequestMapping("/dashboard")
@Tag(name = "Dashboard", description = "Atividade recente e pendências do dashboard geral")
@SecurityRequirement(name = "bearerAuth")
public class DashboardController {

    private final DashboardUseCase useCase;

    public DashboardController(DashboardUseCase useCase) {
        this.useCase = useCase;
    }

    @Operation(summary = "Atividade recente, em frases",
            description = "Últimas 48h: vendas, cashback, marcados, estoque baixo, cancelamentos e reembolsos, já "
                    + "traduzidos (\"Venda de R$ 52,57 no balcão\"). Vendas seguidas do mesmo canal e alertas de estoque "
                    + "seguidos (5 min) viram um item só (`agrupados` > 1). Eventos de sistema não entram. "
                    + "`limit` de 1 a 50.")
    @ApiResponse(responseCode = "200", description = "OK")
    @GetMapping("/atividade")
    @PreAuthorize("hasAuthority('ORDER_READ')")
    public List<AtividadeItemResponseDTO> atividade(@RequestParam(defaultValue = "8") int limit) {
        return useCase.atividade(limit).stream().map(AtividadeItemResponseDTO::from).toList();
    }

    @Operation(summary = "O que precisa de atenção agora",
            description = "Estoque abaixo do mínimo, marcados vencidos (com total), caixa aberto há mais de 16h e "
                    + "pedidos do app parados há mais de 10 min. Contagem de estoque "
                    + "aguardando aprovação só aparece com `ESTOQUE_STOCK_MANAGE`; cliente \"de olho\" para revisar, só "
                    + "com `CRM_CUSTOMER_ATENCAO_MANAGE`. Cada item traz `link` e `acao`. Lista vazia = tudo em "
                    + "ordem. Mais grave primeiro.")
    @ApiResponse(responseCode = "200", description = "OK")
    @GetMapping("/atencao")
    @PreAuthorize("hasAuthority('ORDER_READ')")
    public List<AtencaoItemResponseDTO> atencao(Authentication authentication) {
        // Quem só vende ou conta não pode ver a diferença da contagem (PROMPT_BACKEND_CAIXAS_CONTAGEM §0).
        boolean gerenteDeEstoque = authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> "ESTOQUE_STOCK_MANAGE".equals(a.getAuthority()));
        return useCase.atencao(gerenteDeEstoque, ClienteAtencaoController.gerencia(authentication)).stream()
                .map(AtencaoItemResponseDTO::from).toList();
    }
}
