package com.cernecommerce.core.domain.exception.crm;

/** A mescla de dois clientes não pode ser feita. O nome do motivo é o {@code errorCode} da resposta. */
public class MesclaClientesException extends RuntimeException {

    public enum Motivo {
        MERGE_SAME_CUSTOMER("Escolha dois clientes diferentes"),
        MERGE_CPF_CONFLICT("Os dois clientes têm CPFs diferentes: são pessoas diferentes"),
        MERGE_APP_ACCOUNT("O cliente de origem tem uma conta de acesso. Faça a mescla ao contrário, ficando com ele"),
        MERGE_OPEN_COMANDA("O cliente de origem tem comanda aberta ou pedido de mesa esperando resposta"),
        /** Campo de {@code campos} que não existe: 400, os demais são 409. */
        MERGE_INVALID_FIELD("Campo desconhecido na mescla");

        private final String mensagem;

        Motivo(String mensagem) {
            this.mensagem = mensagem;
        }

        public String mensagem() {
            return mensagem;
        }
    }

    private final Motivo motivo;

    public MesclaClientesException(Motivo motivo) {
        super(motivo.mensagem());
        this.motivo = motivo;
    }

    public MesclaClientesException(Motivo motivo, String detalhe) {
        super(motivo.mensagem() + ": " + detalhe);
        this.motivo = motivo;
    }

    public Motivo motivo() {
        return motivo;
    }
}
