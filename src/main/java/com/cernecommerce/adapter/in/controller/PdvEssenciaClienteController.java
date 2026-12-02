package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.in.dtos.response.CompraEssenciasResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.EssenciaCompradaResponseDTO;
import com.cernecommerce.core.ports.in.EssenciaClienteUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** PDV-F064 — as essências que o cliente comprou, para a sessão "Essência do cliente" e a ficha do CRM. */
@RestController
@Tag(name = "PDV (Sessão)")
@SecurityRequirement(name = "bearerAuth")
public class PdvEssenciaClienteController {

    private final EssenciaClienteUseCase essenciaClienteUseCase;

    public PdvEssenciaClienteController(EssenciaClienteUseCase essenciaClienteUseCase) {
        this.essenciaClienteUseCase = essenciaClienteUseCase;
    }

    @Operation(summary = "Essências de sessão que o cliente comprou",
            description = "PDV-F064 — itens de pedidos CONCLUIDO do cliente que são essência de sessão, sem os "
                    + "totalmente reembolsados e, com essenciaClienteValidadeDias configurada, sem os vencidos. "
                    + "Das compras mais recentes para as mais antigas. usos conta só os não estornados; limiteUsos "
                    + "= sessions_per_unit × quantidade (nulo sem \"rende\"). Cliente sem compras: lista vazia. "
                    + "Permissão: PDV_COMANDA_MANAGE (lançar sessão) ou CRM_CUSTOMER_READ (ficha do cliente no CRM).")
    @GetMapping("/pdv/clientes/{customerId}/essencias-compradas")
    // O PDV lê para lançar a sessão; o CRM, para o bloco "Essências compradas" da ficha do cliente.
    @PreAuthorize("hasAnyAuthority('PDV_COMANDA_MANAGE', 'CRM_CUSTOMER_READ')")
    public ResponseEntity<List<EssenciaCompradaResponseDTO>> list(@PathVariable Long customerId) {
        return ResponseEntity.ok(essenciaClienteUseCase.listarCompradas(customerId).stream()
                .map(EssenciaCompradaResponseDTO::of).toList());
    }

    @Operation(summary = "Buscar pela compra: o pedido do cupom e as essências dele",
            description = "PDV-F064 — acha o pedido pelo número (o do cupom; aceita \"#\" na frente). Pedido com "
                    + "cliente: devolve o cliente e todas as essências dele, como a lista do cliente; o PDV vincula "
                    + "o cliente à mesa e segue. Pedido anônimo (customerId nulo): só as essências daquele pedido, "
                    + "que valem em qualquer mesa, com ou sem cliente. Pedido fora de CONCLUIDO (reembolsado, "
                    + "cancelado…): essencias vazia. Número inexistente: 404 ORDER_NOT_FOUND. "
                    + "Permissão: PDV_COMANDA_MANAGE ou CRM_CUSTOMER_READ.")
    @GetMapping("/pdv/essencias-compradas/por-compra")
    @PreAuthorize("hasAnyAuthority('PDV_COMANDA_MANAGE', 'CRM_CUSTOMER_READ')")
    public ResponseEntity<CompraEssenciasResponseDTO> byPurchase(@RequestParam String numero) {
        return ResponseEntity.ok(CompraEssenciasResponseDTO.of(essenciaClienteUseCase.buscarPelaCompra(numero)));
    }
}
