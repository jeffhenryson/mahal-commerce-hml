package com.cernecommerce.adapter.in.controller;

import org.springframework.security.core.GrantedAuthority;

import com.cernecommerce.core.domain.exception.pdv.SessionEssenceRequiredException;

import com.cernecommerce.core.domain.exception.pdv.CourtesyNotAllowedException;
import com.cernecommerce.core.domain.exception.pdv.SessionPayLaterNotAllowedException;

import com.cernecommerce.adapter.in.converter.ComandaDTOConverter;
import com.cernecommerce.adapter.in.dtos.request.AddRoshExtraRequest;
import com.cernecommerce.adapter.in.dtos.request.AddSessionAddonRequest;
import com.cernecommerce.core.domain.exception.pdv.SessionModalityDuploException;
import com.cernecommerce.core.domain.model.pdv.SessionModality;
import com.cernecommerce.adapter.in.dtos.request.RepeatSessionRequest;
import com.cernecommerce.adapter.in.dtos.request.SetRoshFlavorRequest;
import com.cernecommerce.adapter.in.dtos.request.SessionAddonRequest;
import com.cernecommerce.adapter.in.dtos.request.SessionPackageRequest;
import com.cernecommerce.adapter.in.dtos.response.SessionAddonResponseDTO;
import com.cernecommerce.adapter.in.dtos.request.UpdateSessionStatusRequest;
import com.cernecommerce.adapter.in.dtos.request.AddSessionRequest;
import com.cernecommerce.adapter.in.dtos.request.EditSessionRequest;
import com.cernecommerce.adapter.in.dtos.request.SessionAssetTypeRequest;
import com.cernecommerce.adapter.in.dtos.request.SessionSettingsRequest;
import com.cernecommerce.adapter.in.dtos.request.SessionTierRequest;
import com.cernecommerce.adapter.in.dtos.response.ComandaResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.SessionAssetTypeResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.SessionMenuResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.SessionSettingsResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.SessionTierResponseDTO;
import com.cernecommerce.core.domain.event.AuditEvent;
import com.cernecommerce.core.domain.event.AuditEvent.EventType;
import com.cernecommerce.core.domain.model.pdv.Charcoal;
import com.cernecommerce.core.domain.model.pdv.Comanda;
import com.cernecommerce.core.domain.model.pdv.ComandaItem;
import com.cernecommerce.core.domain.model.pdv.SessionSetup;
import com.cernecommerce.core.domain.model.pdv.SessionAddon;
import com.cernecommerce.core.domain.model.pdv.SessionAssetType;
import com.cernecommerce.core.domain.model.pdv.SessionSettings;
import com.cernecommerce.core.domain.model.pdv.SessionTier;
import com.cernecommerce.core.ports.in.ComandaUseCase;
import com.cernecommerce.core.ports.in.CrmUseCase;
import com.cernecommerce.core.ports.in.SessionMenuUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Cardápio de sessão da mesa (PDV-F021): o cadastro (faixas, utensílios, configuração — admin) e o
 * lançamento na comanda (sessão e 2º rosh — atendente). Controller próprio, como o do kit montável,
 * porque metade dele é cadastro e não mesa.
 */
@RestController
@Tag(name = "PDV (Sessão)", description = "Cardápio de sessão de narguilé: faixas, utensílios e duplo rosh")
@SecurityRequirement(name = "bearerAuth")
@Validated
public class PdvSessaoController {

    private final SessionMenuUseCase sessionMenuUseCase;
    private final ComandaUseCase comandaUseCase;
    private final CrmUseCase crmUseCase;
    private final ComandaDTOConverter comandaConverter;
    private final ApplicationEventPublisher publisher;
    private final com.cernecommerce.adapter.in.converter.AtencaoEnricher atencaoEnricher;

    public PdvSessaoController(SessionMenuUseCase sessionMenuUseCase, ComandaUseCase comandaUseCase,
            CrmUseCase crmUseCase, ComandaDTOConverter comandaConverter, ApplicationEventPublisher publisher,
            com.cernecommerce.adapter.in.converter.AtencaoEnricher atencaoEnricher) {
        this.atencaoEnricher = atencaoEnricher;
        this.sessionMenuUseCase = sessionMenuUseCase;
        this.comandaUseCase = comandaUseCase;
        this.crmUseCase = crmUseCase;
        this.comandaConverter = comandaConverter;
        this.publisher = publisher;
    }

    // ── Mesa (atendente) ──────────────────────────────────────────────────────────────────────

    @Operation(summary = "Cardápio de sessão para a mesa",
            description = "Faixas ativas, utensílios com quantos estão livres agora, configuração "
                    + "(upgrade de vaso, dias de duplo rosh) e se hoje é dia de duplo rosh.")
    @GetMapping("/pdv/sessao/cardapio")
    @PreAuthorize("hasAnyAuthority('PDV_COMANDA_MANAGE', 'PDV_SESSAO_MANAGE')")
    public ResponseEntity<SessionMenuResponseDTO> menu() {
        return ResponseEntity.ok(SessionMenuResponseDTO.of(sessionMenuUseCase.getMenu()));
    }

