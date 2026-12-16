package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.estoque.ProductNotFoundException;
import com.cernecommerce.core.domain.model.estoque.Product;
import com.cernecommerce.core.domain.model.estoque.busca.ApelidosProduto;
import com.cernecommerce.core.ports.in.ApelidosProdutoUseCase;
import com.cernecommerce.core.ports.out.estoque.ProductAliasRepository;
import com.cernecommerce.core.ports.out.estoque.ProductRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Apelidos do produto (PROMPT_BACKEND_BUSCA_PRODUTOS §4, fatia C). O documento de busca se atualiza sozinho: o
 * trigger de {@code product_alias} remonta o do produto (V234 no Postgres, {@code H2BuscaDocumentoTrigger} no H2).
 */
public class ApelidosProdutoService implements ApelidosProdutoUseCase {

    private final ProductAliasRepository aliasRepository;
    private final ProductRepository productRepository;

    public ApelidosProdutoService(ProductAliasRepository aliasRepository, ProductRepository productRepository) {
        this.aliasRepository = aliasRepository;
        this.productRepository = productRepository;
    }

    @Override
    public void conferir(List<String> aliases) {
        ApelidosProduto.validar(aliases, null);
    }

    @Override
    @Transactional
    public List<String> definir(String sku, List<String> aliases) {
        Product product = productRepository.findBySku(sku).orElseThrow(() -> new ProductNotFoundException(sku));
        List<ApelidosProduto.Apelido> apelidos = ApelidosProduto.validar(aliases, product.name());
        aliasRepository.replace(product.id(), apelidos);
        return apelidos.stream().map(ApelidosProduto.Apelido::alias).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, List<String>> porProduto(Collection<Long> productIds) {
        List<Long> ids = productIds == null ? List.of()
                : productIds.stream().filter(Objects::nonNull).distinct().toList();
        return ids.isEmpty() ? Map.of() : aliasRepository.findByProductIds(ids);
    }
}
