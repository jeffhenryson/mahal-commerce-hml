package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.model.estoque.DadosVariacao;
import com.cernecommerce.core.ports.in.DadosVariacaoUseCase;
import com.cernecommerce.core.ports.out.estoque.DadosVariacaoQuery;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.util.Collection;
import java.util.Map;

/** Ver {@link DadosVariacaoUseCase}. A janela é a mesma do desempate da busca: agora menos 30 dias. */
@Transactional(readOnly = true)
public class DadosVariacaoService implements DadosVariacaoUseCase {

    private static final Duration JANELA = Duration.ofDays(30);

    private final DadosVariacaoQuery query;
    private final Clock clock;

    public DadosVariacaoService(DadosVariacaoQuery query, Clock clock) {
        this.query = query;
        this.clock = clock;
    }

    @Override
    public Map<Long, DadosVariacao> porProdutos(Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Map.of();
        }
        return query.porProdutos(productIds, clock.instant().minus(JANELA));
    }
}
