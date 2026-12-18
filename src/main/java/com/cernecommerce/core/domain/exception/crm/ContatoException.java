package com.cernecommerce.core.domain.exception.crm;

/** Contato com cliente: {@link Motivo} é o {@code errorCode} da resposta. */
public class ContatoException extends RuntimeException {

    public enum Motivo {
        /** 404. */
        CONTACT_NOT_FOUND("Contato não encontrado"),
        /** 409, como todos os seguintes. */
        CONTACT_UNDO_EXPIRED("O contato só pode ser desfeito em até 24 horas"),
        CONTACT_HAS_RETURN("O cliente já voltou depois deste contato, que não pode mais ser desfeito"),
        CONTACT_NOT_UNDOABLE("Mensagem de automação já foi enviada e não pode ser desfeita"),
        TEMPLATE_NOT_CONFIGURED("Esta oportunidade não tem template aprovado do WhatsApp"),
        CHANNEL_OFFLINE("O WhatsApp da loja está desconectado"),
        /** A chave foi usada por um envio que ainda não terminou (ou caiu no meio). */
        SEND_IN_PROGRESS("Este envio ainda está em andamento"),
        GIFT_NOT_AVAILABLE("O presente de aniversário não está ativo");

        private final String mensagem;

        Motivo(String mensagem) {
            this.mensagem = mensagem;
        }
    }

    private final Motivo motivo;

    public ContatoException(Motivo motivo) {
        super(motivo.mensagem);
        this.motivo = motivo;
    }

    public Motivo motivo() {
        return motivo;
    }
}
