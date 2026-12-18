package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.crm.InvalidCustomerFilterException;
import com.cernecommerce.core.domain.exception.crm.SegmentoSalvoException;
import com.cernecommerce.core.domain.model.crm.CampaignAutomation;
import com.cernecommerce.core.domain.model.crm.ClienteMetricas;
import com.cernecommerce.core.domain.model.crm.CustomerFilter;
import com.cernecommerce.core.domain.model.crm.DetectorDuplicados.Duplicado;
import com.cernecommerce.core.domain.model.crm.LimitesOportunidade;
import com.cernecommerce.core.domain.model.crm.DetectorDuplicados;
import com.cernecommerce.core.domain.model.crm.SegmentoSalvo;
import com.cernecommerce.core.ports.in.SegmentoSalvoUseCase;
import com.cernecommerce.core.ports.out.SystemConfigPort;
import com.cernecommerce.core.ports.out.crm.CampaignAutomationRepository;
import com.cernecommerce.core.ports.out.crm.ClienteListaQuery;
import com.cernecommerce.core.ports.out.crm.SegmentoSalvoRepository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/** Ver {@link SegmentoSalvoUseCase}. */
@Transactional(readOnly = true)
public class SegmentoSalvoService implements SegmentoSalvoUseCase {

    private final SegmentoSalvoRepository repository;
    private final CampaignAutomationRepository automations;
    private final BuscaClientes busca;
    private final Clock clock;

    public SegmentoSalvoService(SegmentoSalvoRepository repository, CampaignAutomationRepository automations,
            ClienteListaQuery clienteLista, SystemConfigPort systemConfig, Clock clock) {
        this.repository = repository;
        this.automations = automations;
        this.busca = new BuscaClientes(clienteLista, systemConfig);
        this.clock = clock;
    }

    @Override
    public List<SegmentoContado> listar(UnaryOperator<CustomerFilter> visivel) {
        return repository.findAll().stream().map(s -> contar(s, visivel)).toList();
    }

    @Override
    public SegmentoContado contar(SegmentoSalvo segmento, UnaryOperator<CustomerFilter> visivel) {
        try {
            return new SegmentoContado(segmento, busca.ids(visivel.apply(segmento.filtro())).size());
        } catch (InvalidCustomerFilterException e) {
            // Um critério gravado que deixou de valer não pode derrubar a lista inteira.
            return new SegmentoContado(segmento, null);
        }
    }

    @Override
    @Transactional
    public SegmentoSalvo criar(String nome, String descricao, Map<String, ?> criterios, String usuario) {
        Instant agora = clock.instant();
        SegmentoSalvo novo = new SegmentoSalvo(null, nome, descricao, SegmentoSalvo.lerCriterios(criterios), usuario,
                agora, agora);
        exigirNomeLivre(novo);
        return repository.save(novo);
    }

    @Override
    @Transactional
    public SegmentoSalvo atualizar(Long id, String nome, String descricao, Map<String, ?> criterios) {
        SegmentoSalvo atual = exigir(id);
        SegmentoSalvo novo = new SegmentoSalvo(id, nome, descricao, SegmentoSalvo.lerCriterios(criterios),
                atual.criadoPor(), atual.criadoEm(), clock.instant());
        exigirNomeLivre(novo);
        return repository.save(novo);
    }

    @Override
    @Transactional
    public SegmentoSalvo apagar(Long id) {
        SegmentoSalvo segmento = exigir(id);
        String emUso = automations.findAll().stream().filter(a -> id.equals(a.segmentoSalvoId()))
                .map(CampaignAutomation::nome).sorted().collect(Collectors.joining(", "));
        if (!emUso.isEmpty()) {
            throw SegmentoSalvoException.emUso(emUso);
        }
        repository.deleteById(id);
        return segmento;
    }

    @Override
    public Optional<List<Long>> clientes(Long id, UnaryOperator<CustomerFilter> visivel) {
        return repository.findById(id).map(s -> busca.ids(visivel.apply(s.filtro())));
    }

    @Override
    public boolean contem(Long id, Long customerId) {
        return repository.findById(id).map(s -> contem(s, customerId)).orElse(false);
    }

