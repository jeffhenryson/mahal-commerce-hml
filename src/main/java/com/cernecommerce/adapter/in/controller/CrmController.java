package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.in.dtos.request.AniversarioRequest;
import com.cernecommerce.adapter.in.dtos.request.BulkTagRequest;
import com.cernecommerce.adapter.in.dtos.request.PedirAniversarioRequest;
import com.cernecommerce.adapter.in.dtos.request.RevogarCashbackItemRequest;
import com.cernecommerce.adapter.in.dtos.request.RevogarCashbackPedidoRequest;
import com.cernecommerce.core.domain.model.crm.CashbackPorMes;
import com.cernecommerce.core.domain.model.crm.CashbackPorPedido;
import com.cernecommerce.adapter.in.dtos.request.ClienteListaParams;
import com.cernecommerce.core.domain.exception.crm.InvalidCustomerFilterException;
import com.cernecommerce.core.domain.model.crm.EventoTimeline;
import com.cernecommerce.core.domain.model.crm.ResumoCliente;
import com.cernecommerce.core.domain.model.crm.ClienteFiltros;
import com.cernecommerce.core.domain.model.crm.TagEmLoteResultado;
import com.cernecommerce.core.domain.model.crm.CustomerStage;
import com.cernecommerce.core.domain.model.crm.CustomerSummary;
import com.cernecommerce.core.domain.model.crm.Aniversario;
import com.cernecommerce.core.domain.model.crm.CustomerFilter;
import com.cernecommerce.core.domain.model.crm.FiltroOportunidade;
import com.cernecommerce.core.domain.model.crm.Oportunidade;
import com.cernecommerce.adapter.in.converter.CampaignDTOConverter;
import com.cernecommerce.adapter.in.converter.CashbackDTOConverter;
import com.cernecommerce.adapter.in.converter.ChannelStatusDTOConverter;
import com.cernecommerce.adapter.in.converter.CustomerCsvConverter;
import com.cernecommerce.adapter.in.converter.CustomerDTOConverter;
import com.cernecommerce.adapter.in.converter.CustomerNoteDTOConverter;
import com.cernecommerce.adapter.in.converter.StageTransitionDTOConverter;
import com.cernecommerce.adapter.in.converter.TagDTOConverter;
import com.cernecommerce.adapter.in.dtos.request.AssociateTagRequest;
import com.cernecommerce.adapter.in.dtos.request.CampaignActiveRequest;
import com.cernecommerce.adapter.in.dtos.request.CampaignAutomationRequest;
import com.cernecommerce.adapter.in.dtos.request.CustomerNoteRequest;
import com.cernecommerce.adapter.in.dtos.request.CustomerRequest;
import com.cernecommerce.adapter.in.dtos.request.CustomerStageRequest;
import com.cernecommerce.adapter.in.dtos.request.TagRequest;
import com.cernecommerce.adapter.in.dtos.request.UpdateCampaignAutomationRequest;
import com.cernecommerce.adapter.in.dtos.response.CampaignAutomationResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.CampaignLogResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.WebhookTestResultResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.ChannelStatusResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.CrmDashboardResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.CashbackEntryResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.CustomerNoteResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.CustomerMatchResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.CustomerResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.StageTransitionResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.TagResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.TagSummaryResponseDTO;
import com.cernecommerce.core.domain.event.AuditEvent;
import com.cernecommerce.core.domain.event.AuditEvent.EventType;
import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.crm.CampaignAutomation;
import com.cernecommerce.core.domain.model.crm.CampaignLogEntry;
import com.cernecommerce.core.domain.model.crm.CrmDashboardOverview;
import com.cernecommerce.core.domain.model.crm.WebhookTestResult;
import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.crm.CustomerNote;
import com.cernecommerce.core.domain.model.crm.LeadResolution;
import com.cernecommerce.core.ports.in.CashbackUseCase;
import com.cernecommerce.core.ports.in.ReceivableUseCase;
import com.cernecommerce.core.ports.in.CrmUseCase;
import com.cernecommerce.infra.handler.CustomerConflictError;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

/**
 * Cadastro de clientes do domínio <b>crm</b>. Fundação do módulo CRM.
 */
@RestController
@RequestMapping("/crm")
@io.swagger.v3.oas.annotations.tags.Tag(name = "CRM", description = "Cadastro e consulta de clientes")
@SecurityRequirement(name = "bearerAuth")
public class CrmController {

    private final CrmUseCase crmUseCase;
    private final CashbackUseCase cashbackUseCase;
    private final ReceivableUseCase receivableUseCase;
    private final CustomerDTOConverter converter;
    private final CustomerNoteDTOConverter noteConverter;
    private final StageTransitionDTOConverter stageConverter;
    private final TagDTOConverter tagConverter;
    private final CustomerCsvConverter csvConverter;
    private final CampaignDTOConverter campaignConverter;
    private final ChannelStatusDTOConverter channelStatusConverter;
    private final CashbackDTOConverter cashbackConverter;
    private final ApplicationEventPublisher publisher;
    private final com.cernecommerce.core.ports.in.CustomerDeletionUseCase customerDeletionUseCase;
    private final com.cernecommerce.adapter.in.converter.AtencaoEnricher atencaoEnricher;

    public CrmController(CrmUseCase crmUseCase, CashbackUseCase cashbackUseCase, ReceivableUseCase receivableUseCase,
            CustomerDTOConverter converter,
            CustomerNoteDTOConverter noteConverter, StageTransitionDTOConverter stageConverter,
            TagDTOConverter tagConverter, CustomerCsvConverter csvConverter,
            CampaignDTOConverter campaignConverter, ChannelStatusDTOConverter channelStatusConverter,
            CashbackDTOConverter cashbackConverter, ApplicationEventPublisher publisher,
            com.cernecommerce.core.ports.in.CustomerDeletionUseCase customerDeletionUseCase,
            com.cernecommerce.adapter.in.converter.AtencaoEnricher atencaoEnricher) {
        this.atencaoEnricher = atencaoEnricher;
        this.customerDeletionUseCase = customerDeletionUseCase;
        this.crmUseCase = crmUseCase;
        this.cashbackUseCase = cashbackUseCase;
        this.receivableUseCase = receivableUseCase;
        this.converter = converter;
        this.noteConverter = noteConverter;
        this.stageConverter = stageConverter;
        this.tagConverter = tagConverter;
        this.csvConverter = csvConverter;
        this.campaignConverter = campaignConverter;
        this.channelStatusConverter = channelStatusConverter;
        this.cashbackConverter = cashbackConverter;
        this.publisher = publisher;
    }

    @Operation(summary = "Cria um cliente")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Criado", content = @Content(schema = @Schema(implementation = CustomerResponseDTO.class))),
            @ApiResponse(responseCode = "409", description = "Telefone, email ou CPF já cadastrados — "
                    + "CUSTOMER_ALREADY_EXISTS com matchedBy e customerId",
                    content = @Content(schema = @Schema(implementation = CustomerConflictError.class))),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PostMapping("/customers")
    @PreAuthorize("hasAnyAuthority('CRM_CUSTOMER_MANAGE', 'CRM_LEAD_CREATE')")
    public ResponseEntity<CustomerResponseDTO> createCustomer(@Valid @RequestBody CustomerRequest request,
            Authentication authentication) {
        Customer created = crmUseCase.createCustomer(request.getNome(), request.getContato(), request.getEmail(),
                request.getCpf(), request.getOrigem(), request.getDataNascimento(), extras(request));
        publisher.publishEvent(AuditEvent.of(EventType.CUSTOMER_CREATED,
                authentication.getName(), Map.of("customerId", String.valueOf(created.id()))));
        return ResponseEntity.created(URI.create("/crm/customers/" + created.id()))
                .body(converter.toResponse(created));
    }

