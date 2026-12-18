package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.in.dtos.request.RegistrarContatosRequest;
import com.cernecommerce.core.domain.model.crm.Oportunidade;
import com.cernecommerce.core.domain.model.crm.ResultadoContatos;
import com.cernecommerce.core.ports.in.ContatoUseCase;
import com.cernecommerce.core.ports.in.ContatoUseCase.RegistrarContatos;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Contatos com clientes a partir das oportunidades (PROMPT_BACKEND_CRM_OPORTUNIDADES, fatia D). */
@RestController
@RequestMapping("/crm/contatos")
@Tag(name = "CRM", description = "Cadastro e consulta de clientes")
@SecurityRequirement(name = "bearerAuth")
public class ContatoController {

    private final ContatoUseCase contatos;

    public ContatoController(ContatoUseCase contatos) {
        this.contatos = contatos;
    }

    @Operation(summary = "Registra mensagens enviadas a clientes",
            description = "WHATSAPP_LINK e COPIADO só registram; WHATSAPP_API envia o texto salvo na configuração, pelo "
                    + "template aprovado, e só responde depois de enviar a todos. Quem não pode receber vem em `ignorados`: OPT_OUT, "
                    + "DE_OLHO (BLOQUEADO sem CRM_CUSTOMER_ATENCAO_READ), SEM_TELEFONE (não vale para COPIADO), "
                    + "FALHA_ENVIO ou NAO_ENCONTRADO. `presente` só com aniversariantes: cada registrado traz CONCEDIDO, "
                    + "SEM_CPF, JA_RECEBEU ou FORA_DA_DATA.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK, mesmo com todos ignorados"),
            @ApiResponse(responseCode = "400", description = "`VALIDATION_ERROR`, `INVALID_FILTER`, ou `BAD_REQUEST` "
                    + "com `presente` em outra oportunidade",
                    content = @Content),
            @ApiResponse(responseCode = "409", description = "`TEMPLATE_NOT_CONFIGURED`, `CHANNEL_OFFLINE`, "
                    + "`SEND_IN_PROGRESS` (repetir a mesma chave depois) ou `GIFT_NOT_AVAILABLE` (presente inativo)", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PostMapping
    @PreAuthorize("hasAuthority('CRM_CONTACT_SEND')")
    public ResponseEntity<ResultadoContatos> registrar(@Valid @RequestBody RegistrarContatosRequest request,
            Authentication authentication) {
        return ResponseEntity.ok(contatos.registrar(new RegistrarContatos(request.chave().trim(),
                Oportunidade.de(request.oportunidade()), request.canal(), request.customerIds(),
                Boolean.TRUE.equals(request.presente())), authentication.getName(),
                AuthUtils.hasAuthority(authentication, "CRM_CUSTOMER_ATENCAO_READ")));
    }

    @Operation(summary = "Desfaz um contato que não foi enviado",
            description = "Só em até 24 horas e enquanto o cliente não voltou. Estorna o presente que ainda não foi "
                    + "usado. Repetir devolve 204.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Desfeito"),
            @ApiResponse(responseCode = "404", description = "`CONTACT_NOT_FOUND`", content = @Content),
            @ApiResponse(responseCode = "409", description = "`CONTACT_UNDO_EXPIRED`, `CONTACT_HAS_RETURN` ou "
                    + "`CONTACT_NOT_UNDOABLE` (automação)", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('CRM_CONTACT_SEND')")
    public ResponseEntity<Void> desfazer(@PathVariable Long id) {
        contatos.desfazer(id);
        return ResponseEntity.noContent().build();
    }
}
