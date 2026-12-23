package com.cernecommerce.core.ports.out.assistente;

import com.cernecommerce.core.domain.model.assistente.FeedbackRegistro;
import com.cernecommerce.core.domain.model.assistente.NotaFeedback;
import com.cernecommerce.core.domain.model.assistente.RegistroUso;
import com.cernecommerce.core.domain.model.assistente.UsoTokens;

import java.time.Instant;
import java.util.List;

/**
 * Uso de tokens por turno do assistente ({@code assistente_uso}, V246) e as leituras do relatório de uso e de
 * feedback. O registro de uso não depende da conversa: apagar a conversa não apaga o gasto.
 */
public interface AssistenteUsoPort {

    /** Linhas de uso agrupadas por usuário, provedor e modelo. */
    record UsoAgrupado(String username, String provedor, String modelo, long respostas, UsoTokens uso) { }

    /** Um turno de uma conversa. {@code mensagemId} nulo: terminou sem resposta gravada. */
    record UsoTurno(String mensagemId, String provedor, String modelo, UsoTokens uso) { }

    void registrar(RegistroUso registro, Instant em);

    /** Soma do que conta no limite (entrada + escrita no cache + saída) dos turnos em {@code [de, ate)}. */
    long tokensNoLimite(Instant de, Instant ate);

    List<UsoAgrupado> usoPorUsuario(Instant de, Instant ate);

    /** Só do usuário, agrupado por provedor e modelo. */
    List<UsoAgrupado> usoDoUsuario(String username, Instant de, Instant ate);

    /** Os turnos da conversa, na ordem em que aconteceram. */
    List<UsoTurno> usoDaConversa(String conversaId);

    /** Retenção do registro de uso (independe da das conversas). */
    int excluirAntesDe(Instant corte);

    /** Mais recentes primeiro. */
    List<FeedbackRegistro> feedbacks(NotaFeedback nota, int limite);
}
