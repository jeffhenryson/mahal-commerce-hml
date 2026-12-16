package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.crm.AtencaoNotActiveException;
import com.cernecommerce.core.domain.exception.crm.CustomerNotFoundException;
import com.cernecommerce.core.domain.exception.crm.InvalidAtencaoException;
import com.cernecommerce.core.domain.exception.pedido.OrderNotFoundException;
import com.cernecommerce.core.domain.model.crm.AtencaoDetalhe;
import com.cernecommerce.core.domain.model.crm.AtencaoResumo;
import com.cernecommerce.core.domain.model.crm.ClienteAtencao;
import com.cernecommerce.core.domain.model.crm.ClienteOcorrencia;
import com.cernecommerce.core.domain.model.crm.MotivoAtencao;
import com.cernecommerce.core.domain.model.crm.NivelAtencao;
import com.cernecommerce.core.ports.in.ClienteAtencaoUseCase;
import com.cernecommerce.core.ports.out.SystemConfigPort;
import com.cernecommerce.core.ports.out.crm.ClienteAtencaoRepository;
import com.cernecommerce.core.ports.out.crm.CustomerRepository;
import com.cernecommerce.core.ports.out.pedido.OrderRepository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** V231 — clientes "de olho". Ver {@link ClienteAtencaoUseCase}. */
public class ClienteAtencaoService implements ClienteAtencaoUseCase {

    static final String BLOQUEAR_FIADO_KEY = "crm.atencao.bloquear-fiado-confirmado";
    static final String EXCLUIR_DE_CAMPANHAS_KEY = "crm.atencao.excluir-de-campanhas";
    static final int DESCRICAO_MINIMA = 20;
    static final int MOTIVO_REMOCAO_MINIMO = 5;
    static final int ORIENTACAO_MAXIMA = 280;
    static final int PRODUTOS_MAXIMO = 500;
    static final int REVISAR_PADRAO_DIAS = 90;
    private static final ZoneId ZONA_LOJA = ZoneId.of("America/Sao_Paulo");

    private final ClienteAtencaoRepository repository;
    private final CustomerRepository customerRepository;
    private final OrderRepository orderRepository;
    private final SystemConfigPort systemConfig;
    private final Clock clock;

