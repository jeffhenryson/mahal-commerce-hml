package com.cernecommerce.core.ports.out.pdv;

import com.cernecommerce.core.domain.model.pdv.EssencePackageUsage;
import com.cernecommerce.core.domain.model.pdv.PurchaseLookup;
import com.cernecommerce.core.domain.model.pdv.PurchasedEssenceItem;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/** PDV-F064 — usos do pacote de essência do cliente e a leitura dos pacotes que ele comprou. */
public interface EssencePackageUsageRepository {

    EssencePackageUsage save(EssencePackageUsage usage);

    /** Usos não estornados do item de pedido. */
    long countActiveByOrderItem(Long orderItemId);

    /** Os usos (estornados ou não) das linhas de sessão, em ordem de id. */
    List<EssencePackageUsage> findByComandaItems(Collection<Long> comandaItemIds);

    /** Os usos não estornados dos itens de pedido, em ordem de id. */
    List<EssencePackageUsage> findActiveByOrderItems(Collection<Long> orderItemIds);

    /** Estorna os usos ainda ativos das linhas de sessão. Devolve quantos estornou. */
    int reverseActiveByComandaItems(Collection<Long> comandaItemIds, Instant at);

    /** O item de pedido como pacote: dono, status, quantidade e reembolso. Vazio se não existe. */
    Optional<PurchasedEssenceItem> findPurchasedItem(Long orderItemId);

    /**
     * Os itens de pedidos {@code CONCLUIDO} do cliente cujo SKU é de produto vendido por sessão, com o
     * reembolso de cada um, dos mais recentes para os mais antigos ({@code concluded_at desc}).
     */
    List<PurchasedEssenceItem> findPurchasedSessionItems(Long customerId);

    /** Os itens do pedido {@code CONCLUIDO} cujo SKU é de produto vendido por sessão (compra anônima). */
    List<PurchasedEssenceItem> findPurchasedSessionItemsOfOrder(Long orderId);

    /** O pedido pelo número, com o nome do dono. Vazio se não existe. */
    Optional<PurchaseLookup> findOrderByNumber(String orderNumber);
}
