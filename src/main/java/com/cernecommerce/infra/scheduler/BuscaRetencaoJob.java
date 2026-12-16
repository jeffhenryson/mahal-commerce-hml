package com.cernecommerce.infra.scheduler;

import com.cernecommerce.core.ports.in.BuscaEventosUseCase;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Retenção do registro de buscas (PROMPT_BACKEND_BUSCA_PRODUTOS §2.4): apaga os eventos com mais de 180 dias. */
@Component
public class BuscaRetencaoJob {

    private static final Logger log = LoggerFactory.getLogger(BuscaRetencaoJob.class);

    private final BuscaEventosUseCase eventos;
    private final int retencaoDias;

    public BuscaRetencaoJob(BuscaEventosUseCase eventos,
            @Value("${busca.registro.retencao-dias:" + BuscaEventosUseCase.RETENCAO_DIAS + "}") int retencaoDias) {
        this.eventos = eventos;
        this.retencaoDias = retencaoDias;
    }

    @Scheduled(cron = "${busca.registro.retencao.cron:0 15 4 * * *}")
    @SchedulerLock(name = "buscaRetencao", lockAtMostFor = "PT15M", lockAtLeastFor = "PT2M")
    public void executar() {
        long apagados = eventos.aplicarRetencao(retencaoDias);
        log.info("scheduler.busca.retencao.done retencaoDias={} eventosApagados={}", retencaoDias, apagados);
    }
}
