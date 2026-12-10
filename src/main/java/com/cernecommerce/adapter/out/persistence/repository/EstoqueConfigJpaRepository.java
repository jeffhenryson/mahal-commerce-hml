package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.EstoqueConfigEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EstoqueConfigJpaRepository extends JpaRepository<EstoqueConfigEntity, Short> {
}
