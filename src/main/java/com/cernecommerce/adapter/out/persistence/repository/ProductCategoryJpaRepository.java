package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.ProductCategoryEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductCategoryJpaRepository extends JpaRepository<ProductCategoryEntity, Long> {

    // Case-insensitive: o admin ainda manda a categoria como texto livre no cadastro do produto,
    // e "Narguilé"/"narguilé" não podem virar duas categorias. O índice funcional criado na V90
    // (LOWER(name)) é o que sustenta esta consulta.
    @Query("SELECT c FROM ProductCategoryEntity c WHERE LOWER(c.name) = LOWER(:name)")
    Optional<ProductCategoryEntity> findByNameIgnoringCase(@Param("name") String name);

    Page<ProductCategoryEntity> findAllByOrderByFeaturedDescDisplayOrderAscNameAsc(Pageable pageable);

    List<ProductCategoryEntity> findByActiveTrueOrderByFeaturedDescDisplayOrderAscNameAsc();

    List<ProductCategoryEntity> findByCigaretteTrue();

    /** EST-F060 — mesma busca de {@code ProductBrandJpaRepository.search}, na ordem da listagem do admin. */
    @Query("SELECT c FROM ProductCategoryEntity c WHERE :search IS NULL OR LOWER(c.name) LIKE :search "
            + "ORDER BY c.featured DESC, c.displayOrder ASC, c.name ASC")
    Page<ProductCategoryEntity> search(@Param("search") String search, Pageable pageable);

    // EST-F057 — referências à categoria fora de product, repontadas antes de apagar a origem na
    // mesclagem. SQL nativo: kit_template_step, kit_item e product_requests guardam só o id.
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE kit_template_step SET category_id = :targetId WHERE category_id = :sourceId",
            nativeQuery = true)
    int reassignKitTemplateSteps(@Param("sourceId") Long sourceId, @Param("targetId") Long targetId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE kit_item SET category_id = :targetId WHERE category_id = :sourceId", nativeQuery = true)
    int reassignKitItems(@Param("sourceId") Long sourceId, @Param("targetId") Long targetId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE product_requests SET category_id = :targetId WHERE category_id = :sourceId",
            nativeQuery = true)
    int reassignProductRequests(@Param("sourceId") Long sourceId, @Param("targetId") Long targetId);
}
