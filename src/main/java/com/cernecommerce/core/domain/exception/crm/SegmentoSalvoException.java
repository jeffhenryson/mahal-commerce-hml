package com.cernecommerce.core.domain.exception.crm;

/** Segmento salvo: {@link Motivo} é o {@code errorCode} da resposta. */
public class SegmentoSalvoException extends RuntimeException {

    public enum Motivo {
        /** 404. */
        SEGMENT_NOT_FOUND,
        /** 409: já existe um com este nome, sem diferenciar maiúsculas. */
        SEGMENT_NAME_TAKEN,
        /** 409: é o público de uma automação. */
        SEGMENT_IN_USE
    }

    private final Motivo motivo;

    private SegmentoSalvoException(Motivo motivo, String mensagem) {
        super(mensagem);
        this.motivo = motivo;
    }

    public static SegmentoSalvoException naoEncontrado(Long id) {
        return new SegmentoSalvoException(Motivo.SEGMENT_NOT_FOUND, "Segmento " + id + " não encontrado");
    }

    public static SegmentoSalvoException nomeEmUso(String nome) {
        return new SegmentoSalvoException(Motivo.SEGMENT_NAME_TAKEN, "Já existe um segmento chamado '" + nome + "'");
    }

    public static SegmentoSalvoException emUso(String automacoes) {
        return new SegmentoSalvoException(Motivo.SEGMENT_IN_USE, "Segmento em uso pelas automações: " + automacoes);
    }

    public Motivo motivo() {
        return motivo;
    }
}
