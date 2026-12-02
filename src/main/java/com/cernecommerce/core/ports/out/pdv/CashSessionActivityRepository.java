package com.cernecommerce.core.ports.out.pdv;

import com.cernecommerce.core.domain.model.pdv.CashSessionActivity;
import com.cernecommerce.core.domain.model.pdv.CashSessionActivityType;

import java.util.List;
import java.util.Optional;

/** Port de saída das atividades da sessão de caixa (PDV-F047). Append-only, como o de movimentos. */
public interface CashSessionActivityRepository {

    CashSessionActivity save(CashSessionActivity activity);

    /** Atividades da sessão, as mais recentes primeiro. Um turno tem dezenas, não milhares: sem página. */
    List<CashSessionActivity> findBySessionId(Long sessionId);

    /** A primeira atividade do tipo na sessão (V211: FECHAMENTO_CAIXA é única por sessão). */
    Optional<CashSessionActivity> findFirstBySessionIdAndType(Long sessionId, CashSessionActivityType type);
}
