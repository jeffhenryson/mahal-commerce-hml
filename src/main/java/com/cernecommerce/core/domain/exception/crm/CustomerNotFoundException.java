package com.cernecommerce.core.domain.exception.crm;

public class CustomerNotFoundException extends RuntimeException {

    private final Long mergedInto;

    public CustomerNotFoundException(Long id) {
        this(id, null);
    }

    /** V241 — o cadastro foi absorvido por {@code mergedInto}; nulo quando só não existe. */
    public CustomerNotFoundException(Long id, Long mergedInto) {
        super("Cliente não encontrado: " + id);
        this.mergedInto = mergedInto;
    }

    /** Usado pela busca de balcão (CRM-F002), quando o critério é CPF/email/contato, não id. */
    public CustomerNotFoundException(String criteria) {
        super("Cliente não encontrado: " + criteria);
        this.mergedInto = null;
    }

    public Long mergedInto() {
        return mergedInto;
    }
}
