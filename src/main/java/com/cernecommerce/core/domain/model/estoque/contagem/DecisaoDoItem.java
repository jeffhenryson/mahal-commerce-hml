package com.cernecommerce.core.domain.model.estoque.contagem;

import com.cernecommerce.core.domain.exception.estoque.InvalidCountDecisionException;

import java.time.Instant;

/**
 * A decisão gravada no item (V227: {@code decision}, {@code reason}, {@code reason_text}, {@code decided_by},
 * {@code decided_at}, {@code recount_requested_for}).
 *
 * @param recountFor com {@link DecisaoContagem#RECONTAGEM}, a pessoa que deve recontar (opcional)
 */
public record DecisaoDoItem(DecisaoContagem decision, MotivoDiferenca reason, String reasonText, String decidedBy,
        Instant decidedAt, String recountFor) {

    public DecisaoDoItem {
        if (decision == null) {
            throw new IllegalArgumentException("decision é obrigatória");
        }
        reasonText = reasonText == null || reasonText.isBlank() ? null : reasonText.trim();
        recountFor = recountFor == null || recountFor.isBlank() ? null : recountFor.trim();
    }

    /**
     * A decisão pedida, validada: {@code APROVADO} exige motivo, e {@code OUTRO} exige o texto (400
     * {@code INVALID_COUNT_DECISION}).
     */
    public static DecisaoDoItem pedida(DecisaoContagem decision, MotivoDiferenca reason, String reasonText,
            String recountFor, String by, Instant at) {
        if (decision == null) {
            throw new InvalidCountDecisionException("informe a decisão");
        }
        if (decision == DecisaoContagem.APROVADO) {
            if (reason == null) {
                throw new InvalidCountDecisionException("aprovar exige o motivo da diferença");
            }
            if (reason == MotivoDiferenca.OUTRO && (reasonText == null || reasonText.isBlank())) {
                throw new InvalidCountDecisionException("motivo OUTRO exige a descrição");
            }
        }
        return new DecisaoDoItem(decision, decision == DecisaoContagem.RECONTAGEM ? null : reason,
                decision == DecisaoContagem.RECONTAGEM ? null : reasonText, by, at,
                decision == DecisaoContagem.RECONTAGEM ? recountFor : null);
    }

    /** Item sem diferença, aprovado ao encerrar: sem motivo e sem movimento. */
    public static DecisaoDoItem implicita(String by, Instant at) {
        return new DecisaoDoItem(DecisaoContagem.APROVADO, null, null, by, at, null);
    }

    public static DecisaoDoItem ignoradoAoEncerrar(String by, Instant at) {
        return new DecisaoDoItem(DecisaoContagem.IGNORADO, null, null, by, at, null);
    }

    public boolean aprovado() {
        return decision == DecisaoContagem.APROVADO;
    }

    public boolean recontagem() {
        return decision == DecisaoContagem.RECONTAGEM;
    }
}
