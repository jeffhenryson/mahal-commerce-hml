package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.pdv.CashSessionActivity;
import com.cernecommerce.core.domain.model.pdv.CashSessionActivityType;

import java.util.List;

/** Port de entrada das atividades da sessão de caixa (PDV-F047). */
public interface CashSessionActivityUseCase {

    /**
     * Anota uma atividade. Exige a sessão aberta e do próprio operador — salvo {@code canAnySession}
     * (quem tem {@code PDV_SESSION_CLOSE_ANY}, o gerente).
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.CashRegisterSessionNotFoundException se não existir
     * @throws com.cernecommerce.core.domain.exception.pdv.CashRegisterSessionClosedException se estiver fechada
     *         (salvo {@code FECHAMENTO_CAIXA})
     * @throws com.cernecommerce.core.domain.exception.pdv.CashRegisterSessionNotOwnedException se for de outro
     *         operador e {@code canAnySession} for falso
     * @throws IllegalArgumentException {@code OUTRO}/{@code FECHAMENTO_CAIXA} sem {@code note}, ou {@code note} acima de 280 caracteres
     */
    default CashSessionActivity register(Long sessionId, CashSessionActivityType type, String note,
            String username, boolean canAnySession) {
        return registerOnce(sessionId, type, note, username, canAnySession).activity();
    }

    /**
     * Como {@link #register}, dizendo se a linha foi criada agora. {@code FECHAMENTO_CAIXA} (PDV UX parte 4)
     * é aceito em sessão fechada e é um por sessão: a segunda chamada devolve o existente com
     * {@code created = false}.
     */
    Registration registerOnce(Long sessionId, CashSessionActivityType type, String note, String username,
            boolean canAnySession);

    /** A atividade e se ela nasceu nesta chamada (201) ou já existia (200). */
    record Registration(CashSessionActivity activity, boolean created) {
    }

    /** Atividades da sessão, as mais recentes primeiro. */
    List<CashSessionActivity> list(Long sessionId);
}
