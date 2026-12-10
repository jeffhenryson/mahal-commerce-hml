package com.cernecommerce.core.ports.out.estoque;

import com.cernecommerce.core.domain.model.estoque.teste.ProdutoTeste;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** Testes de produto ({@code produto_teste}, V222). No máximo um aberto por produto. */
public interface ProdutoTesteRepository {

    ProdutoTeste save(ProdutoTeste teste);

    /** O teste aberto ({@code EM_TESTE} ou {@code PARA_DECIDIR}) do produto. */
    Optional<ProdutoTeste> findAbertoByProductId(Long productId);

    /** Todos os testes abertos. */
    List<ProdutoTeste> findAbertos();

    /** Os últimos {@code limite} testes decididos, o mais recente primeiro. */
    List<ProdutoTeste> findEncerrados(int limite);

    long countEncerrados();

    /** Os testes decididos do produto, o mais recente primeiro. */
    List<ProdutoTeste> findHistorico(Long productId);

    /** Reprovados com "desativar ao zerar" que ainda esperam o saldo zerar, dos produtos informados. */
    List<ProdutoTeste> findDesativarPendentes(Collection<Long> productIds);

    /**
     * SKUs (pai) que uma movimentação pode afetar: teste em andamento ou reprovado esperando zerar. Filtro barato do
     * gancho que roda depois de toda movimentação.
     */
    java.util.Set<String> skusMonitorados();

    void delete(Long id);
}
