package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.crm.CustomerNotFoundException;
import com.cernecommerce.core.domain.model.crm.CalculadoraRfm;
import com.cernecommerce.core.domain.model.crm.CalculadoraRfm.Compra;
import com.cernecommerce.core.domain.model.crm.CortesRfm;
import com.cernecommerce.core.domain.model.crm.MatrizRfm;
import com.cernecommerce.core.domain.model.crm.SegmentoRfm;
import com.cernecommerce.core.ports.in.MetricasClienteUseCase;
import com.cernecommerce.core.ports.out.crm.CustomerRepository;
import com.cernecommerce.core.ports.out.crm.MetricasClienteRepository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** Ver {@link MetricasClienteUseCase}. */
@Transactional(readOnly = true)
public class MetricasClienteService implements MetricasClienteUseCase {

    private final MetricasClienteRepository repository;
    private final CustomerRepository customers;
    private final Clock clock;

    public MetricasClienteService(MetricasClienteRepository repository, CustomerRepository customers, Clock clock) {
        this.repository = repository;
        this.customers = customers;
        this.clock = clock;
    }

    @Override
    @Transactional
    public int recalcularTodos() {
        Instant agora = agora();
        LocalDate hoje = hoje(agora);
        List<Long> clientes = repository.travar(null, hoje, agora);
        Map<Long, List<Compra>> compras = repository.compras(null).stream()
                .collect(Collectors.groupingBy(Compra::customerId));
        CortesRfm cortes = CalculadoraRfm.cortes(compras.values(), agora);
        repository.gravarCortes(cortes);
        repository.gravar(clientes.stream().map(id -> CalculadoraRfm.calcular(id,
                compras.getOrDefault(id, List.of()), cortes, agora)).toList(), hoje, agora);
        repository.gravarHistorico(null, YearMonth.from(hoje).toString());
        return clientes.size();
    }

    @Override
    @Transactional
    public void recalcular(Long customerId) {
        Instant agora = agora();
        LocalDate hoje = hoje(agora);
        if (repository.travar(customerId, hoje, agora).isEmpty()) {
            return;
        }
        // Antes da primeira rodada não há cortes: as notas saem provisórias e a rodada as refaz.
        CortesRfm cortes = repository.cortes().orElseGet(() -> new CortesRfm(List.of(), List.of(), List.of(),
                BigDecimal.ZERO, agora));
        repository.gravar(List.of(CalculadoraRfm.calcular(customerId, repository.compras(customerId), cortes, agora)),
                hoje, agora);
        repository.gravarHistorico(customerId, YearMonth.from(hoje).toString());
    }

    @Override
    public boolean temCortes() {
        return repository.cortes().isPresent();
    }

    @Override
    public MatrizRfm matriz() {
        Map<String, MatrizRfm.Celula> preenchidas = repository.celulas().stream()
                .collect(Collectors.toMap(c -> c.r() + ":" + c.f(), c -> c));
        List<MatrizRfm.Celula> celulas = new ArrayList<>();
        for (int r = 5; r >= 1; r--) {
            for (int f = 5; f >= 1; f--) {
                celulas.add(preenchidas.getOrDefault(r + ":" + f,
                        new MatrizRfm.Celula(r, f, 0, BigDecimal.ZERO.setScale(2), SegmentoRfm.dasNotas(r, f))));
            }
        }
        return new MatrizRfm(repository.cortes().map(CortesRfm::calculadoEm).orElse(null), celulas,
                contarPorSegmento().entrySet().stream()
                        .map(e -> new MatrizRfm.Segmento(e.getKey(), e.getValue())).toList());
    }

    @Override
    public Map<SegmentoRfm, Long> contarPorSegmento() {
        Map<SegmentoRfm, Long> contagem = repository.contarPorSegmento();
        Map<SegmentoRfm, Long> todos = new EnumMap<>(SegmentoRfm.class);
        for (SegmentoRfm s : SegmentoRfm.values()) {
            todos.put(s, contagem.getOrDefault(s, 0L));
        }
        return todos;
    }

    @Override
    public List<MatrizRfm.MesRfm> historico(Long customerId, int meses) {
        customers.findById(customerId).filter(c -> !c.isAnonymized())
                .orElseThrow(() -> new CustomerNotFoundException(customerId,
                        customers.findMergedInto(customerId).orElse(null)));
        return repository.historico(customerId,
                YearMonth.from(hoje(agora())).minusMonths(meses - 1L).toString());
    }

    /** O banco guarda microssegundos. */
    private Instant agora() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
    }

    private static LocalDate hoje(Instant agora) {
        return LocalDate.ofInstant(agora, CalculadoraRfm.ZONA_LOJA);
    }
}
