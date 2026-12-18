package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.crm.AutomationAuthType;
import com.cernecommerce.core.domain.model.crm.AutomationDestination;
import com.cernecommerce.core.domain.model.crm.AutomationEvent;
import com.cernecommerce.core.domain.model.crm.AutomationMetadata;
import com.cernecommerce.core.domain.model.crm.CampaignAutomation;
import com.cernecommerce.core.domain.model.crm.CampaignChannel;
import com.cernecommerce.core.domain.model.crm.CampaignLogEntry;
import com.cernecommerce.core.domain.model.crm.CampaignTrigger;
import com.cernecommerce.core.domain.model.crm.ChannelStatus;
import com.cernecommerce.core.domain.model.crm.CrmDashboardOverview;
import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.crm.CustomerMatch;
import com.cernecommerce.core.domain.model.crm.CustomerNote;
import com.cernecommerce.core.domain.model.crm.CustomerStage;
import com.cernecommerce.core.domain.model.crm.LeadResolution;
import com.cernecommerce.core.domain.model.crm.StageTransition;
import com.cernecommerce.core.domain.model.crm.Tag;
import com.cernecommerce.core.domain.model.crm.TagSummary;
import com.cernecommerce.core.domain.model.crm.WebhookTestResult;

import java.util.Collection;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.List;
import java.util.Map;

/**
 * Port de entrada do domínio <b>crm</b>.
 */
public interface CrmUseCase {

    /**
     * Cria um cliente. {@code contato} e {@code email} são opcionais desde CRM-C005 — só
     * {@code nome} e ao menos um identificador (cpf, email ou contato) são exigidos, checado no
     * compact constructor de {@link Customer}.
     *
     * @throws com.cernecommerce.core.domain.exception.crm.CustomerAlreadyExistsException
     *         se telefone, email ou cpf já estiverem cadastrados (CRM-C007)
     */
    default Customer createCustomer(String nome, String contato, String email, String cpf, String origem) {
        return createCustomer(nome, contato, email, cpf, origem, null);
    }

    /**
     * Como {@link #createCustomer(String, String, String, String, String)}, com a data de nascimento
     * (CRM-F012), opcional.
     *
     * @throws com.cernecommerce.core.domain.exception.crm.CustomerUnderageException se tiver menos de 18 anos
     */
    default Customer createCustomer(String nome, String contato, String email, String cpf, String origem,
            LocalDate dataNascimento) {
        return createCustomer(nome, contato, email, cpf, origem, dataNascimento, CustomerExtras.NONE);
    }

    /** Como a anterior, com cidade e foto (V183). */
    Customer createCustomer(String nome, String contato, String email, String cpf, String origem,
            LocalDate dataNascimento, CustomerExtras extras);

    /**
     * V183 — cidade e foto do cliente. Na atualização, campo nulo mantém o gravado e vazio apaga: um
     * client antigo, que não conhece os campos, não apaga nada ao salvar.
     *
     * @param aniversario     V243 — dia e mês sem o ano; com a data completa, precisa ser o dela
     * @param aceitaMensagens V244 — nulo mantém o gravado (no cadastro, aceita)
     */
    record CustomerExtras(String cidade, String avatarUrl, MonthDay aniversario, Boolean aceitaMensagens) {
        public CustomerExtras(String cidade, String avatarUrl, MonthDay aniversario) {
            this(cidade, avatarUrl, aniversario, null);
        }

        public CustomerExtras(String cidade, String avatarUrl) {
            this(cidade, avatarUrl, null);
        }

        public static final CustomerExtras NONE = new CustomerExtras(null, null);
    }

