package com.cernecommerce.core.domain.model.crm;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.MonthDay;

/** O cashback que pode ir junto com os parabéns. */
public record PresenteAniversario(boolean ativo, BigDecimal valor, int validadeDias) {

    public static final PresenteAniversario PADRAO = new PresenteAniversario(false, new BigDecimal("10.00"), 15);

    private static final int DIAS_ANTES = 7;

    /** O que aconteceu com o presente pedido junto com um contato. */
    public enum Situacao {
        CONCEDIDO,
        /** Só cadastro com CPF participa do cashback. */
        SEM_CPF,
        JA_RECEBEU,
        /** Sem aniversário no cadastro, ou não é neste mês nem nos próximos 7 dias. */
        FORA_DA_DATA
    }

    /**
     * O ano do aniversário a que o presente se refere, com a mesma janela da lista de aniversariantes: o mês corrente
     * ou os próximos 7 dias. Sem a janela, dois presentes em dias seguidos poderiam cair em anos diferentes.
     *
     * @return nulo fora da janela
     */
    public static Integer anoDoPresente(MonthDay aniversario, LocalDate hoje) {
        if (aniversario == null) {
            return null;
        }
        if (aniversario.getMonth() == hoje.getMonth()) {
            return hoje.getYear();
        }
        LocalDate limite = hoje.plusDays(DIAS_ANTES);
        LocalDate proximo = aniversario.atYear(limite.getYear());
        return proximo.isAfter(hoje) && !proximo.isAfter(limite) ? limite.getYear() : null;
    }
}
