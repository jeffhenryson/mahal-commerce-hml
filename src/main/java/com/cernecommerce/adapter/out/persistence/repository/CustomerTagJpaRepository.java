package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.CustomerTagEntity;
import com.cernecommerce.adapter.out.persistence.entity.TagEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface CustomerTagJpaRepository extends JpaRepository<CustomerTagEntity, CustomerTagEntity.Id> {

    boolean existsByCustomerIdAndTagId(Long customerId, Long tagId);

    @Modifying
    void deleteByCustomerIdAndTagId(Long customerId, Long tagId);

    /** Um INSERT para o lote; quem já tem a tag fica de fora da contagem. */
    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO customer_tags (customer_id, tag_id)
            SELECT c.id, t.id FROM customers c, tags t
            WHERE t.id = :tagId AND c.id IN (:customerIds) AND c.anonymized_at IS NULL
              AND NOT EXISTS (SELECT 1 FROM customer_tags ct WHERE ct.customer_id = c.id AND ct.tag_id = t.id)
            """)
    int associateAll(@Param("customerIds") Collection<Long> customerIds, @Param("tagId") Long tagId);

    @Modifying
    @Query("DELETE FROM CustomerTagEntity ct WHERE ct.tagId = :tagId AND ct.customerId IN :customerIds")
    int disassociateAll(@Param("customerIds") Collection<Long> customerIds, @Param("tagId") Long tagId);

    /** V206 — tira todas as tags do cliente, a VIP inclusive (exclusão do perfil). */
    @Modifying
    @Query("DELETE FROM CustomerTagEntity ct WHERE ct.customerId = :customerId")
    int deleteAllByCustomerId(@Param("customerId") Long customerId);

    @Query("SELECT t FROM TagEntity t JOIN CustomerTagEntity ct ON ct.tagId = t.id "
            + "WHERE ct.customerId = :customerId ORDER BY t.nome")
    List<TagEntity> findTagsByCustomerId(@Param("customerId") Long customerId);
}
