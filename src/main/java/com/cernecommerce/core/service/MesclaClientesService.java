package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.crm.CustomerNotFoundException;
import com.cernecommerce.core.domain.exception.crm.MesclaClientesException;
import com.cernecommerce.core.domain.exception.crm.MesclaClientesException.Motivo;
import com.cernecommerce.core.domain.model.crm.CampoMescla;
import com.cernecommerce.core.domain.model.crm.ClienteAtencao;
import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.crm.LadoMescla;
import com.cernecommerce.core.domain.model.crm.Tag;
import com.cernecommerce.core.ports.in.MesclaClientesUseCase;
import com.cernecommerce.core.ports.in.ReceivableUseCase;
import com.cernecommerce.core.ports.out.cashback.CashbackEntryRepository;
import com.cernecommerce.core.ports.out.crm.ClienteAtencaoRepository;
import com.cernecommerce.core.ports.out.crm.CustomerInsightsRepository;
import com.cernecommerce.core.ports.out.crm.CustomerRepository;
import com.cernecommerce.core.ports.out.crm.CustomerTagRepository;
import com.cernecommerce.core.ports.out.crm.MesclaClientesRepository;
import com.cernecommerce.core.ports.out.ecommerce.CentralPedidosConfigRepository;
import com.cernecommerce.core.ports.out.pdv.ComandaRepository;
import com.cernecommerce.core.ports.out.salao.SalaoAutoatendimentoRepository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * V241 — mescla de clientes. Ver {@link MesclaClientesUseCase}.
 *
 * <p>A ordem importa: as duas linhas são travadas antes de qualquer leitura (a venda em andamento com um dos dois
 * espera, porque a chave estrangeira pede a mesma linha), e a origem é anonimizada antes de o destino receber o
 * e-mail ou o CPF dela, que são únicos.</p>
 */
public class MesclaClientesService implements MesclaClientesUseCase {

    private final MesclaClientesRepository mescla;
    private final CustomerRepository customers;
    private final CustomerTagRepository tags;
    private final CustomerInsightsRepository insights;
    private final ClienteAtencaoRepository atencao;
    private final CashbackEntryRepository cashback;
    private final ReceivableUseCase fiado;
    private final ComandaRepository comandas;
    private final SalaoAutoatendimentoRepository salao;
    private final CentralPedidosConfigRepository centralConfig;
    private final Clock clock;

    public MesclaClientesService(MesclaClientesRepository mescla, CustomerRepository customers,
            CustomerTagRepository tags, CustomerInsightsRepository insights, ClienteAtencaoRepository atencao,
            CashbackEntryRepository cashback, ReceivableUseCase fiado, ComandaRepository comandas,
            SalaoAutoatendimentoRepository salao, CentralPedidosConfigRepository centralConfig, Clock clock) {
        this.mescla = mescla;
        this.customers = customers;
        this.tags = tags;
        this.insights = insights;
        this.atencao = atencao;
        this.cashback = cashback;
        this.fiado = fiado;
        this.comandas = comandas;
        this.salao = salao;
        this.centralConfig = centralConfig;
        this.clock = clock;
    }

    private com.cernecommerce.core.ports.out.crm.MetricasClienteGatilho metricasCliente = id -> { };

    /** V242 — os pedidos da origem passam a contar no RFM do destino. Setter para não mudar o construtor. */
    public void setMetricasCliente(com.cernecommerce.core.ports.out.crm.MetricasClienteGatilho metricasCliente) {
        this.metricasCliente = metricasCliente;
    }

    @Override
    @Transactional(readOnly = true)
    public Previa previa(Long destinoId, Long origemId) {
        Customer destino = ativo(destinoId);
        Customer origem = ativo(origemId);
        Instant agora = clock.instant();
        Lado ladoDestino = lado(destino, agora);
        Lado ladoOrigem = lado(origem, agora);
        boolean acimaDoLimite = ladoOrigem.fiadoAberto().signum() > 0 && !destinoId.equals(origemId)
                && ladoDestino.limiteCredito() != null
                && ladoDestino.fiadoAberto().add(ladoOrigem.fiadoAberto()).compareTo(ladoDestino.limiteCredito()) > 0;
        return new Previa(ladoDestino, ladoOrigem, CampoMescla.conflitos(destino, origem),
                bloqueios(destino, origem, agora), acimaDoLimite);
    }

