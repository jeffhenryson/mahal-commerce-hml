package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.EssencePackageUsageEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;

public interface EssencePackageUsageJpaRepository extends JpaRepository<EssencePackageUsageEntity, Long> {

    long countByOrderItemIdAndReversedAtIsNull(Long orderItemId);

    List<EssencePackageUsageEntity> findByComandaItemIdInOrderByIdAsc(Collection<Long> comandaItemIds);

    List<EssencePackageUsageEntity> findByOrderItemIdInAndReversedAtIsNullOrderByIdAsc(Collection<Long> orderItemIds);

    // Sem clearAutomatically: limpar o contexto no meio da transação da comanda faria o save dela reinserir
    // linhas (o mesmo problema do PDV-C022). Ninguém relê o uso na mesma transação depois do estorno.
    @Modifying(flushAutomatically = true)
    @Query("UPDATE EssencePackageUsageEntity u SET u.reversedAt = :at"
            + " WHERE u.comandaItemId IN :ids AND u.reversedAt IS NULL")
    int reverseActive(@Param("ids") Collection<Long> comandaItemIds, @Param("at") Instant at);
}