    /**
     * Atualiza os dados cadastrais de um cliente (CRM-C006) — é por aqui que um cliente cadastrado
     * sem CPF ganha o CPF depois. Estágio não muda por aqui. Identificadores passam pela mesma
     * normalização do cadastro ({@link com.cernecommerce.core.domain.model.crm.CustomerIdentifiers}).
     *
     * @throws com.cernecommerce.core.domain.exception.crm.CustomerNotFoundException se não existir
     * @throws com.cernecommerce.core.domain.exception.crm.CustomerAlreadyExistsException
     *         se telefone, email ou cpf pertencerem a outro cliente (CRM-C007)
     */
    default Customer updateCustomer(Long id, String nome, String contato, String email, String cpf, String origem) {
        return updateCustomer(id, nome, contato, email, cpf, origem, null);
    }

    /**
     * Como {@link #updateCustomer(Long, String, String, String, String, String)}, com a data de
     * nascimento (CRM-F012). {@code dataNascimento} nula mantém a gravada: um client que ainda não
     * conhece o campo não apaga o aniversário ao salvar o cadastro.
     *
     * @throws com.cernecommerce.core.domain.exception.crm.CustomerUnderageException se tiver menos de 18 anos
     */
    default Customer updateCustomer(Long id, String nome, String contato, String email, String cpf, String origem,
            LocalDate dataNascimento) {
        return updateCustomer(id, nome, contato, email, cpf, origem, dataNascimento, CustomerExtras.NONE);
    }

    /** Como a anterior, com cidade e foto (V183): nulo mantém, vazio apaga. */
    Customer updateCustomer(Long id, String nome, String contato, String email, String cpf, String origem,
            LocalDate dataNascimento, CustomerExtras extras);

    /**
     * Find-or-create do lead do balcão e da mesa (PDV-F020): procura por CPF e depois por
     * telefone (só dígitos); achando, reaproveita — e completa o CPF se o cadastro existente não
     * tinha —; não achando, cria em {@code NOVO_LEAD}. Nunca duplica o cliente só porque o
     * operador digitou o telefone com outra máscara.
     *
     * @throws com.cernecommerce.core.domain.exception.crm.CustomerAlreadyExistsException
     *         se achou pelo telefone um cliente com CPF diferente do informado e o CPF informado já
     *         pertence a um terceiro
     */
    default LeadResolution resolveLead(String nome, String contato, String email, String cpf, String origem) {
        return resolveLead(nome, contato, email, cpf, origem, null);
    }

    /**
     * Como {@link #resolveLead(String, String, String, String, String)}, com a data de nascimento
     * (CRM-F012): no cliente reaproveitado, só completa quando ele ainda não tem data — nunca
     * sobrescreve.
     */
    default LeadResolution resolveLead(String nome, String contato, String email, String cpf, String origem,
            LocalDate dataNascimento) {
        return resolveLead(nome, contato, email, cpf, origem, dataNascimento, null);
    }

    /** Como a anterior, com dia e mês sem o ano (V243), que também só completam. */
    LeadResolution resolveLead(String nome, String contato, String email, String cpf, String origem,
            LocalDate dataNascimento, MonthDay aniversario);

    /**
     * V243 — a resposta do cliente à pergunta do PDV.
     *
     * @throws com.cernecommerce.core.domain.exception.crm.BirthdayAlreadySetException se já tiver aniversário
     */
    Customer completarAniversario(Long id, MonthDay aniversario);

    /** V243 — o cliente não quis responder: 30 dias sem perguntar. Sem efeito em quem já tem aniversário. */
    void adiarPerguntaDeAniversario(Long id);

    /** V243 — limpa o adiamento, para o PDV perguntar no próximo atendimento. Quem não existe é ignorado. */
    void perguntarAniversarioJa(List<Long> ids);

    /**
     * Busca um cliente por id. Lança
     * {@link com.cernecommerce.core.domain.exception.crm.CustomerNotFoundException}
     * se não existir.
     */
    Customer findCustomerById(Long id);

    /**
     * Resolve nome de clientes em lote, para enriquecer telas de outro domínio (ex.: pedidos) sem
     * uma consulta por linha. Id sem cliente correspondente simplesmente não aparece no mapa — ao
     * contrário de {@link #findCustomerById}, não é um lookup pontual e não lança
     * {@link com.cernecommerce.core.domain.exception.crm.CustomerNotFoundException}.
     */
    Map<Long, String> findCustomerNames(Collection<Long> customerIds);

