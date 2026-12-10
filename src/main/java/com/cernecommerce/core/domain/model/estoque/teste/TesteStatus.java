package com.cernecommerce.core.domain.model.estoque.teste;

/**
 * Ciclo do teste de um produto (V222): {@code EM_TESTE} → {@code PARA_DECIDIR} (prazo venceu ou o lote esgotou,
 * números congelados) → {@code ENCERRADO} (decidido). Observar volta para {@code EM_TESTE} com o prazo estendido.
 */
public enum TesteStatus {
    EM_TESTE, PARA_DECIDIR, ENCERRADO
}