    @Operation(summary = "Lança uma sessão do cardápio na mesa",
            description = "Preço = faixa (+ upgrade se vasoGrande) + Σ adicionais, resolvido pelo servidor. "
                    + "A essência vai na nota da linha; o carvão é só registro. Aloca vaso e utensílios "
                    + "inclusos; não move estoque. PDV-F027: a sessão nasce AGUARDANDO_PAGAMENTO e vai a "
                    + "PREPARANDO quando é paga (close com itemIds); a mesa aceita sessões em paralelo, "
                    + "limitadas ao utensílio livre. modo=DUPLO cria também o 2º rosh a R$ 0 ligado à "
                    + "sessão, em NA_FILA, na mesma transação — para pagar a sessão, mande os dois ids em "
                    + "itemIds do close. PDV-F034: pagarNoFinal=true leva a sessão direto a PREPARANDO, "
                    + "a receber na conta (o 2º rosh herda), e exige PDV_SESSION_PAY_LATER. PDV-F044: "
                    + "essenciaRosh/essenciaRoshSku/tierIdRosh são opcionais — sem sabor, o 2º rosh nasce "
                    + "com essenciaPendente=true, sem baixar estoque, e o sabor vem por PUT …/rosh-sabor.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Lançada, com a comanda atualizada"),
            @ApiResponse(responseCode = "400", description = "Essência vazia (SESSION_ESSENCE_REQUIRED); sem faixa na essência nem tierId (SESSION_TIER_REQUIRED, PDV-F050); mescla com o mesmo sabor (SAME_FLAVOR_MIX) ou 2º sabor sem o 1º (SESSION_ESSENCE_SKU_REQUIRED, PDV-F051); PDV-F064: mesa sem cliente (SESSION_CUSTOMER_REQUIRED), pacote do cliente inválido (CUSTOMER_PACKAGE_INVALID) ou vencido (CUSTOMER_PACKAGE_EXPIRED)", content = @Content),
            @ApiResponse(responseCode = "403", description = "DUPLO sem PDV_COMANDA_COURTESY (COURTESY_NOT_ALLOWED, PDV-C025): o 2º rosh do duplo é cortesia; pagarNoFinal sem PDV_SESSION_PAY_LATER (SESSION_PAY_LATER_NOT_ALLOWED, PDV-F034)", content = @Content),
            @ApiResponse(responseCode = "404", description = "Comanda, faixa (SESSION_TIER_NOT_FOUND) ou adicional (SESSION_ADDON_NOT_FOUND) não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Comanda não aberta, sem utensílio livre (SESSION_ASSET_UNAVAILABLE) ou vaso não configurado (SESSION_MENU_CONFLICT); PDV-F061: DUPLO fora de PADRAO (SESSION_MODALITY_DUPLO), essência sem a marca da modalidade (SESSION_ESSENCE_NOT_ALLOWED), sem pacote no Salão (SALAO_SEM_ESTOQUE); PDV-F062: promo sem lata aberta (SESSION_PROMO_REQUIRES_OPEN_PACKAGE) ou com essência fora da promo (SESSION_PROMO_EXCLUDED); PDV-F064: pacote do cliente no limite de usos sem usarAcimaDoLimite (CUSTOMER_PACKAGE_LIMIT, com usos e limite)", content = @Content)
    })
    @PostMapping("/pdv/comandas/{id}/sessoes")
    @PreAuthorize("hasAuthority('PDV_COMANDA_MANAGE')")
    public ResponseEntity<ComandaResponseDTO> addSession(@PathVariable("id") Long comandaId,
            @Valid @RequestBody AddSessionRequest request, Authentication authentication) {
        requirePayLaterAllowed(request.isPagarNoFinal(), authentication);
        requireEssence("essencia", request.getEssencia(), request.getEssenciaSku());
        // PDV-F061 — o duplo nas modalidades novas é recusa de regra (409), não de alçada (403).
        if (request.isDuplo() && request.getModalidade() != null
                && request.getModalidade() != SessionModality.PADRAO) {
            throw new SessionModalityDuploException(request.getModalidade().name());
        }
        requireDuploAllowed(request.isDuplo(), authentication);
        // PDV-F057 — com CUBO (ou sem carvão) o campo é ignorado, e não pede alçada.
        requireCharcoalCourtesyAllowed(request.getCarvao() == Charcoal.JUMBO && request.isCarvaoCortesia(),
                authentication);
        Comanda comanda = comandaUseCase.addSession(comandaId, new ComandaUseCase.AddSessionCommand(
                request.getTierId(), request.getEssencia(), request.isVasoGrande(), request.getCarvao(),
                request.getAdicionalIds(), request.isDuplo(), request.getEssenciaRosh(), request.getTierIdRosh(),
                request.isPagarNoFinal(), request.getEssenciaSku(), request.getEssenciaRoshSku(),
                request.getEssenciaSku2(), request.getEssenciaRoshSku2(), request.getProporcao(),
                request.isCarvaoCortesia(), request.getModalidade(), packages(request.getPacotes()),
                request.getPedidoItemId(), request.isUsarAcimaDoLimite()),
                authentication.getName());
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("comandaId", comandaId);
        putIfPresent(payload, "modalidade", request.getModalidade());
        // PDV-F064 — o pacote do cliente e se o operador passou do limite de usos.
        if (request.getModalidade() == SessionModality.ESSENCIA_CLIENTE) {
            putIfPresent(payload, "pedidoItemId", request.getPedidoItemId());
            payload.put("usarAcimaDoLimite", request.isUsarAcimaDoLimite());
        }
        if (request.getPacotes() != null && !request.getPacotes().isEmpty()) {
            payload.put("pacotes", request.getPacotes().stream()
                    .map(p -> p.getSku() + "×" + p.getQuantidade()).toList());
        }
        putIfPresent(payload, "tierId", request.getTierId());
        putIfPresent(payload, "essenciaSku", request.getEssenciaSku());
        putIfPresent(payload, "essenciaSku2", request.getEssenciaSku2());
        payload.put("vasoGrande", request.isVasoGrande());
        payload.put("duplo", request.isDuplo());
        payload.put("pagarNoFinal", request.isPagarNoFinal());
        // PDV-F057 — a cortesia do jumbo fica na trilha, como o 2º rosh do duplo.
        payload.put("carvaoCortesia", request.getCarvao() == Charcoal.JUMBO && request.isCarvaoCortesia());
        if (request.getAdicionalIds() != null && !request.getAdicionalIds().isEmpty()) {
            payload.put("adicionalIds", request.getAdicionalIds());
        }
        publisher.publishEvent(AuditEvent.of(EventType.COMANDA_SESSION_ADDED, authentication.getName(), payload));
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(comanda));
    }

    @Operation(summary = "Repete uma sessão da mesa (mesma configuração)",
            description = "PDV-F027 — nova sessão com a faixa, o vaso, o carvão e os adicionais da sessão "
                    + "{itemId}, pelo preço atual do cardápio. essencia nula repete o sabor. A origem pode "
                    + "estar recolhida: os utensílios são reservados de novo. Nasce AGUARDANDO_PAGAMENTO, "
                    + "como no lançamento normal.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Lançada, com a comanda atualizada"),
            @ApiResponse(responseCode = "403", description = "DUPLO sem PDV_COMANDA_COURTESY (COURTESY_NOT_ALLOWED, PDV-C025); pagarNoFinal sem PDV_SESSION_PAY_LATER (SESSION_PAY_LATER_NOT_ALLOWED, PDV-F034)", content = @Content),
            @ApiResponse(responseCode = "404", description = "Comanda, faixa (SESSION_TIER_NOT_FOUND) ou adicional (SESSION_ADDON_NOT_FOUND) não encontrado ou inativo", content = @Content),
            @ApiResponse(responseCode = "409", description = "Comanda não aberta, a linha não é uma sessão desta comanda (NOT_A_SESSION_LINE), sem utensílio livre (SESSION_ASSET_UNAVAILABLE) ou vaso não configurado (SESSION_MENU_CONFLICT)", content = @Content)
    })
    @PostMapping("/pdv/comandas/{id}/sessoes/{itemId}/repetir")
    @PreAuthorize("hasAuthority('PDV_COMANDA_MANAGE')")
    public ResponseEntity<ComandaResponseDTO> repeatSession(@PathVariable("id") Long comandaId,
            @PathVariable("itemId") Long sourceItemId, @Valid @RequestBody RepeatSessionRequest request,
            Authentication authentication) {
        requirePayLaterAllowed(request.isPagarNoFinal(), authentication);
        requireDuploAllowed(request.isDuplo(), authentication);
        requireCharcoalCourtesyAllowed(request.isCarvaoCortesia(), authentication);
        Comanda comanda = comandaUseCase.repeatSession(comandaId, sourceItemId,
                new ComandaUseCase.RepeatSessionCommand(request.getEssencia(), request.isDuplo(),
                        request.getEssenciaRosh(), request.getTierIdRosh(), request.isPagarNoFinal(),
                        request.getEssenciaSku(), request.getEssenciaRoshSku(), request.getEssenciaSku2(),
                        request.isCarvaoCortesia(), request.getRepeticao(), request.isUsarAcimaDoLimite()),
                authentication.getName());
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("comandaId", comandaId);
        payload.put("repeatedFromItemId", sourceItemId);
        payload.put("duplo", request.isDuplo());
        payload.put("pagarNoFinal", request.isPagarNoFinal());
        payload.put("carvaoCortesia", request.isCarvaoCortesia());
        publisher.publishEvent(AuditEvent.of(EventType.COMANDA_SESSION_ADDED, authentication.getName(), payload));
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(comanda));
    }

    @Operation(summary = "Edita uma sessão ainda não entregue",
            description = "PDV-F058 — troca faixa, sabores, vaso, carvão e adicionais da sessão {itemId} enquanto "
                    + "ela está AGUARDANDO_PAGAMENTO, NA_FILA ou PREPARANDO. O corpo é a configuração completa "
                    + "(PUT). Recalcula o subtotal como no lançamento. Sabor trocado devolve o uso da lata "
                    + "antiga e consome o novo; mesmo SKU não mexe no estoque. Vaso trocado libera um e aloca "
                    + "o outro. O 2º rosh ligado e o pagar no final não mudam. Sessão já paga só aceita "
                    + "edição com o mesmo valor.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Editada, com a comanda atualizada"),
            @ApiResponse(responseCode = "400", description = "Sem essencia e sem essenciaSku (SESSION_ESSENCE_REQUIRED); sem faixa (SESSION_TIER_REQUIRED); mescla com o mesmo sabor (SAME_FLAVOR_MIX)", content = @Content),
            @ApiResponse(responseCode = "403", description = "carvaoCortesia sem PDV_COMANDA_COURTESY (COURTESY_NOT_ALLOWED)", content = @Content),
            @ApiResponse(responseCode = "404", description = "Comanda, faixa ou adicional não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Comanda não aberta (COMANDA_NOT_OPEN); a linha não é sessão desta comanda ou está desistida (NOT_A_SESSION_LINE); sessão entregue ou recolhida (SESSION_NOT_EDITABLE); sessão paga mudando o valor (SESSION_PAID_PRICE_CHANGE); sem utensílio livre (SESSION_ASSET_UNAVAILABLE); sem lata do sabor (SALAO_SEM_ESTOQUE)", content = @Content)
    })
    @PutMapping("/pdv/comandas/{id}/sessoes/{itemId}")
    @PreAuthorize("hasAuthority('PDV_COMANDA_MANAGE')")
    public ResponseEntity<ComandaResponseDTO> editSession(@PathVariable("id") Long comandaId,
            @PathVariable("itemId") Long itemId, @Valid @RequestBody EditSessionRequest request,
            Authentication authentication) {
        requireEssence("essencia", request.getEssencia(), request.getEssenciaSku());
        requireCharcoalCourtesyAllowed(request.isCarvaoCortesia(), authentication);
        ComandaUseCase.SessionEdited edited = comandaUseCase.editSession(comandaId, itemId,
                new ComandaUseCase.EditSessionCommand(request.getTierId(), request.getEssencia(),
                        request.getEssenciaSku(), request.getEssenciaSku2(), request.getProporcao(),
                        request.isVasoGrande(), request.getCarvao(), request.isCarvaoCortesia(),
                        request.getAdicionalIds(), packages(request.getPacotes())),
                authentication.getName());
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("comandaId", comandaId);
        payload.put("itemId", itemId);
        payload.put("antes", sessionSnapshot(edited.before()));
        payload.put("depois", sessionSnapshot(edited.after()));
        publisher.publishEvent(AuditEvent.of(EventType.COMANDA_SESSION_EDITED, authentication.getName(), payload));
        return ResponseEntity.ok(toResponse(edited.comanda()));
    }

    @Operation(summary = "Passa a sessão para pagar no final",
            description = "PDV-F059 — a sessão {itemId} lançada para pagar agora, ainda AGUARDANDO_PAGAMENTO e "
                    + "sem pedido, passa a pagar no final: o mesmo efeito de lançá-la com pagarNoFinal=true — "
                    + "vai a PREPARANDO, o tempo começa, e o 2º rosh ligado herda a marca. Recolher fica a "
                    + "receber na mesa (PDV-F063).")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Convertida, com a comanda atualizada"),
            @ApiResponse(responseCode = "403", description = "Sem PDV_SESSION_PAY_LATER (SESSION_PAY_LATER_NOT_ALLOWED)", content = @Content),
            @ApiResponse(responseCode = "404", description = "Comanda não encontrada", content = @Content),
            @ApiResponse(responseCode = "409", description = "Comanda não aberta (COMANDA_NOT_OPEN); a linha não é sessão desta comanda (NOT_A_SESSION_LINE); sessão fora de AGUARDANDO_PAGAMENTO ou já num pedido (SESSION_NOT_AWAITING_PAYMENT)", content = @Content)
    })
    @PostMapping("/pdv/comandas/{id}/sessoes/{itemId}/pagar-no-final")
    @PreAuthorize("hasAuthority('PDV_COMANDA_MANAGE')")
    public ResponseEntity<ComandaResponseDTO> convertToPayLater(@PathVariable("id") Long comandaId,
            @PathVariable("itemId") Long itemId, Authentication authentication) {
        requirePayLaterAllowed(true, authentication);
        Comanda comanda = comandaUseCase.convertSessionToPayLater(comandaId, itemId, authentication.getName());
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("comandaId", comandaId);
        payload.put("itemId", itemId);
        payload.put("convertido", true);
        publisher.publishEvent(AuditEvent.of(EventType.COMANDA_SESSION_PAY_LATER, authentication.getName(), payload));
        return ResponseEntity.ok(toResponse(comanda));
    }

    @Operation(summary = "Lança o 2º rosh de uma sessão (duplo rosh)",
            description = "Nova essência, mesmos utensílios, ligado à sessão (fecha junto). De graça no "
                    + "primeiro rosh extra da sessão quando a mesa foi aberta em dia de duplo rosh; "
                    + "pelo preço da faixa nos demais casos.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Lançado, com a comanda atualizada"),
            @ApiResponse(responseCode = "404", description = "Comanda ou faixa não encontrada", content = @Content),
            @ApiResponse(responseCode = "409", description = "A linha não é uma sessão aberta desta comanda (NOT_A_SESSION_LINE)", content = @Content)
    })
    @PostMapping("/pdv/comandas/{id}/sessoes/{itemId}/rosh")
    @PreAuthorize("hasAuthority('PDV_COMANDA_MANAGE')")
    public ResponseEntity<ComandaResponseDTO> addRoshExtra(@PathVariable("id") Long comandaId,
            @PathVariable("itemId") Long sessionItemId, @Valid @RequestBody AddRoshExtraRequest request,
            Authentication authentication) {
        requireEssence("essencia", request.getEssencia(), request.getEssenciaSku());
        Comanda comanda = comandaUseCase.addRoshExtra(comandaId, sessionItemId, request.getTierId(),
                request.getEssencia(), request.getEssenciaSku(), authentication.getName());
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("comandaId", comandaId);
        payload.put("sessionItemId", sessionItemId);
        if (request.getTierId() != null) {
            payload.put("tierId", request.getTierId());
        }
        publisher.publishEvent(AuditEvent.of(EventType.COMANDA_ROSH_EXTRA_ADDED, authentication.getName(), payload));
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(comanda));
    }

    @Operation(summary = "Converte uma sessão simples em rosh duplo",
            description = "PDV-F053 — cria o mesmo 2º rosh do modo=DUPLO lançado sem sabor (PDV-F044): R$ 0, "
                    + "cortesia, ligado à sessão, NA_FILA com essenciaPendente=true, sem baixar estoque e sem "
                    + "utensílio novo; herda o pagarNoFinal da sessão. O sabor vem por PUT …/rosh-sabor e o "
                    + "recolhimento da sessão o promove. Vale em qualquer status antes de recolher, inclusive "
                    + "com a sessão já paga. O preço da sessão não muda.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Convertida, com a comanda atualizada"),
            @ApiResponse(responseCode = "403", description = "Sem PDV_COMANDA_COURTESY (COURTESY_NOT_ALLOWED, PDV-C025): o 2º rosh do duplo é cortesia", content = @Content),
            @ApiResponse(responseCode = "404", description = "Comanda ou faixa da sessão não encontrada", content = @Content),
            @ApiResponse(responseCode = "409", description = "Comanda não aberta (COMANDA_NOT_OPEN); a linha não é uma sessão desta comanda ainda no salão — recolhida ou desistida (NOT_A_SESSION_LINE); a sessão já tem rosh ligado (SESSION_ALREADY_DUPLO)", content = @Content)
    })
    @PostMapping("/pdv/comandas/{id}/sessoes/{itemId}/duplo")
    @PreAuthorize("hasAuthority('PDV_COMANDA_MANAGE')")
    public ResponseEntity<ComandaResponseDTO> convertToDuplo(@PathVariable("id") Long comandaId,
            @PathVariable("itemId") Long sessionItemId, Authentication authentication) {
        requireDuploAllowed(true, authentication);
        Comanda comanda = comandaUseCase.convertToDuplo(comandaId, sessionItemId, authentication.getName());
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("comandaId", comandaId);
        payload.put("sessionItemId", sessionItemId);
        payload.put("duplo", true);
        payload.put("convertido", true);
        publisher.publishEvent(AuditEvent.of(EventType.COMANDA_ROSH_EXTRA_ADDED, authentication.getName(), payload));
        return ResponseEntity.status(HttpStatus.CREATED).body(toResponse(comanda));
    }

    @Operation(summary = "Inclui um adicional na sessão (inclusive depois da entrega)",
            description = "PDV-F061 — até a sessão ser recolhida. Sem pedido ainda (aguardando pagamento ou paga "
                    + "no final), o adicional entra nos adicionais da sessão e o subtotal dela sobe. Já paga, vira "
                    + "uma linha nova a pagar (mode ADICIONAL_SESSAO, vinculoSessao ADICIONAL, linkedItemId = a "
                    + "sessão), sem taxa de serviço; o valor pago da sessão não muda. Com a sessão ENTREGUE, só "
                    + "adicional marcado permitePosEntrega.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Incluído, com a comanda atualizada"),
            @ApiResponse(responseCode = "404", description = "Comanda não encontrada; adicional inativo ou inexistente (SESSION_ADDON_NOT_FOUND)", content = @Content),
            @ApiResponse(responseCode = "409", description = "Comanda não aberta (COMANDA_NOT_OPEN); a linha não é uma sessão desta comanda (NOT_A_SESSION_LINE); sessão recolhida ou desistida (SESSION_COLLECTED); adicional sem permitePosEntrega com a sessão entregue (SESSION_ADDON_NOT_AFTER_DELIVERY)", content = @Content)
    })
    @PostMapping("/pdv/comandas/{id}/sessoes/{itemId}/adicionais")
    @PreAuthorize("hasAuthority('PDV_COMANDA_MANAGE')")
    public ResponseEntity<ComandaResponseDTO> addSessionAddon(@PathVariable("id") Long comandaId,
            @PathVariable("itemId") Long sessionItemId, @Valid @RequestBody AddSessionAddonRequest request,
            Authentication authentication) {
        Comanda comanda = comandaUseCase.addSessionAddon(comandaId, sessionItemId, request.getAdicionalId(),
                authentication.getName());
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("comandaId", comandaId);
        payload.put("sessionItemId", sessionItemId);
        payload.put("adicionalId", request.getAdicionalId());
        publisher.publishEvent(AuditEvent.of(EventType.COMANDA_SESSION_ADDON_ADDED, authentication.getName(), payload));
        return ResponseEntity.ok(toResponse(comanda));
    }

    @Operation(summary = "Desfaz o rosh duplo de uma sessão",
            description = "PDV-F055 — volta a sessão a simples removendo o 2º rosh cortesia ligado a ela, enquanto "
                    + "ele ainda está NA_FILA (convertido ou lançado sem sabor). Se o sabor já tinha sido "
                    + "escolhido, o uso da lata volta. Do preparo em diante o caminho é a desistência.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Desfeito, com a comanda atualizada"),
            @ApiResponse(responseCode = "403", description = "Sem PDV_COMANDA_COURTESY (COURTESY_NOT_ALLOWED)", content = @Content),
            @ApiResponse(responseCode = "404", description = "Comanda não encontrada", content = @Content),
            @ApiResponse(responseCode = "409", description = "Comanda não aberta (COMANDA_NOT_OPEN); a linha não é uma sessão desta comanda (NOT_A_SESSION_LINE); sessão sem rosh ligado (SESSION_NOT_DUPLO); 2º rosh fora da fila (ROSH_ALREADY_STARTED); 2º rosh cobrado (ROSH_ALREADY_CHARGED)", content = @Content)
    })
    @DeleteMapping("/pdv/comandas/{id}/sessoes/{itemId}/duplo")
    @PreAuthorize("hasAuthority('PDV_COMANDA_MANAGE')")
    public ResponseEntity<ComandaResponseDTO> undoDuplo(@PathVariable("id") Long comandaId,
            @PathVariable("itemId") Long sessionItemId, Authentication authentication) {
        requireDuploAllowed(true, authentication);
        ComandaUseCase.DuploUndone result = comandaUseCase.undoDuplo(comandaId, sessionItemId,
                authentication.getName());
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("comandaId", comandaId);
        payload.put("sessionItemId", sessionItemId);
        payload.put("roshItemId", result.roshItemId());
        payload.put("desfeito", true);
        publisher.publishEvent(AuditEvent.of(EventType.COMANDA_ROSH_EXTRA_REMOVED, authentication.getName(), payload));
        return ResponseEntity.ok(toResponse(result.comanda()));
    }

    @Operation(summary = "Avança o status de uma sessão da mesa",
            description = "PDV-F023 — NA_FILA → PREPARANDO → ENTREGUE → RECOLHIDO (e PREPARANDO → "
                    + "RECOLHIDO). Recolher libera os utensílios quando a sessão e os roshs ligados a "
                    + "ela estão todos recolhidos, e promove o próximo rosh NA_FILA da mesma sessão para "
                    + "PREPARANDO. AGUARDANDO_PAGAMENTO não sai por aqui: quem a promove é o pagamento "
                    + "(PDV-F027). PDV-F063: a sessão paga no final (e o 2º rosh dela) é recolhida de ENTREGUE sem "
                    + "pagar — libera os utensílios e promove a fila, e a linha fica em aberto (amountReceivable) "
                    + "até o close completo ou o parcial com ela; o finish recusa a mesa com valor a receber.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Atualizada, com a comanda"),
            @ApiResponse(responseCode = "404", description = "Comanda ou linha não encontrada", content = @Content),
            @ApiResponse(responseCode = "409", description = "Comanda não aberta, linha sem status de sessão (NOT_A_SESSION_LINE) transição inválida (INVALID_SESSION_TRANSITION), ou rosh da fila mandado ao preparo antes de pago — a própria linha ainda a cobrar, ou a sessão raiz aguardando pagamento (SESSION_NOT_PAID, PDV-C026); ou desistência (PREPARANDO → RECOLHIDO) de sessão paga no final ainda não paga (SESSION_NOT_PAID_FOR_COLLECT, PDV-F040): quem desistiu sem pagar sai pela remoção da linha. PDV-C046: na desistência do duplo pago no final a raiz sai sem pagar enquanto o 2º rosh está no salão, e a desistência do 2º rosh recusa com o mesmo código enquanto a sessão não estiver paga", content = @Content)
    })
    @PatchMapping("/pdv/comandas/{id}/sessoes/{itemId}/status")
    @PreAuthorize("hasAuthority('PDV_COMANDA_MANAGE')")
    public ResponseEntity<ComandaResponseDTO> updateSessionStatus(@PathVariable("id") Long comandaId,
            @PathVariable("itemId") Long itemId, @Valid @RequestBody UpdateSessionStatusRequest request,
            Authentication authentication) {
        Comanda comanda = comandaUseCase.updateSessionStatus(comandaId, itemId, request.getStatus(),
                authentication.getName());
        publisher.publishEvent(AuditEvent.of(EventType.COMANDA_SESSION_STATUS_CHANGED, authentication.getName(),
                Map.of("comandaId", comandaId, "itemId", itemId, "status", request.getStatus().name())));
        return ResponseEntity.ok(toResponse(comanda));
    }

    @Operation(summary = "Escolhe o sabor do 2º rosh do duplo",
            description = "PDV-F044 — {itemId} é o ROSH_EXTRA lançado sem sabor (essenciaPendente=true), não "
                    + "a sessão. Grava essência e faixa (tierId nulo = a da sessão; o preço continua R$ 0), "
                    + "consome a lata do sabor como o lançamento faria e, com a sessão já recolhida, põe o "
                    + "rosh em PREPARANDO. Com a sessão ainda no salão, o rosh fica NA_FILA e o recolhimento "
                    + "o promove — funciona nas duas ordens.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Sabor gravado, com a comanda atualizada"),
            @ApiResponse(responseCode = "400", description = "Sem essencia e sem essenciaSku (SESSION_ESSENCE_REQUIRED); SKU que não é sabor de sessão (NOT_A_SESSION_PRODUCT, ESSENCE_MUST_BE_FLAVOR, PARENT_NOT_SELLABLE); mescla com o mesmo sabor (SAME_FLAVOR_MIX, PDV-F051)", content = @Content),
            @ApiResponse(responseCode = "404", description = "Comanda, item ou faixa não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "O rosh já tem sabor (ROSH_FLAVOR_NOT_PENDING) ou comanda não aberta (COMANDA_NOT_OPEN)", content = @Content),
            @ApiResponse(responseCode = "422", description = "O item não é um 2º rosh (ITEM_NOT_ROSH_EXTRA)", content = @Content)
    })
    @PutMapping("/pdv/comandas/{id}/itens/{itemId}/rosh-sabor")
    @PreAuthorize("hasAuthority('PDV_COMANDA_MANAGE')")
    public ResponseEntity<ComandaResponseDTO> setRoshFlavor(@PathVariable("id") Long comandaId,
            @PathVariable("itemId") Long itemId, @Valid @RequestBody SetRoshFlavorRequest request,
            Authentication authentication) {
        requireEssence("essencia", request.getEssencia(), request.getEssenciaSku());
        Comanda comanda = comandaUseCase.setRoshFlavor(comandaId, itemId, request.getEssencia(),
                request.getEssenciaSku(), request.getEssenciaSku2(), request.getTierId(), authentication.getName());
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("comandaId", comandaId);
        payload.put("itemId", itemId);
        putIfPresent(payload, "essenciaSku", request.getEssenciaSku());
        putIfPresent(payload, "essenciaSku2", request.getEssenciaSku2());
        putIfPresent(payload, "tierId", request.getTierId());
        publisher.publishEvent(AuditEvent.of(EventType.COMANDA_ROSH_FLAVOR_SET, authentication.getName(), payload));
        return ResponseEntity.ok(toResponse(comanda));
    }

    // ── Cadastro (admin) ──────────────────────────────────────────────────────────────────────

    @Operation(summary = "Lista as faixas de sessão (ativas e inativas)")
    @GetMapping("/pdv/sessao/faixas")
    @PreAuthorize("hasAuthority('PDV_SESSAO_MANAGE')")
    public ResponseEntity<List<SessionTierResponseDTO>> listTiers() {
        return ResponseEntity.ok(sessionMenuUseCase.listTiers().stream().map(SessionTierResponseDTO::of).toList());
    }

    @Operation(summary = "Cria uma faixa de sessão")
    @PostMapping("/pdv/sessao/faixas")
    @PreAuthorize("hasAuthority('PDV_SESSAO_MANAGE')")
    public ResponseEntity<SessionTierResponseDTO> createTier(@Valid @RequestBody SessionTierRequest request,
            Authentication authentication) {
        var tier = sessionMenuUseCase.createTier(request.getNome(), request.getPreco(), request.getMarcas(),
                request.getOrdem() == null ? 0 : request.getOrdem());
        audit(authentication, menuPayload("faixa", tier));
        return ResponseEntity.status(HttpStatus.CREATED).body(SessionTierResponseDTO.of(tier));
    }

    @Operation(summary = "Atualiza uma faixa de sessão",
            description = "Mudar o preço vale para lançamentos novos; linha já lançada mantém o preço congelado.")
    @PutMapping("/pdv/sessao/faixas/{id}")
    @PreAuthorize("hasAuthority('PDV_SESSAO_MANAGE')")
    public ResponseEntity<SessionTierResponseDTO> updateTier(@PathVariable Long id,
            @Valid @RequestBody SessionTierRequest request, Authentication authentication) {
        var tier = sessionMenuUseCase.updateTier(id, request.getNome(), request.getPreco(), request.getMarcas(),
                request.getOrdem(), request.getAtivo() == null || request.getAtivo());
        audit(authentication, menuPayload("faixa", tier));
        return ResponseEntity.ok(SessionTierResponseDTO.of(tier));
    }

    @Operation(summary = "Lista os adicionais pagos da sessão (ativos e inativos)")
    @GetMapping("/pdv/sessao/adicionais")
    @PreAuthorize("hasAuthority('PDV_SESSAO_MANAGE')")
    public ResponseEntity<List<SessionAddonResponseDTO>> listAddons() {
        return ResponseEntity.ok(sessionMenuUseCase.listAddons().stream().map(SessionAddonResponseDTO::of).toList());
    }

    @Operation(summary = "Cria um adicional pago da sessão", description = "PDV-F024 — ex.: filtro de gelo.")
    @PostMapping("/pdv/sessao/adicionais")
    @PreAuthorize("hasAuthority('PDV_SESSAO_MANAGE')")
    public ResponseEntity<SessionAddonResponseDTO> createAddon(@Valid @RequestBody SessionAddonRequest request,
            Authentication authentication) {
        var addon = sessionMenuUseCase.createAddon(request.getNome(), request.getPreco(),
                request.getOrdem() == null ? 0 : request.getOrdem(), Boolean.TRUE.equals(request.getPermitePosEntrega()));
        audit(authentication, menuPayload("adicional", addon));
        return ResponseEntity.status(HttpStatus.CREATED).body(SessionAddonResponseDTO.of(addon));
    }

    @Operation(summary = "Atualiza um adicional pago da sessão",
            description = "Mudar o preço vale para lançamentos novos; a linha já lançada guarda o preço da época.")
    @PutMapping("/pdv/sessao/adicionais/{id}")
    @PreAuthorize("hasAuthority('PDV_SESSAO_MANAGE')")
    public ResponseEntity<SessionAddonResponseDTO> updateAddon(@PathVariable Long id,
            @Valid @RequestBody SessionAddonRequest request, Authentication authentication) {
        var addon = sessionMenuUseCase.updateAddon(id, request.getNome(), request.getPreco(), request.getOrdem(),
                request.getAtivo() == null || request.getAtivo(), request.getPermitePosEntrega());
        audit(authentication, menuPayload("adicional", addon));
        return ResponseEntity.ok(SessionAddonResponseDTO.of(addon));
    }

    @Operation(summary = "Lista os utensílios da sessão")
    @GetMapping("/pdv/sessao/utensilios")
    @PreAuthorize("hasAuthority('PDV_SESSAO_MANAGE')")
    public ResponseEntity<List<SessionAssetTypeResponseDTO>> listAssetTypes() {
        return ResponseEntity.ok(sessionMenuUseCase.listAssetTypes().stream()
                .map(SessionAssetTypeResponseDTO::of).toList());
    }

    @Operation(summary = "Cria um tipo de utensílio")
    @PostMapping("/pdv/sessao/utensilios")
    @PreAuthorize("hasAuthority('PDV_SESSAO_MANAGE')")
    public ResponseEntity<SessionAssetTypeResponseDTO> createAssetType(
            @Valid @RequestBody SessionAssetTypeRequest request, Authentication authentication) {
        if (request.getCodigo() == null || request.getCodigo().isBlank()) {
            throw new IllegalArgumentException("código do utensílio é obrigatório");
        }
        var type = sessionMenuUseCase.createAssetType(request.getCodigo(), request.getNome(),
                request.getQuantidadeTotal() == null ? 0 : request.getQuantidadeTotal(),
                Boolean.TRUE.equals(request.getIncluso()));
        audit(authentication, menuPayload("utensilio", type));
        return ResponseEntity.status(HttpStatus.CREATED).body(SessionAssetTypeResponseDTO.of(type));
    }

    @Operation(summary = "Atualiza um tipo de utensílio (nome, quantidade, incluso, ativo)")
    @PutMapping("/pdv/sessao/utensilios/{id}")
    @PreAuthorize("hasAuthority('PDV_SESSAO_MANAGE')")
    public ResponseEntity<SessionAssetTypeResponseDTO> updateAssetType(@PathVariable Long id,
            @Valid @RequestBody SessionAssetTypeRequest request, Authentication authentication) {
        var type = sessionMenuUseCase.updateAssetType(id, request.getNome(), request.getQuantidadeTotal(),
                request.getIncluso(), request.getAtivo() == null || request.getAtivo());
        audit(authentication, menuPayload("utensilio", type));
        return ResponseEntity.ok(SessionAssetTypeResponseDTO.of(type));
    }

    @Operation(summary = "Configuração do cardápio de sessão")
    @GetMapping("/pdv/sessao/config")
    @PreAuthorize("hasAuthority('PDV_SESSAO_MANAGE')")
    public ResponseEntity<SessionSettingsResponseDTO> getSettings() {
        return ResponseEntity.ok(SessionSettingsResponseDTO.of(sessionMenuUseCase.getSettings()));
    }

    @Operation(summary = "Atualiza a configuração: vasos, preço do upgrade e dias de duplo rosh")
    @PutMapping("/pdv/sessao/config")
    @PreAuthorize("hasAuthority('PDV_SESSAO_MANAGE')")
    public ResponseEntity<SessionSettingsResponseDTO> updateSettings(@Valid @RequestBody SessionSettingsRequest request,
            Authentication authentication) {
        // Client que ainda não conhece o carvão jumbo não zera o preço ao salvar.
        // PDV-F061 — idem para os preços das modalidades novas.
        SessionSettings atual = sessionMenuUseCase.getSettings();
        BigDecimal jumbo = request.getUpgradeCarvaoJumboPreco() != null ? request.getUpgradeCarvaoJumboPreco()
                : atual.upgradeCarvaoJumboPreco();
        BigDecimal itensPessoais = request.getItensPessoaisPreco() != null ? request.getItensPessoaisPreco()
                : atual.itensPessoaisPreco();
        BigDecimal compraEssencia = request.getCompraEssenciaDesconto() != null ? request.getCompraEssenciaDesconto()
                : atual.compraEssenciaDesconto();
        // PDV-F062 — idem para o preço da promo de essência.
        BigDecimal promoEssencia = request.getPromoEssenciaPreco() != null ? request.getPromoEssenciaPreco()
                : atual.promoEssenciaPreco();
        // PDV-F064 — idem para a essência do cliente. A validade aceita null explícito (sem validade).
        BigDecimal essenciaCliente = request.getEssenciaClienteDesconto() != null
                ? request.getEssenciaClienteDesconto() : atual.essenciaClienteDesconto();
        Integer validadeDias = request.isEssenciaClienteValidadeDiasInformada()
                ? request.getEssenciaClienteValidadeDias() : atual.essenciaClienteValidadeDias();
        SessionSettings saved = sessionMenuUseCase.updateSettings(new SessionSettings(request.getVasoPadraoCodigo(),
                request.getVasoGrandeCodigo(), request.getUpgradeVasoGrandePreco(), request.getDiasDuploRosh(), jumbo,
                itensPessoais, compraEssencia, promoEssencia, essenciaCliente, validadeDias));
        audit(authentication, menuPayload("config", saved));
        return ResponseEntity.ok(SessionSettingsResponseDTO.of(saved));
    }

    private void audit(Authentication authentication, Map<String, Object> payload) {
        publisher.publishEvent(AuditEvent.of(EventType.SESSION_MENU_CHANGED, authentication.getName(), payload));
    }

    /**
     * PDV-C043 — o evento levava só {@code target} e {@code id}: dizia que a faixa 2 mudou, não para
     * quanto. O preço de toda sessão da casa sai daqui, então o payload leva o estado gravado (preço,
     * ativo, quantidade de utensílio, dias de duplo). Campo nulo fica de fora — {@code AuditEvent}
     * serializa o mapa, e nulo não diz nada que a ausência não diga.
     */
    static Map<String, Object> menuPayload(String target, Object saved) {
        Map<String, Object> p = new LinkedHashMap<>();
        p.put("target", target);
        if (saved instanceof SessionTier t) {
            p.put("id", String.valueOf(t.id()));
            putIfPresent(p, "nome", t.nome());
            putIfPresent(p, "preco", t.preco());
            p.put("ativo", t.ativo());
        } else if (saved instanceof SessionAddon a) {
            p.put("id", String.valueOf(a.id()));
            putIfPresent(p, "nome", a.nome());
            putIfPresent(p, "preco", a.preco());
            p.put("ativo", a.ativo());
            p.put("permitePosEntrega", a.permitePosEntrega());
        } else if (saved instanceof SessionAssetType u) {
            p.put("id", String.valueOf(u.id()));
            putIfPresent(p, "codigo", u.codigo());
            putIfPresent(p, "nome", u.nome());
            p.put("quantidadeTotal", u.quantidadeTotal());
            p.put("incluso", u.incluso());
            p.put("ativo", u.ativo());
        } else if (saved instanceof SessionSettings c) {
            p.put("id", "1");
            putIfPresent(p, "vasoPadraoCodigo", c.vasoPadraoCodigo());
            putIfPresent(p, "vasoGrandeCodigo", c.vasoGrandeCodigo());
            putIfPresent(p, "upgradeVasoGrandePreco", c.upgradeVasoGrandePreco());
            putIfPresent(p, "upgradeCarvaoJumboPreco", c.upgradeCarvaoJumboPreco());
            putIfPresent(p, "itensPessoaisPreco", c.itensPessoaisPreco());
            putIfPresent(p, "compraEssenciaDesconto", c.compraEssenciaDesconto());
            putIfPresent(p, "promoEssenciaPreco", c.promoEssenciaPreco());
            putIfPresent(p, "essenciaClienteDesconto", c.essenciaClienteDesconto());
            putIfPresent(p, "essenciaClienteValidadeDias", c.essenciaClienteValidadeDias());
            putIfPresent(p, "diasDuploRosh", c.diasDuploRosh() == null ? null
                    : c.diasDuploRosh().stream().map(Enum::name).sorted().toList());
        }
        return p;
    }

    private static void putIfPresent(Map<String, Object> payload, String key, Object value) {
        if (value != null) {
            payload.put(key, value);
        }
    }

    /** PDV-F061 — os pacotes do corpo como o caso de uso os recebe; nulo continua nulo (edição: mantém). */
    private static List<ComandaUseCase.PackageChoice> packages(List<SessionPackageRequest> pacotes) {
        return pacotes == null ? null
                : pacotes.stream().map(p -> new ComandaUseCase.PackageChoice(p.getSku(), p.getQuantidade())).toList();
    }

    /** Mesmo enriquecimento de nome de cliente de {@code PdvComandaController}. */
    private ComandaResponseDTO toResponse(Comanda comanda) {
        ComandaResponseDTO dto = comandaConverter.toResponse(comanda);
        if (dto.getCustomerId() != null) {
            dto.setCustomerName(crmUseCase.findCustomerNames(List.of(dto.getCustomerId())).get(dto.getCustomerId()));
        }
        return atencaoEnricher.comanda(dto);
    }

    /**
     * PDV-C025 — o 2º rosh do duplo é uma linha de cortesia a R$ 0, em qualquer dia. Cortesia na mesa
     * exige {@code PDV_COMANDA_COURTESY} desde PDV-F010; sem a mesma exigência aqui, qualquer
     * atendente lançava toda sessão como duplo. Decisão do dono (01/10/2026). PDV-F044 — o sabor do
     * 2º rosh deixou de ser obrigatório no lançamento: sem ele, o rosh nasce aguardando sabor.
     */
    private void requireDuploAllowed(boolean duplo, Authentication authentication) {
        if (!duplo) {
            return;
        }
        boolean allowed = authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .anyMatch(COURTESY_AUTHORITY::equals);
        if (!allowed) {
            throw new CourtesyNotAllowedException(authentication.getName());
        }
    }

    /**
     * PDV-F057 — o jumbo de cortesia tira o acréscimo do subtotal: é cortesia como o 2º rosh do duplo,
     * com a mesma alçada.
     */
    private void requireCharcoalCourtesyAllowed(boolean carvaoCortesia, Authentication authentication) {
        requireDuploAllowed(carvaoCortesia, authentication);
    }

    /** PDV-F058 — o que a trilha guarda da sessão antes e depois da edição. */
    private static Map<String, Object> sessionSnapshot(ComandaItem item) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        putIfPresent(snapshot, "tierId", item.sessionTierId());
        putIfPresent(snapshot, "essencia", item.sessionEssencia());
        putIfPresent(snapshot, "essenciaSku", item.essenceSku());
        putIfPresent(snapshot, "essenciaSku2", item.essenceSku2());
        SessionSetup setup = item.setup();
        snapshot.put("vasoGrande", setup != null && setup.vasoGrande());
        putIfPresent(snapshot, "carvao", setup == null || setup.charcoal() == null ? null : setup.charcoal().name());
        snapshot.put("carvaoCortesia", setup != null && setup.charcoalCourtesy());
        snapshot.put("adicionalIds", setup == null ? List.of()
                : setup.addons().stream().map(SessionSetup.Addon::addonId).toList());
        snapshot.put("subtotal", item.subtotal());
        return snapshot;
    }

    /**
     * PDV-F042 — a essência vem em texto <b>ou</b> do catálogo; sem as duas é o
     * {@code SESSION_ESSENCE_REQUIRED} de sempre. Conferido aqui, antes do use case: o erro de corpo
     * não depende de a comanda existir.
     */
    private static void requireEssence(String field, String essencia, String essenciaSku) {
        if ((essencia == null || essencia.isBlank()) && (essenciaSku == null || essenciaSku.isBlank())) {
            throw new SessionEssenceRequiredException(field);
        }
    }

    /** PDV-F034 — sessão paga no final é risco de calote, e o risco tem dono (decisão de 02/10/2026). */
    private void requirePayLaterAllowed(boolean pagarNoFinal, Authentication authentication) {
        if (pagarNoFinal && authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .noneMatch(PAY_LATER_AUTHORITY::equals)) {
            throw new SessionPayLaterNotAllowedException(authentication.getName());
        }
    }

    private static final String COURTESY_AUTHORITY = "PDV_COMANDA_COURTESY";
    private static final String PAY_LATER_AUTHORITY = "PDV_SESSION_PAY_LATER";
}