    /**
     * Como {@link #findCustomerNames}, com o cliente inteiro — para a tela que precisa de mais que o
     * nome (a fila de pedidos do QR do Salão mostra o contato). Id sem cliente não aparece no mapa.
     */
    Map<Long, Customer> findCustomersByIds(Collection<Long> customerIds);

    /**
     * Busca pontual por CPF, email ou contato — o "CPF na nota?" do balcão (CRM-F002). Informe
     * exatamente um critério; os demais como {@code null}. Tentados nessa ordem de prioridade
     * quando mais de um vier preenchido: cpf (identificador oficial) → email → contato.
     *
     * @throws IllegalArgumentException se nenhum critério for informado
     * @throws com.cernecommerce.core.domain.exception.crm.CustomerNotFoundException
     *         se não achar ninguém pelo critério informado
     */
    Customer lookupCustomer(String cpf, String email, String contato);

    /**
     * Quem já usa este telefone, email ou CPF (CRM-C007) — o PDV barra o cadastro duplicado e
     * oferece selecionar o existente. Devolve TODOS os clientes que batem em qualquer
     * um dos critérios informados — telefone só pelos dígitos, email aparado e sem diferenciar
     * maiúsculas, CPF com ou sem máscara —, cada um com os campos que bateram. Lista vazia quando
     * ninguém bate. Ordem por id.
     *
     * @throws IllegalArgumentException se nenhum critério for informado ou o CPF não tiver 11 dígitos
     */
    List<CustomerMatch> lookupCustomers(String phone, String email, String cpf);

    /**
     * Lista clientes paginados (mais recentes primeiro), filtrando por nome, contato, email ou CPF
     * quando {@code search} não for nulo/vazio.
     */
    PageResult<Customer> listCustomers(String search, int page, int size);

    /**
     * Lista todos os clientes correspondentes ao filtro, sem paginação — usado para exportação
     * (ex.: CSV).
     */
    List<Customer> listCustomersForExport(String search);

    /**
     * Pendência 7/8 — lista com filtros repetíveis e ordem, já com LTV, pedidos, cashback e tags
     * reais (montados em lote: algumas consultas por página, nenhuma por linha).
     */
    PageResult<com.cernecommerce.core.domain.model.crm.CustomerSummary> listCustomerSummaries(
            com.cernecommerce.core.domain.model.crm.CustomerFilter filter, int page, int size);

    /** Exportação com o mesmo filtro e a mesma ordem da lista. */
    List<Customer> listCustomersForExport(com.cernecommerce.core.domain.model.crm.CustomerFilter filter);

    /** Origens e cidades em uso, para as listas de escolha dos filtros. */
    com.cernecommerce.core.domain.model.crm.ClienteFiltros listCustomerFilterValues();

    /**
     * Põe ou tira a tag de vários clientes de uma vez. Idempotente; com {@code onlyVip}, só a tag VIP. O
     * segmento dos clientes é recalculado uma vez para o lote.
     */
    com.cernecommerce.core.domain.model.crm.TagEmLoteResultado changeTagInBulk(Collection<Long> customerIds,
            Long tagId, boolean adicionar, boolean onlyVip);

    /** O cliente com LTV, pedidos, ticket médio, última compra, cashback e tags. */
    com.cernecommerce.core.domain.model.crm.CustomerSummary getCustomerSummary(Long id);

    /**
     * Resumo da ficha (fatia B): os números da lista mais o padrão de compra, os tops e os contadores. Devolve
     * tudo; quem chama omite fiado e cashback conforme a permissão.
     */
    com.cernecommerce.core.domain.model.crm.ResumoCliente getCustomerResumo(Long id);

