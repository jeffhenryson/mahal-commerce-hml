package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.assistente.FeedbackRegistro;
import com.cernecommerce.core.domain.model.assistente.NotaFeedback;
import com.cernecommerce.core.domain.model.assistente.RegistroUso;
import com.cernecommerce.core.domain.model.assistente.UsoConversa;
import com.cernecommerce.core.domain.model.assistente.UsoMensal;
import com.cernecommerce.core.domain.model.assistente.UsoProprio;

import java.time.YearMonth;
import java.util.List;

/** Custo e limites do assistente: tokens por turno, limite mensal da loja e relatórios. */
public interface AssistenteUsoUseCase {

    /** Grava o gasto de um turno. Turno sem nenhum token não gera linha. */
    void registrar(RegistroUso registro);

    /**
     * @throws com.cernecommerce.core.domain.exception.assistente.AssistenteLimiteMensalException
     *         quando o mês corrente já passou do limite configurado
     */
    void exigirDentroDoLimite();

    UsoMensal usoDoMes(YearMonth mes);

    /** Gasto da conversa; {@code comCusto=false} devolve {@code custoEstimado} nulo. */
    UsoConversa usoDaConversa(String conversaId, boolean comCusto);

    /** Gasto do próprio usuário no mês; {@code comCusto=false} devolve {@code custoEstimado} nulo. */
    UsoProprio usoDoUsuario(String username, YearMonth mes, boolean comCusto);

    /** Retenção do registro de uso; devolve quantas linhas apagou. */
    int aplicarRetencao(int dias);

    List<FeedbackRegistro> feedbacks(NotaFeedback nota, int limite);
}
