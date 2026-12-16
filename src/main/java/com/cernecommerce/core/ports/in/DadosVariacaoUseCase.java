package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.estoque.DadosVariacao;

import java.util.Collection;
import java.util.Map;

/** {@code createdAt} e {@code vendidos30d} das variações (PROMPT_BACKEND_BUSCA_PRODUTOS §7, fatia F). */
public interface DadosVariacaoUseCase {

    /** Por id de variação, todas as dos produtos pedidos. */
    Map<Long, DadosVariacao> porProdutos(Collection<Long> productIds);
}