    /**
     * Linha do tempo do cliente, do mais recente ao mais antigo (fatia B).
     *
     * @param tipos               os tipos pedidos e permitidos; vazio = página vazia
     * @param cursor              o {@code proximoCursor} da página anterior; nulo = do começo
     * @param verDescricaoAtencao só quem gerencia a atenção (V231) vê a descrição
     */
    com.cernecommerce.core.domain.model.crm.EventoTimeline.Pagina getCustomerTimeline(Long id,
            java.util.Set<com.cernecommerce.core.domain.model.crm.EventoTimeline.Tipo> tipos, String cursor,
            int size, boolean verDescricaoAtencao);

    /**
     * Extrato de cashback agrupado por pedido e tipo (fatia C), do mais recente ao mais antigo.
     *
     * @param tipos os tipos de lançamento pedidos ({@code EARNED}, {@code REDEEMED}...); vazio = todos
     */
    PageResult<com.cernecommerce.core.domain.model.crm.CashbackPorPedido> getCashbackPorPedido(Long id,
            java.util.Set<String> tipos, int page, int size);

    /** Ganho, uso e vencimento de cashback por mês da loja, os últimos {@code meses} (fatia C). */
    List<com.cernecommerce.core.domain.model.crm.CashbackPorMes> getCashbackPorMes(Long id, int meses);

    /**
     * V183 — segmento escolhido pelo operador (Novo, Recorrente, VIP, Em Risco, Inativo), que o
     * recálculo não sobrescreve. Nulo devolve o cliente ao cálculo automático e recalcula na hora.
     */
    Customer setSegmento(Long id, String segmento);

    /**
     * Pendência 10 §3 — dos clientes pedidos, os que têm a tag VIP (a mesma regra do "Marcar"), numa
     * consulta só.
     */
    java.util.Set<Long> findVipCustomerIds(Collection<Long> customerIds);

    /** Recalcula o segmento da base inteira (o job diário chama isto). Devolve quantos foram regravados. */
    int recalculateSegments();

    /**
     * Adiciona uma nota a um cliente. Lança
     * {@link com.cernecommerce.core.domain.exception.crm.CustomerNotFoundException}
     * se o cliente não existir.
     */
    CustomerNote addNote(Long customerId, String autor, String texto);

    /**
     * Lista as notas de um cliente, mais recentes primeiro. Lança
     * {@link com.cernecommerce.core.domain.exception.crm.CustomerNotFoundException}
     * se o cliente não existir.
     */
    List<CustomerNote> listNotes(Long customerId);

    /** V183 — página de notas, mais recentes primeiro, com os anexos. */
    PageResult<CustomerNote> listNotes(Long customerId, int page, int size);

    /**
     * V183 — nota com anexos (documento ou imagem). Até {@code 5} arquivos de até 5 MB cada; tipos
     * aceitos: PDF, imagens (PNG, JPG, WEBP, GIF), TXT, CSV, DOC/DOCX e XLS/XLSX.
     *
     * @throws com.cernecommerce.core.domain.exception.crm.InvalidNoteAttachmentException se algum
     *         arquivo for recusado — nada é gravado
     */
    CustomerNote addNote(Long customerId, String autor, String texto, List<NewNoteAttachment> anexos);

    /** O arquivo de um anexo, conferindo que pertence à nota e ao cliente. */
    NoteAttachmentContent loadNoteAttachment(Long customerId, Long noteId, Long attachmentId);

    record NewNoteAttachment(String nomeArquivo, byte[] bytes) {
    }

    record NoteAttachmentContent(com.cernecommerce.core.domain.model.crm.CustomerNoteAttachment attachment,
            java.io.InputStream stream) {
    }

    /**
     * Move um cliente para um novo estágio no Kanban de atendimento, registrando a transição.
     * Lança {@link com.cernecommerce.core.domain.exception.crm.CustomerNotFoundException}
     * se o cliente não existir, ou {@link IllegalArgumentException} se {@code novoEstagio} for
     * igual ao estágio atual.
     */
    Customer moveStage(Long customerId, CustomerStage novoEstagio, String autor);

