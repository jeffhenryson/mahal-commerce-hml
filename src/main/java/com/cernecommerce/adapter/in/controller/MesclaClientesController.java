package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.in.dtos.request.MesclaClientesRequest;
import com.cernecommerce.adapter.in.dtos.response.MesclaPreviaResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.MesclaResultadoResponseDTO;
import com.cernecommerce.core.domain.event.AuditEvent;
import com.cernecommerce.core.domain.event.AuditEvent.EventType;
import com.cernecommerce.core.ports.in.MesclaClientesUseCase;
import com.cernecommerce.core.ports.in.MesclaClientesUseCase.Resultado;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Mescla de clientes duplicados (PROMPT_BACKEND_CRM_FICHAS, fatia F). {@code {id}} é sempre quem fica. */
@RestController
@RequestMapping("/crm/customers/{id}")
@Tag(name = "CRM — Mesclar clientes", description = "Junta dois cadastros da mesma pessoa. Não tem volta")
@SecurityRequirement(name = "bearerAuth")
public class MesclaClientesController {

    private final MesclaClientesUseCase mescla;
    private final ApplicationEventPublisher publisher;

    public MesclaClientesController(MesclaClientesUseCase mescla, ApplicationEventPublisher publisher) {
        this.mescla = mescla;
        this.publisher = publisher;
    }

    @Operation(summary = "Mostra o que a mescla faria, sem mudar nada",
            description = "Os bloqueios vêm em `bloqueios`, com status 200.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "403", description = "Sem CRM_CUSTOMER_MERGE", content = @Content)
    @ApiResponse(responseCode = "404", description = "CUSTOMER_NOT_FOUND", content = @Content)
    @GetMapping("/merge-preview")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_MERGE')")
    public MesclaPreviaResponseDTO previa(@PathVariable("id") Long destinoId, @RequestParam Long origemId,
            Authentication authentication) {
        return MesclaPreviaResponseDTO.de(mescla.previa(destinoId, origemId),
                verFiado(authentication), verCashback(authentication), verAtencao(authentication));
    }

    @Operation(summary = "Mescla a origem neste cliente",
            description = "Pedidos, comandas, fiado, cashback, tags, notas e todo o resto passam para `{id}`. A origem "
                    + "fica anonimizada, e a ficha dela responde 404 com `mergedInto`. Não tem volta.")
    @ApiResponse(responseCode = "200", description = "Mesclado")
    @ApiResponse(responseCode = "400", description = "MERGE_INVALID_FIELD ou VALIDATION_ERROR", content = @Content)
    @ApiResponse(responseCode = "403", description = "Sem CRM_CUSTOMER_MERGE", content = @Content)
    @ApiResponse(responseCode = "404", description = "CUSTOMER_NOT_FOUND", content = @Content)
    @ApiResponse(responseCode = "409", description = "MERGE_SAME_CUSTOMER, MERGE_CPF_CONFLICT, MERGE_APP_ACCOUNT ou "
            + "MERGE_OPEN_COMANDA", content = @Content)
    @PostMapping("/merge")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_MERGE')")
    public MesclaResultadoResponseDTO mesclar(@PathVariable("id") Long destinoId,
            @Valid @RequestBody MesclaClientesRequest request, Authentication authentication) {
        Resultado resultado = mescla.mesclar(destinoId, request.origemId(), request.campos(), request.motivo(),
                authentication.getName());
        // O motivo é texto livre e pode ter dado pessoal: fica só em customer_merge.
        publisher.publishEvent(AuditEvent.of(EventType.CUSTOMER_MERGED, authentication.getName(),
                Map.of("customerId", String.valueOf(destinoId), "origemId", String.valueOf(request.origemId()),
                        "movidos", resultado.movidos())));
        return MesclaResultadoResponseDTO.de(resultado, tabela -> podeVer(tabela, authentication));
    }

    private static boolean podeVer(String tabela, Authentication authentication) {
        return switch (tabela) {
            case "customer_receivable", "receivable_payment", "receivable_payment_batch", "customer_credit_limit" ->
                    verFiado(authentication);
            case "cashback_entry" -> verCashback(authentication);
            case "cliente_atencao", "cliente_ocorrencia" -> verAtencao(authentication);
            default -> true;
        };
    }

    private static boolean verFiado(Authentication authentication) {
        return AuthUtils.hasAuthority(authentication, "RECEIVABLE_READ");
    }

    private static boolean verCashback(Authentication authentication) {
        return AuthUtils.hasAuthority(authentication, "CASHBACK_READ");
    }

    private static boolean verAtencao(Authentication authentication) {
        return AuthUtils.hasAuthority(authentication, ClienteAtencaoController.READ_AUTHORITY)
                || AuthUtils.hasAuthority(authentication, ClienteAtencaoController.MANAGE_AUTHORITY);
    }
}
