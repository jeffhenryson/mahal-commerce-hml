package com.cernecommerce.core.domain.exception.recebivel;

/** "Marcar" recusado: cliente "de olho" CONFIRMADO com {@code crm.atencao.bloquear-fiado-confirmado} ligado. */
public class CustomerAtencaoBlockedException extends RuntimeException {
    public CustomerAtencaoBlockedException() {
        super("O Marcar está bloqueado para este cliente. Fale com o gerente.");
    }
}