    @Override
    @Transactional
    public Resultado mesclar(Long destinoId, Long origemId, Map<String, LadoMescla> campos, String motivo,
            String username) {
        Map<CampoMescla, LadoMescla> escolhas = escolhas(campos);
        if (destinoId.equals(origemId)) {
            throw new MesclaClientesException(Motivo.MERGE_SAME_CUSTOMER);
        }
        mescla.travar(destinoId, origemId);
        Customer destino = ativo(destinoId);
        Customer origem = ativo(origemId);
        Instant agora = clock.instant();
        bloqueios(destino, origem, agora).stream().findFirst().ifPresent(m -> {
            throw new MesclaClientesException(m);
        });

        encerrarAtencaoMenor(destinoId, origemId, username, agora);
        Map<String, List<Long>> movidos = mescla.mover(origemId, destinoId);
        if (!customers.anonymize(origemId, Customer.NOME_ANONIMIZADO, agora)) {
            throw new CustomerNotFoundException(origemId);
        }
        mescla.registrar(origemId, destinoId, motivo.strip(), movidos, username, agora);
        customers.save(CampoMescla.juntar(destino, origem, escolhas));
        insights.recalculateSegments(destinoId, agora);
        metricasCliente.mudou(destinoId);
        return new Resultado(destinoId, origemId, movidos);
    }

    private static Map<CampoMescla, LadoMescla> escolhas(Map<String, LadoMescla> campos) {
        Map<CampoMescla, LadoMescla> escolhas = new EnumMap<>(CampoMescla.class);
        if (campos != null) {
            campos.forEach((chave, lado) -> escolhas.put(CampoMescla.porChave(chave)
                    .orElseThrow(() -> new MesclaClientesException(Motivo.MERGE_INVALID_FIELD, chave)),
                    lado == null ? LadoMescla.DESTINO : lado));
        }
        return escolhas;
    }

    private List<Motivo> bloqueios(Customer destino, Customer origem, Instant agora) {
        if (destino.id().equals(origem.id())) {
            return List.of(Motivo.MERGE_SAME_CUSTOMER);
        }
        List<Motivo> bloqueios = new ArrayList<>();
        if (CampoMescla.CPF.conflita(destino, origem)) {
            bloqueios.add(Motivo.MERGE_CPF_CONFLICT);
        }
        if (mescla.temConta(origem.id())) {
            bloqueios.add(Motivo.MERGE_APP_ACCOUNT);
        }
        Duration validade = Duration.ofMinutes(centralConfig.atual().expiracaoSolicitacaoMin());
        if (!comandas.findOpenIdsByCustomerId(origem.id()).isEmpty()
                || salao.existsPendenteDoCliente(origem.id(), agora.minus(validade))) {
            bloqueios.add(Motivo.MERGE_OPEN_COMANDA);
        }
        return bloqueios;
    }

    /** Com os dois "de olho", fica o nível mais alto; no empate, a marcação do destino. */
    private void encerrarAtencaoMenor(Long destinoId, Long origemId, String username, Instant agora) {
        Optional<ClienteAtencao> doDestino = atencao.findAtiva(destinoId);
        Optional<ClienteAtencao> daOrigem = atencao.findAtiva(origemId);
        if (doDestino.isEmpty() || daOrigem.isEmpty()) {
            return;
        }
        ClienteAtencao menor = daOrigem.get().nivel().acimaDe(doDestino.get().nivel()) ? doDestino.get()
                : daOrigem.get();
        atencao.save(menor.removida(username, "Encerrada na mescla de cadastros: ficou a marcação de nível maior ou igual",
                agora));
    }

    private Lado lado(Customer cliente, Instant agora) {
        ReceivableUseCase.CustomerBalance saldo = fiado.balance(cliente.id());
        return new Lado(cliente, tags.findTagsByCustomerId(cliente.id()).stream().map(Tag::nome).sorted().toList(),
                mescla.contar(cliente.id()), zeroSeNulo(saldo.openBalance()), saldo.creditLimit(),
                zeroSeNulo(cashback.sumAvailableByCustomerId(cliente.id(), agora)),
                atencao.findAtiva(cliente.id()).map(ClienteAtencao::nivel).orElse(null));
    }

    private static BigDecimal zeroSeNulo(BigDecimal valor) {
        return Objects.requireNonNullElse(valor, BigDecimal.ZERO);
    }

    private Customer ativo(Long id) {
        return customers.findById(id).filter(c -> !c.isAnonymized())
                .orElseThrow(() -> new CustomerNotFoundException(id, customers.findMergedInto(id).orElse(null)));
    }
}
