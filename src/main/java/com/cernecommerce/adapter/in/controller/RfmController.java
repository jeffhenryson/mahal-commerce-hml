package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.core.domain.exception.crm.InvalidCustomerFilterException;
import com.cernecommerce.core.domain.model.crm.MatrizRfm;
import com.cernecommerce.core.ports.in.MetricasClienteUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Leituras do RFM (PROMPT_BACKEND_CRM_OPORTUNIDADES, A3). */
@RestController
@RequestMapping("/crm")
@io.swagger.v3.oas.annotations.tags.Tag(name = "CRM", description = "Cadastro e consulta de clientes")
@SecurityRequirement(name = "bearerAuth")
public class RfmController {

    private static final int MESES_MAX = 36;

    private final MetricasClienteUseCase metricas;

    public RfmController(MetricasClienteUseCase metricas) {
        this.metricas = metricas;
    }

    @Operation(summary = "Segmento RFM do cliente mês a mês",
            description = "Do mês mais antigo ao atual: o segmento do fim do mês e, no mês corrente, o de agora. O "
                    + "histórico começa no mês em que o RFM foi ligado; mês sem registro não vem. `meses` de 1 a 36.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "400", description = "INVALID_FILTER — `meses` fora da faixa",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado ou excluído", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/customers/{id}/rfm/historico")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_READ')")
    public ResponseEntity<List<MatrizRfm.MesRfm>> historico(@PathVariable Long id,
            @RequestParam(defaultValue = "12") int meses) {
        if (meses < 1 || meses > MESES_MAX) {
            throw new InvalidCustomerFilterException("meses", "use um inteiro de 1 a " + MESES_MAX);
        }
        return ResponseEntity.ok(metricas.historico(id, meses));
    }

    @Operation(summary = "Matriz RFM da base",
            description = "Sempre 25 células (R e F de 5 a 1), com zeros; `gasto` é o dos últimos 12 meses. NOVOS e "
                    + "PERDIDOS ficam fora das células e aparecem só em `segmentos`, cuja soma é o total da base.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/rfm/matriz")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_READ')")
    public ResponseEntity<MatrizRfm> matriz() {
        return ResponseEntity.ok(metricas.matriz());
    }
}
