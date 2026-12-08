package com.cernecommerce.core.domain.exception.pedido;

import java.time.YearMonth;

/**
 * Meta de mês já fechado alterada ou excluída sem confirmação. O fechamento fica congelado: mexer nele
 * reescreve o histórico de "meta batida" — só com {@code confirmarMesFechado=true}, e auditado.
 */
public class ClosedMonthGoalException extends RuntimeException {
    public ClosedMonthGoalException(YearMonth month) {
        super("A meta de " + month + " é de um mês já fechado. Confirme para alterar o histórico.");
    }
}
