package com.cernecommerce.core.ports.out.estoque;

import com.cernecommerce.core.domain.model.estoque.busca.ApelidosProduto;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/** Apelidos do produto (V234, {@code product_alias}). */
public interface ProductAliasRepository {

    /** Os apelidos do produto, na ordem em que foram gravados. */
    List<String> findByProductId(Long productId);

    /** Os apelidos de cada produto; produto sem apelido não aparece no mapa. */
    Map<Long, List<String>> findByProductIds(Collection<Long> productIds);

    /** Troca a lista inteira do produto pela dada (vazia apaga todos). */
    void replace(Long productId, List<ApelidosProduto.Apelido> apelidos);
}