    /**
     * Lista a trilha de transições de estágio de um cliente, mais recentes primeiro. Lança
     * {@link com.cernecommerce.core.domain.exception.crm.CustomerNotFoundException}
     * se o cliente não existir.
     */
    List<StageTransition> listStageHistory(Long customerId);

    /** Agrega as métricas do CRM para o dashboard overview. */
    CrmDashboardOverview getDashboardOverview();

    /**
     * Cria uma tag. Lança
     * {@link com.cernecommerce.core.domain.exception.crm.DuplicateTagNameException}
     * se o nome já existir.
     */
    default Tag createTag(String nome) {
        return createTag(nome, false);
    }

    /**
     * PDV-F046 — com {@code onlyVip}, só cria a tag VIP (o vendedor criando-a na primeira vez); outra
     * lança {@link com.cernecommerce.core.domain.exception.crm.TagNotAllowedException}.
     */
    Tag createTag(String nome, boolean onlyVip);

    /** Lista todas as tags com a contagem de clientes associados a cada uma. */
    List<TagSummary> listTags();

    /**
     * Remove uma tag e todas as suas associações. Lança
     * {@link com.cernecommerce.core.domain.exception.crm.TagNotFoundException}
     * se não existir.
     */
    void deleteTag(Long tagId);

    /**
     * Associa uma tag a um cliente. Idempotente. Lança
     * {@link com.cernecommerce.core.domain.exception.crm.CustomerNotFoundException}
     * se o cliente não existir, ou
     * {@link com.cernecommerce.core.domain.exception.crm.TagNotFoundException}
     * se a tag não existir.
     */
    default void addTagToCustomer(Long customerId, Long tagId) {
        addTagToCustomer(customerId, tagId, false);
    }

    /**
     * PDV-F046 — com {@code onlyVip}, só associa a tag VIP; outra lança
     * {@link com.cernecommerce.core.domain.exception.crm.TagNotAllowedException}.
     */
    void addTagToCustomer(Long customerId, Long tagId, boolean onlyVip);

    /**
     * Remove a associação entre um cliente e uma tag. Lança
     * {@link com.cernecommerce.core.domain.exception.crm.CustomerNotFoundException}
     * se o cliente não existir, ou
     * {@link com.cernecommerce.core.domain.exception.crm.TagNotFoundException}
     * se a tag não existir.
     */
    default void removeTagFromCustomer(Long customerId, Long tagId) {
        removeTagFromCustomer(customerId, tagId, false);
    }

    /** PDV-F046 — com {@code onlyVip}, só desassocia a tag VIP. */
    void removeTagFromCustomer(Long customerId, Long tagId, boolean onlyVip);

    /**
     * Lista as tags associadas a um cliente. Lança
     * {@link com.cernecommerce.core.domain.exception.crm.CustomerNotFoundException}
     * se o cliente não existir.
     */
    List<Tag> listCustomerTags(Long customerId);

    /**
     * Cria uma automação de campanha (ativa por padrão). Lança
     * {@link com.cernecommerce.core.domain.exception.crm.InvalidAutomationException} quando o
     * destino não tem o campo que exige, falta o evento de um gatilho EVENTO, etc.
     */
    CampaignAutomation createAutomation(AutomationCommand command);

    /** Lista todas as automações de campanha. */
    List<CampaignAutomation> listAutomations();

    /**
     * Ativa ou desativa uma automação. Lança
     * {@link com.cernecommerce.core.domain.exception.crm.CampaignAutomationNotFoundException}
     * se não existir.
     */
    CampaignAutomation setAutomationActive(Long automationId, boolean ativa);

    /**
     * Atualiza todos os campos editáveis de uma automação existente, sem precisar recriá-la.
     * {@code webhookHeaders} {@code null} mantém o segredo salvo; {@code {}} o remove. Lança
     * {@link com.cernecommerce.core.domain.exception.crm.CampaignAutomationNotFoundException}
     * se não existir.
     */
    CampaignAutomation updateAutomation(Long automationId, AutomationCommand command);

