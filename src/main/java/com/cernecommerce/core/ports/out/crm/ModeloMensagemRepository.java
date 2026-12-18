package com.cernecommerce.core.ports.out.crm;

import com.cernecommerce.core.domain.model.crm.ModeloMensagem;

import java.time.Instant;
import java.util.List;

public interface ModeloMensagemRepository {

    /** Em ordem de oportunidade. */
    List<ModeloMensagem> listar();

    void salvar(ModeloMensagem modelo, String username, Instant agora);
}
