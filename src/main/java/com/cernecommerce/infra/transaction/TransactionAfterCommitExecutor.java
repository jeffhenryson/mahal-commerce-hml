package com.cernecommerce.infra.transaction;

import com.cernecommerce.core.ports.out.AfterCommitExecutor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Implementação do {@link AfterCommitExecutor} sobre o
 * {@link TransactionSynchronizationManager} do Spring.
 *
 * <p>Os lotes ficam na própria {@link TransactionSynchronization} registrada na transação corrente, e não
 * num estado da thread: uma transação nova ({@code REQUIRES_NEW}) aberta durante o pós-commit de outra
 * — o gancho dos produtos em teste roda assim — tem a lista de sincronizações dela, e os itens dela saem
 * depois do commit dela, em vez de cair no lote da transação de fora que já está sendo despachado. O
 * lote é descartado no {@code afterCompletion}, que roda tanto no commit quanto no rollback.</p>
 */
@Component
public class TransactionAfterCommitExecutor implements AfterCommitExecutor {

    private static final Logger log = LoggerFactory.getLogger(TransactionAfterCommitExecutor.class);

    private record Batch<T>(List<T> items, Consumer<List<T>> flush) {
    }

    /** Os lotes de uma transação, registrados nela na primeira acumulação. */
    private static final class Batches implements TransactionSynchronization {

        private final Map<String, Batch<?>> porChave = new LinkedHashMap<>();
        private boolean encerrado;

        @Override
        public void afterCommit() {
            for (Batch<?> batch : List.copyOf(porChave.values())) {
                try {
                    flush(batch);
                } catch (RuntimeException e) {
                    // O commit já aconteceu; falha no efeito colateral não pode derrubar a requisição.
                    log.error("Falha ao despachar lote pós-commit", e);
                }
            }
        }

        @Override
        public void afterCompletion(int status) {
            // Roda também em rollback: nada é despachado e o lote é descartado.
            encerrado = true;
            porChave.clear();
        }

        private static <T> void flush(Batch<T> batch) {
            batch.flush().accept(List.copyOf(batch.items()));
        }
    }

    @Override
    public <T> void accumulate(String key, T item, Consumer<List<T>> flush) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            // Sem transação ativa não há commit para esperar — despacha o item isolado.
            flush.accept(List.of(item));
            return;
        }

        Batches batches = TransactionSynchronizationManager.getSynchronizations().stream()
                .filter(Batches.class::isInstance).map(Batches.class::cast)
                .filter(b -> !b.encerrado)
                .findFirst()
                .orElseGet(() -> {
                    Batches novo = new Batches();
                    TransactionSynchronizationManager.registerSynchronization(novo);
                    return novo;
                });

        @SuppressWarnings("unchecked")
        Batch<T> batch = (Batch<T>) batches.porChave.computeIfAbsent(key, k -> new Batch<>(new ArrayList<T>(), flush));
        batch.items().add(item);
    }
}
