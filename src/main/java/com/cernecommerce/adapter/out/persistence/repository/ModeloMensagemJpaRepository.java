package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.ModeloMensagemEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ModeloMensagemJpaRepository extends JpaRepository<ModeloMensagemEntity, String> {

    List<ModeloMensagemEntity> findAllByOrderByOportunidade();
}
