package com.cernecommerce.core.service;

import com.cernecommerce.adapter.out.persistence.entity.ProductEntity;
import com.cernecommerce.adapter.out.persistence.entity.WarehouseEntity;
import com.cernecommerce.adapter.out.persistence.repository.ProductJpaRepository;
import com.cernecommerce.adapter.out.persistence.repository.WarehouseJpaRepository;
import com.cernecommerce.core.domain.exception.estoque.BoxCompositionMismatchException;
import com.cernecommerce.core.domain.exception.estoque.BoxControlDisabledException;
import com.cernecommerce.core.domain.exception.estoque.BoxControlledAbsoluteAdjustException;
import com.cernecommerce.core.domain.model.estoque.MovementType;
import com.cernecommerce.core.domain.model.estoque.StockBalance;
import com.cernecommerce.core.domain.model.estoque.StockMovementOrigin;
import com.cernecommerce.core.domain.model.estoque.StockMovementOriginContext;
import com.cernecommerce.core.domain.model.estoque.WarehouseType;
import com.cernecommerce.core.domain.model.estoque.caixa.BoxComposition;
import com.cernecommerce.core.domain.model.estoque.caixa.BoxOpenReason;
import com.cernecommerce.core.domain.model.estoque.caixa.BoxSummary;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBox;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBoxStatus;
import com.cernecommerce.core.ports.in.CaixaUseCase;
import com.cernecommerce.core.ports.in.EstoqueUseCase;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Caixas (PROMPT_BACKEND_CAIXAS_CONTAGEM §1, V223/V224) contra banco (perfil dev, H2), pelo caminho real do
 * {@code EstoqueService}: entrada com composição, venda que abre a caixa mais antiga (QA 1), o pedido do PDV
 * carimbado depois da baixa, o ajuste absoluto recusado e o interruptor desligado.
 */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class CaixasIT {

    @Autowired EstoqueUseCase estoque;
    @Autowired CaixaUseCase caixas;
    @Autowired ProductJpaRepository productJpaRepository;
    @Autowired WarehouseJpaRepository warehouseJpaRepository;
    @Autowired com.cernecommerce.core.ports.out.estoque.StockBoxRepository stockBoxRepository;
    @Autowired org.springframework.jdbc.core.JdbcTemplate jdbc;
    @PersistenceContext EntityManager em;

    private String sku;
    private String wh;

    @BeforeEach
    void cenario() {
        String token = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        WarehouseEntity w = new WarehouseEntity();
        w.setCode("CX-" + token);
        w.setName("Caixas");
        w.setType(WarehouseType.LOJA_FISICA);
        w.setActive(true);
        wh = warehouseJpaRepository.save(w).getCode();

        sku = "SEDA-" + token;
        ProductEntity p = new ProductEntity();
        p.setSku(sku);
        p.setName("Seda " + token);
        p.setType("SIMPLES");
        p.setUnit("UN");
        p.setStatus("ATIVO");
        p.setActive(true);
        p.setSalePrice(new BigDecimal("5.00"));
        productJpaRepository.save(p);
        em.flush();
    }

    private EstoqueUseCase.EntradaComCaixas entrada3Caixas() {
        caixas.setBoxControlled(sku, true, "ana");
        return estoque.adjustStockWithBoxes(sku, wh, new BigDecimal("32"),
                new BoxComposition(List.of(12, 12, 8), BigDecimal.ZERO), "Compra", "ana", null, null);
    }

    @Test
    void qa1_entradaDeTresCaixas_vendaDeUmAbreAMaisAntiga_comOPedido() {
        EstoqueUseCase.EntradaComCaixas e = entrada3Caixas();
        assertThat(e.balance().quantity()).isEqualByComparingTo("32");
        assertThat(e.boxesCreated()).hasSize(3).allSatisfy(b -> {
            assertThat(b.code()).matches("CX-\\d{4,}");
            assertThat(b.status()).isEqualTo(StockBoxStatus.FECHADA);
        });
        String maisAntiga = e.boxesCreated().get(0).code();

        // Venda de balcão: a baixa vem antes de o pedido ter id; o id chega depois (V181).
        List<Long> movimentos;
        try (var origem = StockMovementOriginContext.open(StockMovementOrigin.order(null))) {
            estoque.adjustStock(sku, wh, MovementType.SAIDA, BigDecimal.ONE, "Venda", "ana");
            movimentos = List.copyOf(origem.movementIds());
        }
        estoque.assignMovementOrigin(movimentos, StockMovementOrigin.order(777L));
        em.flush();
        em.clear();

        List<CaixaUseCase.CaixaVisao> abertas = caixas.listar(sku, wh, Set.of(StockBoxStatus.ABERTA));
        assertThat(abertas).singleElement().satisfies(v -> {
            StockBox b = v.caixa();
            assertThat(b.code()).isEqualTo(maisAntiga);
            assertThat(b.remainingUnits()).isEqualTo(11);
            assertThat(b.openReason()).isEqualTo(BoxOpenReason.VENDA);
            assertThat(b.openedBy()).isEqualTo("ana");
            assertThat(b.openOrderId()).isEqualTo(777L);
        });
        assertThat(caixas.abertasPeloPedido(777L)).singleElement()
                .satisfies(c -> {
                    assertThat(c.code()).isEqualTo(maisAntiga);
                    assertThat(c.units()).isEqualTo(12);
                });

        BoxSummary resumo = caixas.resumos(List.of(sku), wh).get(sku);
        assertThat(resumo.closed()).isEqualTo(2);
        assertThat(resumo.closedUnits()).isEqualTo(20);
        assertThat(resumo.open()).containsExactly(new BoxSummary.Open(maisAntiga, 11, 12));
        assertThat(resumo.loose()).isEqualByComparingTo("0");
    }

    @Test
    void devolucaoVoltaSolta_eAProximaVendaTiraDasSoltas() {
        entrada3Caixas();
        estoque.adjustStock(sku, wh, MovementType.ENTRADA, new BigDecimal("2"), "Devolução", "ana");

        estoque.adjustStock(sku, wh, MovementType.SAIDA, BigDecimal.ONE, "Venda", "ana");

        assertThat(caixas.listar(sku, wh, Set.of(StockBoxStatus.ABERTA))).isEmpty();
        assertThat(caixas.resumos(List.of(sku), wh).get(sku).loose()).isEqualByComparingTo("1");
    }

    private List<com.cernecommerce.core.domain.model.estoque.caixa.OrigemCaixa> origemDaUltimaSaida() {
        em.flush();
        Long id = jdbc.queryForObject("SELECT MAX(id) FROM stock_movement WHERE sku = ? AND type = 'SAIDA'",
                Long.class, sku);
        return stockBoxRepository.origensPorMovimento(List.of(id)).get(id);
    }

    /** V238, teste 7 do PROMPT_BACKEND_CRM_FICHAS: avulsas, caixa aberta e caixa fechada dão três linhas. */
    @Test
    void saidaQueAtravessaTudo_gravaDeQueCaixaSaiuCadaUnidade() {
        EstoqueUseCase.EntradaComCaixas e = entrada3Caixas();
        String primeira = e.boxesCreated().get(0).code();
        String segunda = e.boxesCreated().get(1).code();
        estoque.adjustStock(sku, wh, MovementType.SAIDA, new BigDecimal("10"), "Venda", "ana");
        assertThat(origemDaUltimaSaida()).singleElement().satisfies(o -> {
            assertThat(o.code()).isEqualTo(primeira);
            assertThat(o.unidades()).isEqualByComparingTo("10");
        });
        estoque.adjustStock(sku, wh, MovementType.ENTRADA, new BigDecimal("3"), "Devolução", "ana");

        estoque.adjustStock(sku, wh, MovementType.SAIDA, new BigDecimal("9"), "Venda", "ana");

        var origem = origemDaUltimaSaida();
        assertThat(origem).extracting(o -> o.code()).containsExactly(null, primeira, segunda);
        assertThat(origem).extracting(o -> o.unidades().intValueExact()).containsExactly(3, 2, 4);
    }

    @Test
    void skuSemCaixas_naoGravaOrigem() {
        estoque.adjustStock(sku, wh, MovementType.ENTRADA, new BigDecimal("5"), "Compra", "ana");
        estoque.adjustStock(sku, wh, MovementType.SAIDA, BigDecimal.ONE, "Venda", "ana");
        assertThat(origemDaUltimaSaida()).isNull();
    }

    /** A venda do app não passa por adjustStock: antes da V238 baixava o saldo e deixava a caixa cheia. */
    @Test
    void reservaConsumida_tiraDaCaixa_eGravaAOrigem() {
        String primeira = entrada3Caixas().boxesCreated().get(0).code();
        var reserva = estoque.reserveStock(sku, wh, new BigDecimal("2"), "ORDER:1", null, "app");
        assertThat(caixas.listar(sku, wh, Set.of(StockBoxStatus.ABERTA))).isEmpty();

        estoque.consumeReservation(reserva.id(), "app");

        assertThat(caixas.listar(sku, wh, Set.of(StockBoxStatus.ABERTA))).singleElement().satisfies(v -> {
            assertThat(v.caixa().code()).isEqualTo(primeira);
            assertThat(v.caixa().remainingUnits()).isEqualTo(10);
            assertThat(v.caixa().openReason()).isEqualTo(BoxOpenReason.VENDA);
        });
        assertThat(caixas.resumos(List.of(sku), wh).get(sku).loose()).isEqualByComparingTo("0");
        assertThat(origemDaUltimaSaida()).singleElement().satisfies(o -> {
            assertThat(o.code()).isEqualTo(primeira);
            assertThat(o.unidades()).isEqualByComparingTo("2");
        });
    }

    @Test
    void ajusteAbsoluto_422() {
        entrada3Caixas();
        assertThatThrownBy(() -> estoque.adjustStock(sku, wh, MovementType.AJUSTE, new BigDecimal("10"), "x", "ana"))
                .isInstanceOf(BoxControlledAbsoluteAdjustException.class);
    }

    @Test
    void composicaoQueNaoFecha_400_eSkuSemCaixas_422() {
        caixas.setBoxControlled(sku, true, "ana");
        assertThatThrownBy(() -> estoque.adjustStockWithBoxes(sku, wh, new BigDecimal("30"),
                new BoxComposition(List.of(12, 12, 8), BigDecimal.ZERO), "Compra", "ana", null, null))
                .isInstanceOf(BoxCompositionMismatchException.class);

        caixas.setBoxControlled(sku, false, "ana");
        assertThatThrownBy(() -> estoque.adjustStockWithBoxes(sku, wh, new BigDecimal("12"),
                new BoxComposition(List.of(12), BigDecimal.ZERO), "Compra", "ana", null, null))
                .isInstanceOf(BoxControlDisabledException.class);
    }

    @Test
    void desligar_esvaziaAsCaixas_eOSaldoFica() {
        entrada3Caixas();
        caixas.setBoxControlled(sku, false, "ana");
        em.flush();

        assertThat(caixas.listar(sku, wh, Set.of())).hasSize(3).allSatisfy(v -> {
            assertThat(v.caixa().status()).isEqualTo(StockBoxStatus.VAZIA);
            assertThat(v.caixa().closeReason()).isEqualTo(StockBox.CONTROLE_DESLIGADO);
        });
        assertThat(caixas.resumos(List.of(sku), wh)).isEmpty();
        StockBalance saldo = estoque.getStockBalance(sku, wh);
        assertThat(saldo.quantity()).isEqualByComparingTo("32");
        // Sem caixas, o ajuste volta a valer.
        estoque.adjustStock(sku, wh, MovementType.AJUSTE, new BigDecimal("30"), "Balanço", "ana");
    }

    @Test
    void ultimaComposicao_eAbrirAMaisAntigaAMao() {
        entrada3Caixas();
        assertThat(caixas.ultimaComposicao(sku)).hasValueSatisfying(c -> {
            assertThat(c.boxes()).containsExactly(12, 12, 8);
            assertThat(c.loose()).isEqualByComparingTo("0");
        });

        CaixaUseCase.CaixaVisao aberta = caixas.abrirMaisAntiga(sku, wh, "joao");
        assertThat(aberta.caixa().openReason()).isEqualTo(BoxOpenReason.MANUAL);
        assertThat(aberta.caixa().remainingUnits()).isEqualTo(12);
        // Abrir à mão não mexe no saldo.
        assertThat(estoque.getStockBalance(sku, wh).quantity()).isEqualByComparingTo("32");
    }
}
