package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.event.AuditEvent;
import com.cernecommerce.core.domain.exception.estoque.BoxControlNotAllowedException;
import com.cernecommerce.core.domain.exception.estoque.NoClosedBoxException;
import com.cernecommerce.core.domain.exception.estoque.ProductNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.StockBoxNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.WarehouseNotFoundException;
import com.cernecommerce.core.domain.model.config.SystemConfig;
import com.cernecommerce.core.domain.model.estoque.Category;
import com.cernecommerce.core.domain.model.estoque.Product;
import com.cernecommerce.core.domain.model.estoque.Warehouse;
import com.cernecommerce.core.domain.model.estoque.caixa.BoxComposition;
import com.cernecommerce.core.domain.model.estoque.caixa.BoxOpenReason;
import com.cernecommerce.core.domain.model.estoque.caixa.BoxSummary;
import com.cernecommerce.core.domain.model.estoque.caixa.ElegibilidadeCaixa;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBox;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBoxStatus;
import com.cernecommerce.core.domain.model.pedido.Order;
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
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Caixas (PROMPT_BACKEND_CAIXAS_CONTAGEM §1, V223/V224). Ver {@link CaixaUseCase}. O consumo na saída e a criação
 * na entrada ficam no {@code EstoqueService}, que é quem tem a transação da movimentação.
 */
public class CaixaService implements CaixaUseCase {

    /** Mesma chave de {@code EstoqueService.getDefaultWarehouse}. */
    static final String DEFAULT_WAREHOUSE_CONFIG_KEY = "estoque.warehouse.default-code";

    private static final Set<StockBoxStatus> ATIVAS = Set.of(StockBoxStatus.FECHADA, StockBoxStatus.ABERTA);

    private final StockBoxRepository boxes;
    private final ProductRepository products;
    private final WarehouseRepository warehouses;
    private final SkuPackagingRepository packaging;
    private final CategoryRepository categories;
    private final EstoqueConfigRepository config;
    private final OrderRepository orders;
    private final AuditEventPublisherPort audit;
    private final SystemConfigPort systemConfig;
    private final Clock clock;

    public CaixaService(StockBoxRepository boxes, ProductRepository products, WarehouseRepository warehouses,
            SkuPackagingRepository packaging, CategoryRepository categories, EstoqueConfigRepository config,
            OrderRepository orders, AuditEventPublisherPort audit, SystemConfigPort systemConfig, Clock clock) {
        this.boxes = boxes;
        this.products = products;
        this.warehouses = warehouses;
        this.packaging = packaging;
        this.categories = categories;
        this.config = config;
        this.orders = orders;
        this.audit = audit;
        this.systemConfig = systemConfig;
        this.clock = clock;
    }

