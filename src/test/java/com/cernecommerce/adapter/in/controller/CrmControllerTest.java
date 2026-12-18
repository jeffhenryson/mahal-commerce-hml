package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.core.domain.model.crm.CustomerSummary;
import com.cernecommerce.core.domain.model.crm.CustomerFilter;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.cernecommerce.core.domain.model.crm.AutomationMetadata;
import com.cernecommerce.core.domain.model.crm.AutomationEvent;
import com.cernecommerce.core.domain.model.crm.AutomationDelivery;
import com.cernecommerce.core.domain.model.crm.AutomationAuthType;
import com.cernecommerce.core.domain.exception.crm.InvalidAutomationException;
import com.cernecommerce.adapter.in.converter.CampaignDTOConverter;
import com.cernecommerce.adapter.in.converter.CashbackDTOConverter;
import com.cernecommerce.adapter.in.converter.ChannelStatusDTOConverter;
import com.cernecommerce.adapter.in.converter.CustomerCsvConverter;
import com.cernecommerce.adapter.in.converter.CustomerDTOConverter;
import com.cernecommerce.adapter.in.converter.CustomerNoteDTOConverter;
import com.cernecommerce.adapter.in.converter.StageTransitionDTOConverter;
import com.cernecommerce.adapter.in.converter.TagDTOConverter;
import com.cernecommerce.core.domain.exception.crm.CampaignAutomationNotFoundException;
import com.cernecommerce.core.domain.exception.crm.CustomerNotFoundException;
import com.cernecommerce.core.domain.exception.crm.CustomerAlreadyExistsException;
import com.cernecommerce.core.domain.exception.crm.CustomerUnderageException;
import com.cernecommerce.core.domain.exception.crm.DuplicateTagNameException;
import com.cernecommerce.core.domain.exception.crm.TagNotAllowedException;
import com.cernecommerce.core.domain.exception.crm.TagNotFoundException;
import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.cashback.CashbackBalance;
import com.cernecommerce.core.domain.model.crm.CampaignAutomation;
import com.cernecommerce.core.domain.model.crm.CampaignChannel;
import com.cernecommerce.core.domain.model.crm.CampaignLogEntry;
import com.cernecommerce.core.domain.model.crm.CampaignTrigger;
import com.cernecommerce.core.domain.model.crm.ChannelStatus;
import com.cernecommerce.core.domain.model.crm.ChannelType;
import com.cernecommerce.core.domain.model.crm.CrmDashboardOverview;
import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.crm.CustomerMatch;
import com.cernecommerce.core.domain.model.crm.CustomerMatchField;
import com.cernecommerce.core.domain.model.crm.CustomerNote;
import com.cernecommerce.core.domain.model.crm.CustomerStage;
import com.cernecommerce.core.domain.model.crm.StageTransition;
import com.cernecommerce.core.domain.model.crm.Tag;
import com.cernecommerce.core.domain.model.crm.TagSummary;
import com.cernecommerce.core.ports.in.CashbackUseCase;
import com.cernecommerce.core.ports.in.ReceivableUseCase;
import com.cernecommerce.core.ports.in.CrmUseCase;
import com.cernecommerce.infra.handler.GlobalExceptionHandler;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class CrmControllerTest {

    private MockMvc mockMvc;
    private CrmUseCase crmUseCase;
    private CashbackUseCase cashbackUseCase;
    private com.cernecommerce.core.ports.in.CustomerDeletionUseCase customerDeletionUseCase;
    private ApplicationEventPublisher publisher;

    private static final UsernamePasswordAuthenticationToken AUTH =
            new UsernamePasswordAuthenticationToken("admin", null,
                    List.of(new SimpleGrantedAuthority("CRM_CUSTOMER_MANAGE")));

    /** PDV-F046 — o vendedor: só a permissão de VIP. */
    private static final UsernamePasswordAuthenticationToken VENDEDOR =
            new UsernamePasswordAuthenticationToken("vendedor", null,
                    List.of(new SimpleGrantedAuthority("CRM_CUSTOMER_VIP_MANAGE")));

    @BeforeEach
    void setup() {
        crmUseCase = mock(CrmUseCase.class);
        cashbackUseCase = mock(CashbackUseCase.class);
        ReceivableUseCase receivableUseCase = mock(ReceivableUseCase.class);
        when(receivableUseCase.balance(any())).thenReturn(new ReceivableUseCase.CustomerBalance(
                java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO));
        publisher = mock(ApplicationEventPublisher.class);
        customerDeletionUseCase = mock(com.cernecommerce.core.ports.in.CustomerDeletionUseCase.class);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new CrmController(crmUseCase, cashbackUseCase, receivableUseCase,
                        new CustomerDTOConverter(),
                        new CustomerNoteDTOConverter(), new StageTransitionDTOConverter(),
                        new TagDTOConverter(), new CustomerCsvConverter(), new CampaignDTOConverter(),
                        new ChannelStatusDTOConverter(), new CashbackDTOConverter(), publisher,
                        customerDeletionUseCase, new com.cernecommerce.adapter.in.converter.AtencaoEnricher(
                                mock(com.cernecommerce.core.ports.in.ClienteAtencaoUseCase.class))))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private Customer customer(Long id, String email) {
        return Customer.of(id, "Maria Silva", "11999998888", email, null, null, Instant.now(),
                CustomerStage.NOVO_LEAD);
    }

    private CampaignAutomation automation(Long id, boolean ativa) {
        return CampaignAutomation.of(id, "Boas-vindas", CampaignTrigger.MANUAL, CustomerStage.NOVO_LEAD,
                CampaignChannel.EMAIL, "Ola {nome}", ativa, Instant.now(), null, Map.of());
    }

    private CustomerNote note(Long id, Long customerId) {
        return CustomerNote.of(id, customerId, "admin", "Cliente prefere WhatsApp", Instant.now());
    }

    private StageTransition transition(Long id, Long customerId) {
        return StageTransition.of(id, customerId, CustomerStage.NOVO_LEAD, CustomerStage.EM_ATENDIMENTO, "admin",
                Instant.now());
    }

    // ── V206 — exclusão do perfil (anonimização LGPD) ─────────────────────────

    @Test
    void deleteCustomer_returns_204_andAuditsWithoutPersonalData() throws Exception {
        when(customerDeletionUseCase.deleteCustomer(7L)).thenReturn(true);

        mockMvc.perform(delete("/crm/customers/7").principal(AUTH))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        verify(customerDeletionUseCase).deleteCustomer(7L);
        org.mockito.ArgumentCaptor<Object> event = org.mockito.ArgumentCaptor.forClass(Object.class);
        verify(publisher).publishEvent(event.capture());
        com.cernecommerce.core.domain.event.AuditEvent audit =
                (com.cernecommerce.core.domain.event.AuditEvent) event.getValue();
        org.assertj.core.api.Assertions.assertThat(audit.type())
                .isEqualTo(com.cernecommerce.core.domain.event.AuditEvent.EventType.CUSTOMER_DELETED);
        org.assertj.core.api.Assertions.assertThat(audit.username()).isEqualTo("admin");
        org.assertj.core.api.Assertions.assertThat(audit.details()).containsOnlyKeys("customerId")
                .containsEntry("customerId", "7");
    }

    @Test
    void deleteCustomer_alreadyAnonymized_returns_204_withoutSecondAudit() throws Exception {
        when(customerDeletionUseCase.deleteCustomer(7L)).thenReturn(false);

        mockMvc.perform(delete("/crm/customers/7").principal(AUTH))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        verifyNoInteractions(publisher);
    }

    @Test
    void deleteCustomer_notFound_returns_404() throws Exception {
        doThrow(new CustomerNotFoundException(7L)).when(customerDeletionUseCase).deleteCustomer(7L);

        mockMvc.perform(delete("/crm/customers/7").principal(AUTH))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("CUSTOMER_NOT_FOUND"));
        verifyNoInteractions(publisher);
    }

    @Test
    void deleteCustomer_withOpenComanda_returns_409() throws Exception {
        doThrow(new com.cernecommerce.core.domain.exception.crm.CustomerHasOpenComandaException(7L))
                .when(customerDeletionUseCase).deleteCustomer(7L);

        mockMvc.perform(delete("/crm/customers/7").principal(AUTH))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CUSTOMER_HAS_OPEN_COMANDA"));
        verifyNoInteractions(publisher);
    }

    @Test
    void deleteCustomer_withOpenBalance_returns_409() throws Exception {
        doThrow(new com.cernecommerce.core.domain.exception.crm.CustomerHasOpenBalanceException(7L))
                .when(customerDeletionUseCase).deleteCustomer(7L);

        mockMvc.perform(delete("/crm/customers/7").principal(AUTH))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CUSTOMER_HAS_OPEN_BALANCE"));
    }

    @Test
    void converter_exposesAnonymizedFlag() throws Exception {
        Customer anon = Customer.of(9L, Customer.NOME_ANONIMIZADO, null, null, null, null, Instant.now(),
                CustomerStage.NOVO_LEAD, null, null, null, "Novo", false, Instant.now());
        org.assertj.core.api.Assertions.assertThat(new CustomerDTOConverter().toResponse(anon).isAnonymized())
                .isTrue();
        org.assertj.core.api.Assertions.assertThat(new CustomerDTOConverter()
                .toResponse(customer(1L, "maria@example.com")).isAnonymized()).isFalse();
    }

    @Test
    void create_returns_201() throws Exception {
        when(crmUseCase.createCustomer("Maria Silva", "11999998888", "maria@example.com", null, null, null,
                new CrmUseCase.CustomerExtras(null, null)))
                .thenReturn(customer(1L, "maria@example.com"));

        mockMvc.perform(post("/crm/customers")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Maria Silva\",\"contato\":\"11999998888\",\"email\":\"maria@example.com\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.email").value("maria@example.com"))
                // Resposta de escrita: sem números de outros domínios (nulo, nunca um zero falso).
                .andExpect(jsonPath("$.ltv").doesNotExist())
                .andExpect(jsonPath("$.cashback").doesNotExist())
                .andExpect(jsonPath("$.segmento").value("Novo"))
                .andExpect(jsonPath("$.tags").isEmpty());
    }

    @Test
    void create_withoutNome_returns_400() throws Exception {
        mockMvc.perform(post("/crm/customers")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"contato\":\"11999998888\",\"email\":\"maria@example.com\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_withInvalidEmail_returns_400() throws Exception {
        mockMvc.perform(post("/crm/customers")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Maria Silva\",\"contato\":\"11999998888\",\"email\":\"invalido\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void create_duplicate_returns_409_withMatchedByAndCustomerId() throws Exception {
        when(crmUseCase.createCustomer(any(), any(), eq("maria@example.com"), any(), any(), any(), any()))
                .thenThrow(new CustomerAlreadyExistsException(
                        Set.of(CustomerMatchField.PHONE, CustomerMatchField.EMAIL), 7L));

        mockMvc.perform(post("/crm/customers")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Maria Silva\",\"contato\":\"11999998888\",\"email\":\"maria@example.com\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CUSTOMER_ALREADY_EXISTS"))
                .andExpect(jsonPath("$.customerId").value(7))
                .andExpect(jsonPath("$.matchedBy[0]").value("PHONE"))
                .andExpect(jsonPath("$.matchedBy[1]").value("EMAIL"));
    }

    @Test
    void create_customerLeveWithOnlyContato_returns_201() throws Exception {
        // CRM-C005: sem email nem cpf, só nome + contato — "cliente leve".
        when(crmUseCase.createCustomer("Maria Silva", "11999998888", null, null, null, null, new CrmUseCase.CustomerExtras(null, null)))
                .thenReturn(Customer.of(1L, "Maria Silva", "11999998888", null, null, null, Instant.now(),
                        CustomerStage.NOVO_LEAD));

        mockMvc.perform(post("/crm/customers")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Maria Silva\",\"contato\":\"11999998888\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").doesNotExist());
    }

    // ── CRM-F012: data de nascimento ─────────────────────────────────────────────────────────

    @Test
    void create_comDataNascimento_repassaEDevolve() throws Exception {
        LocalDate nascimento = LocalDate.of(1990, 5, 17);
        when(crmUseCase.createCustomer("Maria Silva", "11999998888", null, null, null, nascimento, new CrmUseCase.CustomerExtras(null, null)))
                .thenReturn(Customer.of(1L, "Maria Silva", "11999998888", null, null, null, Instant.now(),
                        CustomerStage.NOVO_LEAD, nascimento));

        mockMvc.perform(post("/crm/customers")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Maria Silva\",\"contato\":\"11999998888\",\"dataNascimento\":\"1990-05-17\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.dataNascimento").value("1990-05-17"));
    }

    @Test
    void create_menorDeIdade_returns_400_CUSTOMER_UNDERAGE() throws Exception {
        when(crmUseCase.createCustomer(any(), any(), any(), any(), any(), any(), any()))
                .thenThrow(new CustomerUnderageException(16));

        mockMvc.perform(post("/crm/customers")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Maria Silva\",\"contato\":\"11999998888\",\"dataNascimento\":\"2010-01-01\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("CUSTOMER_UNDERAGE"));
    }

    @Test
    void create_dataNascimentoNoFuturo_returns_400() throws Exception {
        mockMvc.perform(post("/crm/customers")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Maria Silva\",\"contato\":\"11999998888\",\"dataNascimento\":\"2999-01-01\"}"))
                .andExpect(status().isBadRequest());
    }

    // ── CRM-F002: busca de balcão ─────────────────────────────────────────────────────────────

    @Test
    void lookup_byCpf_returns_200() throws Exception {
        when(crmUseCase.lookupCustomer("12345678900", null, null))
                .thenReturn(customer(1L, "maria@example.com"));

        mockMvc.perform(get("/crm/customers/lookup").param("cpf", "12345678900").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1));
    }

    @Test
    void lookup_notFound_returns_404() throws Exception {
        when(crmUseCase.lookupCustomer(null, null, "11999998888"))
                .thenThrow(new CustomerNotFoundException("contato 11999998888"));

        mockMvc.perform(get("/crm/customers/lookup").param("contato", "11999998888").principal(AUTH))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("CUSTOMER_NOT_FOUND"));
    }

    @Test
    void lookup_withoutAnyCriteria_returns_400() throws Exception {
        when(crmUseCase.lookupCustomer(null, null, null))
                .thenThrow(new IllegalArgumentException("informe cpf, email ou contato para a busca"));

        mockMvc.perform(get("/crm/customers/lookup").principal(AUTH))
                .andExpect(status().isBadRequest());
    }

    // ── CRM-C007: quem já usa este telefone/email/CPF ─────────────────────────────────────────

    @Test
    void lookupContact_returnsCustomerDtoWithMatchedBy() throws Exception {
        when(crmUseCase.lookupCustomers("11999998888", "maria@example.com", null))
                .thenReturn(List.of(new CustomerMatch(customer(1L, "maria@example.com"),
                        Set.of(CustomerMatchField.EMAIL, CustomerMatchField.PHONE))));

        mockMvc.perform(get("/crm/customers/lookup/contact").param("phone", "11999998888")
                        .param("email", "maria@example.com").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].nome").value("Maria Silva"))
                .andExpect(jsonPath("$[0].email").value("maria@example.com"))
                .andExpect(jsonPath("$[0].matchedBy[0]").value("PHONE"))
                .andExpect(jsonPath("$[0].matchedBy[1]").value("EMAIL"));
    }

    @Test
    void lookupContact_noMatch_returns_emptyList() throws Exception {
        when(crmUseCase.lookupCustomers("11999998888", null, null)).thenReturn(List.of());

        mockMvc.perform(get("/crm/customers/lookup/contact").param("phone", "11999998888").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void get_returns_200() throws Exception {
        when(crmUseCase.getCustomerSummary(1L)).thenReturn(summary(customer(1L, "maria@example.com"), List.of()));

        mockMvc.perform(get("/crm/customers/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.ltv").value(250.0))
                .andExpect(jsonPath("$.pedidosCount").value(2))
                .andExpect(jsonPath("$.ticketMedio").value(125.0))
                .andExpect(jsonPath("$.cashback").value(12.5));
    }

    private static CustomerSummary summary(Customer c, List<String> tags) {
        return new CustomerSummary(c, tags, new BigDecimal("250.00"), 2, new BigDecimal("125.00"),
                Instant.parse("2026-10-30T12:00:00Z"), new BigDecimal("12.50"));
    }

    @Test
    void get_notFound_returns_404() throws Exception {
        when(crmUseCase.getCustomerSummary(99L)).thenThrow(new CustomerNotFoundException(99L));

        mockMvc.perform(get("/crm/customers/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("CUSTOMER_NOT_FOUND"));
    }

    @Test
    void list_returns_200_with_customers() throws Exception {
        when(crmUseCase.listCustomerSummaries(any(CustomerFilter.class), eq(0), eq(20)))
                .thenReturn(new PageResult<>(List.of(summary(customer(1L, "maria@example.com"), List.of("VIP"))),
                        0, 20, 1L, 1));

        mockMvc.perform(get("/crm/customers"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.content[0].email").value("maria@example.com"))
                .andExpect(jsonPath("$.content[0].segmento").value("Novo"))
                .andExpect(jsonPath("$.content[0].ltv").value(250.0))
                .andExpect(jsonPath("$.content[0].tags[0]").value("VIP"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void list_withSearch_passesSearchThrough() throws Exception {
        when(crmUseCase.listCustomerSummaries(argThat(f -> "maria".equals(f.search())), eq(0), eq(20)))
                .thenReturn(new PageResult<>(List.of(summary(customer(1L, "maria@example.com"), List.of())),
                        0, 20, 1L, 1));

        mockMvc.perform(get("/crm/customers").param("search", "maria"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].email").value("maria@example.com"));
    }

    @Test
    void list_capsPageSizeAt100() throws Exception {
        when(crmUseCase.listCustomerSummaries(any(CustomerFilter.class), eq(0), eq(100)))
                .thenReturn(new PageResult<>(List.of(), 0, 100, 0L, 0));

        mockMvc.perform(get("/crm/customers").param("size", "500"))
                .andExpect(status().isOk());

        verify(crmUseCase).listCustomerSummaries(any(CustomerFilter.class), eq(0), eq(100));
    }

    /** Pendência 7 — filtros repetíveis e ordem chegam ao use case. */
    @Test
    void list_filtrosEOrdem_chegamAoUseCase() throws Exception {
        when(crmUseCase.listCustomerSummaries(any(CustomerFilter.class), eq(0), eq(20)))
                .thenReturn(new PageResult<>(List.of(), 0, 20, 0L, 0));

        mockMvc.perform(get("/crm/customers")
                        .param("estagio", "NOVO_LEAD").param("estagio", "QUALIFICADO")
                        .param("segmento", "VIP").param("origem", "Instagram")
                        .param("tagId", "3").param("sort", "nome").param("direction", "ASC"))
                .andExpect(status().isOk());

        verify(crmUseCase).listCustomerSummaries(argThat(f ->
                f.estagios().equals(List.of(CustomerStage.NOVO_LEAD, CustomerStage.QUALIFICADO))
                        && f.segmentos().equals(List.of("VIP")) && f.origens().equals(List.of("Instagram"))
                        && f.tagIds().equals(List.of(3L)) && f.sort().equals("nome") && f.ascending()),
                eq(0), eq(20));
    }

    private static UsernamePasswordAuthenticationToken com(String... permissoes) {
        return new UsernamePasswordAuthenticationToken("ana", null,
                java.util.Arrays.stream(permissoes).map(SimpleGrantedAuthority::new).toList());
    }

    private static CustomerSummary comMetricas(Customer c) {
        return CustomerSummary.of(c, List.of(), new com.cernecommerce.core.domain.model.crm.ClienteMetricas(c.id(),
                new BigDecimal("250.00"), 2, new BigDecimal("125.00"), Instant.parse("2026-10-30T12:00:00Z"), 9,
                "MESA", new BigDecimal("12.50"), LocalDate.of(2026, 12, 20), new BigDecimal("5.00"),
                new BigDecimal("42.00"), new BigDecimal("14.00"), new BigDecimal("200.00")), null, null);
    }

    /** CRM-F015 — fiado e vencimento do cashback só para quem pode vê-los; o resto vem para todos. */
    @Test
    void list_camposNovos_respeitamPermissao() throws Exception {
        when(crmUseCase.listCustomerSummaries(any(CustomerFilter.class), eq(0), eq(20)))
                .thenReturn(new PageResult<>(List.of(comMetricas(customer(1L, "maria@example.com"))), 0, 20, 1L, 1));

        mockMvc.perform(get("/crm/customers").principal(com("RECEIVABLE_READ", "CASHBACK_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].canalPreferido").value("MESA"))
                .andExpect(jsonPath("$.content[0].frequenciaDias").value(9))
                .andExpect(jsonPath("$.content[0].openBalance").value(42.0))
                .andExpect(jsonPath("$.content[0].overdueBalance").value(14.0))
                .andExpect(jsonPath("$.content[0].creditLimit").value(200.0))
                .andExpect(jsonPath("$.content[0].cashbackExpiraValor").value(5.0))
                .andExpect(jsonPath("$.content[0].duplicado").doesNotExist());

        mockMvc.perform(get("/crm/customers").principal(com("CRM_CUSTOMER_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].canalPreferido").value("MESA"))
                .andExpect(jsonPath("$.content[0].cashback").value(12.5))
                .andExpect(jsonPath("$.content[0].openBalance").isEmpty())
                .andExpect(jsonPath("$.content[0].creditLimit").isEmpty())
                .andExpect(jsonPath("$.content[0].cashbackExpiraEm").isEmpty());
    }

    @Test
    void list_filtroEOrdemSemPermissao_saoIgnorados() throws Exception {
        when(crmUseCase.listCustomerSummaries(any(CustomerFilter.class), eq(0), eq(20)))
                .thenReturn(new PageResult<>(List.of(), 0, 20, 0L, 0));

        mockMvc.perform(get("/crm/customers").principal(com("CRM_CUSTOMER_READ"))
                        .param("fiadoVencido", "true").param("cashbackMin", "5").param("deOlho", "true")
                        .param("semComprarDias", "60").param("pedidosMin", "3")
                        .param("sort", "openBalance").param("direction", "ASC"))
                .andExpect(status().isOk());

        verify(crmUseCase).listCustomerSummaries(argThat(f -> !f.criterios().fiado().vencido()
                && f.criterios().cashback().min() == null && !f.criterios().cadastro().deOlho()
                && f.criterios().recencia().semComprarDias() == 60
                && f.criterios().valores().pedidos().min().intValue() == 3
                && f.sort().equals("cadastradoEm") && !f.ascending()), eq(0), eq(20));
    }

    @Test
    void list_filtroEOrdemComPermissao_chegamAoUseCase() throws Exception {
        when(crmUseCase.listCustomerSummaries(any(CustomerFilter.class), eq(0), eq(20)))
                .thenReturn(new PageResult<>(List.of(), 0, 20, 0L, 0));

        mockMvc.perform(get("/crm/customers").principal(com("RECEIVABLE_READ"))
                        .param("fiadoVencido", "true").param("sort", "overdueBalance")
                        .param("canal", "MESA").param("canal", "BALCAO"))
                .andExpect(status().isOk());

        verify(crmUseCase).listCustomerSummaries(argThat(f -> f.criterios().fiado().vencido()
                && f.criterios().compra().canais().equals(List.of("MESA", "BALCAO"))
                && f.sort().equals("overdueBalance")), eq(0), eq(20));
    }

    @Test
    void list_filtroInvalido_returns_400_comONomeDoParametro() throws Exception {
        mockMvc.perform(get("/crm/customers").param("semComprarDias", "abc"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_FILTER"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("semComprarDias")));
    }

    @Test
    void filtros_returns_200() throws Exception {
        when(crmUseCase.listCustomerFilterValues()).thenReturn(
                new com.cernecommerce.core.domain.model.crm.ClienteFiltros(List.of("Balcão"), List.of("Recife")));

        mockMvc.perform(get("/crm/customers/filtros"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.origens[0]").value("Balcão"))
                .andExpect(jsonPath("$.cidades[0]").value("Recife"));
    }

    @Test
    void bulkTag_vendedorSoVip_eAudita() throws Exception {
        when(crmUseCase.changeTagInBulk(List.of(1L, 2L), 3L, false, true))
                .thenReturn(new com.cernecommerce.core.domain.model.crm.TagEmLoteResultado(1, 1));

        mockMvc.perform(post("/crm/customers/tags/bulk").principal(VENDEDOR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerIds\":[1,2],\"tagId\":3,\"acao\":\"REMOVER\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.alterados").value(1))
                .andExpect(jsonPath("$.ignorados").value(1));

        verify(publisher).publishEvent(any(Object.class));
    }

    @Test
    void bulkTag_maisDe500_returns_400() throws Exception {
        String ids = java.util.stream.LongStream.rangeClosed(1, 501).mapToObj(String::valueOf)
                .collect(java.util.stream.Collectors.joining(","));

        mockMvc.perform(post("/crm/customers/tags/bulk").principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"customerIds\":[" + ids + "],\"tagId\":3,\"acao\":\"ADICIONAR\"}"))
                .andExpect(status().isBadRequest());

        verify(crmUseCase, never()).changeTagInBulk(any(), any(), org.mockito.ArgumentMatchers.anyBoolean(),
                org.mockito.ArgumentMatchers.anyBoolean());
    }

    @Test
    void exportCustomersCsv_soOsEscolhidos() throws Exception {
        when(crmUseCase.listCustomersForExport(any(CustomerFilter.class))).thenReturn(List.of());

        mockMvc.perform(get("/crm/customers/export").param("ids", "7").param("ids", "9").principal(AUTH))
                .andExpect(status().isOk());

        verify(crmUseCase).listCustomersForExport(
                argThat((CustomerFilter f) -> List.of(7L, 9L).equals(f.criterios().ids())));
    }

    @Test
    void list_sortInvalido_returns_400() throws Exception {
        mockMvc.perform(get("/crm/customers").param("sort", "cpf"))
                .andExpect(status().isBadRequest());

        verify(crmUseCase, never()).listCustomerSummaries(any(), anyInt(), anyInt());
    }

    @Test
    void setSegmento_returns_200() throws Exception {
        Customer vip = customer(1L, "maria@example.com").withSegmentoManual("VIP");
        when(crmUseCase.setSegmento(1L, "VIP")).thenReturn(vip);
        when(crmUseCase.getCustomerSummary(1L)).thenReturn(summary(vip, List.of()));

        mockMvc.perform(patch("/crm/customers/1/segmento")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"segmento\":\"VIP\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.segmento").value("VIP"))
                .andExpect(jsonPath("$.segmentoManual").value(true));
    }

    @Test
    void addNote_returns_201() throws Exception {
        when(crmUseCase.addNote(1L, "admin", "Cliente prefere WhatsApp")).thenReturn(note(10L, 1L));

        mockMvc.perform(post("/crm/customers/1/notes")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"texto\":\"Cliente prefere WhatsApp\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.customerId").value(1))
                .andExpect(jsonPath("$.autor").value("admin"));
    }

    @Test
    void addNote_withoutTexto_returns_400() throws Exception {
        mockMvc.perform(post("/crm/customers/1/notes")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void addNote_customerNotFound_returns_404() throws Exception {
        when(crmUseCase.addNote(eq(99L), any(), any())).thenThrow(new CustomerNotFoundException(99L));

        mockMvc.perform(post("/crm/customers/99/notes")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"texto\":\"Nota\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("CUSTOMER_NOT_FOUND"));
    }

    @Test
    void listNotes_returns_200() throws Exception {
        when(crmUseCase.listNotes(1L, 0, 20)).thenReturn(new PageResult<>(List.of(note(10L, 1L).withAnexos(List.of(
                new com.cernecommerce.core.domain.model.crm.CustomerNoteAttachment(3L, 10L, "rg.pdf", "application/pdf",
                        1024, "abc.pdf", Instant.now())))), 0, 20, 1L, 1));

        mockMvc.perform(get("/crm/customers/1/notes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].id").value(10))
                .andExpect(jsonPath("$.content[0].anexos[0].nomeArquivo").value("rg.pdf"))
                .andExpect(jsonPath("$.content[0].anexos[0].url").value("/crm/customers/1/notes/10/anexos/3"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void addNoteWithAttachments_multipart_returns_201() throws Exception {
        when(crmUseCase.addNote(eq(1L), eq("admin"), eq("Documento do cliente"), argThat(files -> files.size() == 1
                && files.get(0).nomeArquivo().equals("rg.pdf") && files.get(0).bytes().length == 3)))
                .thenReturn(note(10L, 1L));

        mockMvc.perform(multipart("/crm/customers/1/notes")
                        .file(new org.springframework.mock.web.MockMultipartFile("anexos", "rg.pdf", "application/pdf",
                                new byte[]{1, 2, 3}))
                        .file(new org.springframework.mock.web.MockMultipartFile("texto", "", "text/plain",
                                "Documento do cliente".getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                        .principal(AUTH))
                .andExpect(status().isCreated());
    }

    @Test
    void addNoteWithAttachments_anexoRecusado_returns_400() throws Exception {
        when(crmUseCase.addNote(eq(1L), any(), any(), any())).thenThrow(
                new com.cernecommerce.core.domain.exception.crm.InvalidNoteAttachmentException("Tipo de arquivo não aceito: .exe"));

        mockMvc.perform(multipart("/crm/customers/1/notes")
                        .file(new org.springframework.mock.web.MockMultipartFile("anexos", "x.exe", "application/octet-stream",
                                new byte[]{1}))
                        .file(new org.springframework.mock.web.MockMultipartFile("texto", "", "text/plain",
                                "x".getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                        .principal(AUTH))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_NOTE_ATTACHMENT"));
    }

    @Test
    void downloadNoteAttachment_servesFileWithServerContentType() throws Exception {
        var anexo = new com.cernecommerce.core.domain.model.crm.CustomerNoteAttachment(3L, 10L, "rg.pdf",
                "application/pdf", 3, "abc.pdf", Instant.now());
        when(crmUseCase.loadNoteAttachment(1L, 10L, 3L)).thenReturn(new CrmUseCase.NoteAttachmentContent(anexo,
                new java.io.ByteArrayInputStream(new byte[]{1, 2, 3})));

        mockMvc.perform(get("/crm/customers/1/notes/10/anexos/3"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.startsWith("inline")));
    }

    @Test
    void listNotes_customerNotFound_returns_404() throws Exception {
        when(crmUseCase.listNotes(99L, 0, 20)).thenThrow(new CustomerNotFoundException(99L));

        mockMvc.perform(get("/crm/customers/99/notes"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("CUSTOMER_NOT_FOUND"));
    }

    @Test
    void listOrders_returns_200_withEmptyPlaceholder() throws Exception {
        when(crmUseCase.findCustomerById(1L)).thenReturn(customer(1L, "maria@example.com"));

        mockMvc.perform(get("/crm/customers/1/orders"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void listOrders_customerNotFound_returns_404() throws Exception {
        when(crmUseCase.findCustomerById(99L)).thenThrow(new CustomerNotFoundException(99L));

        mockMvc.perform(get("/crm/customers/99/orders"))
                .andExpect(status().isNotFound());
    }

    @Test
    void listCashback_delegatesToCashbackUseCaseAndReturns200() throws Exception {
        when(crmUseCase.findCustomerById(1L)).thenReturn(customer(1L, "maria@example.com"));
        when(cashbackUseCase.listCustomerEntries(1L, 1, 10))
                .thenReturn(new PageResult<>(List.of(), 1, 10, 0, 0));

        mockMvc.perform(get("/crm/customers/1/cashback").param("page", "1").param("size", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isArray())
                .andExpect(jsonPath("$.page").value(1));
    }

    @Test
    void revokeCashback_returns_200_withReversal() throws Exception {
        var earned = com.cernecommerce.core.domain.model.cashback.CashbackEntry.of(5L, 1L, 77L, null,
                com.cernecommerce.core.domain.model.cashback.CashbackEntryType.EARNED, new BigDecimal("8.00"),
                Instant.now(), null, null, Instant.now());
        when(cashbackUseCase.revokeEntry(eq(1L), eq(5L), isNull())).thenReturn(
                com.cernecommerce.core.domain.model.cashback.CashbackEntry.reversed(earned, Instant.now()));

        mockMvc.perform(post("/crm/customers/1/cashback/5/revoke").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("REVERSED"))
                .andExpect(jsonPath("$.reversesEntryId").value(5));
    }

    @Test
    void revokeCashback_naoRevogavel_returns_409() throws Exception {
        when(cashbackUseCase.revokeEntry(eq(1L), eq(5L), isNull())).thenThrow(
                new com.cernecommerce.core.domain.exception.cashback.CashbackEntryNotRevocableException(5L, "já foi anulado"));

        mockMvc.perform(post("/crm/customers/1/cashback/5/revoke").principal(AUTH))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CASHBACK_ENTRY_NOT_REVOCABLE"));
    }

    @Test
    void unlockEarlyRedeem_returnsBalance() throws Exception {
        when(cashbackUseCase.releasePending(1L)).thenReturn(
                new CashbackBalance(new BigDecimal("20.00"), BigDecimal.ZERO, BigDecimal.ZERO));

        mockMvc.perform(post("/crm/customers/1/cashback/unlock-early-redeem").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.available").value(20.0));
    }

    @Test
    void listCashback_customerNotFound_returns_404() throws Exception {
        when(crmUseCase.findCustomerById(99L)).thenThrow(new CustomerNotFoundException(99L));

        mockMvc.perform(get("/crm/customers/99/cashback"))
                .andExpect(status().isNotFound());
    }

    @Test
    void moveStage_returns_200() throws Exception {
        Customer moved = Customer.of(1L, "Maria Silva", "11999998888", "maria@example.com", null, null,
                Instant.now(), CustomerStage.EM_ATENDIMENTO);
        when(crmUseCase.moveStage(1L, CustomerStage.EM_ATENDIMENTO, "admin")).thenReturn(moved);

        mockMvc.perform(patch("/crm/customers/1/estagio")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estagio\":\"EM_ATENDIMENTO\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estagio").value("EM_ATENDIMENTO"));
    }

    @Test
    void moveStage_withoutEstagio_returns_400() throws Exception {
        mockMvc.perform(patch("/crm/customers/1/estagio")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void moveStage_invalidEstagioValue_returns_400() throws Exception {
        mockMvc.perform(patch("/crm/customers/1/estagio")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estagio\":\"INEXISTENTE\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void moveStage_customerNotFound_returns_404() throws Exception {
        when(crmUseCase.moveStage(eq(99L), any(), any())).thenThrow(new CustomerNotFoundException(99L));

        mockMvc.perform(patch("/crm/customers/99/estagio")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estagio\":\"EM_ATENDIMENTO\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("CUSTOMER_NOT_FOUND"));
    }

    @Test
    void moveStage_sameStage_returns_400() throws Exception {
        when(crmUseCase.moveStage(eq(1L), any(), any()))
                .thenThrow(new IllegalArgumentException("de e para não podem ser o mesmo estágio"));

        mockMvc.perform(patch("/crm/customers/1/estagio")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"estagio\":\"NOVO_LEAD\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listStageHistory_returns_200() throws Exception {
        when(crmUseCase.listStageHistory(1L)).thenReturn(List.of(transition(20L, 1L)));

        mockMvc.perform(get("/crm/customers/1/estagio/historico"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(20))
                .andExpect(jsonPath("$[0].de").value("NOVO_LEAD"))
                .andExpect(jsonPath("$[0].para").value("EM_ATENDIMENTO"));
    }

    @Test
    void listStageHistory_customerNotFound_returns_404() throws Exception {
        when(crmUseCase.listStageHistory(99L)).thenThrow(new CustomerNotFoundException(99L));

        mockMvc.perform(get("/crm/customers/99/estagio/historico"))
                .andExpect(status().isNotFound());
    }

    @Test
    void getDashboardOverview_returns_200() throws Exception {
        CrmDashboardOverview overview = new CrmDashboardOverview(
                10L, 7L, BigDecimal.ZERO, 0L,
                Map.of("NOVO", 10L),
                Map.of(CustomerStage.NOVO_LEAD, 5L, CustomerStage.INATIVO, 3L));
        when(crmUseCase.getDashboardOverview()).thenReturn(overview);

        mockMvc.perform(get("/crm/dashboard/overview"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalClientes").value(10))
                .andExpect(jsonPath("$.clientesAtivos").value(7))
                .andExpect(jsonPath("$.ltvMedio").value(0))
                .andExpect(jsonPath("$.disparosWhatsappMes").value(0))
                .andExpect(jsonPath("$.porSegmento.NOVO").value(10))
                .andExpect(jsonPath("$.porEstagio.NOVO_LEAD").value(5));
    }

    @Test
    void get_returns_tags_from_use_case() throws Exception {
        when(crmUseCase.getCustomerSummary(1L)).thenReturn(summary(customer(1L, "maria@example.com"),
                List.of("VIP")));

        mockMvc.perform(get("/crm/customers/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tags[0]").value("VIP"));
    }

    @Test
    void createTag_returns_201() throws Exception {
        when(crmUseCase.createTag("VIP", false)).thenReturn(Tag.of(1L, "VIP"));

        mockMvc.perform(post("/crm/tags")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"VIP\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.nome").value("VIP"));
    }

    @Test
    void createTag_withoutNome_returns_400() throws Exception {
        mockMvc.perform(post("/crm/tags")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createTag_duplicateName_returns_409() throws Exception {
        when(crmUseCase.createTag("VIP", false)).thenThrow(new DuplicateTagNameException("VIP"));

        mockMvc.perform(post("/crm/tags")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"VIP\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("TAG_ALREADY_EXISTS"));
    }

    @Test
    void listTags_returns_200_withCounts() throws Exception {
        when(crmUseCase.listTags()).thenReturn(List.of(new TagSummary(1L, "VIP", 3L)));

        mockMvc.perform(get("/crm/tags"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nome").value("VIP"))
                .andExpect(jsonPath("$[0].clientesCount").value(3));
    }

    @Test
    void deleteTag_returns_204() throws Exception {
        mockMvc.perform(delete("/crm/tags/1").principal(AUTH))
                .andExpect(status().isNoContent());

        verify(crmUseCase).deleteTag(1L);
    }

    @Test
    void deleteTag_notFound_returns_404() throws Exception {
        doThrow(new TagNotFoundException(99L)).when(crmUseCase).deleteTag(99L);

        mockMvc.perform(delete("/crm/tags/99").principal(AUTH))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("TAG_NOT_FOUND"));
    }

    @Test
    void addTagToCustomer_returns_204() throws Exception {
        mockMvc.perform(post("/crm/customers/1/tags")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tagId\":1}"))
                .andExpect(status().isNoContent());

        verify(crmUseCase).addTagToCustomer(1L, 1L, false);
    }

    @Test
    void addTagToCustomer_withoutTagId_returns_400() throws Exception {
        mockMvc.perform(post("/crm/customers/1/tags")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void addTagToCustomer_customerNotFound_returns_404() throws Exception {
        doThrow(new CustomerNotFoundException(99L)).when(crmUseCase).addTagToCustomer(99L, 1L, false);

        mockMvc.perform(post("/crm/customers/99/tags")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tagId\":1}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("CUSTOMER_NOT_FOUND"));
    }

    @Test
    void addTagToCustomer_tagNotFound_returns_404() throws Exception {
        doThrow(new TagNotFoundException(99L)).when(crmUseCase).addTagToCustomer(1L, 99L, false);

        mockMvc.perform(post("/crm/customers/1/tags")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tagId\":99}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("TAG_NOT_FOUND"));
    }

    @Test
    void removeTagFromCustomer_returns_204() throws Exception {
        mockMvc.perform(delete("/crm/customers/1/tags/1").principal(AUTH))
                .andExpect(status().isNoContent());

        verify(crmUseCase).removeTagFromCustomer(1L, 1L, false);
    }

    // ── PDV-F046: vendedor só mexe na tag VIP ────────────────────────────────────────────────

    @Test
    void addTagToCustomer_vendedor_repassaOnlyVip() throws Exception {
        mockMvc.perform(post("/crm/customers/1/tags")
                        .principal(VENDEDOR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tagId\":1}"))
                .andExpect(status().isNoContent());

        verify(crmUseCase).addTagToCustomer(1L, 1L, true);
    }

    @Test
    void addTagToCustomer_vendedorComOutraTag_returns_403_TAG_NOT_ALLOWED() throws Exception {
        doThrow(new TagNotAllowedException("Atacado")).when(crmUseCase).addTagToCustomer(1L, 2L, true);

        mockMvc.perform(post("/crm/customers/1/tags")
                        .principal(VENDEDOR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"tagId\":2}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.errorCode").value("TAG_NOT_ALLOWED"));
    }

    @Test
    void createTag_vendedor_repassaOnlyVip() throws Exception {
        when(crmUseCase.createTag("VIP", true)).thenReturn(Tag.of(1L, "VIP"));

        mockMvc.perform(post("/crm/tags")
                        .principal(VENDEDOR)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"VIP\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void removeTagFromCustomer_vendedor_repassaOnlyVip() throws Exception {
        mockMvc.perform(delete("/crm/customers/1/tags/1").principal(VENDEDOR))
                .andExpect(status().isNoContent());

        verify(crmUseCase).removeTagFromCustomer(1L, 1L, true);
    }

    @Test
    void listCustomerTags_returns_200() throws Exception {
        when(crmUseCase.listCustomerTags(1L)).thenReturn(List.of(Tag.of(1L, "VIP")));

        mockMvc.perform(get("/crm/customers/1/tags"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].nome").value("VIP"));
    }

    @Test
    void listCustomerTags_customerNotFound_returns_404() throws Exception {
        when(crmUseCase.listCustomerTags(99L)).thenThrow(new CustomerNotFoundException(99L));

        mockMvc.perform(get("/crm/customers/99/tags"))
                .andExpect(status().isNotFound());
    }

    @Test
    void exportCustomersCsv_returns_200_withCsvContentAndHeaders() throws Exception {
        when(crmUseCase.listCustomersForExport(any(CustomerFilter.class)))
                .thenReturn(List.of(customer(1L, "maria@example.com")));

        byte[] body = mockMvc.perform(get("/crm/customers/export").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/csv;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", org.hamcrest.Matchers.containsString("clientes.csv")))
                .andReturn().getResponse().getContentAsByteArray();

        String csv = new String(body, java.nio.charset.StandardCharsets.UTF_8);
        assertThatCsvHasUtf8Bom(body);
        org.assertj.core.api.Assertions.assertThat(csv).contains("maria@example.com");
    }

    @Test
    void exportCustomersCsv_passesSearchThrough() throws Exception {
        when(crmUseCase.listCustomersForExport(any(CustomerFilter.class)))
                .thenReturn(List.of(customer(1L, "maria@example.com")));

        mockMvc.perform(get("/crm/customers/export").param("search", "maria").param("segmento", "VIP")
                        .principal(AUTH))
                .andExpect(status().isOk());

        verify(crmUseCase).listCustomersForExport(argThat((CustomerFilter f) -> "maria".equals(f.search())
                && f.segmentos().equals(List.of("VIP"))));
    }

    private void assertThatCsvHasUtf8Bom(byte[] body) {
        org.assertj.core.api.Assertions.assertThat(body[0] & 0xFF).isEqualTo(0xEF);
        org.assertj.core.api.Assertions.assertThat(body[1] & 0xFF).isEqualTo(0xBB);
        org.assertj.core.api.Assertions.assertThat(body[2] & 0xFF).isEqualTo(0xBF);
    }

    @Test
    void createAutomation_returns_201() throws Exception {
        when(crmUseCase.createAutomation(any())).thenReturn(automation(1L, true));

        mockMvc.perform(post("/crm/automacoes")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Boas-vindas\",\"gatilho\":\"MANUAL\",\"segmentoAlvo\":\"NOVO_LEAD\","
                                + "\"canal\":\"EMAIL\",\"template\":\"Ola {nome}\",\"webhookUrl\":\"https://x.com/h\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.ativa").value(true))
                .andExpect(jsonPath("$.destino").value("WEBHOOK"))
                .andExpect(jsonPath("$.metadados.length()").value(4));

        verify(crmUseCase).createAutomation(argThat(c -> "Boas-vindas".equals(c.nome())
                && c.gatilho() == CampaignTrigger.MANUAL && c.webhookHeaders() == null));
    }

    @Test
    void createAutomation_repassaCamposNovos_eNuncaDevolveOSegredo() throws Exception {
        CampaignAutomation saved = new CampaignAutomation(2L, "Pós-venda", CampaignTrigger.EVENTO,
                AutomationEvent.PEDIDO_CONCLUIDO, null, CampaignChannel.WHATSAPP, "Oi", true, Instant.now(),
                AutomationDelivery.webhook("https://x.com/h", Map.of("Authorization", "Bearer segredo-1234")),
                List.of(AutomationMetadata.CLIENTE, AutomationMetadata.PEDIDO));
        when(crmUseCase.createAutomation(any())).thenReturn(saved);

        mockMvc.perform(post("/crm/automacoes")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Pós-venda\",\"gatilho\":\"EVENTO\",\"evento\":\"PEDIDO_CONCLUIDO\","
                                + "\"canal\":\"WHATSAPP\",\"template\":\"Oi\",\"destino\":\"WEBHOOK\","
                                + "\"webhookUrl\":\"https://x.com/h\",\"authTipo\":\"BEARER\","
                                + "\"webhookHeaders\":{\"Authorization\":\"Bearer segredo-1234\"},"
                                + "\"metadados\":[\"CLIENTE\",\"PEDIDO\"]}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.evento").value("PEDIDO_CONCLUIDO"))
                .andExpect(jsonPath("$.authTipo").value("BEARER"))
                .andExpect(jsonPath("$.authLast4").value("1234"))
                .andExpect(jsonPath("$.webhookHeaders").doesNotExist())
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("segredo"))));

        verify(crmUseCase).createAutomation(argThat(c -> c.evento() == AutomationEvent.PEDIDO_CONCLUIDO
                && c.segmentoAlvo() == null && c.authTipo() == AutomationAuthType.BEARER
                && c.metadados().equals(List.of(AutomationMetadata.CLIENTE, AutomationMetadata.PEDIDO))));
    }

    @Test
    void createAutomation_invalida_returns_400_invalid_automation() throws Exception {
        when(crmUseCase.createAutomation(any())).thenThrow(new InvalidAutomationException("webhookUrl é obrigatório"));

        mockMvc.perform(post("/crm/automacoes")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"A\",\"gatilho\":\"MANUAL\",\"segmentoAlvo\":\"NOVO_LEAD\","
                                + "\"canal\":\"EMAIL\",\"template\":\"Oi\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_AUTOMATION"));
    }

    @Test
    void updateAutomation_semWebhookHeaders_repassaNull() throws Exception {
        when(crmUseCase.updateAutomation(eq(1L), any())).thenReturn(automation(1L, true));

        mockMvc.perform(put("/crm/automacoes/1")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"A\",\"gatilho\":\"MANUAL\",\"segmentoAlvo\":\"NOVO_LEAD\","
                                + "\"canal\":\"EMAIL\",\"template\":\"Oi\",\"webhookUrl\":\"https://x.com/h\","
                                + "\"authTipo\":\"BEARER\"}"))
                .andExpect(status().isOk());

        verify(crmUseCase).updateAutomation(eq(1L), argThat(c -> c.webhookHeaders() == null
                && c.authTipo() == AutomationAuthType.BEARER));
    }

    @Test
    void createAutomation_withoutNome_returns_400() throws Exception {
        mockMvc.perform(post("/crm/automacoes")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"gatilho\":\"MANUAL\",\"segmentoAlvo\":\"NOVO_LEAD\",\"canal\":\"EMAIL\","
                                + "\"template\":\"Ola {nome}\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void listAutomations_returns_200() throws Exception {
        when(crmUseCase.listAutomations()).thenReturn(List.of(automation(1L, true)));

        mockMvc.perform(get("/crm/automacoes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1));
    }

    @Test
    void setAutomationActive_returns_200() throws Exception {
        when(crmUseCase.setAutomationActive(1L, false)).thenReturn(automation(1L, false));

        mockMvc.perform(patch("/crm/automacoes/1/ativa")
                        .principal(AUTH)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ativa\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativa").value(false));
    }

    @Test
    void setAutomationActive_notFound_returns_404() throws Exception {
        when(crmUseCase.setAutomationActive(eq(99L), anyBoolean())).thenThrow(new CampaignAutomationNotFoundException(99L));

        mockMvc.perform(patch("/crm/automacoes/99/ativa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"ativa\":false}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("CAMPAIGN_AUTOMATION_NOT_FOUND"));
    }

    @Test
    void deleteAutomation_returns_204() throws Exception {
        mockMvc.perform(delete("/crm/automacoes/1").principal(AUTH))
                .andExpect(status().isNoContent());

        verify(crmUseCase).deleteAutomation(1L);
    }

    @Test
    void deleteAutomation_notFound_returns_404() throws Exception {
        doThrow(new CampaignAutomationNotFoundException(99L)).when(crmUseCase).deleteAutomation(99L);

        mockMvc.perform(delete("/crm/automacoes/99").principal(AUTH))
                .andExpect(status().isNotFound());
    }

    @Test
    void dispatchAutomation_returns_200_withLogEntries() throws Exception {
        CampaignLogEntry entry = CampaignLogEntry.create(1L, 10L);
        when(crmUseCase.dispatchAutomation(1L)).thenReturn(List.of(entry));

        mockMvc.perform(post("/crm/automacoes/1/disparar").principal(AUTH))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].automationId").value(1))
                .andExpect(jsonPath("$[0].customerId").value(10))
                .andExpect(jsonPath("$[0].status").value("PENDENTE_INTEGRACAO"))
                .andExpect(jsonPath("$[0].convertidoEm").doesNotExist());
    }

    @Test
    void dispatchAutomation_notFound_returns_404() throws Exception {
        when(crmUseCase.dispatchAutomation(99L)).thenThrow(new CampaignAutomationNotFoundException(99L));

        mockMvc.perform(post("/crm/automacoes/99/disparar").principal(AUTH))
                .andExpect(status().isNotFound());
    }

    @Test
    void listAutomationLog_returns_200() throws Exception {
        when(crmUseCase.listAutomationLog(1L)).thenReturn(List.of(CampaignLogEntry.create(1L, 10L)));

        mockMvc.perform(get("/crm/automacoes/1/log"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].customerId").value(10));
    }

    @Test
    void listAutomationLog_notFound_returns_404() throws Exception {
        when(crmUseCase.listAutomationLog(99L)).thenThrow(new CampaignAutomationNotFoundException(99L));

        mockMvc.perform(get("/crm/automacoes/99/log"))
                .andExpect(status().isNotFound());
    }

    @Test
    void getChannelStatus_returns_200_with_email_and_whatsapp_status() throws Exception {
        when(crmUseCase.getChannelStatus()).thenReturn(List.of(
                ChannelStatus.of(ChannelType.EMAIL, true, "MAILPIT", "Conectado ao Mailpit"),
                ChannelStatus.of(ChannelType.WHATSAPP, false, null, "Integração de WhatsApp ainda não implementada")));

        mockMvc.perform(get("/crm/canais/status"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].canal").value("EMAIL"))
                .andExpect(jsonPath("$[0].conectado").value(true))
                .andExpect(jsonPath("$[0].provedor").value("MAILPIT"))
                .andExpect(jsonPath("$[1].canal").value("WHATSAPP"))
                .andExpect(jsonPath("$[1].conectado").value(false));
    }
    // ── Fatia B — resumo e linha do tempo da ficha ─────────────────────────────

    private static com.cernecommerce.core.domain.model.crm.ResumoCliente resumo() {
        java.math.BigDecimal dez = new java.math.BigDecimal("10.00");
        return new com.cernecommerce.core.domain.model.crm.ResumoCliente(dez, 1, dez, null, null,
                new com.cernecommerce.core.domain.model.crm.ResumoCliente.Fiado(dez, dez, null),
                new com.cernecommerce.core.domain.model.crm.ResumoCliente.Cashback(dez, dez, null, null),
                List.of(), List.of(), List.of(), List.of(), List.of(), null, null,
                new com.cernecommerce.core.domain.model.crm.ResumoCliente.Contadores(1, 2L, 3));
    }

    @Test
    void resumo_comPermissoes_trazFiadoECashback() throws Exception {
        when(crmUseCase.getCustomerResumo(1L)).thenReturn(resumo());

        mockMvc.perform(get("/crm/customers/1/resumo").principal(com("RECEIVABLE_READ", "CASHBACK_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ltv").value(10.00))
                .andExpect(jsonPath("$.fiado.aberto").value(10.00))
                .andExpect(jsonPath("$.cashback.disponivel").value(10.00))
                .andExpect(jsonPath("$.contadores.marcadosAbertos").value(2));
    }

    @Test
    void resumo_semPermissoes_fiadoECashbackNulos_com200() throws Exception {
        when(crmUseCase.getCustomerResumo(1L)).thenReturn(resumo());

        mockMvc.perform(get("/crm/customers/1/resumo").principal(com("CRM_CUSTOMER_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ltv").value(10.00))
                .andExpect(jsonPath("$.fiado").doesNotExist())
                .andExpect(jsonPath("$.cashback").doesNotExist())
                .andExpect(jsonPath("$.contadores.marcadosAbertos").doesNotExist())
                .andExpect(jsonPath("$.contadores.notas").value(3));
    }

    @Test
    @SuppressWarnings("unchecked")
    void timeline_tiposSemPermissaoSomem_eDescricaoSoParaQuemGerencia() throws Exception {
        when(crmUseCase.getCustomerTimeline(eq(1L), any(), any(), anyInt(), anyBoolean())).thenReturn(
                new com.cernecommerce.core.domain.model.crm.EventoTimeline.Pagina(List.of(), null));

        mockMvc.perform(get("/crm/customers/1/timeline").principal(com("CRM_CUSTOMER_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.itens").isEmpty());
        org.mockito.ArgumentCaptor<java.util.Set<com.cernecommerce.core.domain.model.crm.EventoTimeline.Tipo>> tipos =
                org.mockito.ArgumentCaptor.forClass(java.util.Set.class);
        verify(crmUseCase).getCustomerTimeline(eq(1L), tipos.capture(), isNull(), eq(20), eq(false));
        org.assertj.core.api.Assertions.assertThat(tipos.getValue()).containsExactlyInAnyOrder(
                com.cernecommerce.core.domain.model.crm.EventoTimeline.Tipo.PEDIDO,
                com.cernecommerce.core.domain.model.crm.EventoTimeline.Tipo.NOTA,
                com.cernecommerce.core.domain.model.crm.EventoTimeline.Tipo.MENSAGEM);

        mockMvc.perform(get("/crm/customers/1/timeline").param("tipo", "ATENCAO", "cashback").param("size", "500")
                        .principal(com("CRM_CUSTOMER_ATENCAO_MANAGE", "CASHBACK_READ")))
                .andExpect(status().isOk());
        verify(crmUseCase).getCustomerTimeline(eq(1L), tipos.capture(), isNull(), eq(50), eq(true));
        org.assertj.core.api.Assertions.assertThat(tipos.getValue()).containsExactlyInAnyOrder(
                com.cernecommerce.core.domain.model.crm.EventoTimeline.Tipo.ATENCAO,
                com.cernecommerce.core.domain.model.crm.EventoTimeline.Tipo.CASHBACK);
    }

    @Test
    void timeline_tipoInvalido_400InvalidFilter() throws Exception {
        mockMvc.perform(get("/crm/customers/1/timeline").param("tipo", "XPTO").principal(com("CRM_CUSTOMER_READ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_FILTER"));
        verify(crmUseCase, never()).getCustomerTimeline(any(), any(), any(), anyInt(), anyBoolean());
    }

    // ── Fatia C — cashback por pedido ──────────────────────────────────────────

    private static com.cernecommerce.core.domain.model.crm.CashbackPorPedido linhaGanho() {
        java.math.BigDecimal meio = new java.math.BigDecimal("0.75");
        return new com.cernecommerce.core.domain.model.crm.CashbackPorPedido("3943:EARNED", "EARNED", 3943L,
                "000003943", Instant.parse("2026-12-01T20:00:00Z"), new java.math.BigDecimal("1.50"), null, null,
                null, true, List.of(
                        new com.cernecommerce.core.domain.model.crm.CashbackPorPedido.ItemCashback(1L, 9L, "SESS-1",
                                "Sessão Tradicional", java.math.BigDecimal.ONE, meio, false),
                        new com.cernecommerce.core.domain.model.crm.CashbackPorPedido.ItemCashback(2L, 10L, "SESS-1",
                                "Sessão Tradicional", java.math.BigDecimal.ONE, meio, false)));
    }

    @Test
    void cashbackPorPedido_comPermissao_devolveAPagina() throws Exception {
        when(crmUseCase.getCashbackPorPedido(eq(1L), eq(java.util.Set.of("EARNED")), eq(0), eq(20)))
                .thenReturn(new com.cernecommerce.core.domain.model.PageResult<>(List.of(linhaGanho()), 0, 20, 1, 1));

        mockMvc.perform(get("/crm/customers/1/cashback/por-pedido").param("tipo", "earned")
                        .principal(com("CRM_CUSTOMER_READ", "CASHBACK_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].chave").value("3943:EARNED"))
                .andExpect(jsonPath("$.content[0].total").value(1.50))
                .andExpect(jsonPath("$.content[0].itens.length()").value(2));
    }

    @Test
    void cashbackPorPedido_semCashbackRead_paginaVaziaCom200() throws Exception {
        mockMvc.perform(get("/crm/customers/1/cashback/por-pedido").principal(com("CRM_CUSTOMER_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").isEmpty());

        verify(crmUseCase).findCustomerById(1L);
        verify(crmUseCase, never()).getCashbackPorPedido(any(), any(), anyInt(), anyInt());
    }

    @Test
    void cashbackPorPedido_tipoInvalido_400() throws Exception {
        mockMvc.perform(get("/crm/customers/1/cashback/por-pedido").param("tipo", "GANHO")
                        .principal(com("CRM_CUSTOMER_READ", "CASHBACK_READ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_FILTER"));
    }

    @Test
    void revokeCashbackDoPedido_devolveTotalESaldo_eAudita() throws Exception {
        when(cashbackUseCase.revokeOrder(1L, 3943L, "Venda cancelada")).thenReturn(
                new CashbackUseCase.RevogacaoPedido(new java.math.BigDecimal("1.50"), new java.math.BigDecimal("4.00")));

        mockMvc.perform(post("/crm/customers/1/cashback/por-pedido/3943/revoke").principal(AUTH)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"  Venda cancelada \"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1.50))
                .andExpect(jsonPath("$.saldo").value(4.00));

        verify(publisher).publishEvent(any(Object.class));
    }

    @Test
    void revokeCashbackDoPedido_motivoCurto_400() throws Exception {
        mockMvc.perform(post("/crm/customers/1/cashback/por-pedido/3943/revoke").principal(AUTH)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"ok\"}"))
                .andExpect(status().isBadRequest());

        verify(cashbackUseCase, never()).revokeOrder(any(), any(), any());
    }

    @Test
    void revokeCashbackDoPedido_semGanhoVivo_409() throws Exception {
        when(cashbackUseCase.revokeOrder(1L, 3943L, "Venda cancelada")).thenThrow(
                com.cernecommerce.core.domain.exception.cashback.CashbackEntryNotRevocableException.doPedido(3943L));

        mockMvc.perform(post("/crm/customers/1/cashback/por-pedido/3943/revoke").principal(AUTH)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"Venda cancelada\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CASHBACK_ENTRY_NOT_REVOCABLE"));
    }

    @Test
    void revokeCashback_comMotivo_passaOMotivo() throws Exception {
        var earned = com.cernecommerce.core.domain.model.cashback.CashbackEntry.of(5L, 1L, 77L, null,
                com.cernecommerce.core.domain.model.cashback.CashbackEntryType.EARNED, new BigDecimal("8.00"),
                Instant.now(), null, null, Instant.now());
        when(cashbackUseCase.revokeEntry(1L, 5L, "Lançado errado")).thenReturn(
                com.cernecommerce.core.domain.model.cashback.CashbackEntry.reversed(earned, Instant.now())
                        .withRevokeReason("Lançado errado"));

        mockMvc.perform(post("/crm/customers/1/cashback/5/revoke").principal(AUTH)
                        .contentType(org.springframework.http.MediaType.APPLICATION_JSON)
                        .content("{\"motivo\":\"Lançado errado\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.revokeReason").value("Lançado errado"));
    }

    @Test
    void cashbackPorMes_mesesForaDaFaixa_400() throws Exception {
        mockMvc.perform(get("/crm/customers/1/cashback/por-mes").param("meses", "37")
                        .principal(com("CRM_CUSTOMER_READ", "CASHBACK_READ")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_FILTER"));
    }

    @Test
    void cashbackPorMes_comPermissao_devolveOsMeses() throws Exception {
        when(crmUseCase.getCashbackPorMes(1L, 12)).thenReturn(List.of(
                new com.cernecommerce.core.domain.model.crm.CashbackPorMes("2026-12", new java.math.BigDecimal("1.50"),
                        java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO)));

        mockMvc.perform(get("/crm/customers/1/cashback/por-mes").principal(com("CRM_CUSTOMER_READ", "CASHBACK_READ")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].mes").value("2026-12"))
                .andExpect(jsonPath("$[0].ganho").value(1.50));
    }
}
