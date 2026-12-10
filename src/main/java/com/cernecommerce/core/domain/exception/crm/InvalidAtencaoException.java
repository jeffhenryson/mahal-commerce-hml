package com.cernecommerce.core.domain.exception.crm;

/** Dado inválido na marcação "de olho" (descrição ou motivo curtos, texto longo). */
public class InvalidAtencaoException extends RuntimeException {
    public InvalidAtencaoException(String message) {
        super(message);
    }
}
