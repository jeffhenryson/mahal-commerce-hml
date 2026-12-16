package com.cernecommerce.core.ports.out.estoque;

import com.cernecommerce.core.domain.model.estoque.DadosVariacao;

import java.time.Instant;
import java.util.Collection;
import java.util.Map;

/** Cadastro e vendas recentes das variações (PROMPT_BACKEND_BUSCA_PRODUTOS §7). */
public interface DadosVariacaoQuery {

    /** Por id de variação, todas as dos produtos pedidos, numa consulta só. Vendas a partir de {@code desde}. */
    Map<Long, DadosVariacao> porProdutos(Collection<Long> productIds, Instant desde);
}
