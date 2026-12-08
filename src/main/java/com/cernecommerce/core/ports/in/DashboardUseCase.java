package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.dashboard.Atencao;
import com.cernecommerce.core.domain.model.dashboard.Atividade;

import java.util.List;

/** Dashboard geral do admin. */
public interface DashboardUseCase {

    /** Atividade recente em frases, já agrupada; no máximo {@code limite} itens. */
    List<Atividade.Item> atividade(int limite);

    /** O que precisa de atenção agora. Vazia = tudo em ordem. */
    List<Atencao.Item> atencao();
}
