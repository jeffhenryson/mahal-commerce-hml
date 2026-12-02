package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.OrderCustomerLinkEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OrderCustomerLinkJpaRepository extends JpaRepository<OrderCustomerLinkEntity, Long> {

    Optional<OrderCustomerLinkEntity> findFirstByOrderIdOrderByIdDesc(Long orderId);
}
