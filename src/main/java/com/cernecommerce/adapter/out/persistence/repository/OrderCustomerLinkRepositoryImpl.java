package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.OrderCustomerLinkEntity;
import com.cernecommerce.core.domain.model.pedido.OrderCustomerLink;
import com.cernecommerce.core.ports.out.pedido.OrderCustomerLinkRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Repository
@Transactional
public class OrderCustomerLinkRepositoryImpl implements OrderCustomerLinkRepository {

    private final OrderCustomerLinkJpaRepository jpaRepository;

    public OrderCustomerLinkRepositoryImpl(OrderCustomerLinkJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    public OrderCustomerLink save(OrderCustomerLink link) {
        OrderCustomerLinkEntity entity = new OrderCustomerLinkEntity();
        entity.setId(link.id());
        entity.setOrderId(link.orderId());
        entity.setFromCustomerId(link.fromCustomerId());
        entity.setToCustomerId(link.toCustomerId());
        entity.setUsername(link.username());
        entity.setCreatedAt(link.createdAt());
        return toDomain(jpaRepository.save(entity));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<OrderCustomerLink> findLatestByOrderId(Long orderId) {
        return jpaRepository.findFirstByOrderIdOrderByIdDesc(orderId).map(this::toDomain);
    }

    private OrderCustomerLink toDomain(OrderCustomerLinkEntity e) {
        return new OrderCustomerLink(e.getId(), e.getOrderId(), e.getFromCustomerId(), e.getToCustomerId(),
                e.getUsername(), e.getCreatedAt());
    }
}
