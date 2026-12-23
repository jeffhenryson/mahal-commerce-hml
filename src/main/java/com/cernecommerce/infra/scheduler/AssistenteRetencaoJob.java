package com.cernecommerce.infra.scheduler;

import com.cernecommerce.core.ports.in.AssistenteConversaUseCase;
import com.cernecommerce.core.ports.in.AssistenteUsoUseCase;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Retenção do assistente de IA: apaga conversas sem atividade há mais de
 * {@code assistente.retencao-dias} (90 por padrão), com mensagens e ações, e fecha ações que
 * ficaram para trás (pendentes vencidas, execuções interrompidas). O registro de uso de tokens (V246) tem prazo
 * próprio, {@code assistente.uso.retencao-dias} (400): o relatório do ano não pode sumir com as conversas.
 */
@Component
public class AssistenteRetencaoJob {

    private static final Logger log = LoggerFactory.getLogger(AssistenteRetencaoJob.class);

    private final AssistenteConversaUseCase conversas;
    private final AssistenteUsoUseCase uso;
    private final int retencaoDias;
    private final int retencaoUsoDias;

    public AssistenteRetencaoJob(AssistenteConversaUseCase conversas, AssistenteUsoUseCase uso,
            @Value("${assistente.retencao-dias:90}") int retencaoDias,
            @Value("${assistente.uso.retencao-dias:400}") int retencaoUsoDias) {
        this.conversas = conversas;
        this.uso = uso;
        this.retencaoDias = retencaoDias;
        this.retencaoUsoDias = retencaoUsoDias;
    }

    @Scheduled(cron = "${assistente.retencao.cron:0 30 4 * * *}")
    @SchedulerLock(name = "assistenteRetencao", lockAtMostFor = "PT15M", lockAtLeastFor = "PT2M")
    public void executar() {
        long apagadas = conversas.aplicarRetencao(retencaoDias);
        int usoApagado = uso.aplicarRetencao(retencaoUsoDias);
        log.info("scheduler.assistente.retencao.done retencaoDias={} conversasApagadas={} usoApagado={}", retencaoDias,
                apagadas, usoApagado);
    }
}
