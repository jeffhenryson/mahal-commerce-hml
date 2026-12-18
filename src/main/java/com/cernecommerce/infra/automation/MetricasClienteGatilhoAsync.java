package com.cernecommerce.infra.automation;

import com.cernecommerce.core.ports.in.MetricasClienteUseCase;
import com.cernecommerce.core.ports.in.RetornoContatoUseCase;
import com.cernecommerce.core.ports.out.AfterCommitExecutor;
import com.cernecommerce.core.ports.out.crm.MetricasClienteGatilho;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;

/**
 * {@link MetricasClienteGatilho}: um recálculo por cliente e por transação, depois do commit, no {@code taskExecutor}.
 * Cada cliente tem a sua transação. O que falhar aqui o job das 3h corrige.
 */
@Component
public class MetricasClienteGatilhoAsync implements MetricasClienteGatilho {

    private static final Logger log = LoggerFactory.getLogger(MetricasClienteGatilhoAsync.class);
    private static final String LOTE = "crm.metricas-cliente";

    private final AfterCommitExecutor afterCommit;
    private final MetricasClienteUseCase metricas;
    private final RetornoContatoUseCase retornos;
    private final Executor executor;

    public MetricasClienteGatilhoAsync(AfterCommitExecutor afterCommit, MetricasClienteUseCase metricas,
            RetornoContatoUseCase retornos, @Qualifier("taskExecutor") Executor executor) {
        this.afterCommit = afterCommit;
        this.metricas = metricas;
        this.retornos = retornos;
        this.executor = executor;
    }

    @Override
    public void mudou(Long customerId) {
        if (customerId != null) {
            afterCommit.accumulate(LOTE, customerId, this::agendar);
        }
    }

    private void agendar(List<Long> customerIds) {
        Set<Long> ids = new LinkedHashSet<>(customerIds);
        try {
            executor.execute(() -> ids.forEach(this::recalcular));
        } catch (RejectedExecutionException e) {
            log.error("crm.metricas.recalculo.recusado customerIds={}", ids, e);
        }
    }

    private void recalcular(Long customerId) {
        try {
            metricas.recalcular(customerId);
        } catch (RuntimeException e) {
            log.error("crm.metricas.recalculo.falhou customerId={}", customerId, e);
        }
        try {
            retornos.recalcular(customerId);
        } catch (RuntimeException e) {
            log.error("crm.contatos.retorno.falhou customerId={}", customerId, e);
        }
    }
}
