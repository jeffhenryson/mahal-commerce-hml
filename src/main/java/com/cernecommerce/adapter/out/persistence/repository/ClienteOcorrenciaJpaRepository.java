package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.ClienteOcorrenciaEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface ClienteOcorrenciaJpaRepository extends JpaRepository<ClienteOcorrenciaEntity, Long> {

    List<ClienteOcorrenciaEntity> findByCustomerIdOrderByOcorridoEmDescIdDesc(Long customerId);

    /** Pares (customerId, maior ocorridoEm). */
    @Query("SELECT o.customerId, MAX(o.ocorridoEm) FROM ClienteOcorrenciaEntity o "
            + "WHERE o.customerId IN :customerIds GROUP BY o.customerId")
    List<Object[]> findUltimas(@Param("customerIds") Collection<Long> customerIds);

    @Modifying
    @Query("DELETE FROM ClienteOcorrenciaEntity o WHERE o.customerId = :customerId")
    void deleteAllByCustomerId(@Param("customerId") Long customerId);
}
