package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.ProductEntity;
import com.cernecommerce.adapter.out.persistence.entity.ReorderPointEntity;
import com.cernecommerce.adapter.out.persistence.entity.StockBalanceEntity;
import com.cernecommerce.adapter.out.persistence.entity.WarehouseEntity;
import com.cernecommerce.core.domain.model.dashboard.Atencao;
import com.cernecommerce.core.domain.model.estoque.Pricing;
import com.cernecommerce.core.domain.model.estoque.WarehouseType;
import com.cernecommerce.core.domain.model.pedido.Order;
import com.cernecommerce.core.domain.model.pedido.OrderItem;
import com.cernecommerce.core.domain.model.pedido.OrderSummary;
import com.cernecommerce.core.domain.model.pedido.SalesGoal;
import com.cernecommerce.core.domain.model.pedido.TopSeller;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * V219 contra banco (perfil dev, H2): pedido com Produto teste sai de todos os números de indicadores, e a
 * marcação vale para o passado. Também roda o JPQL novo do carrossel e do "Precisa de você", que só falharia
 * em execução.
 */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class IndicadoresVendaTesteIT {

    @Autowired OrderRepositoryImpl orderRepository;
    @Autowired SalesAnalyticsRepositoryImpl analytics;
    @Autowired OrderReportRepositoryImpl orderReportRepository;
    @Autowired DashboardRepositoryImpl dashboardRepository;
    @Autowired ProductJpaRepository productJpaRepository;
    @Autowired WarehouseJpaRepository warehouseJpaRepository;
    @Autowired StockBalanceJpaRepository stockBalanceJpaRepository;
    @PersistenceContext EntityManager em;

    private static final Pricing PRECO = Pricing.of(new BigDecimal("5.00"), null, new BigDecimal("10.00"));
    private static final Instant T = Instant.parse("2031-03-14T18:00:00Z");

    private void venda(String wh, String sku, String qty) {
        Order saved = orderRepository.save(Order.openBalcao(1L, wh, null,
                        List.of(OrderItem.fromCatalog(sku, new BigDecimal(qty), PRECO, null)))
                .concluded(orderRepository.nextOrderNumber(), null, Instant.now()));
        em.flush();
        em.createQuery("UPDATE OrderEntity o SET o.createdAt = :t WHERE o.id = :id")
                .setParameter("t", T).setParameter("id", saved.id()).executeUpdate();
    }

    private void produto(String sku, String nome) {
        ProductEntity p = new ProductEntity();
        p.setSku(sku);
        p.setName(nome);
        p.setType("SIMPLES");
        p.setUnit("UN");
        p.setStatus("ATIVO");
        p.setActive(true);
        p.setBrand("Gold");
        p.setCategory("Acessórios");
        p.setImageUrl("/img/" + sku + ".webp");
        productJpaRepository.save(p);
    }

    private String deposito() {
        WarehouseEntity w = new WarehouseEntity();
        w.setCode("VT-" + UUID.randomUUID().toString().substring(0, 6));
        w.setName("Venda teste");
        w.setType(WarehouseType.LOJA_FISICA);
        w.setActive(true);
        return warehouseJpaRepository.save(w).getCode();
    }

    private BigDecimal receita() {
        return orderReportRepository.summarize(null, null, null, null, T.minusSeconds(60), T.plusSeconds(60), 10)
                .totalRevenueNet();
    }

    @Test
    void produtoTeste_tiraOPedidoDeTodosOsNumeros_eDesmarcarDevolve() {
        String wh = deposito();
        String teste = "VT-PIT-" + UUID.randomUUID().toString().substring(0, 4);
        String real = "VT-CARV-" + UUID.randomUUID().toString().substring(0, 4);
        produto(teste, "Piteira Gold");
        produto(real, "Carvão");
        venda(wh, teste, "300");   // R$ 3.000
        venda(wh, teste, "300");   // R$ 3.000
        venda(wh, real, "3");      // R$ 30
        em.flush();

        assertThat(receita()).isEqualByComparingTo("6030.00");
        assertThat(productJpaRepository.findTestProductBySku(teste)).contains(false);

        productJpaRepository.updateTestProduct(teste, true);

        assertThat(productJpaRepository.findTestProductBySku(teste)).contains(true);
        assertThat(productJpaRepository.findTestProductSkus()).contains(teste);
        OrderSummary resumo = orderReportRepository.summarize(null, null, null, null, T.minusSeconds(60),
                T.plusSeconds(60), 10);
        assertThat(resumo.totalRevenueNet()).isEqualByComparingTo("30.00");
        assertThat(resumo.totalOrders()).isEqualTo(1);
        assertThat(resumo.topProducts()).extracting(OrderSummary.TopProduct::sku).containsExactly(real);
        assertThat(analytics.paidOrders(null, null, T.minusSeconds(60), T.plusSeconds(60))).hasSize(1);
        assertThat(orderReportRepository.findTopProducts(null, null, null, T.minusSeconds(60), T.plusSeconds(60),
                10, true, null)).extracting(OrderSummary.TopProduct::sku).containsExactly(real);
        assertThat(dashboardRepository.vendasRecentes(T.minusSeconds(60), 10)).hasSize(1);

        // Salvar o produto pelo caminho normal não zera a marcação (coluna só leitura na entity).
        ProductEntity p = productJpaRepository.findAll().stream().filter(e -> e.getSku().equals(teste))
                .findFirst().orElseThrow();
        p.setName("Piteira Gold 2");
        productJpaRepository.saveAndFlush(p);
        em.clear();
        assertThat(productJpaRepository.findTestProductBySku(teste)).contains(true);

        productJpaRepository.updateTestProduct(teste, false);
        assertThat(receita()).isEqualByComparingTo("6030.00");
    }

    @Test
    void catalogoDoCarrossel_estoqueMinimo_eConsultasNovasRodam() {
        String wh = deposito();
        String sku = "VT-ESS-" + UUID.randomUUID().toString().substring(0, 4);
        produto(sku, "Essência Menta");
        StockBalanceEntity b = new StockBalanceEntity();
        b.setSku(sku);
        b.setWarehouseId(warehouseJpaRepository.findByCode(wh).orElseThrow().getId());
        b.setQuantity(new BigDecimal("5"));
        b.setReservedQuantity(new BigDecimal("2"));
        stockBalanceJpaRepository.save(b);
        ReorderPointEntity rp = new ReorderPointEntity();
        rp.setSku(sku);
        rp.setWarehouseId(b.getWarehouseId());
        rp.setMinQuantity(new BigDecimal("6"));
        rp.setCriticalQuantity(new BigDecimal("2"));
        em.persist(rp);
        em.flush();

        Map<String, TopSeller.CatalogInfo> info = orderReportRepository.catalogInfo(List.of(sku, "NAO-EXISTE"));

        assertThat(info).containsOnlyKeys(sku);
        assertThat(info.get(sku).stock()).isEqualByComparingTo("3");
        assertThat(info.get(sku).minStock()).isEqualByComparingTo("6");
        assertThat(info.get(sku).imageUrl()).isEqualTo("/img/" + sku + ".webp");
        assertThat(info.get(sku).brand()).isEqualTo("Gold");

        // JPQL novo, sem dado: só precisa rodar.
        assertThat(orderReportRepository.findTopEssences(null, null, T.minusSeconds(60), T.plusSeconds(60), 10,
                true)).isEmpty();
        assertThat(orderReportRepository.sessionTierNames(List.of(-1L))).isEmpty();
        assertThat(dashboardRepository.mesasAbertasAntesDe(Instant.parse("2000-01-01T00:00:00Z")).quantidade())
                .isZero();
        Atencao.Carrinhos carrinhos = dashboardRepository.carrinhosComItensDesde(Instant.parse("2999-01-01T00:00:00Z"));
        assertThat(carrinhos.quantidade()).isZero();
        assertThat(dashboardRepository.caixasAbertosAntesDe(Instant.parse("2000-01-01T00:00:00Z"))).isEmpty();
    }

    @Test
    void metasDoIntervalo_soOsMesesComMeta() {
        analytics.saveGoal(new SalesGoal(YearMonth.of(2031, 2), new BigDecimal("5000.00"), "dono",
                Instant.parse("2031-02-01T12:00:00Z")));
        analytics.saveGoal(new SalesGoal(YearMonth.of(2031, 4), new BigDecimal("6000.00"), "dono",
                Instant.parse("2031-04-01T12:00:00Z")));
        em.flush();

        assertThat(analytics.findGoals(YearMonth.of(2031, 1), YearMonth.of(2031, 3)))
                .extracting(SalesGoal::month).containsExactly(YearMonth.of(2031, 2));
    }
}
