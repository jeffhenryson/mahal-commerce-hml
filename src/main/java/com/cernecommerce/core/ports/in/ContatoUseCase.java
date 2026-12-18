package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.crm.CanalContato;
import com.cernecommerce.core.domain.model.crm.Oportunidade;
import com.cernecommerce.core.domain.model.crm.ResultadoContatos;

import java.util.List;

/** Registro das mensagens que a loja manda aos clientes pela página de oportunidades. */
public interface ContatoUseCase {

    /** @param chave gerada por quem chama: repetida, devolve a resposta da primeira vez e não grava nada */
    record RegistrarContatos(String chave, Oportunidade oportunidade, CanalContato canal, List<Long> customerIds,
            boolean presente) {
    }

    /**
     * Quem não pode receber entra em {@code ignorados}, com o motivo, e os outros são registrados.
     *
     * @param verAtencao sem ele, quem está "de olho" sai como {@code BLOQUEADO}
     */
    ResultadoContatos registrar(RegistrarContatos comando, String username, boolean verAtencao);

    /** "Não enviei": só em até 24 horas e sem retorno. Repetir não faz nada. */
    void desfazer(Long contatoId);
}
