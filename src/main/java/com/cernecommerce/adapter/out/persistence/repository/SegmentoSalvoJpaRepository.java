package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.SegmentoSalvoEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SegmentoSalvoJpaRepository extends JpaRepository<SegmentoSalvoEntity, Long> {

    Optional<SegmentoSalvoEntity> findFirstByNomeIgnoreCase(String nome);
}
