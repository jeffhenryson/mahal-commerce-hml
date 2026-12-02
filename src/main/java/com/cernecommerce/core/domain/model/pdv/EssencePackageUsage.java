package com.cernecommerce.core.domain.model.pdv;

import java.time.Instant;

/**
 * PDV-F064 — um uso do pacote de essência que o cliente comprou: uma sessão {@code ESSENCIA_CLIENTE}
 * lançada com ele. É também o vínculo da linha de sessão com o item do pedido.
 *
 * @param customerId    dono do pedido; nulo na compra anônima
 * @param comandaItemId a linha de sessão. Sem FK: a linha removida da mesa sai da tabela, e o uso fica
 * @param tableLabel    o rótulo da mesa no momento do uso
 * @param operatorId    quem lançou; nulo se o usuário não foi encontrado
 * @param reversedAt    estorno (sessão removida, desistida ou mesa cancelada): o uso deixa de contar
 */
public record EssencePackageUsage(Long id, Long customerId, Long orderId, Long orderItemId, Long comandaItemId,
        String tableLabel, Instant usedAt, Long operatorId, Instant reversedAt) {

    public EssencePackageUsage {
        // customerId nulo: compra anônima, o pacote vale em qualquer mesa.
        if (orderId == null || orderItemId == null || comandaItemId == null) {
            throw new IllegalArgumentException("pedido, item do pedido e linha da sessão são obrigatórios");
        }
        if (usedAt == null) {
            throw new IllegalArgumentException("usedAt é obrigatório");
        }
    }

    public static EssencePackageUsage register(PurchasedEssenceItem item, Long comandaItemId, String tableLabel,
            Long operatorId, Instant at) {
        return new EssencePackageUsage(null, item.customerId(), item.orderId(), item.orderItemId(), comandaItemId,
                tableLabel, at, operatorId, null);
    }

    public boolean isActive() {
        return reversedAt == null;
    }
}
