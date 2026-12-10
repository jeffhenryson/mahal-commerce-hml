package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.estoque.contagem.Perdas;

import java.time.Instant;

/** Perdas apuradas nas contagens cegas (PROMPT_BACKEND_CAIXAS_CONTAGEM §2.7). Só para quem gerencia estoque. */
public interface PerdasUseCase {

    /**
     * @param from          aprovações a partir deste instante; nulo = desde sempre
     * @param to            até este instante, inclusive; nulo = até agora
     * @param warehouseCode nulo = todos os depósitos
     */
    Perdas perdas(Instant from, Instant to, String warehouseCode);
}
