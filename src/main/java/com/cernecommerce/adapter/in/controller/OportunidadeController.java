package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.core.domain.event.AuditEvent;
import com.cernecommerce.core.domain.event.AuditEvent.EventType;
import com.cernecommerce.core.domain.model.crm.ConfigOportunidades;
import com.cernecommerce.core.domain.model.crm.PainelOportunidades;
import com.cernecommerce.core.ports.in.OportunidadeConfigUseCase;
import com.cernecommerce.core.ports.in.OportunidadeUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Cartões de "quem chamar" (PROMPT_BACKEND_CRM_OPORTUNIDADES, B2). A lista de cada um é GET /crm/customers. */
@RestController
@RequestMapping("/crm/oportunidades")
@io.swagger.v3.oas.annotations.tags.Tag(name = "CRM", description = "Cadastro e consulta de clientes")
@SecurityRequirement(name = "bearerAuth")
public class OportunidadeController {

    private final OportunidadeUseCase oportunidades;
    private final OportunidadeConfigUseCase config;
    private final ApplicationEventPublisher publisher;

    public OportunidadeController(OportunidadeUseCase oportunidades, OportunidadeConfigUseCase config,
            ApplicationEventPublisher publisher) {
        this.oportunidades = oportunidades;
        this.config = config;
        this.publisher = publisher;
    }

    @Operation(summary = "Limites, textos e presente das oportunidades",
            description = "`modelos` traz só os textos que a loja já salvou.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/config")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_READ')")
    public ResponseEntity<ConfigOportunidades> lerConfig() {
        return ResponseEntity.ok(config.ler());
    }

    @Operation(summary = "Altera os limites, os textos e o presente das oportunidades",
            description = "`limites` e `presente` vão inteiros. Modelo ausente continua como estava. Variáveis do texto: "
                    + "{nome}, {favorito}, {saldo_cashback} e {dias}. O template da Meta precisa ter uma variável no "
                    + "corpo, que recebe o texto pronto.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Salvo"),
            @ApiResponse(responseCode = "400", description = "`VALIDATION_ERROR`, com o campo na mensagem; "
                    + "`INVALID_FILTER` em oportunidade desconhecida; `UNREADABLE_BODY` com número inteiro ausente", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PutMapping("/config")
    @PreAuthorize("hasAuthority('CRM_OPORTUNIDADES_MANAGE')")
    public ResponseEntity<ConfigOportunidades> salvarConfig(@RequestBody ConfigOportunidades request,
            Authentication authentication) {
        OportunidadeConfigUseCase.Salva salva = config.salvar(request, authentication.getName());
        oportunidades.esquecer();
        if (!salva.mudancas().isEmpty()) {
            publisher.publishEvent(AuditEvent.of(EventType.CRM_OPORTUNIDADES_CONFIG_CHANGED, authentication.getName(),
                    salva.mudancas()));
        }
        return ResponseEntity.ok(salva.config());
    }

    @Operation(summary = "Cartões de oportunidade e contador do menu",
            description = "`quantidade` é o totalElements de GET /crm/customers?oportunidade=, e `clientes` são os 3 "
                    + "primeiros dela. `valor` nulo em aniversariantes e nunca-compraram. Sem RECEIVABLE_READ o "
                    + "cartão fiado-vencido não vem, e sem CASHBACK_READ, o cashback-parado. Pode estar até 60 "
                    + "segundos atrasado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_READ')")
    public ResponseEntity<PainelOportunidades> painel(Authentication authentication) {
        return ResponseEntity.ok(oportunidades.painel(AuthUtils.hasAuthority(authentication, "RECEIVABLE_READ"),
                AuthUtils.hasAuthority(authentication, "CASHBACK_READ")));
    }
}
