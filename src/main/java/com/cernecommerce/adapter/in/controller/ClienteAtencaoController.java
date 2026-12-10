package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.in.dtos.request.MarcarAtencaoRequest;
import com.cernecommerce.adapter.in.dtos.request.OcorrenciaAtencaoRequest;
import com.cernecommerce.adapter.in.dtos.request.RemoverAtencaoRequest;
import com.cernecommerce.adapter.in.dtos.response.AtencaoDetalheResponseDTO;
import com.cernecommerce.core.domain.event.AuditEvent;
import com.cernecommerce.core.domain.event.AuditEvent.EventType;
import com.cernecommerce.core.ports.in.ClienteAtencaoUseCase;
import com.cernecommerce.core.ports.in.ClienteAtencaoUseCase.Alteracao;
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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.Map;

/** V231 — clientes "de olho": marcação interna de atenção. A descrição só sai para quem gerencia. */
@RestController
@RequestMapping("/crm/customers/{id}/atencao")
@Tag(name = "CRM — Clientes de olho", description = "Marcação interna de clientes que exigem atenção")
@SecurityRequirement(name = "bearerAuth")
public class ClienteAtencaoController {

    static final String READ_AUTHORITY = "CRM_CUSTOMER_ATENCAO_READ";
    static final String MANAGE_AUTHORITY = "CRM_CUSTOMER_ATENCAO_MANAGE";

    private final ClienteAtencaoUseCase atencao;
    private final ApplicationEventPublisher publisher;

    public ClienteAtencaoController(ClienteAtencaoUseCase atencao, ApplicationEventPublisher publisher) {
        this.atencao = atencao;
        this.publisher = publisher;
    }

    @Operation(summary = "Marcação, ocorrências e remoções de um cliente",
            description = "Só com CRM_CUSTOMER_ATENCAO_READ, `descricao` sai vazia. Datas na hora local da loja.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "403", description = "Sem READ nem MANAGE", content = @Content)
    @ApiResponse(responseCode = "404", description = "CUSTOMER_NOT_FOUND", content = @Content)
    @GetMapping
    @PreAuthorize("hasAnyAuthority('CRM_CUSTOMER_ATENCAO_READ', 'CRM_CUSTOMER_ATENCAO_MANAGE')")
    public AtencaoDetalheResponseDTO detalhe(@PathVariable("id") Long customerId, Authentication authentication) {
        return AtencaoDetalheResponseDTO.from(atencao.detalhe(customerId), gerencia(authentication));
    }

    @Operation(summary = "Marca o cliente ou altera a marcação ativa")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "400", description = "INVALID_ATENCAO — descrição com menos de 20 caracteres, "
            + "orientação acima de 280, ou nível/motivo ausente", content = @Content)
    @ApiResponse(responseCode = "404", description = "CUSTOMER_NOT_FOUND", content = @Content)
    @PutMapping
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_ATENCAO_MANAGE')")
    public AtencaoDetalheResponseDTO marcar(@PathVariable("id") Long customerId,
            @Valid @RequestBody MarcarAtencaoRequest request, Authentication authentication) {
        Alteracao alteracao = atencao.marcar(customerId, new ClienteAtencaoUseCase.Marcacao(request.getNivel(),
                request.getMotivo(), request.getDescricao(), request.getOrientacao(), request.getRevisarEm()),
                authentication.getName());
        return auditada(alteracao.nivelAntes() == null ? EventType.CUSTOMER_ATENCAO_MARKED
                : EventType.CUSTOMER_ATENCAO_UPDATED, customerId, alteracao, authentication);
    }

    @Operation(summary = "Registra uma ocorrência",
            description = "`novoNivel` só sobe o nível. Sem marcação ativa, cria uma com `novoNivel` (ou OBSERVAR), "
                    + "motivo OUTRO e a própria descrição.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "400", description = "INVALID_ATENCAO", content = @Content)
    @ApiResponse(responseCode = "404", description = "Cliente ou pedido não encontrado", content = @Content)
    @PostMapping("/ocorrencias")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_ATENCAO_MANAGE')")
    public AtencaoDetalheResponseDTO registrarOcorrencia(@PathVariable("id") Long customerId,
            @Valid @RequestBody OcorrenciaAtencaoRequest request, Authentication authentication) {
        Alteracao alteracao = atencao.registrarOcorrencia(customerId, new ClienteAtencaoUseCase.NovaOcorrencia(
                request.getOcorridoEm(), request.getDescricao(), request.getProdutos(), request.getValorEstimado(),
                request.getOrderId(), request.getNovoNivel()), authentication.getName());
        return auditada(EventType.CUSTOMER_ATENCAO_OCCURRENCE_ADDED, customerId, alteracao, authentication);
    }

    @Operation(summary = "Remove a marcação", description = "As ocorrências ficam, e a remoção entra no histórico.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "400", description = "INVALID_ATENCAO — motivo com menos de 5 caracteres",
            content = @Content)
    @ApiResponse(responseCode = "404", description = "CUSTOMER_NOT_FOUND", content = @Content)
    @ApiResponse(responseCode = "409", description = "ATENCAO_NOT_ACTIVE — o cliente não está marcado",
            content = @Content)
    @PostMapping("/remover")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_ATENCAO_MANAGE')")
    public AtencaoDetalheResponseDTO remover(@PathVariable("id") Long customerId,
            @Valid @RequestBody RemoverAtencaoRequest request, Authentication authentication) {
        return auditada(EventType.CUSTOMER_ATENCAO_REMOVED, customerId,
                atencao.remover(customerId, request.getMotivo(), authentication.getName()), authentication);
    }

    /** Quem pode filtrar a lista de clientes pelo nível. */
    static boolean podeVer(Authentication authentication) {
        return tem(authentication, READ_AUTHORITY) || gerencia(authentication);
    }

    static boolean gerencia(Authentication authentication) {
        return tem(authentication, MANAGE_AUTHORITY);
    }

    private static boolean tem(Authentication authentication, String authority) {
        return authentication != null && authentication.getAuthorities().stream()
                .anyMatch(a -> authority.equals(a.getAuthority()));
    }

    /** A descrição não vai para a auditoria: quem lê o log não é necessariamente quem gerencia a atenção. */
    private AtencaoDetalheResponseDTO auditada(EventType tipo, Long customerId, Alteracao alteracao,
            Authentication authentication) {
        Map<String, Object> details = new HashMap<>();
        details.put("customerId", customerId);
        if (alteracao.nivelAntes() != null) {
            details.put("nivelAntes", alteracao.nivelAntes().name());
        }
        if (alteracao.nivelDepois() != null) {
            details.put("nivelDepois", alteracao.nivelDepois().name());
        }
        publisher.publishEvent(AuditEvent.of(tipo, authentication.getName(), details));
        // Toda escrita exige MANAGE, que vê a descrição.
        return AtencaoDetalheResponseDTO.from(alteracao.detalhe(), true);
    }
}