    /**
     * Remove uma automação e seu log de disparos. Lança
     * {@link com.cernecommerce.core.domain.exception.crm.CampaignAutomationNotFoundException}
     * se não existir.
     */
    void deleteAutomation(Long automationId);

    /**
     * Dispara uma automação manualmente: resolve os clientes do {@code segmentoAlvo} e cria uma
     * {@link CampaignLogEntry} por cliente, entregando pelo destino da automação (status
     * {@code ENVIADO}/{@code FALHA} conforme o resultado). Webhook próprio sem {@code webhookUrl}
     * mantém o comportamento legado — status {@code PENDENTE_INTEGRACAO}, sem envio real. Um
     * cliente-alvo com falha não interrompe o disparo para os demais. Lança
     * {@link com.cernecommerce.core.domain.exception.crm.CampaignAutomationNotFoundException}
     * se a automação não existir.
     */
    List<CampaignLogEntry> dispatchAutomation(Long automationId);

    /**
     * Dispara um payload de teste pelo destino da automação, com um cliente fictício — não
     * persiste {@link CampaignLogEntry}. Destino WhatsApp não envia (cliente fictício). Lança
     * {@link com.cernecommerce.core.domain.exception.crm.CampaignAutomationNotFoundException}
     * se a automação não existir, ou
     * {@link com.cernecommerce.core.domain.exception.crm.AutomationWebhookNotConfiguredException}
     * se o destino não tiver o campo que exige (ex.: {@code webhookUrl}).
     */
    WebhookTestResult testAutomation(Long automationId);

    /**
     * Lista o log de disparos de uma automação, mais recentes primeiro. Lança
     * {@link com.cernecommerce.core.domain.exception.crm.CampaignAutomationNotFoundException}
     * se a automação não existir.
     */
    List<CampaignLogEntry> listAutomationLog(Long automationId);

    /**
     * Status de conexão dos canais de envio (WhatsApp/E-mail) — o badge da tela de Automações.
     * WhatsApp vem da integração com a Cloud API (mesmo {@code connected} da tela de Integrações).
     */
    List<ChannelStatus> getChannelStatus();

    /**
     * Campos editáveis de uma automação (POST/PUT). {@code webhookHeaders} é o segredo de
     * autenticação do webhook próprio: {@code null} mantém o salvo, {@code {}} remove.
     */
    record AutomationCommand(
            String nome,
            CampaignTrigger gatilho,
            AutomationEvent evento,
            CustomerStage segmentoAlvo,
            CampaignChannel canal,
            String template,
            AutomationDestination destino,
            String webhookUrl,
            String workflowPath,
            String whatsappTemplate,
            String whatsappIdioma,
            AutomationAuthType authTipo,
            String authHeaderNome,
            Map<String, String> webhookHeaders,
            List<AutomationMetadata> metadados,
            Long segmentoSalvoId) {

        /** Sem segmento salvo. */
        public AutomationCommand(String nome, CampaignTrigger gatilho, AutomationEvent evento,
                CustomerStage segmentoAlvo, CampaignChannel canal, String template, AutomationDestination destino,
                String webhookUrl, String workflowPath, String whatsappTemplate, String whatsappIdioma,
                AutomationAuthType authTipo, String authHeaderNome, Map<String, String> webhookHeaders,
                List<AutomationMetadata> metadados) {
            this(nome, gatilho, evento, segmentoAlvo, canal, template, destino, webhookUrl, workflowPath,
                    whatsappTemplate, whatsappIdioma, authTipo, authHeaderNome, webhookHeaders, metadados, null);
        }

        @Override
        public String toString() {
            return "AutomationCommand[nome=" + nome + ", gatilho=" + gatilho + ", evento=" + evento
                    + ", destino=" + destino + ", authTipo=" + authTipo
                    + ", webhookHeaders=" + (webhookHeaders == null ? "null" : "***") + "]";
        }
    }
}
