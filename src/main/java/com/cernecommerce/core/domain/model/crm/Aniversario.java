package com.cernecommerce.core.domain.model.crm;

import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.MonthDay;

/** Aniversário sem o ano (V243). 29/02 vale; dia que não existe, não. */
public final class Aniversario {

    private Aniversario() {
    }

    /**
     * @return nulo sem os dois
     * @throws IllegalArgumentException só um dos dois, ou dia que não existe
     */
    public static MonthDay de(Integer dia, Integer mes) {
        if (dia == null && mes == null) {
            return null;
        }
        if (dia == null || mes == null) {
            throw new IllegalArgumentException("aniversário precisa do dia e do mês");
        }
        try {
            return MonthDay.of(mes, dia);
        } catch (DateTimeException e) {
            throw new IllegalArgumentException("aniversário inválido: " + dia + "/" + mes, e);
        }
    }

    /** @throws IllegalArgumentException vieram os dois e o dia não é o mesmo */
    public static void conferir(LocalDate dataNascimento, MonthDay aniversario) {
        if (dataNascimento != null && aniversario != null && !MonthDay.from(dataNascimento).equals(aniversario)) {
            throw new IllegalArgumentException("aniversarioDia e aniversarioMes não são os de dataNascimento");
        }
    }
}
