package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.ReorderPointEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ReorderPointJpaRepository extends JpaRepository<ReorderPointEntity, Long> {

    Optional<ReorderPointEntity> findBySkuAndWarehouseId(String sku, Long warehouseId);

    // EST-F054 — só ponto de produto publicado: rascunho e arquivado não são reposição. Mesma regra
    // de countAlertsRaw, para a tela de Alertas e o resumo continuarem batendo (EST-C019). V222 — produto
    // em teste também fica fora: dispensa o mínimo até a decisão.
    @Query(value = """
            SELECT rp FROM ReorderPointEntity rp
            WHERE rp.warehouseId = :warehouseId
              AND NOT EXISTS (SELECT 1 FROM ProductEntity p WHERE p.sku = rp.sku AND p.status <> 'ATIVO')
              AND NOT EXISTS (SELECT 1 FROM ProductVariantEntity v
                              WHERE v.sku = rp.sku AND v.product.status <> 'ATIVO')
              AND NOT EXISTS (SELECT 1 FROM ProductEntity pt WHERE pt.sku = rp.sku AND pt.testProduct = true)
              AND NOT EXISTS (SELECT 1 FROM ProductVariantEntity vt
                              WHERE vt.sku = rp.sku AND vt.product.testProduct = true)
            ORDER BY rp.sku ASC
            """,
            countQuery = """
            SELECT COUNT(rp) FROM ReorderPointEntity rp
            WHERE rp.warehouseId = :warehouseId
              AND NOT EXISTS (SELECT 1 FROM ProductEntity p WHERE p.sku = rp.sku AND p.status <> 'ATIVO')
              AND NOT EXISTS (SELECT 1 FROM ProductVariantEntity v
                              WHERE v.sku = rp.sku AND v.product.status <> 'ATIVO')
              AND NOT EXISTS (SELECT 1 FROM ProductEntity pt WHERE pt.sku = rp.sku AND pt.testProduct = true)
              AND NOT EXISTS (SELECT 1 FROM ProductVariantEntity vt
                              WHERE vt.sku = rp.sku AND vt.product.testProduct = true)
            """)
    Page<ReorderPointEntity> findPublishedByWarehouseId(@Param("warehouseId") Long warehouseId, Pageable pageable);

    void deleteBySkuAndWarehouseId(String sku, Long warehouseId);

    // EST-F022 — GET /estoque/summary. Replica em SQL a mesma regra de
    // ReorderPoint.severityFor: com min > 0, CRÍTICO é saldo <= crítico efetivo (criticalQuantity,
    // ou floor(min/2) para mínimo inteiro e min/2 para fracionário); "atenção" (ABAIXO + NO_LIMITE)
    // é saldo <= min e acima do crítico. min = 0 desliga o alerta. O crítico efetivo é sempre >= 0,
    // então saldo <= 0 cai em CRÍTICO sem cláusula própria.
    // List<Object[]> (mesmo idioma de findCategoryWithMostProductsRaw) e não uma constructor
    // expression: SUM sem linha nenhuma devolve NULL, e o adapter converte para 0 — uma
    // constructor expression para (long, long) quebraria nesse caso.
    //
    // EST-C019 — o LEFT JOIN com COALESCE(sb.quantity, 0) não é defensivo, é a regra: quem tem ponto
    // de reposição e NENHUMA linha em stock_balance nunca recebeu entrada naquele depósito, então o
    // saldo dele é zero — o caso mais crítico que existe. Com o INNER JOIN anterior esses SKUs eram
    // descartados das duas contagens, e o resumo dizia "nenhum produto crítico" enquanto a tela de
    // Alertas (que resolve saldo ausente como zero, em EstoqueService) os listava corretamente.
    //
    // EST-F053 — produto base com variações (e sem parentSellable) fica fora: não vende nem recebe
    // entrada, então o saldo dele é sempre zero e o alerta seria sempre um falso "Crítico".
    //
    // EST-F054 — produto rascunho ou arquivado também fica fora (ver findPublishedByWarehouseId).
    //
    // V222 — produto em teste (e as variações dele) também: ele dispensa o mínimo até a decisão do teste.
    //
    // O cálculo do crítico padrão duplica ReorderPoint.effectiveCriticalQuantity de propósito —
    // JPQL não chama método de domínio. Mudar a regra lá exige mudar aqui; o teste de EST-C019 cobre os dois.
    @Query("""
            SELECT
              SUM(CASE WHEN rp.minQuantity > 0
                         AND COALESCE(sb.quantity, 0) <= COALESCE(rp.criticalQuantity,
                           CASE WHEN rp.minQuantity = FLOOR(rp.minQuantity) THEN FLOOR(rp.minQuantity / 2)
                                ELSE rp.minQuantity / 2 END)
                       THEN 1L ELSE 0L END),
              SUM(CASE WHEN rp.minQuantity > 0
                         AND COALESCE(sb.quantity, 0) <= rp.minQuantity
                         AND COALESCE(sb.quantity, 0) > COALESCE(rp.criticalQuantity,
                           CASE WHEN rp.minQuantity = FLOOR(rp.minQuantity) THEN FLOOR(rp.minQuantity / 2)
                                ELSE rp.minQuantity / 2 END)
                       THEN 1L ELSE 0L END)
            FROM ReorderPointEntity rp
            LEFT JOIN StockBalanceEntity sb ON sb.sku = rp.sku AND sb.warehouseId = rp.warehouseId
            WHERE NOT EXISTS (
              SELECT 1 FROM ProductVariantEntity v
              WHERE v.product.sku = rp.sku AND v.product.parentSellable = false)
              AND NOT EXISTS (SELECT 1 FROM ProductEntity p WHERE p.sku = rp.sku AND p.status <> 'ATIVO')
              AND NOT EXISTS (SELECT 1 FROM ProductVariantEntity v2
                              WHERE v2.sku = rp.sku AND v2.product.status <> 'ATIVO')
              AND NOT EXISTS (SELECT 1 FROM ProductEntity pt WHERE pt.sku = rp.sku AND pt.testProduct = true)
              AND NOT EXISTS (SELECT 1 FROM ProductVariantEntity vt
                              WHERE vt.sku = rp.sku AND vt.product.testProduct = true)
            """)
    List<Object[]> countAlertsRaw();
}