    private boolean contem(SegmentoSalvo segmento, Long customerId) {
        try {
            CustomerFilter f = segmento.filtro();
            // Duplicado só se sabe olhando o grupo inteiro: com um id só, o grupo sobraria com um e sairia.
            CustomerFilter alvo = f.criterios().possiveisDuplicados() ? f
                    : f.comCriterios(f.criterios().comIds(List.of(customerId)));
            return busca.ids(alvo).contains(customerId);
        } catch (InvalidCustomerFilterException e) {
            // Critério que deixou de valer: não dispara, sem derrubar as outras automações do mesmo evento.
            return false;
        }
    }

    @Override
    public boolean existe(Long id) {
        return repository.findById(id).isPresent();
    }

    private SegmentoSalvo exigir(Long id) {
        return repository.findById(id).orElseThrow(() -> SegmentoSalvoException.naoEncontrado(id));
    }

    private void exigirNomeLivre(SegmentoSalvo segmento) {
        repository.findByNome(segmento.nome()).filter(outro -> !outro.id().equals(segmento.id())).ifPresent(outro -> {
            throw SegmentoSalvoException.nomeEmUso(outro.nome());
        });
    }

    /** Quem passa num filtro da base de clientes: a mesma regra na lista, no export e no segmento salvo. */
    static class BuscaClientes {

        /** Teto de ids num IN: acima disso a consulta é dividida. */
        static final int MAX_IDS_NA_CONSULTA = 1000;

        private final ClienteListaQuery clienteLista;
        private final SystemConfigPort systemConfig;

        BuscaClientes(ClienteListaQuery clienteLista, SystemConfigPort systemConfig) {
            this.clienteLista = clienteLista;
            this.systemConfig = systemConfig;
        }

        /** Todos os que passam, na ordem do filtro. */
        List<Long> ids(CustomerFilter filter) {
            return (filter.criterios().possiveisDuplicados()
                    ? duplicadosEmOrdem(filter, DetectorDuplicados.detectar(clienteLista.identidades()))
                    : clienteLista.listarTodos(consulta(filter))).stream().map(ClienteMetricas::customerId).toList();
        }

        ClienteListaQuery.Consulta consulta(CustomerFilter filter) {
            return consulta(filter, filter.oportunidade() == null ? LimitesOportunidade.PADRAO : limites());
        }

        /** Com os limites das oportunidades, mesmo sem filtrar por uma. */
        ClienteListaQuery.Consulta consultaDeOportunidades(CustomerFilter filter) {
            return consulta(filter, limites());
        }

        private LimitesOportunidade limites() {
            return OportunidadeConfigService.limites(systemConfig);
        }

        private ClienteListaQuery.Consulta consulta(CustomerFilter filter, LimitesOportunidade limites) {
            BigDecimal geral = systemConfig.getDecimal(ReceivableService.DEFAULT_CREDIT_LIMIT_KEY, BigDecimal.ZERO);
            return new ClienteListaQuery.Consulta(filter, Instant.now(),
                    systemConfig.getDecimal(ReceivableService.DEFAULT_CREDIT_LIMIT_BALCAO_KEY, geral),
                    systemConfig.getDecimal(ReceivableService.DEFAULT_CREDIT_LIMIT_MESA_KEY, geral), limites);
        }

        /**
         * Os possíveis duplicados são achados na base inteira e os outros filtros vêm depois; o grupo que ficar com
         * um só cliente sai. Os do mesmo grupo vêm juntos, e os grupos seguem a ordem pedida pelo primeiro deles.
         */
        List<ClienteMetricas> duplicadosEmOrdem(CustomerFilter filter, Map<Long, Duplicado> duplicados) {
            List<Long> pedidos = filter.criterios().ids();
            Collection<Long> candidatos = pedidos == null ? duplicados.keySet()
                    : pedidos.stream().filter(duplicados::containsKey).toList();
            // Na base muito repetida o IN ficaria grande demais: lê tudo e separa aqui.
            CustomerFilter comIds = candidatos.size() > MAX_IDS_NA_CONSULTA ? filter
                    : filter.comCriterios(filter.criterios().comIds(List.copyOf(candidatos)));
            Map<Long, List<ClienteMetricas>> grupos = new LinkedHashMap<>();
            for (ClienteMetricas m : clienteLista.listarTodos(consulta(comIds))) {
                Duplicado d = duplicados.get(m.customerId());
                if (d != null) {
                    grupos.computeIfAbsent(d.grupo(), k -> new ArrayList<>()).add(m);
                }
            }
            return grupos.values().stream().filter(g -> g.size() > 1).flatMap(List::stream).toList();
        }
    }
}
