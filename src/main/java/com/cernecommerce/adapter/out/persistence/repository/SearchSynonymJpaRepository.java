package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.SearchSynonymEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface SearchSynonymJpaRepository extends JpaRepository<SearchSynonymEntity, Long> {

    List<SearchSynonymEntity> findAllByOrderByTermoNormAsc();

    Optional<SearchSynonymEntity> findByTermoNorm(String termoNorm);

    /** Pares (termo normalizado, expansão), na ordem das expansões. */
    @Query("SELECT s.termoNorm, e FROM SearchSynonymEntity s JOIN s.expandePara e"
            + " WHERE s.termoNorm IN :termos ORDER BY s.termoNorm, INDEX(e)")
    List<Object[]> expansoes(@Param("termos") Collection<String> termos);
}
