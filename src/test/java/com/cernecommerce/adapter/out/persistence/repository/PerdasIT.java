package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.CashRegisterSessionEntity;
import com.cernecommerce.adapter.out.persistence.entity.ProductEntity;
import com.cernecommerce.adapter.out.persistence.entity.ProductVariantEntity;
import com.cernecommerce.adapter.out.persistence.entity.WarehouseEntity;
import com.cernecommerce.core.domain.model.estoque.MovementType;
import com.cernecommerce.core.domain.model.estoque.WarehouseType;
import com.cernecommerce.core.domain.model.estoque.caixa.BoxComposition;
import com.cernecommerce.core.domain.model.estoque.contagem.DecisaoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.EscopoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.MotivoDiferenca;
import com.cernecommerce.core.domain.model.estoque.contagem.Perdas;
import com.cernecommerce.core.domain.model.estoque.contagem.ValoresContados;
import com.cernecommerce.core.ports.in.CaixaUseCase;
import com.cernecommerce.core.ports.in.ContagemCegaUseCase;
import com.cernecommerce.core.ports.in.ContagemCegaUseCase.PedidoDecisao;
import com.cernecommerce.core.ports.in.EstoqueUseCase;
import com.cernecommerce.core.ports.in.PerdasUseCase;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Perdas (§2.7) contra o banco (perfil dev, H2), a partir de contagens de verdade. */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class PerdasIT {

    @Autowired PerdasUseCase perdas;
    @Autowired ContagemCegaUseCase contagens;
    @Autowired EstoqueUseCase estoque;
    @Autowired CaixaUseCase caixas;
    @Autowired ProductJpaRepository products;
    @Autowired WarehouseJpaRepository warehouses;
    @Autowired JdbcTemplate jdbc;
    @PersistenceContext EntityManager em;

    private String token;
    private String wh;

    @BeforeEach
    void cenario() {
        token = UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        WarehouseEntity w = new WarehouseEntity();
        w.setCode("PE-" + token);
        w.setName("Perdas");
        w.setType(WarehouseType.LOJA_FISICA);
        w.setActive(true);
        wh = warehouses.save(w).getCode();
        em.flush();
    }

    private String produto(String sufixo) {
        return produto(sufixo, null).getSku();
    }

    private ProductEntity produto(String sufixo, String custo) {
        ProductEntity p = new ProductEntity();
        p.setSku("PE-" + token + "-" + sufixo);
        p.setName("Produto " + sufixo);
        p.setType("SIMPLES");
        p.setUnit("UN");
        p.setStatus("ATIVO");
        p.setActive(true);
        p.setSalePrice(new BigDecimal("5.00"));
        p.setCostPrice(custo == null ? null : new BigDecimal(custo));
        ProductEntity salvo = products.save(p);
        em.flush();
        return salvo;
    }

    private String variacao(ProductEntity pai, String sufixo, String custo) {
        ProductVariantEntity v = new ProductVariantEntity();
        v.setProduct(pai);
        v.setSku(pai.getSku() + "-" + sufixo);
        v.setActive(true);
        v.setCostPrice(custo == null ? null : new BigDecimal(custo));
        em.persist(v);
        em.flush();
        return v.getSku();
    }

    /** Entrada de 10 unidades; {@code custo} nulo não gera custo médio. */
    private void entrada(String sku, String custo) {
        estoque.adjustStock(sku, wh, MovementType.ENTRADA, BigDecimal.TEN, "carga", "gerente", null, null,
                custo == null ? null : new BigDecimal(custo));
        em.flush();
    }

    /** Conta 7 de 10 em cada SKU e aprova como sumiço, com o custo que a própria foto gravou. */
    private void perderTresDeCada(String... skus) {
        Long id = contagens.iniciar(wh, EscopoContagem.TUDO, false, "ana").id();
        ValoresContados sete = ValoresContados.unidades(new BigDecimal("7"));
        for (String sku : skus) {
            contagens.contar(id, sku, sete, "ana");
            contagens.contar(id, sku, sete, "ana");
        }
        contagens.enviar(id, "ana");
        contagens.aprovar(id, java.util.Arrays.stream(skus).map(sku -> new PedidoDecisao(sku,
                DecisaoContagem.APROVADO, MotivoDiferenca.SUMICO, null, null, null)).toList(), true, "gerente");
        em.flush();
    }

    private BigDecimal custoDaPerda(Perdas p, String sku) {
        return p.topProducts().stream().filter(i -> i.sku().equals(sku)).findFirst().orElseThrow().cost();
    }

    @Test
    void semCustoMedio_usaOCustoDoCadastro_eOMedioTemPrioridade() {
        String cadastro = produto("CAD", "5.00").getSku();
        String medio = produto("MED", "5.00").getSku();
        entrada(cadastro, null);
        entrada(medio, "6.00");

        perderTresDeCada(cadastro, medio);

        Perdas p = perdas.perdas(null, null, wh);
        assertThat(custoDaPerda(p, cadastro)).isEqualByComparingTo("15");
        assertThat(custoDaPerda(p, medio)).isEqualByComparingTo("18");
        assertThat(p.totalCost()).isEqualByComparingTo("33");
        assertThat(p.productsWithoutCost()).isZero();
    }

    @Test
    void variacao_usaOProprioCusto_senaoODoPai() {
        ProductEntity pai = produto("PAI", "5.00");
        String propria = variacao(pai, "A", "4.00");
        String herdada = variacao(pai, "B", null);
        em.refresh(pai);
        entrada(propria, null);
        entrada(herdada, null);

        perderTresDeCada(propria, herdada);

        Perdas p = perdas.perdas(null, null, wh);
        assertThat(custoDaPerda(p, propria)).isEqualByComparingTo("12");
        assertThat(custoDaPerda(p, herdada)).isEqualByComparingTo("15");
    }

    @Test
    void semCustoNenhum_perdaZerada_eProdutoInformado() {
        String sku = produto("SC");
        entrada(sku, null);

        perderTresDeCada(sku);

        Perdas p = perdas.perdas(null, null, wh);
        assertThat(p.totalCost()).isEqualByComparingTo("0");
        assertThat(p.productsWithoutCost()).isEqualTo(1);
    }

    /** Conta um SKU duas vezes com o mesmo valor (a segunda vale), aprova e encerra, com custo 2 forçado na foto. */
    private Long contarEAprovar(String sku, ValoresContados valores, MotivoDiferenca motivo) {
        Long id = contagens.iniciar(wh, EscopoContagem.TUDO, false, "ana").id();
        jdbc.update("UPDATE stock_count_snapshot SET unit_cost = 2 WHERE count_id = ?", id);
        contagens.contar(id, sku, valores, "ana");
        contagens.contar(id, sku, valores, "ana");
        contagens.enviar(id, "ana");
        contagens.aprovar(id, motivo == null ? List.of()
                : List.of(new PedidoDecisao(sku, DecisaoContagem.APROVADO, motivo, null, null, null)), true, "gerente");
        em.flush();
        return id;
    }

    @Test
    void caixaSumida_viraPerdaECaixaPerdida() {
        String sku = produto("CX");
        caixas.setBoxControlled(sku, true, "gerente");
        estoque.adjustStockWithBoxes(sku, wh, new BigDecimal("20"),
                new BoxComposition(List.of(12, 8), BigDecimal.ZERO), "Compra", "gerente", null, null);
        em.flush();
        Long id = contarEAprovar(sku, ValoresContados.caixas(1, BigDecimal.ZERO, List.of()), MotivoDiferenca.SUMICO);

        Perdas p = perdas.perdas(null, null, wh);

        assertThat(p.totalCost()).isEqualByComparingTo("16");
        assertThat(p.totalSale()).isEqualByComparingTo("40");
        assertThat(p.byPeriod()).hasSize(1);
        assertThat(p.byCategory()).singleElement().satisfies(c -> assertThat(c.name()).isEqualTo("Sem categoria"));
        assertThat(p.lostBoxes()).singleElement().satisfies(b -> {
            assertThat(b.countId()).isEqualTo(id);
            assertThat(b.units()).isEqualTo(8);
            assertThat(b.productName()).isEqualTo("Produto CX");
        });
        // Fora do período e em outro depósito, nada.
        assertThat(perdas.perdas(null, Instant.now().minus(1, ChronoUnit.DAYS), wh).totalCost()).isZero();
        assertThat(perdas.perdas(Instant.now().plus(1, ChronoUnit.DAYS), null, wh).lostBoxes()).isEmpty();
    }

    @Test
    void erroDeContagem_naoEPerda() {
        String sku = produto("EC");
        estoque.adjustStock(sku, wh, MovementType.ENTRADA, BigDecimal.TEN, "carga", "gerente");
        em.flush();
        contarEAprovar(sku, ValoresContados.unidades(new BigDecimal("7")), MotivoDiferenca.ERRO_CONTAGEM);

        assertThat(perdas.perdas(null, null, wh).topProducts()).isEmpty();
    }

    @Test
    void segundaContagem_divideEntreQuemEstavaNoCaixa() {
        String sku = produto("OP");
        estoque.adjustStock(sku, wh, MovementType.ENTRADA, BigDecimal.TEN, "carga", "gerente");
        em.flush();
        Long primeira = contarEAprovar(sku, ValoresContados.unidades(BigDecimal.TEN), null);
        Instant agora = Instant.now();
        jdbc.update("UPDATE stock_count_item SET counted_at = ? WHERE stock_count_id = ?",
                Timestamp.from(agora.minus(5, ChronoUnit.HOURS)), primeira);
        sessao("antigo", agora.minus(9, ChronoUnit.HOURS), agora.minus(6, ChronoUnit.HOURS));
        sessao("ana", agora.minus(4, ChronoUnit.HOURS), agora.minus(1, ChronoUnit.HOURS));
        sessao("bob", agora.minus(2, ChronoUnit.HOURS), agora.minus(1, ChronoUnit.HOURS));
        contarEAprovar(sku, ValoresContados.unidades(new BigDecimal("6")), MotivoDiferenca.SUMICO);

        Perdas p = perdas.perdas(null, null, wh);

        assertThat(p.totalCost()).isEqualByComparingTo("8");
        assertThat(p.byOperator()).extracting(Perdas.PorOperador::username).containsExactly("ana", "bob");
        assertThat(p.byOperator().get(0).cost()).isEqualByComparingTo("6");
        assertThat(p.byOperator().get(1).cost()).isEqualByComparingTo("2");
        assertThat(p.byShift()).isNotEmpty();
    }

    private void sessao(String operador, Instant inicio, Instant fim) {
        CashRegisterSessionEntity s = new CashRegisterSessionEntity();
        s.setOperator(operador);
        s.setOpenedAt(inicio);
        s.setClosedAt(fim);
        s.setOpeningAmount(BigDecimal.ZERO);
        s.setWarehouseCode(wh);
        s.setStatus("CLOSED");
        em.persist(s);
        em.flush();
    }
}
