package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.ProductAliasEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ProductAliasJpaRepository extends JpaRepository<ProductAliasEntity, Long> {

    List<ProductAliasEntity> findByProductIdOrderByIdAsc(Long productId);

    List<ProductAliasEntity> findByProductIdInOrderByIdAsc(Collection<Long> productIds);

    /**
     * Em lote e na hora: o flush do Hibernate faz os INSERTs antes dos DELETEs, e regravar um apelido que já
     * existia bateria na {@code uk_product_alias}.
     */
    @Modifying(flushAutomatically = true)
    @Query("DELETE FROM ProductAliasEntity a WHERE a.productId = :productId")
    int deleteAllOfProduct(@Param("productId") Long productId);
}