    public ClienteAtencaoService(ClienteAtencaoRepository repository, CustomerRepository customerRepository,
            OrderRepository orderRepository, SystemConfigPort systemConfig, Clock clock) {
        this.repository = repository;
        this.customerRepository = customerRepository;
        this.orderRepository = orderRepository;
        this.systemConfig = systemConfig;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public AtencaoDetalhe detalhe(Long customerId) {
        requireCustomer(customerId);
        return montar(customerId);
    }

    @Override
    @Transactional
    public Alteracao marcar(Long customerId, Marcacao marcacao, String username) {
        if (marcacao.nivel() == null) {
            throw new InvalidAtencaoException("Informe o nível");
        }
        if (marcacao.motivo() == null) {
            throw new InvalidAtencaoException("Informe o motivo");
        }
        String descricao = descricao(marcacao.descricao());
        String orientacao = opcional(marcacao.orientacao(), ORIENTACAO_MAXIMA, "A orientação");
        requireCustomer(customerId);

        Optional<ClienteAtencao> ativa = repository.findAtiva(customerId);
        ClienteAtencao nova = ativa
                .map(a -> a.alterada(marcacao.nivel(), marcacao.motivo(), descricao, orientacao,
                        marcacao.revisarEm() == null ? a.revisarEm() : marcacao.revisarEm()))
                .orElseGet(() -> ClienteAtencao.nova(customerId, marcacao.nivel(), marcacao.motivo(), descricao,
                        orientacao, marcacao.revisarEm() == null ? revisaoPadrao() : marcacao.revisarEm(), username,
                        clock.instant()));
        repository.save(nova);
        return new Alteracao(montar(customerId), ativa.map(ClienteAtencao::nivel).orElse(null), nova.nivel());
    }

    @Override
    @Transactional
    public Alteracao registrarOcorrencia(Long customerId, NovaOcorrencia ocorrencia, String username) {
        if (ocorrencia.ocorridoEm() == null) {
            throw new InvalidAtencaoException("Informe quando aconteceu");
        }
        String descricao = descricao(ocorrencia.descricao());
        String produtos = opcional(ocorrencia.produtos(), PRODUTOS_MAXIMO, "A lista de produtos");
        if (ocorrencia.valorEstimado() != null && ocorrencia.valorEstimado().signum() < 0) {
            throw new InvalidAtencaoException("O valor estimado não pode ser negativo");
        }
        requireCustomer(customerId);
        if (ocorrencia.orderId() != null && orderRepository.findById(ocorrencia.orderId()).isEmpty()) {
            throw new OrderNotFoundException(ocorrencia.orderId());
        }

        Optional<ClienteAtencao> ativa = repository.findAtiva(customerId);
        NivelAtencao novoNivel = ocorrencia.novoNivel();
        ClienteAtencao atual;
        if (ativa.isEmpty()) {
            atual = repository.save(ClienteAtencao.nova(customerId,
                    novoNivel == null ? NivelAtencao.OBSERVAR : novoNivel, MotivoAtencao.OUTRO, descricao, null,
                    revisaoPadrao(), username, clock.instant()));
        } else if (novoNivel != null && novoNivel.acimaDe(ativa.get().nivel())) {
            atual = repository.save(ativa.get().comNivel(novoNivel));
        } else {
            atual = ativa.get();
        }
        repository.save(new ClienteOcorrencia(null, customerId, atual.id(), ocorrencia.ocorridoEm(), descricao,
                produtos, ocorrencia.valorEstimado(), ocorrencia.orderId(), username, clock.instant()));
        return new Alteracao(montar(customerId), ativa.map(ClienteAtencao::nivel).orElse(null), atual.nivel());
    }

    @Override
    @Transactional
    public Alteracao remover(Long customerId, String motivo, String username) {
        String texto = motivo == null ? "" : motivo.strip();
        if (texto.length() < MOTIVO_REMOCAO_MINIMO) {
            throw new InvalidAtencaoException(
                    "O motivo da remoção precisa de ao menos " + MOTIVO_REMOCAO_MINIMO + " caracteres");
        }
        requireCustomer(customerId);
        ClienteAtencao ativa = repository.findAtiva(customerId)
                .orElseThrow(() -> new AtencaoNotActiveException(customerId));
        repository.save(ativa.removida(username, texto, clock.instant()));
        return new Alteracao(montar(customerId), ativa.nivel(), null);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, AtencaoResumo> resumos(Collection<Long> customerIds) {
        List<Long> ids = customerIds.stream().filter(Objects::nonNull).distinct().toList();
        return ids.isEmpty() ? Map.of() : repository.findResumos(ids);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean bloqueiaFiado(Long customerId) {
        return systemConfig.getBoolean(BLOQUEAR_FIADO_KEY, true)
                && repository.findAtiva(customerId).filter(a -> a.nivel() == NivelAtencao.CONFIRMADO).isPresent();
    }

    @Override
    @Transactional(readOnly = true)
    public Set<Long> foraDeCampanhas() {
        return systemConfig.getBoolean(EXCLUIR_DE_CAMPANHAS_KEY, true) ? repository.findMarcados() : Set.of();
    }

    @Override
    @Transactional(readOnly = true)
    public long paraRevisar() {
        return repository.countParaRevisar(hoje());
    }

    @Override
    @Transactional
    public void apagarDoCliente(Long customerId) {
        repository.deleteAllByCustomerId(customerId);
    }

    private AtencaoDetalhe montar(Long customerId) {
        return new AtencaoDetalhe(repository.findAtiva(customerId).orElse(null),
                repository.findOcorrencias(customerId), repository.findRemovidas(customerId));
    }

    /** O perfil excluído (anonimizado) não volta a ser marcado: conta como inexistente, como na ficha. */
    private void requireCustomer(Long customerId) {
        customerRepository.findById(customerId).filter(c -> !c.isAnonymized())
                .orElseThrow(() -> new CustomerNotFoundException(customerId,
                        customerRepository.findMergedInto(customerId).orElse(null)));
    }

    private LocalDate hoje() {
        return LocalDate.now(clock.withZone(ZONA_LOJA));
    }

    private LocalDate revisaoPadrao() {
        return hoje().plusDays(REVISAR_PADRAO_DIAS);
    }

    private static String descricao(String texto) {
        String limpo = texto == null ? "" : texto.strip();
        if (limpo.length() < DESCRICAO_MINIMA) {
            throw new InvalidAtencaoException("A descrição precisa de ao menos " + DESCRICAO_MINIMA + " caracteres");
        }
        return limpo;
    }

    private static String opcional(String texto, int maximo, String campo) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        String limpo = texto.strip();
        if (limpo.length() > maximo) {
            throw new InvalidAtencaoException(campo + " passa de " + maximo + " caracteres");
        }
        return limpo;
    }
}
