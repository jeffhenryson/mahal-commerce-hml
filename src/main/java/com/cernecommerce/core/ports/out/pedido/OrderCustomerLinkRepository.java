package com.cernecommerce.core.ports.out.pedido;

import com.cernecommerce.core.domain.model.pedido.OrderCustomerLink;

import java.util.Optional;

/** Port de saída do histórico de vínculo de cliente ao pedido (PDV UX parte 4). Append-only. */
public interface OrderCustomerLinkRepository {

    OrderCustomerLink save(OrderCustomerLink link);

    /** O vínculo mais recente do pedido. */
    Optional<OrderCustomerLink> findLatestByOrderId(Long orderId);
}
