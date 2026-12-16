package com.cernecommerce.core.ports.in;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Apelidos do produto, o "Também conhecido como" (PROMPT_BACKEND_BUSCA_PRODUTOS §4, fatia C). */
public interface ApelidosProdutoUseCase {

    /**
     * Confere as regras antes de gravar o produto, para um apelido inválido não deixar o cadastro pela metade.
     *
     * @throws com.cernecommerce.core.domain.exception.estoque.AliasInvalidoException apelido fora das regras
     */
    void conferir(List<String> aliases);

    /**
     * Substitui a lista do produto (SKU pai). O apelido igual ao nome atual do produto é descartado.
     *
     * @return os apelidos gravados
     * @throws com.cernecommerce.core.domain.exception.estoque.AliasInvalidoException apelido fora das regras
     * @throws com.cernecommerce.core.domain.exception.estoque.ProductNotFoundException SKU pai inexistente
     */
    List<String> definir(String sku, List<String> aliases);

    /** Os apelidos de cada produto, para a lista e o detalhe; produto sem apelido não aparece no mapa. */
    Map<Long, List<String>> porProduto(Collection<Long> productIds);
}
