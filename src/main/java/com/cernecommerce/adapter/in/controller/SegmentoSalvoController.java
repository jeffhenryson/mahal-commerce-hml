package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.in.dtos.request.SegmentoSalvoRequest;
import com.cernecommerce.adapter.in.dtos.response.SegmentoSalvoResponseDTO;
import com.cernecommerce.core.domain.event.AuditEvent;
import com.cernecommerce.core.domain.event.AuditEvent.EventType;
import com.cernecommerce.core.domain.model.crm.SegmentoSalvo;
import com.cernecommerce.core.ports.in.SegmentoSalvoUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;
import java.util.Map;

/** Segmentos salvos da base de clientes (PROMPT_BACKEND_CRM_FICHAS, fatia E). */
@RestController
@RequestMapping("/crm/segmentos-salvos")
@Tag(name = "Segmentos salvos", description = "Filtros da base de clientes guardados com nome")
public class SegmentoSalvoController {

    private final SegmentoSalvoUseCase segmentos;
    private final ApplicationEventPublisher publisher;

    public SegmentoSalvoController(SegmentoSalvoUseCase segmentos, ApplicationEventPublisher publisher) {
        this.segmentos = segmentos;
        this.publisher = publisher;
    }

    @Operation(summary = "Lista os segmentos salvos, por nome",
            description = "`totalClientes` é contado na hora. Critério por dado que o usuário não pode ver (fiado, "
                    + "cashback, atenção) é ignorado na conta, como na lista de clientes.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_READ')")
    public ResponseEntity<List<SegmentoSalvoResponseDTO>> listar(Authentication authentication) {
        return ResponseEntity.ok(segmentos.listar(f -> CrmController.permitido(f, authentication)).stream()
                .map(SegmentoSalvoResponseDTO::de).toList());
    }

    @Operation(summary = "Salva um segmento",
            description = "Validado com a mesma regra de `GET /crm/customers`. Para continuar dinâmico, use as "
                    + "janelas em dias (`semComprarDias`, `compradoNosDias`), não as datas.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Criado"),
            @ApiResponse(responseCode = "400", description = "`INVALID_FILTER` com o nome do critério, ou "
                    + "`VALIDATION_ERROR`", content = @Content),
            @ApiResponse(responseCode = "409", description = "`SEGMENT_NAME_TAKEN`", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PostMapping
    @PreAuthorize("hasAuthority('CRM_SEGMENT_MANAGE')")
    public ResponseEntity<SegmentoSalvoResponseDTO> criar(@Valid @RequestBody SegmentoSalvoRequest request,
            Authentication authentication) {
        SegmentoSalvo salvo = segmentos.criar(request.nome(), request.descricao(), request.criterios(),
                authentication.getName());
        auditar(EventType.CUSTOMER_SEGMENT_CREATED, salvo, authentication);
        return ResponseEntity.created(URI.create("/crm/segmentos-salvos/" + salvo.id()))
                .body(resposta(salvo, authentication));
    }

    @Operation(summary = "Troca nome, descrição e critérios de um segmento",
            description = "As automações que o usam passam a valer para o novo público.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "400", description = "`INVALID_FILTER` ou `VALIDATION_ERROR`",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "`SEGMENT_NOT_FOUND`", content = @Content),
            @ApiResponse(responseCode = "409", description = "`SEGMENT_NAME_TAKEN`", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('CRM_SEGMENT_MANAGE')")
    public ResponseEntity<SegmentoSalvoResponseDTO> atualizar(@PathVariable Long id,
            @Valid @RequestBody SegmentoSalvoRequest request, Authentication authentication) {
        SegmentoSalvo salvo = segmentos.atualizar(id, request.nome(), request.descricao(), request.criterios());
        auditar(EventType.CUSTOMER_SEGMENT_UPDATED, salvo, authentication);
        return ResponseEntity.ok(resposta(salvo, authentication));
    }

    @Operation(summary = "Apaga um segmento salvo")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Apagado"),
            @ApiResponse(responseCode = "404", description = "`SEGMENT_NOT_FOUND`", content = @Content),
            @ApiResponse(responseCode = "409", description = "`SEGMENT_IN_USE`: é o público de uma automação; a "
                    + "mensagem diz quais", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('CRM_SEGMENT_MANAGE')")
    public ResponseEntity<Void> apagar(@PathVariable Long id, Authentication authentication) {
        auditar(EventType.CUSTOMER_SEGMENT_DELETED, segmentos.apagar(id), authentication);
        return ResponseEntity.noContent().build();
    }

    private SegmentoSalvoResponseDTO resposta(SegmentoSalvo salvo, Authentication authentication) {
        return SegmentoSalvoResponseDTO.de(segmentos.contar(salvo, f -> CrmController.permitido(f, authentication)));
    }

    private void auditar(EventType tipo, SegmentoSalvo s, Authentication authentication) {
        publisher.publishEvent(AuditEvent.of(tipo, authentication.getName(),
                Map.of("segmentId", String.valueOf(s.id()), "nome", s.nome())));
    }
}
