package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.ProductEntity;
import com.cernecommerce.adapter.out.persistence.entity.ReorderPointEntity;
import com.cernecommerce.adapter.out.persistence.entity.StockBalanceEntity;
import com.cernecommerce.adapter.out.persistence.entity.StockMovementEntity;
import com.cernecommerce.adapter.out.persistence.entity.WarehouseEntity;
import com.cernecommerce.core.domain.model.estoque.Pricing;
import com.cernecommerce.core.domain.model.estoque.WarehouseType;
import com.cernecommerce.core.domain.model.estoque.teste.EstoqueConfig;
import com.cernecommerce.core.domain.model.estoque.teste.MovimentoTeste;
import com.cernecommerce.core.domain.model.estoque.teste.ProdutoTeste;
import com.cernecommerce.core.domain.model.estoque.teste.TesteMetricas;
import com.cernecommerce.core.domain.model.estoque.teste.TesteStatus;
import com.cernecommerce.core.domain.model.estoque.teste.TesteVeredito;
import com.cernecommerce.core.domain.model.pedido.Order;
import com.cernecommerce.core.domain.model.pedido.OrderItem;
import com.cernecommerce.core.ports.out.estoque.ProdutoTesteDadosQuery.ProdutoInfo;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

/** V222 contra banco (perfil dev, H2): classificação das movimentações, snapshot JSON, configuração e alertas. */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class ProdutoTesteRepositoryIT {

    @Autowired ProdutoTesteDadosJdbc dados;
    @Autowired ProdutoTesteRepositoryImpl repository;
    @Autowired EstoqueConfigRepositoryImpl configRepository;
    @Autowired ProductJpaRepository productJpaRepository;
    @Autowired WarehouseJpaRepository warehouseJpaRepository;
    @Autowired OrderRepositoryImpl orderRepository;
    @Autowired ReorderPointJpaRepository reorderPointJpaRepository;
    @PersistenceContext EntityManager em;

    private static final Instant T0 = Instant.parse("2031-03-01T17:00:00Z");
    private static final Pricing PRECO = Pricing.of(new BigDecimal("4.00"), null, new BigDecimal("10.00"));

    private String produto() {
        String sku = "PT-" + UUID.randomUUID().toString().substring(0, 6);
        ProductEntity p = new ProductEntity();
        p.setSku(sku);
        p.setName("Essência Menta");
        p.setType("SIMPLES");
        p.setUnit("UN");
        p.setStatus("ATIVO");
        p.setActive(true);
        p.setBrand("Zomo");
        p.setCategory("Essências");
        p.setCostPrice(new BigDecimal("4.00"));
        productJpaRepository.save(p);
        em.flush();
        productJpaRepository.updateTestProduct(sku, true);
        return sku;
    }

    private Long deposito() {
        WarehouseEntity w = new WarehouseEntity();
        w.setCode("PT-" + UUID.randomUUID().toString().substring(0, 6));
        w.setName("Teste");
        w.setType(WarehouseType.LOJA_FISICA);
        w.setActive(true);
        return warehouseJpaRepository.save(w).getId();
    }

    private void movimento(String sku, Long wh, String tipo, String qtd, Instant quando, String origem, Long origemId,
            BigDecimal custo, Long contraparte, String antes, String depois) {
        StockMovementEntity m = new StockMovementEntity();
        m.setSku(sku);
        m.setWarehouseId(wh);
        m.setType(tipo);
        m.setQuantity(new BigDecimal(qtd));
        m.setReason("teste");
        m.setUsername("dono");
        m.setCreatedAt(quando);
        m.setOriginType(origem);
        m.setOriginId(origemId);
        m.setUnitCost(custo);
        m.setCounterpartWarehouseId(contraparte);
        m.setBalanceBefore(antes == null ? null : new BigDecimal(antes));
        m.setBalanceAfter(depois == null ? null : new BigDecimal(depois));
        em.persist(m);
    }

    private Long venda(String wh, String sku, String qtd) {
        Order saved = orderRepository.save(Order.openBalcao(1L, wh, null,
                        List.of(OrderItem.fromCatalog(sku, new BigDecimal(qtd), PRECO, null)))
                .concluded(orderRepository.nextOrderNumber(), null, Instant.now()));
        em.flush();
        return saved.id();
    }

    @Test
    void movimentos_classificadosComPrecoDoPedido_eTransferenciaDeFora() {
        String sku = produto();
        Long wh = deposito();
        Long outro = deposito();
        String whCode = warehouseJpaRepository.findById(wh).orElseThrow().getCode();
        Long pedido = venda(whCode, sku, "2");

        movimento(sku, wh, "ENTRADA", "10", T0, null, null, new BigDecimal("4.00"), null, "0", "10");
        movimento(sku, wh, "SAIDA", "2", T0.plusSeconds(3600), "ORDER", pedido, null, null, "10", "8");
        movimento(sku, wh, "ENTRADA", "1", T0.plusSeconds(7200), "ORDER", pedido, null, null, "8", "9");
        movimento(sku, wh, "SAIDA", "1", T0.plusSeconds(10_800), "MANUAL", null, null, null, "9", "8");
        movimento(sku, wh, "SAIDA", "3", T0.plusSeconds(14_400), "TRANSFER", null, null, outro, "8", "5");
        movimento(sku, outro, "ENTRADA", "3", T0.plusSeconds(14_400), "TRANSFER", null, null, wh, "0", "3");
        movimento(sku, wh, "AJUSTE", "6", T0.plusSeconds(18_000), "MANUAL", null, null, null, "5", "6");
        movimento(sku, wh, "AJUSTE", "4", T0.plusSeconds(21_600), "MANUAL", null, null, null, "6", "4");
        em.flush();

        ProdutoInfo info = dados.produto(sku).orElseThrow();
        assertThat(info.testProduct()).isTrue();
        assertThat(info.variantes()).isEmpty();
        assertThat(info.categoria()).isEqualTo("Essências");

        List<MovimentoTeste> movimentos = dados.movimentos(info, T0.minusSeconds(60));

        assertThat(movimentos).extracting(MovimentoTeste::classe, m -> m.quantidade().stripTrailingZeros().toPlainString())
                .containsExactly(
                        tuple(MovimentoTeste.Classe.LOTE, "10"),
                        tuple(MovimentoTeste.Classe.VENDA, "2"),
                        tuple(MovimentoTeste.Classe.DEVOLUCAO, "1"),
                        tuple(MovimentoTeste.Classe.FORA_DE_VENDA, "1"),
                        tuple(MovimentoTeste.Classe.LOTE, "1"),
                        tuple(MovimentoTeste.Classe.FORA_DE_VENDA, "2"));
        MovimentoTeste vendaMov = movimentos.get(1);
        assertThat(vendaMov.origem()).isEqualTo("ORDER:" + pedido);
        assertThat(vendaMov.precoUnitario()).isEqualByComparingTo("10.00");
        assertThat(vendaMov.pedidoId()).isEqualTo(pedido);
        assertThat(vendaMov.pedidoTotal()).isNotNull();
        assertThat(movimentos.get(2).origem()).isEqualTo("ORDER:" + pedido);

        assertThat(dados.primeiraEntrada(info, null)).contains(T0);
        assertThat(dados.primeiraEntrada(info, T0.plusSeconds(60))).as("o ajuste para cima também é entrada")
                .contains(T0.plusSeconds(18_000));
    }

    @Test
    void snapshotDasMetricas_idaEVoltaPeloJson_eSkusMonitorados() {
        String sku = produto();
        Long productId = productJpaRepository.findAll().stream().filter(p -> p.getSku().equals(sku)).findFirst()
                .orElseThrow().getId();
        TesteMetricas metricas = new TesteMetricas(BigDecimal.TEN, new BigDecimal("6"), new BigDecimal("4"),
                BigDecimal.ZERO, BigDecimal.ZERO, new BigDecimal("60"), null, T0.plusSeconds(172_800),
                new BigDecimal("48"), new BigDecimal("5.5"), new BigDecimal("5"), new BigDecimal("8"), null, null,
                null, new BigDecimal("3.5"), new BigDecimal("8"), new BigDecimal("60.00"), new BigDecimal("24.00"),
                new BigDecimal("36.00"), new BigDecimal("60"), null, new BigDecimal("4.00"),
                new TesteMetricas.ComparacaoCategoria("Essências", new BigDecimal("6"), null, 2));
        ZoneId sp = ZoneId.of("America/Sao_Paulo");

        ProdutoTeste aberto = repository.save(ProdutoTeste.abrir(productId, sku, T0, 30, sp, T0));
        assertThat(repository.skusMonitorados()).contains(sku);
        assertThat(repository.findAbertoByProductId(productId)).isPresent();

        repository.save(aberto.paraDecidir(T0.plusSeconds(86_400), metricas, TesteVeredito.APROVADO));
        em.clear();

        ProdutoTeste lido = repository.findAbertoByProductId(productId).orElseThrow();
        assertThat(lido.status()).isEqualTo(TesteStatus.PARA_DECIDIR);
        assertThat(lido.vereditoSugerido()).isEqualTo(TesteVeredito.APROVADO);
        assertThat(lido.metricasSnapshot().tempoMedioDias()).isEqualByComparingTo("5.5");
        assertThat(lido.metricasSnapshot().primeiraVendaEm()).isEqualTo(T0.plusSeconds(172_800));
        assertThat(lido.metricasSnapshot().categoria().amostra()).isEqualTo(2);
        assertThat(repository.skusMonitorados()).as("PARA_DECIDIR não depende de movimentação").doesNotContain(sku);
        assertThat(repository.findAbertos()).extracting(ProdutoTeste::sku).contains(sku);
    }

    @Test
    void configuracao_padraoSemLinha_eSalva() {
        assertThat(configRepository.get()).isEqualTo(EstoqueConfig.PADRAO);

        configRepository.save(new EstoqueConfig(15, 70, 10, 3, 6));

        assertThat(configRepository.get()).isEqualTo(new EstoqueConfig(15, 70, 10, 3, 6));
    }

    @Test
    void produtoEmTeste_ficaForaDosAlertasDeReposicao() {
        String sku = produto();
        Long wh = deposito();
        StockBalanceEntity b = new StockBalanceEntity();
        b.setSku(sku);
        b.setWarehouseId(wh);
        b.setQuantity(BigDecimal.ONE);
        b.setReservedQuantity(BigDecimal.ZERO);
        em.persist(b);
        ReorderPointEntity rp = new ReorderPointEntity();
        rp.setSku(sku);
        rp.setWarehouseId(wh);
        rp.setMinQuantity(new BigDecimal("5"));
        em.persist(rp);
        em.flush();

        assertThat(reorderPointJpaRepository.findPublishedByWarehouseId(wh,
                org.springframework.data.domain.PageRequest.of(0, 10)).getContent()).isEmpty();

        productJpaRepository.updateTestProduct(sku, false);
        assertThat(reorderPointJpaRepository.findPublishedByWarehouseId(wh,
                org.springframework.data.domain.PageRequest.of(0, 10)).getContent())
                .extracting(ReorderPointEntity::getSku).containsExactly(sku);
    }
}
