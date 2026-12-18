package com.cernecommerce.core.domain.model.crm;

import java.util.List;

/** A resposta de {@code POST /crm/contatos}. Guardada como está, para a chave repetida devolver a mesma. */
public record ResultadoContatos(List<ContatoRegistrado> registrados, List<ContatoIgnorado> ignorados) {

    public ResultadoContatos {
        registrados = List.copyOf(registrados);
        ignorados = List.copyOf(ignorados);
    }

    /** @param presente nulo se não foi pedido */
    public record ContatoRegistrado(Long customerId, Long contatoId, PresenteAniversario.Situacao presente) {
    }

    public record ContatoIgnorado(Long customerId, Motivo motivo) {

        public enum Motivo {
            OPT_OUT,
            /** Marcado "de olho", com {@code crm.atencao.excluir-de-campanhas} ligado. */
            DE_OLHO,
            /** {@link #DE_OLHO} para quem não pode ver a marcação. */
            BLOQUEADO,
            SEM_TELEFONE,
            /** O WhatsApp recusou ou não respondeu; o contato não ficou registrado. */
            FALHA_ENVIO,
            /** Id que não existe ou de perfil excluído. */
            NAO_ENCONTRADO
        }
    }

    /** Sem revelar quem está "de olho". */
    public ResultadoContatos semAtencao() {
        return new ResultadoContatos(registrados, ignorados.stream()
                .map(i -> i.motivo() == ContatoIgnorado.Motivo.DE_OLHO
                        ? new ContatoIgnorado(i.customerId(), ContatoIgnorado.Motivo.BLOQUEADO) : i).toList());
    }
}