    @Operation(summary = "Atualiza os dados cadastrais de um cliente (CRM-C006)",
            description = "Nome, contato, email, CPF e origem. CPF aceita máscara e é gravado só com "
                    + "dígitos; campo vazio vira nulo. O estágio muda só por PATCH /estagio.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Atualizado", content = @Content(schema = @Schema(implementation = CustomerResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "Dados inválidos", content = @Content),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "Email ou CPF de outro cliente", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PutMapping("/customers/{id}")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_MANAGE')")
    public ResponseEntity<CustomerResponseDTO> updateCustomer(@PathVariable Long id,
            @Valid @RequestBody CustomerRequest request, Authentication authentication) {
        Customer updated = crmUseCase.updateCustomer(id, request.getNome(), request.getContato(),
                request.getEmail(), request.getCpf(), request.getOrigem(), request.getDataNascimento(),
                extras(request));
        publisher.publishEvent(AuditEvent.of(EventType.CUSTOMER_UPDATED,
                authentication.getName(), Map.of("customerId", String.valueOf(id))));
        return ResponseEntity.ok(atencaoEnricher.cliente(converter.toResponse(updated)));
    }

    @Operation(summary = "Exclui o perfil do cliente (anonimização LGPD, V206)",
            description = "Não apaga a linha: nome vira \"Cliente excluído\" e contato, e-mail, CPF, nascimento, "
                    + "cidade e foto ficam nulos; estágio e segmento voltam ao neutro. Remove tags (a VIP "
                    + "inclusive), notas e anexos (também do storage), zera o saldo de cashback por lançamento "
                    + "(EXPIRED/REVERSED, motivo CUSTOMER_DELETED) sem apagar o extrato e impede disparos futuros. "
                    + "Pedidos, comandas, estoque e auditoria mantêm o customer_id. Não tem volta. "
                    + "Idempotente: num perfil já excluído devolve 204 sem efeito.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Perfil excluído (anonimizado), também quando já estava"),
            @ApiResponse(responseCode = "404", description = "CUSTOMER_NOT_FOUND — o cliente não existe",
                    content = @Content(schema = @Schema(implementation = com.cernecommerce.infra.handler.ApiError.class))),
            @ApiResponse(responseCode = "409", description = "CUSTOMER_HAS_OPEN_COMANDA — comanda, mesa ou sessão "
                    + "aberta; CUSTOMER_HAS_OPEN_BALANCE — saldo devedor em Marcados",
                    content = @Content(schema = @Schema(implementation = com.cernecommerce.infra.handler.ApiError.class))),
            @ApiResponse(responseCode = "403", description = "Sem permissão (CRM_CUSTOMER_DELETE)", content = @Content)
    })
    @DeleteMapping("/customers/{id}")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_DELETE')")
    public ResponseEntity<Void> deleteCustomer(@PathVariable Long id, Authentication authentication) {
        if (customerDeletionUseCase.deleteCustomer(id)) {
            // Sem dado pessoal no payload: só o id, e o usuário no próprio evento. A repetição
            // idempotente (já anonimizado) não gera um segundo evento.
            publisher.publishEvent(AuditEvent.of(EventType.CUSTOMER_DELETED,
                    authentication.getName(), Map.of("customerId", String.valueOf(id))));
        }
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Cadastra ou reaproveita o lead do balcão/mesa (PDV-F020)",
            description = "Find-or-create: procura por CPF, depois telefone (só dígitos), depois email. "
                    + "Achando, devolve o cadastro existente (200) completando o que faltava (ex.: CPF); "
                    + "não achando, cria em NOVO_LEAD (201). Chamado ao concluir a 1ª etapa da venda.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Lead criado", content = @Content(schema = @Schema(implementation = CustomerResponseDTO.class))),
            @ApiResponse(responseCode = "200", description = "Cliente existente reaproveitado", content = @Content(schema = @Schema(implementation = CustomerResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "Dados inválidos", content = @Content),
            @ApiResponse(responseCode = "409", description = "CPF/email de outro cliente", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PostMapping("/customers/lead")
    @PreAuthorize("hasAnyAuthority('CRM_CUSTOMER_MANAGE', 'CRM_LEAD_CREATE')")
    public ResponseEntity<CustomerResponseDTO> resolveLead(@Valid @RequestBody CustomerRequest request,
            Authentication authentication) {
        LeadResolution resolution = crmUseCase.resolveLead(request.getNome(), request.getContato(),
                request.getEmail(), request.getCpf(), request.getOrigem(), request.getDataNascimento(),
                Aniversario.de(request.getAniversarioDia(), request.getAniversarioMes()));
        Customer customer = resolution.customer();
        if (!resolution.created()) {
            return ResponseEntity.ok(atencaoEnricher.cliente(converter.toResponse(customer)));
        }
        publisher.publishEvent(AuditEvent.of(EventType.CUSTOMER_CREATED,
                authentication.getName(), Map.of("customerId", String.valueOf(customer.id()))));
        return ResponseEntity.created(URI.create("/crm/customers/" + customer.id()))
                .body(converter.toResponse(customer));
    }

    @Operation(summary = "Completa o aniversário de quem não tem (V243)", description = "Dia e mês, sem o ano. 29/02 vale.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Gravado", content = @Content(schema = @Schema(implementation = CustomerResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "Dia que não existe", content = @Content),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado", content = @Content),
            @ApiResponse(responseCode = "409", description = "BIRTHDAY_ALREADY_SET — já tem aniversário", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PostMapping("/customers/{id}/aniversario")
    @PreAuthorize("hasAnyAuthority('CRM_CUSTOMER_MANAGE', 'CRM_LEAD_CREATE')")
    public ResponseEntity<CustomerResponseDTO> completarAniversario(@PathVariable Long id,
            @Valid @RequestBody AniversarioRequest request, Authentication authentication) {
        Customer updated = crmUseCase.completarAniversario(id, Aniversario.de(request.dia(), request.mes()));
        publisher.publishEvent(AuditEvent.of(EventType.CUSTOMER_UPDATED,
                authentication.getName(), Map.of("customerId", String.valueOf(id))));
        return ResponseEntity.ok(atencaoEnricher.cliente(converter.toResponse(updated)));
    }

    @Operation(summary = "Não perguntar o aniversário por 30 dias (V243)",
            description = "Sem efeito em quem já tem aniversário.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Adiado"),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PostMapping("/customers/{id}/aniversario/adiar")
    @PreAuthorize("hasAnyAuthority('CRM_CUSTOMER_MANAGE', 'CRM_LEAD_CREATE')")
    public ResponseEntity<Void> adiarPerguntaDeAniversario(@PathVariable Long id) {
        crmUseCase.adiarPerguntaDeAniversario(id);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Perguntar o aniversário no próximo atendimento (V243)",
            description = "Limpa o adiamento de até 500 clientes. Quem não existe é ignorado.")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "OK"),
            @ApiResponse(responseCode = "400", description = "Lista vazia ou com mais de 500", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PostMapping("/customers/aniversario/pedir")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_MANAGE')")
    public ResponseEntity<Void> pedirAniversario(@Valid @RequestBody PedirAniversarioRequest request) {
        crmUseCase.perguntarAniversarioJa(request.customerIds());
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Busca um cliente por CPF, email ou contato — o \"CPF na nota?\" do balcão",
            description = "Informe exatamente um critério. Prioridade quando mais de um vier "
                    + "preenchido: cpf (identificador oficial) → email → contato. Não achando, o "
                    + "operador segue para o cadastro rápido (POST /crm/customers) — venda anônima "
                    + "continua sempre permitida sem passar por aqui.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "400", description = "Nenhum critério informado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/customers/lookup")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_LOOKUP')")
    public ResponseEntity<CustomerResponseDTO> lookupCustomer(
            @RequestParam(required = false) String cpf,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String contato) {
        Customer customer = crmUseCase.lookupCustomer(cpf, email, contato);
        return ResponseEntity.ok(atencaoEnricher.cliente(converter.toResponse(customer)));
    }

    @Operation(summary = "Clientes que já usam este telefone, email ou CPF (CRM-C007)",
            description = "Para o PDV barrar o cadastro duplicado e oferecer \"Selecionar este "
                    + "cliente\". Critérios opcionais, ao menos um: telefone comparado só pelos "
                    + "dígitos, email aparado e sem diferenciar maiúsculas, CPF com ou sem máscara. "
                    + "Devolve TODOS os clientes que batem em qualquer critério, cada um com "
                    + "matchedBy; [] quando ninguém bate.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK — lista, possivelmente vazia"),
            @ApiResponse(responseCode = "400", description = "Nenhum critério informado ou CPF inválido",
                    content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/customers/lookup/contact")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_LOOKUP')")
    public ResponseEntity<List<CustomerMatchResponseDTO>> lookupCustomersByContact(
            @RequestParam(required = false) String phone,
            @RequestParam(required = false) String email,
            @RequestParam(required = false) String cpf) {
        return ResponseEntity.ok(atencaoEnricher.clientes(crmUseCase.lookupCustomers(phone, email, cpf).stream()
                .map(converter::toMatchResponse)
                .toList()));
    }

    @Operation(summary = "Busca um cliente por id")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/customers/{id}")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_READ')")
    public ResponseEntity<CustomerResponseDTO> getCustomer(@PathVariable Long id,
            Authentication authentication) {
        // Pendência 8 — LTV, pedidos, ticket médio, última compra, cashback e tags reais.
        CustomerResponseDTO dto = atencaoEnricher.cliente(converter.toResponse(crmUseCase.getCustomerSummary(id),
                verFiado(authentication), verCashback(authentication)));
        // CRM-F010 — saldo do "Marcar" na ficha.
        ReceivableUseCase.CustomerBalance balance = receivableUseCase.balance(id);
        dto.setCreditLimit(balance.creditLimit());
        dto.setOpenBalance(balance.openBalance());
        dto.setOverdueBalance(balance.overdueBalance());
        return ResponseEntity.ok(dto);
    }

    @Operation(summary = "Resumo da ficha do cliente (fatia B do CRM)",
            description = "LTV, pedidos, ticket, última compra e frequência pela mesma regra da lista (batem com "
                    + "GET /crm/customers). `comprasPorMes` sempre com 12 meses, do mais antigo ao atual, no fuso da "
                    + "loja. Tops com até 5 itens, por total e, no empate, por quantidade; `tipo` PRODUTO ou SESSAO "
                    + "(sessão e adicional, com o nome da faixa). `diaSemana` (1 = segunda) e `faixaHoraria` (janela "
                    + "de 3 horas, `fim` exclusivo, pode atravessar a meia-noite) nulos com menos de 3 pedidos. "
                    + "Sem RECEIVABLE_READ, `fiado` e `contadores.marcadosAbertos` nulos; sem CASHBACK_READ, "
                    + "`cashback` nulo.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado ou excluído", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/customers/{id}/resumo")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_READ')")
    public ResponseEntity<ResumoCliente> getCustomerResumo(
            @PathVariable Long id, Authentication authentication) {
        ResumoCliente resumo = crmUseCase.getCustomerResumo(id);
        if (!verFiado(authentication)) {
            resumo = resumo.semFiado();
        }
        if (!verCashback(authentication)) {
            resumo = resumo.semCashback();
        }
        return ResponseEntity.ok(resumo);
    }

    @Operation(summary = "Linha do tempo do cliente (fatia B do CRM)",
            description = "Do mais recente ao mais antigo. `tipo` repetível: PEDIDO, FIADO_PAGAMENTO, CASHBACK, NOTA, "
                    + "ATENCAO, MENSAGEM (sem `tipo`, todos). Cashback agrupado por pedido e tipo de lançamento. "
                    + "Tipo sem permissão some sem erro: FIADO_PAGAMENTO pede RECEIVABLE_READ, CASHBACK pede "
                    + "CASHBACK_READ e ATENCAO pede CRM_CUSTOMER_ATENCAO_READ ou _MANAGE; a descrição da atenção só "
                    + "sai para _MANAGE. Paginação por `cursor` (o `proximoCursor` da página anterior; nulo na "
                    + "última). `size` de 1 a 50. Cursor ou tipo inválido: 400 INVALID_FILTER.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "400", description = "INVALID_FILTER — `tipo` ou `cursor` inválido",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado ou excluído", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/customers/{id}/timeline")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_READ')")
    public ResponseEntity<EventoTimeline.Pagina> getCustomerTimeline(
            @PathVariable Long id, @RequestParam(required = false) List<String> tipo,
            @RequestParam(required = false) String cursor, @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {
        return ResponseEntity.ok(crmUseCase.getCustomerTimeline(id, tiposPermitidos(tipo, authentication), cursor,
                Math.min(Math.max(size, 1), 50), ClienteAtencaoController.gerencia(authentication)));
    }

    /** Os tipos pedidos (todos, quando nenhum), menos os que o usuário não pode ver. */
    private static java.util.Set<EventoTimeline.Tipo> tiposPermitidos(
            List<String> pedidos, Authentication authentication) {
        java.util.EnumSet<EventoTimeline.Tipo> tipos =
                java.util.EnumSet.noneOf(EventoTimeline.Tipo.class);
        List<String> valores = pedidos == null ? List.of() : pedidos.stream()
                .flatMap(v -> java.util.Arrays.stream(v.split(","))).map(String::trim)
                .filter(v -> !v.isEmpty()).toList();
        if (valores.isEmpty()) {
            tipos = java.util.EnumSet.allOf(EventoTimeline.Tipo.class);
        }
        for (String v : valores) {
            try {
                tipos.add(EventoTimeline.Tipo.valueOf(
                        v.toUpperCase(java.util.Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                throw new InvalidCustomerFilterException("tipo", "use PEDIDO, FIADO_PAGAMENTO, CASHBACK, NOTA, "
                        + "ATENCAO ou MENSAGEM");
            }
        }
        if (!verFiado(authentication)) {
            tipos.remove(EventoTimeline.Tipo.FIADO_PAGAMENTO);
        }
        if (!verCashback(authentication)) {
            tipos.remove(EventoTimeline.Tipo.CASHBACK);
        }
        if (!ClienteAtencaoController.podeVer(authentication)) {
            tipos.remove(EventoTimeline.Tipo.ATENCAO);
        }
        return tipos;
    }

    @Operation(summary = "Lista clientes paginados, com filtros e ordem",
            description = "Pendência 7/8. `search` livre (nome/email sem acento, telefone, CPF). Filtros repetíveis "
                    + "(`?estagio=NOVO_LEAD&estagio=QUALIFICADO`): OU dentro do mesmo campo, E entre campos. "
                    + "`origem` compara sem caixa. `sort` = nome|email|cadastradoEm|estagio|ultimaCompraEm|"
                    + "pedidosCount|ltv|ticketMedio|openBalance|overdueBalance|cashback|cashbackExpiraEm|"
                    + "frequenciaDias|cidade|aniversario|proximaCompraEsperada, `direction` = ASC|DESC (padrão "
                    + "cadastradoEm DESC); nulos no fim nos dois sentidos e o id desempata. `totalElements` já filtrado. Cada linha traz ltv, "
                    + "pedidosCount, ticketMedio, ultimaCompraEm, cashback e tags reais, montados em lote. `atencao` "
                    + "(OBSERVAR|SUSPEITO|CONFIRMADO, repetível) filtra os clientes \"de olho\"; sem "
                    + "CRM_CUSTOMER_ATENCAO_READ ou _MANAGE é ignorado. CRM-F015: filtro, ordem e campos de fiado pedem "
                    + "RECEIVABLE_READ, e os de cashback, CASHBACK_READ; sem a permissão o filtro e a ordem são "
                    + "ignorados e os campos saem nulos. Valor inválido: 400 INVALID_FILTER com o nome do parâmetro. "
                    + "Com `possiveisDuplicados=true`, os do mesmo grupo vêm juntos, acima do `sort`.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "400", description = "INVALID_FILTER — parâmetro inválido, com o nome dele",
                    content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/customers")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_READ')")
    public ResponseEntity<PageResult<CustomerResponseDTO>> listCustomers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) List<CustomerStage> estagio,
            @RequestParam(required = false) List<String> segmento,
            @RequestParam(required = false) List<String> origem,
            @RequestParam(required = false) List<Long> tagId,
            @RequestParam(required = false) List<com.cernecommerce.core.domain.model.crm.NivelAtencao> atencao,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String direction,
            @org.springdoc.core.annotations.ParameterObject ClienteListaParams criterios,
            @io.swagger.v3.oas.annotations.Parameter(description = "Segmento salvo: os critérios dele somam por E aos "
                    + "demais filtros. Não existe: 400 INVALID_FILTER")
            @RequestParam(required = false) Long segmentoSalvoId,
            @io.swagger.v3.oas.annotations.Parameter(description = "aniversariantes, primeira-compra, resgatar, "
                    + "atrasados, maiores-compradores, quase-vip, cashback-parado, fiado-vencido ou nunca-compraram. "
                    + "Soma por E aos demais filtros e traz o bloco `oportunidade`; sem `sort`, vale a ordem dela")
            @RequestParam(required = false) String oportunidade,
            @io.swagger.v3.oas.annotations.Parameter(description = "Só com oportunidade=aniversariantes: HOJE, 7D ou "
                    + "MES (padrão)")
            @RequestParam(required = false) String aniversario,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            Authentication authentication) {
        CustomerFilter filter = permitido(filter(search, estagio, segmento, origem, tagId, sort, direction)
                .comAtencao(atencao).comCriterios(ClienteFiltroParser.parse(criterios))
                .comOportunidade(FiltroOportunidade.de(oportunidade, aniversario, sort)), authentication);
        filter = doSegmento(filter, segmentoSalvoId, authentication);
        boolean verFiado = verFiado(authentication);
        boolean verCashback = verCashback(authentication);
        PageResult<CustomerSummary> result = crmUseCase.listCustomerSummaries(filter, Math.max(page, 0),
                Math.min(Math.max(size, 1), 100));
        PageResult<CustomerResponseDTO> response = new PageResult<>(
                atencaoEnricher.clientes(result.content().stream()
                        .map(c -> converter.toResponse(c, verFiado, verCashback)).toList()),
                result.page(), result.size(), result.totalElements(), result.totalPages());
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Define o segmento do cliente à mão (V183)",
            description = "Congela o segmento (Novo, Recorrente, VIP, Em Risco, Inativo): o recálculo diário não "
                    + "sobrescreve. `segmento` nulo devolve ao cálculo automático e recalcula na hora. A tag VIP "
                    + "continua dando VIP automaticamente.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK", content = @Content(schema = @Schema(implementation = CustomerResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "Segmento inválido", content = @Content),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PatchMapping("/customers/{id}/segmento")
    @PreAuthorize("hasAnyAuthority('CRM_CUSTOMER_MANAGE', 'CRM_CUSTOMER_VIP_MANAGE')")
    public ResponseEntity<CustomerResponseDTO> setSegmento(@PathVariable Long id,
            @RequestBody com.cernecommerce.adapter.in.dtos.request.CustomerSegmentoRequest request,
            Authentication authentication) {
        Customer updated = crmUseCase.setSegmento(id, request.getSegmento());
        publisher.publishEvent(AuditEvent.of(EventType.CUSTOMER_UPDATED, authentication.getName(),
                Map.of("customerId", String.valueOf(id), "segmento",
                        request.getSegmento() == null ? "AUTOMATICO" : request.getSegmento())));
        return ResponseEntity.ok(atencaoEnricher.cliente(
                converter.toResponse(crmUseCase.getCustomerSummary(updated.id()))));
    }

    @Operation(summary = "Recalcula o segmento de toda a base agora (V183)",
            description = "O job roda todo dia às 03:30; isto é para não esperar. Clientes com segmento manual ficam "
                    + "de fora. Devolve quantos foram regravados.")
    @PostMapping("/segmentos/recalcular")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_MANAGE')")
    public ResponseEntity<Map<String, Integer>> recalculateSegments(Authentication authentication) {
        int updated = crmUseCase.recalculateSegments();
        return ResponseEntity.ok(Map.of("updated", updated));
    }

    private static CustomerFilter filter(String search, List<CustomerStage> estagio, List<String> segmento,
            List<String> origem, List<Long> tagId, String sort, String direction) {
        Boolean ascending = null;
        if (direction != null && !direction.isBlank()) {
            if (!direction.equalsIgnoreCase("ASC") && !direction.equalsIgnoreCase("DESC")) {
                throw new InvalidCustomerFilterException("direction", "use ASC ou DESC");
            }
            ascending = direction.equalsIgnoreCase("ASC");
        }
        return new CustomerFilter(search, estagio, segmento, origem, tagId, sort, ascending);
    }

    /** Filtro e ordem por dado que o usuário não pode ver são ignorados, não recusados (V231). */
    static CustomerFilter permitido(CustomerFilter filter, Authentication authentication) {
        CustomerFilter out = filter;
        if (!ClienteAtencaoController.podeVer(authentication)) {
            out = out.comAtencao(null).comCriterios(out.criterios().semDeOlho());
        }
        if (!verFiado(authentication)) {
            out = out.comCriterios(out.criterios().semFiado());
            out = CustomerFilter.SORT_FIADO.contains(out.sort()) ? out.comOrdemPadrao() : out;
            out = semOportunidade(out, Oportunidade.FIADO_VENCIDO);
        }
        if (!verCashback(authentication)) {
            out = out.comCriterios(out.criterios().semCashback());
            out = CustomerFilter.SORT_CASHBACK.contains(out.sort()) ? out.comOrdemPadrao() : out;
            out = semOportunidade(out, Oportunidade.CASHBACK_PARADO);
        }
        return out;
    }

    /** Ignorar esta devolveria a base inteira numa tela feita para mandar mensagem: sem a permissão, vem vazia. */
    private static CustomerFilter semOportunidade(CustomerFilter filter, Oportunidade proibida) {
        return filter.oportunidade() != null && filter.oportunidade().tipo() == proibida
                ? filter.comCriterios(filter.criterios().comIds(List.of())) : filter;
    }

    private com.cernecommerce.core.ports.in.SegmentoSalvoUseCase segmentosSalvos;

    /** Fatia E. Setter para não multiplicar construtores. */
    @org.springframework.beans.factory.annotation.Autowired
    void setSegmentosSalvos(com.cernecommerce.core.ports.in.SegmentoSalvoUseCase segmentosSalvos) {
        this.segmentosSalvos = segmentosSalvos;
    }

    /** Só os clientes do segmento, além do que o filtro já pede. */
    private CustomerFilter doSegmento(CustomerFilter filter, Long segmentoSalvoId, Authentication authentication) {
        if (segmentoSalvoId == null) {
            return filter;
        }
        List<Long> doSegmento = segmentosSalvos.clientes(segmentoSalvoId, f -> permitido(f, authentication))
                .orElseThrow(() -> new InvalidCustomerFilterException("segmentoSalvoId",
                        "segmento " + segmentoSalvoId + " não existe"));
        List<Long> pedidos = filter.criterios().ids();
        if (pedidos != null) {
            doSegmento = doSegmento.stream().filter(new java.util.HashSet<>(pedidos)::contains).toList();
        }
        return filter.comCriterios(filter.criterios().comIds(doSegmento));
    }

    private static boolean verFiado(Authentication authentication) {
        return AuthUtils.hasAuthority(authentication, "RECEIVABLE_READ");
    }

    private static boolean verCashback(Authentication authentication) {
        return AuthUtils.hasAuthority(authentication, "CASHBACK_READ");
    }

    @Operation(summary = "Origens e cidades em uso no cadastro, para os filtros da lista (CRM-F015)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/customers/filtros")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_READ')")
    public ResponseEntity<ClienteFiltros> listCustomerFilterValues() {
        return ResponseEntity.ok(crmUseCase.listCustomerFilterValues());
    }

    private static CrmUseCase.CustomerExtras extras(CustomerRequest request) {
        return new CrmUseCase.CustomerExtras(request.getCidade(), request.getAvatarUrl(),
                Aniversario.de(request.getAniversarioDia(), request.getAniversarioMes()), request.getAceitaMensagens());
    }

    @Operation(summary = "Exporta a listagem de clientes em CSV — não paginado, mesmos filtros e ordem de listCustomers",
            description = "`ids` (repetível, até 1000) exporta só os clientes escolhidos.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK", content = @Content(mediaType = "text/csv")),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/customers/export")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_EXPORT')")
    public ResponseEntity<byte[]> exportCustomersCsv(@RequestParam(required = false) String search,
            @RequestParam(required = false) List<CustomerStage> estagio,
            @RequestParam(required = false) List<String> segmento,
            @RequestParam(required = false) List<String> origem,
            @RequestParam(required = false) List<Long> tagId,
            @RequestParam(required = false) List<com.cernecommerce.core.domain.model.crm.NivelAtencao> atencao,
            @RequestParam(required = false) String sort,
            @RequestParam(required = false) String direction,
            @org.springdoc.core.annotations.ParameterObject ClienteListaParams criterios,
            @RequestParam(required = false) Long segmentoSalvoId,
            @RequestParam(required = false) String oportunidade,
            @RequestParam(required = false) String aniversario,
            @RequestParam(required = false) List<String> ids,
            Authentication authentication) {
        List<Customer> customers = crmUseCase.listCustomersForExport(doSegmento(permitido(
                filter(search, estagio, segmento, origem, tagId, sort, direction).comAtencao(atencao)
                        .comCriterios(ClienteFiltroParser.parse(criterios)
                                .comIds(ClienteFiltroParser.idsDoExport(ids)))
                        .comOportunidade(FiltroOportunidade.de(oportunidade, aniversario, sort)), authentication),
                segmentoSalvoId,
                authentication));
        String csv = csvConverter.toCsv(customers);
        byte[] body = withUtf8Bom(csv);
        publisher.publishEvent(AuditEvent.of(EventType.CUSTOMER_LIST_EXPORTED,
                authentication.getName(), Map.of("search", search == null ? "" : search, "count", String.valueOf(customers.size()))));
        return ResponseEntity.ok()
                .contentType(new MediaType("text", "csv", StandardCharsets.UTF_8))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename("clientes.csv", StandardCharsets.UTF_8).build().toString())
                .body(body);
    }

    /** Prefixo BOM UTF-8 — evita acentos quebrados ao abrir o CSV no Excel. */
    private byte[] withUtf8Bom(String csv) {
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            out.write(0xEF);
            out.write(0xBB);
            out.write(0xBF);
            out.write(csv.getBytes(StandardCharsets.UTF_8));
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    @Operation(summary = "Cria uma nota para o cliente")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Criada", content = @Content(schema = @Schema(implementation = CustomerNoteResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PostMapping("/customers/{id}/notes")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_MANAGE')")
    public ResponseEntity<CustomerNoteResponseDTO> addNote(@PathVariable Long id,
            @Valid @RequestBody CustomerNoteRequest request, Authentication authentication) {
        CustomerNote created = crmUseCase.addNote(id, authentication.getName(), request.getTexto());
        publisher.publishEvent(AuditEvent.of(EventType.CUSTOMER_NOTE_ADDED,
                authentication.getName(), Map.of("customerId", String.valueOf(id))));
        return ResponseEntity.created(URI.create("/crm/customers/" + id + "/notes/" + created.id()))
                .body(noteConverter.toResponse(created));
    }

    @Operation(summary = "Cria uma nota com anexos (multipart, V183)",
            description = "Partes: `texto` (obrigatório) e `anexos` (0 a 5 arquivos, até 5 MB cada; PDF, PNG, JPG, "
                    + "WEBP, GIF, TXT, CSV, DOC/DOCX, XLS/XLSX). Arquivo recusado: 400 INVALID_NOTE_ATTACHMENT e "
                    + "nada é gravado. O corpo inteiro da requisição tem teto de 6 MB.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Criada", content = @Content(schema = @Schema(implementation = CustomerNoteResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "Texto vazio ou anexo recusado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado", content = @Content),
            @ApiResponse(responseCode = "413", description = "Requisição acima de 6 MB", content = @Content)
    })
    @PostMapping(value = "/customers/{id}/notes", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_MANAGE')")
    public ResponseEntity<CustomerNoteResponseDTO> addNoteWithAttachments(@PathVariable Long id,
            @RequestPart("texto") String texto,
            @RequestPart(value = "anexos", required = false) List<org.springframework.web.multipart.MultipartFile> anexos,
            Authentication authentication) {
        if (texto == null || texto.isBlank()) {
            throw new IllegalArgumentException("texto é obrigatório");
        }
        List<CrmUseCase.NewNoteAttachment> files = new java.util.ArrayList<>();
        for (org.springframework.web.multipart.MultipartFile file : anexos == null ? List.<org.springframework.web.multipart.MultipartFile>of() : anexos) {
            try {
                files.add(new CrmUseCase.NewNoteAttachment(file.getOriginalFilename(), file.getBytes()));
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        CustomerNote created = crmUseCase.addNote(id, authentication.getName(), texto.trim(), files);
        publisher.publishEvent(AuditEvent.of(EventType.CUSTOMER_NOTE_ADDED,
                authentication.getName(), Map.of("customerId", String.valueOf(id),
                        "anexos", String.valueOf(files.size()))));
        return ResponseEntity.created(URI.create("/crm/customers/" + id + "/notes/" + created.id()))
                .body(noteConverter.toResponse(created));
    }

    @Operation(summary = "Lista as notas de um cliente, paginadas, mais recentes primeiro",
            description = "V183 — devolve página (antes era a lista inteira). Cada nota traz seus anexos.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/customers/{id}/notes")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_READ')")
    public ResponseEntity<PageResult<CustomerNoteResponseDTO>> listNotes(@PathVariable Long id,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        PageResult<CustomerNote> result = crmUseCase.listNotes(id, Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return ResponseEntity.ok(new PageResult<>(result.content().stream().map(noteConverter::toResponse).toList(),
                result.page(), result.size(), result.totalElements(), result.totalPages()));
    }

    @Operation(summary = "Baixa um anexo de nota (V183)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "O arquivo", content = @Content(
                    mediaType = "application/octet-stream",
                    schema = @io.swagger.v3.oas.annotations.media.Schema(type = "string", format = "binary"))),
            @ApiResponse(responseCode = "404", description = "Cliente, nota ou anexo não encontrado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/customers/{id}/notes/{noteId}/anexos/{anexoId}")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_READ')")
    public ResponseEntity<org.springframework.core.io.Resource> downloadNoteAttachment(@PathVariable Long id,
            @PathVariable Long noteId, @PathVariable Long anexoId) {
        CrmUseCase.NoteAttachmentContent content = crmUseCase.loadNoteAttachment(id, noteId, anexoId);
        // Imagem e PDF abrem no navegador; o resto baixa. nosniff: o tipo é o que o servidor decidiu.
        boolean inline = content.attachment().contentType().startsWith("image/")
                || content.attachment().contentType().equals("application/pdf");
        ContentDisposition disposition = (inline ? ContentDisposition.inline() : ContentDisposition.attachment())
                .filename(content.attachment().nomeArquivo(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(content.attachment().contentType()))
                .contentLength(content.attachment().tamanho())
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .header("X-Content-Type-Options", "nosniff")
                .body(new org.springframework.core.io.InputStreamResource(content.stream()));
    }

    /**
     * @deprecated Sempre vazio. O histórico de pedidos do cliente é {@code GET /orders?customerId=}, que é
     * paginado e tipado; o admin já usa aquele. Mantido só para não quebrar o client gerado.
     */
    @Deprecated(since = "2026-11")
    @Operation(summary = "DEPRECADO — histórico de pedidos do cliente (sempre vazio)", deprecated = true,
            description = "Use GET /orders?customerId={id}&page=&size=.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK — sempre lista vazia por enquanto"),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/customers/{id}/orders")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_READ')")
    public ResponseEntity<List<Object>> listOrders(@PathVariable Long id) {
        crmUseCase.findCustomerById(id);
        return ResponseEntity.ok(List.of());
    }

    @Operation(summary = "Extrato de cashback do cliente, paginado",
            description = "V183 — devolve página (antes eram as 100 mais recentes): EARNED, REDEEMED, REVERSED e "
                    + "EXPIRED, mais recentes primeiro.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/customers/{id}/cashback")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_READ')")
    public ResponseEntity<PageResult<CashbackEntryResponseDTO>> listCashback(@PathVariable Long id,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        crmUseCase.findCustomerById(id);
        PageResult<com.cernecommerce.core.domain.model.cashback.CashbackEntry> result =
                cashbackUseCase.listCustomerEntries(id, Math.max(page, 0), Math.min(Math.max(size, 1), 100));
        return ResponseEntity.ok(new PageResult<>(result.content().stream().map(cashbackConverter::toResponse).toList(),
                result.page(), result.size(), result.totalElements(), result.totalPages()));
    }

    @Operation(summary = "Revoga um ganho de cashback do cliente",
            description = "Grava um REVERSED apontando para o ganho (`reversesEntryId`), como no reembolso; nada é "
                    + "apagado. Só um EARNED ainda não revertido/expirado. Body opcional `{ motivo }` (3 a 200), "
                    + "guardado em `revokeReason`. Auditado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "O lançamento de estorno criado"),
            @ApiResponse(responseCode = "404", description = "Cliente ou lançamento não encontrado (CASHBACK_ENTRY_NOT_FOUND)", content = @Content),
            @ApiResponse(responseCode = "409", description = "CASHBACK_ENTRY_NOT_REVOCABLE: não é um ganho ou já foi anulado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PostMapping("/customers/{id}/cashback/{entryId}/revoke")
    @PreAuthorize("hasAuthority('CASHBACK_ADJUST')")
    public ResponseEntity<CashbackEntryResponseDTO> revokeCashback(@PathVariable Long id, @PathVariable Long entryId,
            @Valid @RequestBody(required = false) RevogarCashbackItemRequest request, Authentication authentication) {
        String motivo = request == null || request.motivo() == null || request.motivo().isBlank() ? null
                : request.motivo().strip();
        var reversal = cashbackUseCase.revokeEntry(id, entryId, motivo);
        Map<String, Object> detalhes = new java.util.HashMap<>(Map.of("customerId", String.valueOf(id),
                "action", "CASHBACK_REVOKED", "entryId", String.valueOf(entryId),
                "amount", reversal.amount().negate().toPlainString()));
        if (motivo != null) {
            detalhes.put("motivo", motivo);
        }
        publisher.publishEvent(AuditEvent.of(EventType.CUSTOMER_UPDATED, authentication.getName(), detalhes));
        return ResponseEntity.ok(cashbackConverter.toResponse(reversal));
    }

    @Operation(summary = "Extrato de cashback agrupado por pedido e tipo (fatia C do CRM)",
            description = "Uma linha por pedido e tipo de lançamento (EARNED, REDEEMED, REVERSED, EXPIRED, "
                    + "REDEMPTION_REVERSED); lançamento sem pedido fica em linha própria. Do mais recente ao mais "
                    + "antigo. `total` com sinal; o do EARNED é o ganho original, mesmo já estornado (o estorno vem "
                    + "na linha REVERSED, com o `motivo` da revogação). `revogavel` = ganho com item ainda não anulado. "
                    + "`tipo` repetível ou com vírgula; inválido: 400 INVALID_FILTER. Sem CASHBACK_READ, página vazia.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "400", description = "INVALID_FILTER — `tipo` inválido", content = @Content),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado ou excluído", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/customers/{id}/cashback/por-pedido")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_READ')")
    public ResponseEntity<PageResult<CashbackPorPedido>> getCashbackPorPedido(@PathVariable Long id,
            @RequestParam(required = false) List<String> tipo, @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size, Authentication authentication) {
        java.util.Set<String> tipos = tiposDeCashback(tipo);
        int pagina = Math.max(page, 0);
        int tamanho = Math.min(Math.max(size, 1), 100);
        if (!verCashback(authentication)) {
            crmUseCase.findCustomerById(id);
            return ResponseEntity.ok(new PageResult<>(List.of(), pagina, tamanho, 0, 0));
        }
        return ResponseEntity.ok(crmUseCase.getCashbackPorPedido(id, tipos, pagina, tamanho));
    }

    @Operation(summary = "Revoga todo o cashback ainda vivo de um pedido (fatia C do CRM)",
            description = "Grava um REVERSED para cada ganho do pedido ainda não anulado, com o `motivo` (3 a 200), "
                    + "tudo ou nada. Estorna o valor cheio, mesmo o já resgatado, como a revogação por item. Devolve "
                    + "o total revogado e o saldo disponível depois. Auditado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Total revogado e saldo"),
            @ApiResponse(responseCode = "400", description = "Motivo ausente, curto ou longo", content = @Content),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado ou excluído", content = @Content),
            @ApiResponse(responseCode = "409", description = "CASHBACK_ENTRY_NOT_REVOCABLE: o pedido não tem ganho vivo "
                    + "desse cliente", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PostMapping("/customers/{id}/cashback/por-pedido/{orderId}/revoke")
    @PreAuthorize("hasAuthority('CASHBACK_ADJUST')")
    public ResponseEntity<CashbackUseCase.RevogacaoPedido> revokeCashbackDoPedido(@PathVariable Long id,
            @PathVariable Long orderId, @Valid @RequestBody RevogarCashbackPedidoRequest request,
            Authentication authentication) {
        String motivo = request.motivo().strip();
        CashbackUseCase.RevogacaoPedido resultado = cashbackUseCase.revokeOrder(id, orderId, motivo);
        publisher.publishEvent(AuditEvent.of(EventType.CUSTOMER_UPDATED, authentication.getName(),
                Map.of("customerId", String.valueOf(id), "action", "CASHBACK_ORDER_REVOKED",
                        "orderId", String.valueOf(orderId), "amount", resultado.total().toPlainString(),
                        "motivo", motivo)));
        return ResponseEntity.ok(resultado);
    }

    @Operation(summary = "Cashback por mês da loja (fatia C do CRM)",
            description = "Sempre `meses` linhas (1 a 36, padrão 12), do mês mais antigo ao atual, no fuso da loja. "
                    + "`ganho` = ganhos lançados no mês; `usado` = resgatado menos o resgate devolvido; `expirado` = "
                    + "o que venceu. O estorno de ganho (REVERSED) não entra. Sem CASHBACK_READ, lista vazia.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "400", description = "INVALID_FILTER — `meses` fora de 1 a 36",
                    content = @Content),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado ou excluído", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/customers/{id}/cashback/por-mes")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_READ')")
    public ResponseEntity<List<CashbackPorMes>> getCashbackPorMes(@PathVariable Long id,
            @RequestParam(defaultValue = "12") int meses, Authentication authentication) {
        if (meses < 1 || meses > CashbackPorMes.MESES_MAX) {
            throw new InvalidCustomerFilterException("meses", "use de 1 a " + CashbackPorMes.MESES_MAX);
        }
        if (!verCashback(authentication)) {
            crmUseCase.findCustomerById(id);
            return ResponseEntity.ok(List.of());
        }
        return ResponseEntity.ok(crmUseCase.getCashbackPorMes(id, meses));
    }

    private static final java.util.Set<String> TIPOS_CASHBACK = java.util.Arrays.stream(
            com.cernecommerce.core.domain.model.cashback.CashbackEntryType.values()).map(Enum::name)
            .collect(java.util.stream.Collectors.toUnmodifiableSet());

    /** Os tipos de lançamento pedidos; vazio = todos. */
    private static java.util.Set<String> tiposDeCashback(List<String> pedidos) {
        java.util.Set<String> tipos = new java.util.HashSet<>();
        if (pedidos == null) {
            return tipos;
        }
        for (String valor : pedidos) {
            for (String v : valor.split(",")) {
                String tipo = v.trim().toUpperCase(java.util.Locale.ROOT);
                if (tipo.isEmpty()) {
                    continue;
                }
                if (!TIPOS_CASHBACK.contains(tipo)) {
                    throw new InvalidCustomerFilterException("tipo",
                            "use EARNED, REDEEMED, REVERSED, EXPIRED ou REDEMPTION_REVERSED");
                }
                tipos.add(tipo);
            }
        }
        return tipos;
    }

    @Operation(summary = "Desbloqueia o resgate antecipado do cashback do cliente",
            description = "Tudo o que está em carência passa a disponível agora (o vencimento não muda). Devolve o "
                    + "saldo depois da liberação. Auditado.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Saldo depois da liberação"),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PostMapping("/customers/{id}/cashback/unlock-early-redeem")
    @PreAuthorize("hasAuthority('CASHBACK_ADJUST')")
    public ResponseEntity<com.cernecommerce.core.domain.model.cashback.CashbackBalance> unlockEarlyRedeem(
            @PathVariable Long id, Authentication authentication) {
        var balance = cashbackUseCase.releasePending(id);
        publisher.publishEvent(AuditEvent.of(EventType.CUSTOMER_UPDATED, authentication.getName(),
                Map.of("customerId", String.valueOf(id), "action", "CASHBACK_EARLY_REDEEM_UNLOCKED")));
        return ResponseEntity.ok(balance);
    }

    @Operation(summary = "Move o cliente para um novo estágio no Kanban de atendimento")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK", content = @Content(schema = @Schema(implementation = CustomerResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado", content = @Content),
            @ApiResponse(responseCode = "400", description = "Estágio igual ao atual", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PatchMapping("/customers/{id}/estagio")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_MANAGE')")
    public ResponseEntity<CustomerResponseDTO> moveStage(@PathVariable Long id,
            @Valid @RequestBody CustomerStageRequest request, Authentication authentication) {
        Customer updated = crmUseCase.moveStage(id, request.getEstagio(), authentication.getName());
        publisher.publishEvent(AuditEvent.of(EventType.CUSTOMER_STAGE_CHANGED,
                authentication.getName(),
                Map.of("customerId", String.valueOf(id), "estagio", request.getEstagio().name())));
        List<String> tagNomes = crmUseCase.listCustomerTags(id).stream()
                .map(com.cernecommerce.core.domain.model.crm.Tag::nome).toList();
        return ResponseEntity.ok(atencaoEnricher.cliente(converter.toResponse(updated, tagNomes)));
    }

    @Operation(summary = "Lista a trilha de transições de estágio de um cliente, mais recentes primeiro")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/customers/{id}/estagio/historico")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_READ')")
    public ResponseEntity<List<StageTransitionResponseDTO>> listStageHistory(@PathVariable Long id) {
        List<StageTransitionResponseDTO> response = crmUseCase.listStageHistory(id).stream()
                .map(stageConverter::toResponse).toList();
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Agrega métricas do CRM para o dashboard overview")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/dashboard/overview")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_READ')")
    public ResponseEntity<CrmDashboardResponseDTO> getDashboardOverview() {
        CrmDashboardOverview overview = crmUseCase.getDashboardOverview();
        CrmDashboardResponseDTO response = new CrmDashboardResponseDTO();
        response.setTotalClientes(overview.totalClientes());
        response.setClientesAtivos(overview.clientesAtivos());
        response.setLtvMedio(overview.ltvMedio());
        response.setDisparosWhatsappMes(overview.disparosWhatsappMes());
        response.setPorSegmento(overview.porSegmento());
        response.setPorEstagio(overview.porEstagio());
        response.setCashbackEmAberto(overview.cashbackEmAberto());
        response.setPorSegmentoRfm(overview.porSegmentoRfm());
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Cria uma tag")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Criada", content = @Content(schema = @Schema(implementation = TagResponseDTO.class))),
            @ApiResponse(responseCode = "409", description = "Nome já cadastrado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PostMapping("/tags")
    @PreAuthorize("hasAnyAuthority('CRM_CUSTOMER_MANAGE', 'CRM_CUSTOMER_VIP_MANAGE')")
    public ResponseEntity<TagResponseDTO> createTag(@Valid @RequestBody TagRequest request,
            Authentication authentication) {
        com.cernecommerce.core.domain.model.crm.Tag created = crmUseCase.createTag(request.getNome(),
                onlyVipTag(authentication));
        publisher.publishEvent(AuditEvent.of(EventType.TAG_CREATED,
                authentication.getName(), Map.of("tagId", String.valueOf(created.id()))));
        return ResponseEntity.created(URI.create("/crm/tags/" + created.id()))
                .body(tagConverter.toResponse(created));
    }

    @Operation(summary = "Lista todas as tags com a contagem de clientes associados a cada uma")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/tags")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_READ')")
    public ResponseEntity<List<TagSummaryResponseDTO>> listTags() {
        List<TagSummaryResponseDTO> response = crmUseCase.listTags().stream()
                .map(tagConverter::toResponse).toList();
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Remove uma tag e todas as suas associações")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Removida"),
            @ApiResponse(responseCode = "404", description = "Tag não encontrada", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @DeleteMapping("/tags/{id}")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_MANAGE')")
    public ResponseEntity<Void> deleteTag(@PathVariable Long id, Authentication authentication) {
        crmUseCase.deleteTag(id);
        publisher.publishEvent(AuditEvent.of(EventType.TAG_DELETED,
                authentication.getName(), Map.of("tagId", String.valueOf(id))));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Associa uma tag a um cliente")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Associada"),
            @ApiResponse(responseCode = "404", description = "Cliente ou tag não encontrados", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PostMapping("/customers/{id}/tags")
    @PreAuthorize("hasAnyAuthority('CRM_CUSTOMER_MANAGE', 'CRM_CUSTOMER_VIP_MANAGE')")
    public ResponseEntity<Void> addTagToCustomer(@PathVariable Long id,
            @Valid @RequestBody AssociateTagRequest request, Authentication authentication) {
        crmUseCase.addTagToCustomer(id, request.getTagId(), onlyVipTag(authentication));
        publisher.publishEvent(AuditEvent.of(EventType.CUSTOMER_TAG_ADDED,
                authentication.getName(),
                Map.of("customerId", String.valueOf(id), "tagId", String.valueOf(request.getTagId()))));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Remove a associação entre um cliente e uma tag")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Removida"),
            @ApiResponse(responseCode = "404", description = "Cliente ou tag não encontrados", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @DeleteMapping("/customers/{id}/tags/{tagId}")
    @PreAuthorize("hasAnyAuthority('CRM_CUSTOMER_MANAGE', 'CRM_CUSTOMER_VIP_MANAGE')")
    public ResponseEntity<Void> removeTagFromCustomer(@PathVariable Long id, @PathVariable Long tagId,
            Authentication authentication) {
        crmUseCase.removeTagFromCustomer(id, tagId, onlyVipTag(authentication));
        publisher.publishEvent(AuditEvent.of(EventType.CUSTOMER_TAG_REMOVED,
                authentication.getName(),
                Map.of("customerId", String.valueOf(id), "tagId", String.valueOf(tagId))));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Põe ou tira uma tag de vários clientes (CRM-F015)",
            description = "Até 500 por vez. Idempotente: quem já está como pedido, não existe ou foi excluído conta em "
                    + "`ignorados`. Mesma permissão da tag individual: com CRM_CUSTOMER_VIP_MANAGE, só a tag VIP.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "400", description = "Lista vazia ou com mais de 500", content = @Content),
            @ApiResponse(responseCode = "404", description = "Tag não encontrada", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão, ou TAG_NOT_ALLOWED", content = @Content)
    })
    @PostMapping("/customers/tags/bulk")
    @PreAuthorize("hasAnyAuthority('CRM_CUSTOMER_MANAGE', 'CRM_CUSTOMER_VIP_MANAGE')")
    public ResponseEntity<TagEmLoteResultado> changeTagInBulk(@Valid @RequestBody BulkTagRequest request,
            Authentication authentication) {
        boolean adicionar = request.acao() == BulkTagRequest.Acao.ADICIONAR;
        TagEmLoteResultado resultado = crmUseCase.changeTagInBulk(request.customerIds(), request.tagId(), adicionar,
                onlyVipTag(authentication));
        publisher.publishEvent(AuditEvent.of(
                adicionar ? EventType.CUSTOMER_TAG_ADDED : EventType.CUSTOMER_TAG_REMOVED, authentication.getName(),
                Map.of("tagId", String.valueOf(request.tagId()), "customerIds", request.customerIds().toString(),
                        "alterados", String.valueOf(resultado.alterados()))));
        return ResponseEntity.ok(resultado);
    }

    @Operation(summary = "Lista as tags associadas a um cliente")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "404", description = "Cliente não encontrado", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/customers/{id}/tags")
    @PreAuthorize("hasAuthority('CRM_CUSTOMER_READ')")
    public ResponseEntity<List<TagResponseDTO>> listCustomerTags(@PathVariable Long id) {
        List<TagResponseDTO> response = crmUseCase.listCustomerTags(id).stream()
                .map(tagConverter::toResponse).toList();
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Cria uma automação de campanha (ativa por padrão)",
            description = "O segredo de webhookHeaders é cifrado em repouso e nunca volta — só authLast4.")
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Criada", content = @Content(schema = @Schema(implementation = CampaignAutomationResponseDTO.class))),
            @ApiResponse(responseCode = "400", description = "INVALID_AUTOMATION — destino sem o campo que exige, evento ausente...", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PostMapping("/automacoes")
    @PreAuthorize("hasAuthority('AUTOMATION_MANAGE')")
    public ResponseEntity<CampaignAutomationResponseDTO> createAutomation(
            @Valid @RequestBody CampaignAutomationRequest request, Authentication authentication) {
        CampaignAutomation created = crmUseCase.createAutomation(new CrmUseCase.AutomationCommand(
                request.getNome(), request.getGatilho(), request.getEvento(), request.getSegmentoAlvo(),
                request.getCanal(), request.getTemplate(), request.getDestino(), request.getWebhookUrl(),
                request.getWorkflowPath(), request.getWhatsappTemplate(), request.getWhatsappIdioma(),
                request.getAuthTipo(), request.getAuthHeaderNome(), request.getWebhookHeaders(),
                request.getMetadados(), request.getSegmentoSalvoId()));
        publisher.publishEvent(AuditEvent.of(EventType.CAMPAIGN_AUTOMATION_CREATED,
                authentication.getName(), Map.of("automationId", String.valueOf(created.id()))));
        return ResponseEntity.created(URI.create("/crm/automacoes/" + created.id()))
                .body(campaignConverter.toResponse(created));
    }

    @Operation(summary = "Atualiza todos os campos editáveis de uma automação existente",
            description = "webhookHeaders ausente mantém o segredo salvo; {} remove.")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK", content = @Content(schema = @Schema(implementation = CampaignAutomationResponseDTO.class))),
            @ApiResponse(responseCode = "404", description = "Automação não encontrada", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PutMapping("/automacoes/{id}")
    @PreAuthorize("hasAuthority('AUTOMATION_MANAGE')")
    public ResponseEntity<CampaignAutomationResponseDTO> updateAutomation(@PathVariable Long id,
            @Valid @RequestBody UpdateCampaignAutomationRequest request, Authentication authentication) {
        CampaignAutomation updated = crmUseCase.updateAutomation(id, new CrmUseCase.AutomationCommand(
                request.getNome(), request.getGatilho(), request.getEvento(), request.getSegmentoAlvo(),
                request.getCanal(), request.getTemplate(), request.getDestino(), request.getWebhookUrl(),
                request.getWorkflowPath(), request.getWhatsappTemplate(), request.getWhatsappIdioma(),
                request.getAuthTipo(), request.getAuthHeaderNome(), request.getWebhookHeaders(),
                request.getMetadados(), request.getSegmentoSalvoId()));
        publisher.publishEvent(AuditEvent.of(EventType.CAMPAIGN_AUTOMATION_UPDATED,
                authentication.getName(), Map.of("automationId", String.valueOf(id))));
        return ResponseEntity.ok(campaignConverter.toResponse(updated));
    }

    @Operation(summary = "Lista todas as automações de campanha")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/automacoes")
    @PreAuthorize("hasAnyAuthority('AUTOMATION_MANAGE', 'CRM_CUSTOMER_READ')")
    public ResponseEntity<List<CampaignAutomationResponseDTO>> listAutomations() {
        List<CampaignAutomationResponseDTO> response = crmUseCase.listAutomations().stream()
                .map(campaignConverter::toResponse).toList();
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Ativa ou desativa uma automação")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "404", description = "Automação não encontrada", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PatchMapping("/automacoes/{id}/ativa")
    @PreAuthorize("hasAuthority('AUTOMATION_MANAGE')")
    public ResponseEntity<CampaignAutomationResponseDTO> setAutomationActive(@PathVariable Long id,
            @Valid @RequestBody CampaignActiveRequest request, Authentication authentication) {
        CampaignAutomation updated = crmUseCase.setAutomationActive(id, request.getAtiva());
        publisher.publishEvent(AuditEvent.of(EventType.CAMPAIGN_AUTOMATION_TOGGLED,
                authentication.getName(),
                Map.of("automationId", String.valueOf(id), "ativa", String.valueOf(request.getAtiva()))));
        return ResponseEntity.ok(campaignConverter.toResponse(updated));
    }

    @Operation(summary = "Remove uma automação e seu log de disparos")
    @ApiResponses({
            @ApiResponse(responseCode = "204", description = "Removida"),
            @ApiResponse(responseCode = "404", description = "Automação não encontrada", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @DeleteMapping("/automacoes/{id}")
    @PreAuthorize("hasAuthority('AUTOMATION_MANAGE')")
    public ResponseEntity<Void> deleteAutomation(@PathVariable Long id, Authentication authentication) {
        crmUseCase.deleteAutomation(id);
        publisher.publishEvent(AuditEvent.of(EventType.CAMPAIGN_AUTOMATION_DELETED,
                authentication.getName(), Map.of("automationId", String.valueOf(id))));
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Dispara uma automação manualmente — cria log por cliente-alvo; envia de verdade um "
            + "POST ao webhook quando configurado, senão mantém o log em PENDENTE_INTEGRACAO (ver F008)")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "404", description = "Automação não encontrada", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PostMapping("/automacoes/{id}/disparar")
    @PreAuthorize("hasAuthority('AUTOMATION_MANAGE')")
    public ResponseEntity<List<CampaignLogResponseDTO>> dispatchAutomation(@PathVariable Long id,
            Authentication authentication) {
        List<CampaignLogEntry> entries = crmUseCase.dispatchAutomation(id);
        publisher.publishEvent(AuditEvent.of(EventType.CAMPAIGN_AUTOMATION_DISPATCHED,
                authentication.getName(),
                Map.of("automationId", String.valueOf(id), "clientesAlvo", String.valueOf(entries.size()))));
        List<CampaignLogResponseDTO> response = entries.stream().map(campaignConverter::toResponse).toList();
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Dispara um payload de teste para o webhook configurado, com um cliente fictício — não "
            + "persiste log")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "400", description = "Automação sem webhookUrl configurado", content = @Content),
            @ApiResponse(responseCode = "404", description = "Automação não encontrada", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @PostMapping("/automacoes/{id}/testar")
    @PreAuthorize("hasAuthority('AUTOMATION_MANAGE')")
    public ResponseEntity<WebhookTestResultResponseDTO> testAutomation(@PathVariable Long id,
            Authentication authentication) {
        WebhookTestResult result = crmUseCase.testAutomation(id);
        publisher.publishEvent(AuditEvent.of(EventType.CAMPAIGN_AUTOMATION_TESTED,
                authentication.getName(), Map.of("automationId", String.valueOf(id))));
        return ResponseEntity.ok(campaignConverter.toResponse(result));
    }

    @Operation(summary = "Lista o log de disparos de uma automação, mais recentes primeiro")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "404", description = "Automação não encontrada", content = @Content),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/automacoes/{id}/log")
    @PreAuthorize("hasAuthority('AUTOMATION_MANAGE')")
    public ResponseEntity<List<CampaignLogResponseDTO>> listAutomationLog(@PathVariable Long id) {
        List<CampaignLogResponseDTO> response = crmUseCase.listAutomationLog(id).stream()
                .map(campaignConverter::toResponse).toList();
        return ResponseEntity.ok(response);
    }

    @Operation(summary = "Status de conexão dos canais de envio (WhatsApp/E-mail) — badge da tela Automações")
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "OK"),
            @ApiResponse(responseCode = "403", description = "Sem permissão", content = @Content)
    })
    @GetMapping("/canais/status")
    @PreAuthorize("hasAnyAuthority('CRM_CUSTOMER_READ', 'AUTOMATION_MANAGE')")
    public ResponseEntity<List<ChannelStatusResponseDTO>> getChannelStatus() {
        List<ChannelStatusResponseDTO> response = crmUseCase.getChannelStatus().stream()
                .map(channelStatusConverter::toResponse).toList();
        return ResponseEntity.ok(response);
    }

    /**
     * PDV-F046 — sem {@code CRM_CUSTOMER_MANAGE}, a rota só foi liberada por {@code CRM_CUSTOMER_VIP_MANAGE}:
     * o vendedor mexe apenas na tag VIP (outra tag → 403 {@code TAG_NOT_ALLOWED}).
     */
    private static boolean onlyVipTag(Authentication authentication) {
        return !AuthUtils.hasAuthority(authentication, "CRM_CUSTOMER_MANAGE");
    }
}
