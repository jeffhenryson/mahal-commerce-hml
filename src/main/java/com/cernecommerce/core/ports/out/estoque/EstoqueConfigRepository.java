package com.cernecommerce.core.ports.out.estoque;

import com.cernecommerce.core.domain.model.estoque.teste.EstoqueConfig;

/** {@code estoque_config}: uma linha só (V222). Sem a linha, {@link EstoqueConfig#PADRAO}. */
public interface EstoqueConfigRepository {

    EstoqueConfig get();

    EstoqueConfig save(EstoqueConfig config);
}
