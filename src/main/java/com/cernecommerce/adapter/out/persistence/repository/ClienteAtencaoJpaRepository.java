package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.ClienteAtencaoEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public interface ClienteAtencaoJpaRepository extends JpaRepository<ClienteAtencaoEntity, Long> {

    Optional<ClienteAtencaoEntity> findFirstByCustomerIdAndRemovidoEmIsNullOrderByIdDesc(Long customerId);

    List<ClienteAtencaoEntity> findByCustomerIdAndRemovidoEmIsNotNullOrderByRemovidoEmDescIdDesc(Long customerId);

    List<ClienteAtencaoEntity> findByCustomerIdInAndRemovidoEmIsNull(Collection<Long> customerIds);

    @Query("SELECT a.customerId FROM ClienteAtencaoEntity a WHERE a.removidoEm IS NULL")
    Set<Long> findMarcados();

    @Query("SELECT COUNT(a) FROM ClienteAtencaoEntity a WHERE a.removidoEm IS NULL AND a.revisarEm <= :hoje")
    long countParaRevisar(@Param("hoje") LocalDate hoje);

    @Modifying
    @Query("DELETE FROM ClienteAtencaoEntity a WHERE a.customerId = :customerId")
    void deleteAllByCustomerId(@Param("customerId") Long customerId);
}
