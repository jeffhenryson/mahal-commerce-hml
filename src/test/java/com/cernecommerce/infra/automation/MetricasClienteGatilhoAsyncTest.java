package com.cernecommerce.infra.automation;

import com.cernecommerce.core.ports.in.MetricasClienteUseCase;
import com.cernecommerce.core.ports.in.RetornoContatoUseCase;
import com.cernecommerce.core.ports.out.AfterCommitExecutor;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

class MetricasClienteGatilhoAsyncTest {

    private final MetricasClienteUseCase metricas = mock(MetricasClienteUseCase.class);
    private final RetornoContatoUseCase retornos = mock(RetornoContatoUseCase.class);
    private final Transacao transacao = new Transacao();

    /** Junta tudo e só entrega no commit. */
    private static final class Transacao implements AfterCommitExecutor {
        private final List<Object> itens = new ArrayList<>();
        private Consumer<List<Object>> flush;

        @Override
        @SuppressWarnings("unchecked")
        public <T> void accumulate(String key, T item, Consumer<List<T>> consumer) {
            itens.add(item);
            flush = (Consumer<List<Object>>) (Consumer<?>) consumer;
        }

        void commit() {
            flush.accept(itens);
        }
    }

    private MetricasClienteGatilhoAsync gatilho(Executor executor) {
        return new MetricasClienteGatilhoAsync(transacao, metricas, retornos, executor);
    }

    @Test
    void recalculaUmaVezPorCliente_soDepoisDoCommit() {
        MetricasClienteGatilhoAsync gatilho = gatilho(Runnable::run);
        gatilho.mudou(1L);
        gatilho.mudou(null);
        gatilho.mudou(2L);
        gatilho.mudou(1L);
        verifyNoInteractions(metricas);

        transacao.commit();

        verify(metricas).recalcular(1L);
        verify(metricas).recalcular(2L);
        verifyNoMoreInteractions(metricas);
    }

    @Test
    void falhaEmUm_naoChegaAVenda_nemImpedeOOutro() {
        doThrow(new IllegalStateException("banco fora")).when(metricas).recalcular(1L);
        MetricasClienteGatilhoAsync gatilho = gatilho(Runnable::run);
        gatilho.mudou(1L);
        gatilho.mudou(2L);

        assertThatCode(transacao::commit).doesNotThrowAnyException();

        verify(metricas).recalcular(2L);
        verify(retornos).recalcular(1L);
        verify(retornos).recalcular(2L);
    }

    @Test
    void filaCheia_naoChegaAVenda() {
        MetricasClienteGatilhoAsync gatilho = gatilho(r -> {
            throw new RejectedExecutionException("cheia");
        });
        gatilho.mudou(1L);

        assertThatCode(transacao::commit).doesNotThrowAnyException();
    }
}
