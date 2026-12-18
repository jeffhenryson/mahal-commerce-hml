package com.cernecommerce.infra.scheduler;

import com.cernecommerce.core.ports.in.MetricasClienteUseCase;
import com.cernecommerce.core.ports.in.RetornoContatoUseCase;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * V242 — refaz cortes, notas, segmentos RFM e o histórico do mês da base inteira, todo dia. As notas dependem do tempo e
 * dos outros clientes, então mudam mesmo sem venda.
 */
@Component
public class MetricasClienteJob {

    private static final Logger log = LoggerFactory.getLogger(MetricasClienteJob.class);

    private final MetricasClienteUseCase metricas;
    private final RetornoContatoUseCase retornos;
    private final boolean backfillNaSubida;

    public MetricasClienteJob(MetricasClienteUseCase metricas, RetornoContatoUseCase retornos,
            @Value("${crm.metricas.backfill-na-subida:true}") boolean backfillNaSubida) {
        this.metricas = metricas;
        this.retornos = retornos;
        this.backfillNaSubida = backfillNaSubida;
    }

    @Scheduled(cron = "${crm.metricas.cron:0 0 3 * * *}", zone = "America/Sao_Paulo")
    @SchedulerLock(name = "metricasClienteRecalc", lockAtMostFor = "PT30M", lockAtLeastFor = "PT30S")
    public void recalcular() {
        rodar("diario");
        try {
            log.info("scheduler.crm.contatos.done clientes={}", retornos.recalcularRecentes());
        } catch (RuntimeException e) {
            log.error("scheduler.crm.contatos.failed", e);
        }
    }

    /** Só na primeira subida com a V242. Duas instâncias subindo juntas fazem a conta duas vezes, sem outro efeito. */
    @Async("taskExecutor")
    @EventListener(ApplicationReadyEvent.class)
    public void backfill() {
        if (backfillNaSubida && !metricas.temCortes()) {
            rodar("backfill");
        }
    }

    private void rodar(String origem) {
        try {
            log.info("scheduler.crm.metricas.done origem={} clientes={}", origem, metricas.recalcularTodos());
        } catch (RuntimeException e) {
            log.error("scheduler.crm.metricas.failed origem={}", origem, e);
        }
    }
}
