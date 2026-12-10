package com.cernecommerce.infra.scheduler;

import com.cernecommerce.core.ports.in.ProdutoTesteUseCase;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Produtos em teste (V222): todo dia às 00:10 (fuso da loja) passa para "Para decidir" os testes com o prazo
 * vencido, grava o snapshot das métricas e avisa (sino e "Precisa de você"). O lote que esgota antes do prazo não
 * espera o job: vai na hora da venda.
 */
@Component
public class ProdutoTesteVencidosJob {

    private static final Logger log = LoggerFactory.getLogger(ProdutoTesteVencidosJob.class);

    private final ProdutoTesteUseCase produtoTesteUseCase;

    public ProdutoTesteVencidosJob(ProdutoTesteUseCase produtoTesteUseCase) {
        this.produtoTesteUseCase = produtoTesteUseCase;
    }

    @Scheduled(cron = "${estoque.teste.vencidos.cron:0 10 0 * * *}", zone = "America/Sao_Paulo")
    @SchedulerLock(name = "produtoTesteVencidos", lockAtMostFor = "PT10M", lockAtLeastFor = "PT30S")
    public void fecharVencidos() {
        try {
            int fechados = produtoTesteUseCase.fecharVencidos();
            if (fechados > 0) {
                log.info("produto_teste.job.vencidos fechados={}", fechados);
            }
        } catch (RuntimeException ex) {
            log.error("produto_teste.job.vencidos.falhou erro={}", ex.getMessage(), ex);
        }
    }
}
