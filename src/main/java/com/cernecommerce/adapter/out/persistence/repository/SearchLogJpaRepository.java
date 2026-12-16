package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.SearchLogEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface SearchLogJpaRepository extends JpaRepository<SearchLogEntity, Long> {

    @Modifying
    @Query("DELETE FROM SearchLogEntity s WHERE s.createdAt < :corte")
    int deleteOlderThan(@Param("corte") Instant corte);
}
