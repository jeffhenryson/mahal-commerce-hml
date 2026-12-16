package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.ProductAliasEntity;
import com.cernecommerce.core.domain.model.estoque.busca.ApelidosProduto;
import com.cernecommerce.core.ports.out.estoque.ProductAliasRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Repository
@Transactional
public class ProductAliasRepositoryImpl implements ProductAliasRepository {

    private final ProductAliasJpaRepository jpaRepository;

    public ProductAliasRepositoryImpl(ProductAliasJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> findByProductId(Long productId) {
        return jpaRepository.findByProductIdOrderByIdAsc(productId).stream().map(ProductAliasEntity::getAlias)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, List<String>> findByProductIds(Collection<Long> productIds) {
        Map<Long, List<String>> out = new LinkedHashMap<>();
        if (productIds == null || productIds.isEmpty()) {
            return out;
        }
        for (ProductAliasEntity e : jpaRepository.findByProductIdInOrderByIdAsc(productIds)) {
            out.computeIfAbsent(e.getProductId(), k -> new ArrayList<>()).add(e.getAlias());
        }
        return out;
    }

    @Override
    public void replace(Long productId, List<ApelidosProduto.Apelido> apelidos) {
        jpaRepository.deleteAllOfProduct(productId);
        jpaRepository.saveAllAndFlush(apelidos.stream()
                .map(a -> new ProductAliasEntity(productId, a.alias(), a.norm()))
                .toList());
    }
}
