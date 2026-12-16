package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.in.dtos.request.SinonimoBuscaRequest;
import com.cernecommerce.adapter.in.dtos.response.SinonimoBuscaResponseDTO;
import com.cernecommerce.adapter.in.dtos.request.EventoBuscaRequest;
import com.cernecommerce.adapter.in.dtos.response.TermoSemResultadoResponseDTO;
import com.cernecommerce.core.domain.exception.estoque.InvalidCatalogFilterException;
import com.cernecommerce.core.domain.model.estoque.busca.TelaBusca;
import com.cernecommerce.core.domain.model.estoque.busca.TipoEventoBusca;
import com.cernecommerce.core.ports.in.BuscaEventosUseCase;
import com.cernecommerce.core.ports.in.SinonimosBuscaUseCase;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.RequestParam;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import java.time.LocalDate;
import java.util.List;

/**
 * Busca de produtos (PROMPT_BACKEND_BUSCA_PRODUTOS): sinônimos da loja (§5, fatia D), registro de buscas e o
 * relatório de termos sem resultado (§6, fatia E). A busca em si é o {@code search} de {@code GET /estoque/products}.
 */
@RestController
@RequestMapping("/estoque/busca")
@Tag(name = "Busca de produtos", description = "Sinônimos, registro de buscas e termos sem resultado")
public class BuscaProdutosController {

    private static final int LIMITE_PADRAO = 100;
    private static final int LIMITE_MAX = 500;

    private final SinonimosBuscaUseCase sinonimos;
    private final BuscaEventosUseCase eventos;

    public BuscaProdutosController(SinonimosBuscaUseCase sinonimos, BuscaEventosUseCase eventos) {
        this.sinonimos = sinonimos;
        this.eventos = eventos;
    }

    @Operation(summary = "Registra uma busca sem resultado ou um clique em resultado aproximado",
            description = "Qualquer usuário logado (o PDV também registra); o usuário vem do token. Sempre 204, "
                    + "inclusive quando o evento é descartado: termo com menos de 2 caracteres, termo com cara de "
                    + "telefone/CPF (só dígitos, 10 ou 11) ou mais de 60 eventos no minuto do usuário. Só `tela` ou "
                    + "`tipo` fora da lista dão 400 `INVALID_FILTER`.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Registrado ou descartado"),
            @ApiResponse(responseCode = "400", description = "`INVALID_FILTER`: tela ou tipo fora da lista",
                    content = @Content)
    })
    @PostMapping("/eventos")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<Void> registrarEvento(@RequestBody EventoBuscaRequest request,
            Authentication authentication) {
        TelaBusca tela = valor(TelaBusca.class, "tela", request.tela());
        TipoEventoBusca tipo = valor(TipoEventoBusca.class, "tipo", request.tipo());
        eventos.registrar(request.termo(), tela, tipo, request.resultados(), request.sku(), authentication.getName());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Termos buscados sem resultado, os mais vezes primeiro",
            description = "Agrupado pelo termo normalizado. Padrão: últimos 30 dias (no fuso da loja, `de` e `ate` "
                    + "inclusivos), todas as telas, até 100 termos (`limite` até 500). `achaHoje` diz se a busca exata "
                    + "de hoje, com sinônimos e apelidos, já acha algo.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "400", description = "`INVALID_FILTER`: tela fora da lista, `ate` antes de "
                    + "`de` ou `limite` fora de 1..500", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/sem-resultado")
    @PreAuthorize("hasAuthority('ESTOQUE_PRODUCT_MANAGE')")
    public ResponseEntity<List<TermoSemResultadoResponseDTO>> semResultado(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @RequestParam(required = false) String tela,
            @RequestParam(required = false) Integer limite) {
        int n = limite == null ? LIMITE_PADRAO : limite;
        if (n < 1 || n > LIMITE_MAX) {
            throw new InvalidCatalogFilterException("limite", "de 1 a " + LIMITE_MAX);
        }
        TelaBusca filtro = tela == null || tela.isBlank() ? null : valor(TelaBusca.class, "tela", tela);
        return ResponseEntity.ok(eventos.semResultado(de, ate, filtro, n).stream()
                .map(TermoSemResultadoResponseDTO::de).toList());
    }

    private static <E extends Enum<E>> E valor(Class<E> tipo, String param, String texto) {
        if (texto == null || texto.isBlank()) {
            throw new InvalidCatalogFilterException(param, "obrigatório");
        }
        try {
            return Enum.valueOf(tipo, texto.strip().toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidCatalogFilterException(param, "valor desconhecido: " + texto);
        }
    }

    @Operation(summary = "Lista os sinônimos de busca, ordenados pelo termo",
            description = "Qualquer usuário logado: o PDV e os seletores carregam a lista uma vez por sessão para "
                    + "expandir as buscas locais. Num sentido só: `narga → narguile` faz narga achar narguilé.")
    @GetMapping("/sinonimos")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<List<SinonimoBuscaResponseDTO>> listar() {
        return ResponseEntity.ok(sinonimos.listar().stream().map(SinonimoBuscaResponseDTO::de).toList());
    }

    @Operation(summary = "Cadastra um sinônimo de busca",
            description = "`termo` é uma palavra de 1 a 60 caracteres; `expandePara`, de 1 a 10 expansões de 1 a 60. "
                    + "Termo e expansões são gravados normalizados (sem caixa nem acento); `termo` guarda também a "
                    + "forma digitada.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Criado"),
            @ApiResponse(responseCode = "400", description = "`SINONIMO_INVALIDO`", content = @Content),
            @ApiResponse(responseCode = "409", description = "`SINONIMO_DUPLICADO`: já existe sinônimo com o mesmo "
                    + "termo normalizado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PostMapping("/sinonimos")
    @PreAuthorize("hasAuthority('ESTOQUE_PRODUCT_MANAGE')")
    public ResponseEntity<SinonimoBuscaResponseDTO> criar(@RequestBody SinonimoBuscaRequest request,
            Authentication authentication) {
        SinonimoBuscaResponseDTO criado = SinonimoBuscaResponseDTO.de(
                sinonimos.criar(request.termo(), request.expandePara(), authentication.getName()));
        return ResponseEntity.created(URI.create("/estoque/busca/sinonimos/" + criado.id())).body(criado);
    }

    @Operation(summary = "Edita um sinônimo de busca", description = "Mesmas regras do cadastro; substitui as expansões.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "400", description = "`SINONIMO_INVALIDO`", content = @Content),
            @ApiResponse(responseCode = "404", description = "`SINONIMO_NAO_ENCONTRADO`", content = @Content),
            @ApiResponse(responseCode = "409", description = "`SINONIMO_DUPLICADO`", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PutMapping("/sinonimos/{id}")
    @PreAuthorize("hasAuthority('ESTOQUE_PRODUCT_MANAGE')")
    public ResponseEntity<SinonimoBuscaResponseDTO> atualizar(@PathVariable Long id,
            @RequestBody SinonimoBuscaRequest request) {
        return ResponseEntity.ok(SinonimoBuscaResponseDTO.de(
                sinonimos.atualizar(id, request.termo(), request.expandePara())));
    }

    @Operation(summary = "Exclui um sinônimo de busca")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Excluído"),
            @ApiResponse(responseCode = "404", description = "`SINONIMO_NAO_ENCONTRADO`", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @DeleteMapping("/sinonimos/{id}")
    @PreAuthorize("hasAuthority('ESTOQUE_PRODUCT_MANAGE')")
    public ResponseEntity<Void> excluir(@PathVariable Long id) {
        sinonimos.excluir(id);
        return ResponseEntity.noContent().build();
    }
}
