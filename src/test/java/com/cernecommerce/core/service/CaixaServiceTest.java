package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.event.AuditEvent;
import com.cernecommerce.core.domain.exception.estoque.BoxControlNotAllowedException;
import com.cernecommerce.core.domain.exception.estoque.BoxNotClosedException;
import com.cernecommerce.core.domain.exception.estoque.NoClosedBoxException;
import com.cernecommerce.core.domain.exception.estoque.StockBoxNotFoundException;
import com.cernecommerce.core.domain.model.config.SystemConfig;
import com.cernecommerce.core.domain.model.estoque.Product;
import com.cernecommerce.core.domain.model.estoque.ProductAttribute;
import com.cernecommerce.core.domain.model.estoque.ProductVariant;
import com.cernecommerce.core.domain.model.estoque.SkuPackaging;
import com.cernecommerce.core.domain.model.estoque.Warehouse;
import com.cernecommerce.core.domain.model.estoque.WarehouseType;
import com.cernecommerce.core.domain.model.estoque.caixa.BoxControlBlock;
import com.cernecommerce.core.domain.model.estoque.caixa.BoxOpenReason;
import com.cernecommerce.core.domain.model.estoque.caixa.BoxSummary;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBox;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBoxStatus;
import com.cernecommerce.core.domain.model.estoque.teste.EstoqueConfig;
import com.cernecommerce.core.ports.in.CaixaUseCase;
import com.cernecommerce.core.ports.out.SystemConfigPort;
import com.cernecommerce.core.ports.out.estoque.CategoryRepository;
import com.cernecommerce.core.ports.out.estoque.EstoqueConfigRepository;
import com.cernecommerce.core.ports.out.estoque.ProductRepository;
import com.cernecommerce.core.ports.out.estoque.SkuPackagingRepository;
import com.cernecommerce.core.ports.out.estoque.StockBoxRepository;
import com.cernecommerce.core.ports.out.estoque.WarehouseRepository;
import com.cernecommerce.core.ports.out.event.AuditEventPublisherPort;
import com.cernecommerce.core.ports.out.pedido.OrderRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CaixaServiceTest {

    private static final Instant AGORA = Instant.parse("2026-12-09T15:00:00Z");
    private static final Instant D1 = Instant.parse("2026-12-01T12:00:00Z");
    private static final Instant D2 = Instant.parse("2026-12-02T12:00:00Z");
    private static final Warehouse LOJA = Warehouse.of(1L, "LOJA", "Loja", WarehouseType.LOJA_FISICA, true);

    private StockBoxRepository boxes;
    private ProductRepository products;
    private WarehouseRepository warehouses;
    private SkuPackagingRepository packaging;
    private CategoryRepository categories;
    private EstoqueConfigRepository config;
    private OrderRepository orders;
    private AuditEventPublisherPort audit;
    private SystemConfigPort systemConfig;
    private CaixaService service;

    @BeforeEach
    void setUp() {
        boxes = mock(StockBoxRepository.class);
        products = mock(ProductRepository.class);
        warehouses = mock(WarehouseRepository.class);
        packaging = mock(SkuPackagingRepository.class);
        categories = mock(CategoryRepository.class);
        config = mock(EstoqueConfigRepository.class);
        orders = mock(OrderRepository.class);
        audit = mock(AuditEventPublisherPort.class);
        systemConfig = mock(SystemConfigPort.class);
        service = new CaixaService(boxes, products, warehouses, packaging, categories, config, orders, audit,
                systemConfig, Clock.fixed(AGORA, ZoneOffset.UTC));

        when(warehouses.findByCode("LOJA")).thenReturn(Optional.of(LOJA));
        when(warehouses.findById(1L)).thenReturn(Optional.of(LOJA));
        when(packaging.findByChild(any())).thenReturn(Optional.empty());
        when(packaging.findByParent(any())).thenReturn(List.of());
        when(config.get()).thenReturn(EstoqueConfig.PADRAO);
        when(boxes.saveAll(anyList())).thenAnswer(i -> i.getArgument(0));
        when(boxes.save(any())).thenAnswer(i -> i.getArgument(0));
    }

    private static Product simples(String sku) {
        return Product.create(sku, "Seda " + sku, "Sedas", List.of());
    }

    private static StockBox fechada(long id, int unidades, Instant recebida) {
        return StockBox.fechada("SEDA", 1L, unidades, null, null, recebida).withId(id).withCode(StockBox.codigo(id));
    }

    // ── Interruptor ───────────────────────────────────────────────────────────────

    @Test
    void ligar_gravaOInterruptor_eAudita() {
        when(products.findByAnySku("SEDA")).thenReturn(Optional.of(simples("SEDA")));

        service.setBoxControlled("SEDA", true, "ana");

        verify(boxes).setBoxControlled("SEDA", true);
        ArgumentCaptor<AuditEvent> ev = ArgumentCaptor.forClass(AuditEvent.class);
        verify(audit).publish(ev.capture());
        assertThat(ev.getValue().type()).isEqualTo(AuditEvent.EventType.STOCK_BOX_CONTROL_CHANGED);
    }

    @Test
    void ligarEmCigarro_422ComMotivo() {
        when(products.findByAnySku("MACO")).thenReturn(Optional.of(simples("MACO")));
        when(packaging.findByChild("MACO")).thenReturn(Optional.of(new SkuPackaging("MACO", "CARTEIRA", 10)));

        assertThatThrownBy(() -> service.setBoxControlled("MACO", true, "ana"))
                .isInstanceOf(BoxControlNotAllowedException.class)
                .extracting(e -> ((BoxControlNotAllowedException) e).getReason())
                .isEqualTo(BoxControlBlock.CIGARRO);
        verify(boxes, never()).setBoxControlled(any(), eq(true));
    }

    @Test
    void ligarNaBaseSoEstrutura_422() {
        Product comVariacoes = Product.create("CAMISA", "Camisa", "Roupas",
                List.of(ProductVariant.create("CAMISA-P", List.of(new ProductAttribute("Tamanho", "P")))));
        when(products.findByAnySku("CAMISA")).thenReturn(Optional.of(comVariacoes));

        assertThatThrownBy(() -> service.setBoxControlled("CAMISA", true, "ana"))
                .isInstanceOf(BoxControlNotAllowedException.class)
                .extracting(e -> ((BoxControlNotAllowedException) e).getReason())
                .isEqualTo(BoxControlBlock.SO_ESTRUTURA);
    }

    @Test
    void desligar_esvaziaAsAtivas_semMexerNoSaldo() {
        when(products.findByAnySku("SEDA")).thenReturn(Optional.of(simples("SEDA")));
        StockBox aberta = fechada(1, 12, D1).abrir(BoxOpenReason.VENDA, "ana", null, null, D2).consumir(1, D2);
        when(boxes.find("SEDA", null, Set.of(StockBoxStatus.FECHADA, StockBoxStatus.ABERTA)))
                .thenReturn(List.of(aberta, fechada(2, 12, D2)));

        service.setBoxControlled("SEDA", false, "ana");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<StockBox>> salvas = ArgumentCaptor.forClass(List.class);
        verify(boxes).saveAll(salvas.capture());
        assertThat(salvas.getValue()).allSatisfy(b -> {
            assertThat(b.status()).isEqualTo(StockBoxStatus.VAZIA);
            assertThat(b.closeReason()).isEqualTo(StockBox.CONTROLE_DESLIGADO);
        });
        verify(boxes).setBoxControlled("SEDA", false);
    }

    @Test
    void desligarNaoChecaElegibilidade() {
        Product sessao = mock(Product.class);
        when(products.findByAnySku("SEDA")).thenReturn(Optional.of(sessao));
        when(boxes.find(any(), any(), any())).thenReturn(List.of());

        service.setBoxControlled("SEDA", false, "ana");

        verify(boxes).setBoxControlled("SEDA", false);
    }

    // ── Abrir à mão ───────────────────────────────────────────────────────────────

    @Test
    void abrir_gravaManualEOperador_eAudita() {
        when(boxes.findById(2L)).thenReturn(Optional.of(fechada(2, 12, D1)));

        CaixaUseCase.CaixaVisao v = service.abrir("SEDA", 2L, "LOJA", "ana");

        assertThat(v.caixa().status()).isEqualTo(StockBoxStatus.ABERTA);
        assertThat(v.caixa().openReason()).isEqualTo(BoxOpenReason.MANUAL);
        assertThat(v.caixa().openedBy()).isEqualTo("ana");
        assertThat(v.caixa().openedAt()).isEqualTo(AGORA);
        assertThat(v.warehouseCode()).isEqualTo("LOJA");
        ArgumentCaptor<AuditEvent> ev = ArgumentCaptor.forClass(AuditEvent.class);
        verify(audit).publish(ev.capture());
        assertThat(ev.getValue().type()).isEqualTo(AuditEvent.EventType.STOCK_BOX_OPENED);
    }

    @Test
    void abrirCaixaDeOutroSkuOuDeposito_404() {
        when(boxes.findById(2L)).thenReturn(Optional.of(fechada(2, 12, D1)));
        assertThatThrownBy(() -> service.abrir("OUTRO", 2L, "LOJA", "ana"))
                .isInstanceOf(StockBoxNotFoundException.class);
        when(boxes.findById(3L)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.abrir("SEDA", 3L, "LOJA", "ana"))
                .isInstanceOf(StockBoxNotFoundException.class);
    }

    @Test
    void abrirCaixaJaAberta_409() {
        when(boxes.findById(2L)).thenReturn(Optional.of(
                fechada(2, 12, D1).abrir(BoxOpenReason.VENDA, "ana", null, null, D2)));
        assertThatThrownBy(() -> service.abrir("SEDA", 2L, "LOJA", "ana"))
                .isInstanceOf(BoxNotClosedException.class);
    }

    @Test
    void abrirMaisAntiga_pegaAFechadaRecebidaPrimeiro_ou409() {
        when(boxes.findActive("SEDA", 1L)).thenReturn(List.of(fechada(3, 8, D2), fechada(2, 12, D1)));
        assertThat(service.abrirMaisAntiga("SEDA", "LOJA", "ana").caixa().id()).isEqualTo(2L);

        when(boxes.findActive("SEDA", 1L)).thenReturn(List.of());
        assertThatThrownBy(() -> service.abrirMaisAntiga("SEDA", "LOJA", "ana"))
                .isInstanceOf(NoClosedBoxException.class);
    }

    // ── Resumo e alertas ──────────────────────────────────────────────────────────

    @Test
    void resumos_soDosControlados_noDepositoPadrao() {
        when(systemConfig.findByKey("estoque.warehouse.default-code"))
                .thenReturn(Optional.of(new SystemConfig("estoque.warehouse.default-code", "LOJA", null, null)));
        when(boxes.boxControlledAmong(anyCollection())).thenReturn(Set.of("SEDA"));
        when(boxes.findActiveBySkus(anyCollection(), eq(1L))).thenReturn(List.of(fechada(1, 12, D1)));
        when(boxes.balances(anyCollection(), eq(1L))).thenReturn(Map.of("SEDA", new BigDecimal("15")));

        Map<String, BoxSummary> r = service.resumos(List.of("SEDA", "PITEIRA"), null);

        assertThat(r).containsOnlyKeys("SEDA");
        assertThat(r.get("SEDA").closed()).isEqualTo(1);
        assertThat(r.get("SEDA").loose()).isEqualByComparingTo("3");
    }

    @Test
    void alertas_abertaParadaEMultiplas() {
        StockBox a1 = fechada(1, 12, D1).abrir(BoxOpenReason.VENDA, "ana", null, null, D1);
        StockBox a2 = fechada(2, 12, D1).abrir(BoxOpenReason.MANUAL, "ana", null, null, D2);
        when(boxes.findOpen(null)).thenReturn(List.of(a1, a2));
        when(boxes.lastSaleAt(anyCollection(), eq(null))).thenReturn(Map.of("SEDA", D2));
        when(products.findByAnySku("SEDA")).thenReturn(Optional.of(simples("SEDA")));

        List<CaixaUseCase.Alerta> alertas = service.alertas(null);

        // última venda em 02/12, hoje 09/12: 7 dias não passa de 7; a mais nova foi aberta em 02/12 também.
        assertThat(alertas).extracting(CaixaUseCase.Alerta::tipo)
                .containsExactly(CaixaUseCase.TipoAlerta.CAIXAS_ABERTAS_MULTIPLAS);
        assertThat(alertas.get(0).boxCodes()).containsExactly("CX-0001", "CX-0002");

        when(config.get()).thenReturn(new EstoqueConfig(30, 60, 20, 2, 4, 5));
        List<CaixaUseCase.Alerta> comCinco = service.alertas(null);
        assertThat(comCinco).extracting(CaixaUseCase.Alerta::tipo).containsExactlyInAnyOrder(
                CaixaUseCase.TipoAlerta.CAIXAS_ABERTAS_MULTIPLAS, CaixaUseCase.TipoAlerta.CAIXA_ABERTA_PARADA,
                CaixaUseCase.TipoAlerta.CAIXA_ABERTA_PARADA);
        assertThat(comCinco).filteredOn(a -> a.tipo() == CaixaUseCase.TipoAlerta.CAIXA_ABERTA_PARADA)
                .extracting(CaixaUseCase.Alerta::dias).containsOnly(7L);
    }
}