    // ── Interruptor ───────────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public void setBoxControlled(String sku, boolean enabled, String username) {
        Product product = products.findByAnySku(sku).orElseThrow(() -> new ProductNotFoundException(sku));
        if (enabled) {
            // Ligar não cria caixa: o saldo atual inteiro vira soltas.
            ElegibilidadeCaixa.bloqueio(product, sku, cigarro(product, sku)).ifPresent(reason -> {
                throw new BoxControlNotAllowedException(sku, reason);
            });
        } else {
            // Desligar: as caixas ativas viram VAZIA e as unidades passam a ser soltas. Saldo não muda.
            Instant agora = clock.instant();
            List<StockBox> ativas = boxes.find(sku, null, ATIVAS);
            if (!ativas.isEmpty()) {
                boxes.saveAll(ativas.stream().map(b -> b.desligarControle(agora)).toList());
            }
        }
        boxes.setBoxControlled(sku, enabled);
        audit.publish(AuditEvent.of(AuditEvent.EventType.STOCK_BOX_CONTROL_CHANGED, username,
                Map.of("sku", sku, "enabled", enabled)));
    }

    /** Cigarro: o SKU está numa embalagem (filho ou pai) ou o produto é da categoria cigarro. */
    private boolean cigarro(Product product, String sku) {
        if (packaging.findByChild(sku).isPresent() || !packaging.findByParent(sku).isEmpty()) {
            return true;
        }
        return product.categoryId() != null
                && categories.findById(product.categoryId()).map(Category::cigarette).orElse(false);
    }

    // ── Leitura ───────────────────────────────────────────────────────────────────────────

    @Override
    @Transactional(readOnly = true)
    public List<CaixaVisao> listar(String sku, String warehouseCode, Set<StockBoxStatus> statuses) {
        Long warehouseId = warehouseCode == null ? null : requireWarehouse(warehouseCode).id();
        List<StockBox> encontradas = boxes.find(sku, warehouseId, statuses == null ? Set.of() : statuses);
        return visoes(encontradas.stream()
                .sorted(Comparator.comparing(StockBox::receivedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(StockBox::id, Comparator.nullsLast(Comparator.naturalOrder())))
                .toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<BoxComposition> ultimaComposicao(String sku) {
        return boxes.lastComposition(sku);
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> controladosPorCaixa(Collection<String> skus) {
        return skus == null || skus.isEmpty() ? Set.of() : boxes.boxControlledAmong(skus);
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, BoxSummary> resumos(Collection<String> skus, String warehouseCode) {
        Set<String> controlados = controladosPorCaixa(skus);
        if (controlados.isEmpty()) {
            return Map.of();
        }
        Long warehouseId = warehouseCode != null ? requireWarehouse(warehouseCode).id() : padraoId();
        Map<String, List<StockBox>> porSku = boxes.findActiveBySkus(controlados, warehouseId).stream()
                .collect(Collectors.groupingBy(StockBox::sku));
        Map<String, BigDecimal> saldos = boxes.balances(controlados, warehouseId);
        Map<String, BoxSummary> out = new HashMap<>();
        for (String sku : controlados) {
            out.put(sku, BoxSummary.de(saldos.getOrDefault(sku, BigDecimal.ZERO),
                    porSku.getOrDefault(sku, List.of())));
        }
        return out;
    }

    /** O depósito padrão da loja; sem padrão configurado, nulo (soma todos). */
    private Long padraoId() {
        return systemConfig.findByKey(DEFAULT_WAREHOUSE_CONFIG_KEY)
                .map(SystemConfig::value)
                .filter(v -> !v.isBlank())
                .flatMap(warehouses::findByCode)
                .map(Warehouse::id)
                .orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Alerta> alertas(String warehouseCode) {
        Long warehouseId = warehouseCode == null ? null : requireWarehouse(warehouseCode).id();
        List<StockBox> abertas = boxes.findOpen(warehouseId);
        if (abertas.isEmpty()) {
            return List.of();
        }
        int limite = config.get().caixaParadaDias();
        Instant agora = clock.instant();
        Map<String, Instant> ultimaVenda = boxes.lastSaleAt(
                abertas.stream().map(StockBox::sku).collect(Collectors.toCollection(java.util.LinkedHashSet::new)),
                warehouseId);
        Map<String, String> nomes = new HashMap<>();
        Map<Long, String> codigosDeposito = new HashMap<>();

        List<Alerta> out = new ArrayList<>();
        // Mais de uma aberta do mesmo SKU no mesmo depósito.
        Map<String, List<StockBox>> porSkuDeposito = new LinkedHashMap<>();
        for (StockBox b : abertas) {
            porSkuDeposito.computeIfAbsent(b.sku() + "|" + b.warehouseId(), k -> new ArrayList<>()).add(b);
        }
        for (List<StockBox> grupo : porSkuDeposito.values()) {
            if (grupo.size() > 1) {
                StockBox primeira = grupo.get(0);
                out.add(new Alerta(TipoAlerta.CAIXAS_ABERTAS_MULTIPLAS, primeira.sku(),
                        nome(primeira.sku(), nomes), codigoDeposito(primeira.warehouseId(), codigosDeposito),
                        grupo.stream().map(StockBox::code).sorted().toList(), null));
            }
        }
        // Aberta sem venda do SKU há mais de X dias (contando da abertura, se ela é mais recente que a venda).
        for (StockBox b : abertas) {
            Instant venda = ultimaVenda.get(b.sku());
            Instant referencia = venda == null || (b.openedAt() != null && b.openedAt().isAfter(venda))
                    ? b.openedAt() : venda;
            if (referencia == null) {
                continue;
            }
            long dias = Duration.between(referencia, agora).toDays();
            if (dias > limite) {
                out.add(new Alerta(TipoAlerta.CAIXA_ABERTA_PARADA, b.sku(), nome(b.sku(), nomes),
                        codigoDeposito(b.warehouseId(), codigosDeposito), List.of(b.code()), dias));
            }
        }
        return out;
    }

    @Override
    @Transactional(readOnly = true)
    public List<CaixaDoPedido> abertasPeloPedido(Long orderId) {
        if (orderId == null) {
            return List.of();
        }
        Map<String, String> nomes = new HashMap<>();
        return boxes.findOpenedByOrder(orderId).stream()
                .map(b -> new CaixaDoPedido(b.sku(), nome(b.sku(), nomes), b.code(), b.initialUnits()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<CaixaDoRecebimento> criadasNoRecebimento(Long goodsReceiptId) {
        if (goodsReceiptId == null) {
            return List.of();
        }
        Map<String, String> nomes = new HashMap<>();
        return boxes.findByGoodsReceipt(goodsReceiptId).stream()
                .map(b -> new CaixaDoRecebimento(b.id(), b.code(), b.initialUnits(), b.sku(), nome(b.sku(), nomes)))
                .toList();
    }

    // ── Abrir à mão ───────────────────────────────────────────────────────────────────────

    @Override
    @Transactional
    public CaixaVisao abrir(String sku, Long boxId, String warehouseCode, String username) {
        Warehouse warehouse = requireWarehouse(warehouseCode);
        StockBox box = boxes.findById(boxId)
                .filter(b -> b.sku().equals(sku) && b.warehouseId().equals(warehouse.id()))
                .orElseThrow(() -> new StockBoxNotFoundException(sku, boxId));
        return abrirManual(box, warehouse, username);
    }

    @Override
    @Transactional
    public CaixaVisao abrirMaisAntiga(String sku, String warehouseCode, String username) {
        Warehouse warehouse = requireWarehouse(warehouseCode);
        StockBox box = boxes.findActive(sku, warehouse.id()).stream()
                .filter(b -> b.status() == StockBoxStatus.FECHADA)
                .min(Comparator.comparing(StockBox::receivedAt, Comparator.nullsLast(Comparator.naturalOrder()))
                        .thenComparing(StockBox::id, Comparator.nullsLast(Comparator.naturalOrder())))
                .orElseThrow(() -> new NoClosedBoxException(sku, warehouse.code()));
        return abrirManual(box, warehouse, username);
    }

    /** O saldo não muda: as unidades só passam de "fechadas" para "abertas". */
    private CaixaVisao abrirManual(StockBox box, Warehouse warehouse, String username) {
        StockBox aberta = boxes.save(box.abrir(BoxOpenReason.MANUAL, username, null, null, clock.instant()));
        Map<String, Object> detalhe = new LinkedHashMap<>();
        detalhe.put("sku", aberta.sku());
        detalhe.put("code", aberta.code());
        detalhe.put("warehouseCode", warehouse.code());
        detalhe.put("reason", BoxOpenReason.MANUAL.name());
        detalhe.put("units", aberta.remainingUnits());
        audit.publish(AuditEvent.of(AuditEvent.EventType.STOCK_BOX_OPENED, username, detalhe));
        return new CaixaVisao(aberta, warehouse.code(), null);
    }

    // ── Apoio ─────────────────────────────────────────────────────────────────────────────

    private List<CaixaVisao> visoes(List<StockBox> lista) {
        Map<Long, String> codigosDeposito = new HashMap<>();
        Map<Long, String> numeros = new HashMap<>();
        return lista.stream().map(b -> new CaixaVisao(b, codigoDeposito(b.warehouseId(), codigosDeposito),
                b.openOrderId() == null ? null : numeros.computeIfAbsent(b.openOrderId(),
                        id -> orders.findById(id).map(Order::orderNumber).orElse(null))))
                .toList();
    }

    private Warehouse requireWarehouse(String code) {
        return warehouses.findByCode(code).orElseThrow(() -> new WarehouseNotFoundException(code));
    }

    private String codigoDeposito(Long id, Map<Long, String> cache) {
        return cache.computeIfAbsent(id, k -> warehouses.findById(k).map(Warehouse::code).orElse(null));
    }

    private String nome(String sku, Map<String, String> cache) {
        return cache.computeIfAbsent(sku, k -> products.findByAnySku(k).map(Product::name).orElse(k));
    }
}
