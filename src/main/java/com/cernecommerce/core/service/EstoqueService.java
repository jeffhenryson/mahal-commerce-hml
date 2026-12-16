package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.event.AuditEvent;
import com.cernecommerce.core.domain.model.Money;
import com.cernecommerce.core.ports.out.event.AuditEventPublisherPort;
import com.cernecommerce.core.domain.exception.estoque.BarcodeNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.MergeIntoSelfException;
import com.cernecommerce.core.domain.exception.estoque.ProductIsKitComponentException;
import com.cernecommerce.core.domain.exception.estoque.ProductNotForSaleException;
import com.cernecommerce.core.domain.exception.estoque.ProductTypeChangeInvalidException;
import com.cernecommerce.core.domain.exception.pdv.SessionTierNotFoundException;
import com.cernecommerce.core.domain.exception.pdv.SessionTierRequiredException;
import com.cernecommerce.core.ports.out.pdv.SessionMenuRepository;
import com.cernecommerce.core.domain.exception.estoque.LotTrackedTransferUnsupportedException;
import com.cernecommerce.core.domain.exception.estoque.SalaoSemEstoqueException;
import com.cernecommerce.core.domain.exception.estoque.SalaoWarehouseAlreadyExistsException;
import com.cernecommerce.core.domain.exception.estoque.SameWarehouseTransferException;
import com.cernecommerce.core.domain.exception.estoque.BrandHasProductsException;
import com.cernecommerce.core.domain.exception.estoque.BrandNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.CategoryHasProductsException;
import com.cernecommerce.core.domain.exception.estoque.CategoryNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.DefaultWarehouseNotConfiguredException;
import com.cernecommerce.core.domain.exception.estoque.DuplicateBarcodeException;
import com.cernecommerce.core.domain.exception.estoque.DuplicateAttributeTypeNameException;
import com.cernecommerce.core.domain.exception.estoque.DuplicateBrandNameException;
import com.cernecommerce.core.domain.exception.estoque.DuplicateCategoryNameException;
import com.cernecommerce.core.domain.exception.estoque.ReplenishmentItemNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.DuplicateKitComponentException;
import com.cernecommerce.core.domain.exception.estoque.DraftLimitReachedException;
import com.cernecommerce.core.domain.exception.estoque.DuplicateSkuException;
import com.cernecommerce.core.domain.exception.estoque.DuplicateWarehouseCodeException;
import com.cernecommerce.core.domain.exception.estoque.EmptyKitRecipeException;
import com.cernecommerce.core.domain.exception.estoque.InactiveProductException;
import com.cernecommerce.core.domain.exception.estoque.InactiveWarehouseException;
import com.cernecommerce.core.domain.exception.estoque.KitComponentAlreadyInUseException;
import com.cernecommerce.core.domain.exception.estoque.KitComponentInactiveException;
import com.cernecommerce.core.domain.exception.estoque.KitComponentNotEligibleException;
import com.cernecommerce.core.domain.exception.estoque.KitComponentNotSimpleException;
import com.cernecommerce.core.domain.exception.estoque.KitCostNotEditableException;
import com.cernecommerce.core.domain.exception.estoque.KitDirectAdjustmentException;
import com.cernecommerce.core.domain.exception.estoque.KitHasVariantsException;
import com.cernecommerce.core.domain.exception.estoque.KitInitialStockNotAllowedException;
import com.cernecommerce.core.domain.exception.estoque.InvalidKitModeException;
import com.cernecommerce.core.domain.exception.estoque.KitItemsEmptyException;
import com.cernecommerce.core.domain.exception.estoque.KitNotPreAssembledException;
import com.cernecommerce.core.domain.exception.estoque.KitPreAssembledNoRecipeException;
import com.cernecommerce.core.domain.exception.estoque.KitSelfReferenceException;
import com.cernecommerce.core.domain.exception.estoque.LotExpiryDateMismatchException;
import com.cernecommerce.core.domain.exception.estoque.MissingLotInfoException;
import com.cernecommerce.core.domain.exception.estoque.ProductNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.SameSkuConversionException;
import com.cernecommerce.core.domain.exception.estoque.ProductVariantNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.StockCountAlreadyOpenException;
import com.cernecommerce.core.domain.exception.estoque.StockCountNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.StockCountNotOpenException;
import com.cernecommerce.core.domain.exception.estoque.StockLotNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.StockReservationNotActiveException;
import com.cernecommerce.core.domain.exception.estoque.StockReservationNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.UnexpectedLotInfoException;
import com.cernecommerce.core.domain.exception.estoque.UnexpectedUnitCostException;
import com.cernecommerce.core.domain.exception.estoque.NotAPackagedSessionProductException;
import com.cernecommerce.core.domain.exception.estoque.AutoReplaceInvalidLimitException;
import com.cernecommerce.core.domain.exception.estoque.OpenPackageNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.OpenPackageAlreadyOpenException;
import com.cernecommerce.core.domain.exception.estoque.InvalidPackagingException;
import com.cernecommerce.core.domain.exception.estoque.PackagingNotFoundException;
import com.cernecommerce.core.domain.exception.estoque.NotEnoughClosedPackagingException;
import com.cernecommerce.core.domain.exception.estoque.ParentNotSellableException;
import com.cernecommerce.core.domain.model.estoque.SkuPackaging;
import com.cernecommerce.core.ports.out.estoque.SkuPackagingRepository;
import com.cernecommerce.core.domain.exception.estoque.ProductHasStockHistoryException;
import com.cernecommerce.core.domain.exception.estoque.ProductNotDraftException;
import com.cernecommerce.core.domain.exception.estoque.ProductArchivedException;
import com.cernecommerce.core.domain.exception.estoque.ProductIsDraftException;
import com.cernecommerce.core.domain.exception.estoque.SkuArchivedException;
import com.cernecommerce.core.domain.exception.estoque.VariantHasStockHistoryException;
import com.cernecommerce.core.domain.exception.estoque.WarehouseNotFoundException;
import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.estoque.AbcAnalysis;
import com.cernecommerce.core.domain.model.estoque.AttributeType;
import com.cernecommerce.core.domain.model.estoque.Brand;
import com.cernecommerce.core.domain.model.estoque.Category;
import com.cernecommerce.core.domain.model.estoque.EstoqueSummary;
import com.cernecommerce.core.domain.model.estoque.KitAvailability;
import com.cernecommerce.core.domain.model.estoque.KitBlockedAlert;
import com.cernecommerce.core.domain.model.estoque.KitComponent;
import com.cernecommerce.core.domain.model.estoque.KitItem;
import com.cernecommerce.core.domain.model.estoque.KitMode;
import com.cernecommerce.core.domain.model.estoque.KitComponentAvailability;
import com.cernecommerce.core.domain.model.estoque.KitComponentDetail;
import com.cernecommerce.core.domain.model.estoque.LotIntegrityMismatch;
import com.cernecommerce.core.domain.model.estoque.MeasurementUnit;
import com.cernecommerce.core.domain.model.estoque.MovementType;
import com.cernecommerce.core.domain.model.estoque.StockMovementOrigin;
import com.cernecommerce.core.domain.model.estoque.StockMovementOriginContext;
import com.cernecommerce.core.domain.model.estoque.StockMovementOriginType;
import com.cernecommerce.core.domain.model.estoque.OrphanSku;
import com.cernecommerce.core.domain.model.estoque.OpenPackage;
import com.cernecommerce.core.domain.model.estoque.OpenPackageCloseReason;
import com.cernecommerce.core.domain.model.estoque.Pricing;
import com.cernecommerce.core.domain.model.SortDirection;
import com.cernecommerce.core.domain.model.estoque.Product;
import com.cernecommerce.core.domain.model.estoque.ProductAttribute;
import com.cernecommerce.core.domain.model.estoque.ProductFilter;
import com.cernecommerce.core.domain.model.estoque.ProductSortField;
import com.cernecommerce.core.domain.model.estoque.ProductStatus;
import com.cernecommerce.core.domain.model.estoque.ProductAvailability;
import com.cernecommerce.core.domain.model.estoque.ProductType;
import com.cernecommerce.core.domain.model.estoque.ProductVariant;
import com.cernecommerce.core.domain.model.estoque.SessionModalityFlags;
import com.cernecommerce.core.domain.model.estoque.ReorderAlert;
import com.cernecommerce.core.domain.model.estoque.ReorderAlertCounts;
import com.cernecommerce.core.domain.model.estoque.ReorderPoint;
import com.cernecommerce.core.domain.model.estoque.ReplenishmentListItem;
import com.cernecommerce.core.domain.model.estoque.ReservationIntegrityMismatch;
import com.cernecommerce.core.domain.model.estoque.ReservationStatus;
import com.cernecommerce.core.domain.model.estoque.StockBalance;
import com.cernecommerce.core.domain.model.estoque.StockCount;
import com.cernecommerce.core.domain.model.estoque.StockCountStatus;
import com.cernecommerce.core.domain.model.estoque.StockCountItem;
import com.cernecommerce.core.domain.model.estoque.StockLot;
import com.cernecommerce.core.domain.model.estoque.StockMovement;
import com.cernecommerce.core.domain.model.estoque.StockReservation;
import com.cernecommerce.core.domain.model.estoque.Warehouse;
import com.cernecommerce.core.domain.model.estoque.WarehouseType;
import com.cernecommerce.core.domain.model.config.SystemConfig;
import com.cernecommerce.core.domain.model.notification.NotificationEmail;
import com.cernecommerce.core.domain.model.notification.NotificationType;
import com.cernecommerce.core.ports.in.EstoqueUseCase;
import com.cernecommerce.core.ports.in.NotificationUseCase;
import com.cernecommerce.core.ports.out.AfterCommitExecutor;
import com.cernecommerce.core.ports.out.SystemConfigPort;
import com.cernecommerce.core.ports.out.estoque.AttributeTypeRepository;
import com.cernecommerce.core.ports.out.estoque.BrandRepository;
import com.cernecommerce.core.ports.out.estoque.CategoryRepository;
import com.cernecommerce.core.ports.out.estoque.KitComponentRepository;
import com.cernecommerce.core.ports.out.estoque.KitItemRepository;
import com.cernecommerce.core.ports.out.estoque.ProductRepository;
import com.cernecommerce.core.ports.out.estoque.ReorderPointRepository;
import com.cernecommerce.core.ports.out.estoque.ReplenishmentListRepository;
import com.cernecommerce.core.ports.out.estoque.StockBalanceRepository;
import com.cernecommerce.core.ports.out.estoque.StockCountRepository;
import com.cernecommerce.core.ports.out.estoque.StockIntegrityRepository;
import com.cernecommerce.core.ports.out.estoque.StockLotRepository;
import com.cernecommerce.core.ports.out.estoque.OpenPackageRepository;
import com.cernecommerce.core.ports.out.estoque.StockMovementRepository;
import com.cernecommerce.core.ports.out.estoque.StockReservationRepository;
import com.cernecommerce.core.ports.out.estoque.WarehouseRepository;
import com.cernecommerce.core.ports.out.notification.ManagerNotificationPort;
import com.cernecommerce.core.ports.out.user.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public class EstoqueService implements EstoqueUseCase {

    private static final Logger log = LoggerFactory.getLogger(EstoqueService.class);

    private static final String STOCK_MANAGE_PERMISSION = "ESTOQUE_STOCK_MANAGE";
    private static final String REORDER_ALERT_BATCH = "estoque.reorder-alerts";
    private static final String STOCK_ENTRY_BATCH = "estoque.stock-entries";
    private static final String MOVIMENTACAO_BATCH = "estoque.produto-teste.movimentacoes";
    private static final String KIT_BLOCKED_ALERT_BATCH = "estoque.kit-blocked-alerts";
    private static final String DEFAULT_WAREHOUSE_CONFIG_KEY = "estoque.warehouse.default-code";

    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final StockBalanceRepository stockBalanceRepository;
    private final StockMovementRepository stockMovementRepository;
    private final ReorderPointRepository reorderPointRepository;
    private final StockIntegrityRepository stockIntegrityRepository;
    private final StockCountRepository stockCountRepository;
    private final StockReservationRepository stockReservationRepository;
    private final NotificationUseCase notificationUseCase;
    private final UserRepository userRepository;
    private final AfterCommitExecutor afterCommitExecutor;
    /** Gatilho opcional dos pedidos de clientes (seção 7); nulo = desligado. */
    private com.cernecommerce.core.ports.out.estoque.StockEntryListener stockEntryListener;
    /** V222 — produtos em teste: lote que esgotou e "desativar ao zerar", depois do commit. */
    private java.util.function.Consumer<Set<String>> movimentacaoListener;
    /** V223/V224 — caixas. Nulo (testes que não tocam nelas) desliga o controle por caixas. */
    private com.cernecommerce.core.ports.out.estoque.StockBoxRepository stockBoxRepository;
    private final Duration defaultReservationTtl;
    private final KitComponentRepository kitComponentRepository;
    private final StockLotRepository stockLotRepository;
    private final SystemConfigPort systemConfigPort;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final AttributeTypeRepository attributeTypeRepository;
    private final ReplenishmentListRepository replenishmentListRepository;
    private final OpenPackageRepository openPackageRepository;
    private final SessionMenuRepository sessionMenuRepository;
    private final KitItemRepository kitItemRepository;
    /**
     * PDV-F052 — {@code estoque.produto.faixa-sessao-obrigatoria}: essência de sessão sem faixa é
     * recusada na ficha. Desligada até os produtos antigos ganharem faixa (a faixa dá o preço, PDV-F050).
     */
    private final boolean sessionTierRequired;
    private final ManagerNotificationPort managerNotifications;

    private final AuditEventPublisherPort auditEvents;
    private final SkuPackagingRepository skuPackagingRepository;

    public EstoqueService(ProductRepository productRepository, WarehouseRepository warehouseRepository,
            StockBalanceRepository stockBalanceRepository, StockMovementRepository stockMovementRepository,
            ReorderPointRepository reorderPointRepository, StockIntegrityRepository stockIntegrityRepository,
            StockCountRepository stockCountRepository, StockReservationRepository stockReservationRepository,
            NotificationUseCase notificationUseCase, UserRepository userRepository,
            AfterCommitExecutor afterCommitExecutor, Duration defaultReservationTtl,
            KitComponentRepository kitComponentRepository, StockLotRepository stockLotRepository,
            SystemConfigPort systemConfigPort, CategoryRepository categoryRepository,
            BrandRepository brandRepository, AttributeTypeRepository attributeTypeRepository,
            ReplenishmentListRepository replenishmentListRepository,
            OpenPackageRepository openPackageRepository, ManagerNotificationPort managerNotifications,
            AuditEventPublisherPort auditEvents, SkuPackagingRepository skuPackagingRepository) {
        this(productRepository, warehouseRepository, stockBalanceRepository, stockMovementRepository,
                reorderPointRepository, stockIntegrityRepository, stockCountRepository, stockReservationRepository,
                notificationUseCase, userRepository, afterCommitExecutor, defaultReservationTtl,
                kitComponentRepository, stockLotRepository, systemConfigPort, categoryRepository, brandRepository,
                attributeTypeRepository, replenishmentListRepository, openPackageRepository, managerNotifications,
                auditEvents, skuPackagingRepository, null);
    }

    /**
     * Com o cardápio de sessão, para validar a faixa sugerida no produto (PDV-F048). Nulo nos testes
     * que não tocam nela: a FK da V159 continua barrando faixa inexistente.
     */
    public EstoqueService(ProductRepository productRepository, WarehouseRepository warehouseRepository,
            StockBalanceRepository stockBalanceRepository, StockMovementRepository stockMovementRepository,
            ReorderPointRepository reorderPointRepository, StockIntegrityRepository stockIntegrityRepository,
            StockCountRepository stockCountRepository, StockReservationRepository stockReservationRepository,
            NotificationUseCase notificationUseCase, UserRepository userRepository,
            AfterCommitExecutor afterCommitExecutor, Duration defaultReservationTtl,
            KitComponentRepository kitComponentRepository, StockLotRepository stockLotRepository,
            SystemConfigPort systemConfigPort, CategoryRepository categoryRepository,
            BrandRepository brandRepository, AttributeTypeRepository attributeTypeRepository,
            ReplenishmentListRepository replenishmentListRepository,
            OpenPackageRepository openPackageRepository, ManagerNotificationPort managerNotifications,
            AuditEventPublisherPort auditEvents, SkuPackagingRepository skuPackagingRepository,
            SessionMenuRepository sessionMenuRepository) {
        this(productRepository, warehouseRepository, stockBalanceRepository, stockMovementRepository,
                reorderPointRepository, stockIntegrityRepository, stockCountRepository, stockReservationRepository,
                notificationUseCase, userRepository, afterCommitExecutor, defaultReservationTtl,
                kitComponentRepository, stockLotRepository, systemConfigPort, categoryRepository, brandRepository,
                attributeTypeRepository, replenishmentListRepository, openPackageRepository, managerNotifications,
                auditEvents, skuPackagingRepository, sessionMenuRepository, false);
    }

    /** Com a trava da faixa obrigatória na ficha da essência de sessão (PDV-F052). */
    public EstoqueService(ProductRepository productRepository, WarehouseRepository warehouseRepository,
            StockBalanceRepository stockBalanceRepository, StockMovementRepository stockMovementRepository,
            ReorderPointRepository reorderPointRepository, StockIntegrityRepository stockIntegrityRepository,
            StockCountRepository stockCountRepository, StockReservationRepository stockReservationRepository,
            NotificationUseCase notificationUseCase, UserRepository userRepository,
            AfterCommitExecutor afterCommitExecutor, Duration defaultReservationTtl,
            KitComponentRepository kitComponentRepository, StockLotRepository stockLotRepository,
            SystemConfigPort systemConfigPort, CategoryRepository categoryRepository,
            BrandRepository brandRepository, AttributeTypeRepository attributeTypeRepository,
            ReplenishmentListRepository replenishmentListRepository,
            OpenPackageRepository openPackageRepository, ManagerNotificationPort managerNotifications,
            AuditEventPublisherPort auditEvents, SkuPackagingRepository skuPackagingRepository,
            SessionMenuRepository sessionMenuRepository, boolean sessionTierRequired) {
        this(productRepository, warehouseRepository, stockBalanceRepository, stockMovementRepository,
                reorderPointRepository, stockIntegrityRepository, stockCountRepository, stockReservationRepository,
                notificationUseCase, userRepository, afterCommitExecutor, defaultReservationTtl,
                kitComponentRepository, stockLotRepository, systemConfigPort, categoryRepository, brandRepository,
                attributeTypeRepository, replenishmentListRepository, openPackageRepository, managerNotifications,
                auditEvents, skuPackagingRepository, sessionMenuRepository, sessionTierRequired, null);
    }

    /** Com os itens do kit pré-montado. Nulo nos testes que não tocam neles. */
    public EstoqueService(ProductRepository productRepository, WarehouseRepository warehouseRepository,
            StockBalanceRepository stockBalanceRepository, StockMovementRepository stockMovementRepository,
            ReorderPointRepository reorderPointRepository, StockIntegrityRepository stockIntegrityRepository,
            StockCountRepository stockCountRepository, StockReservationRepository stockReservationRepository,
            NotificationUseCase notificationUseCase, UserRepository userRepository,
            AfterCommitExecutor afterCommitExecutor, Duration defaultReservationTtl,
            KitComponentRepository kitComponentRepository, StockLotRepository stockLotRepository,
            SystemConfigPort systemConfigPort, CategoryRepository categoryRepository,
            BrandRepository brandRepository, AttributeTypeRepository attributeTypeRepository,
            ReplenishmentListRepository replenishmentListRepository,
            OpenPackageRepository openPackageRepository, ManagerNotificationPort managerNotifications,
            AuditEventPublisherPort auditEvents, SkuPackagingRepository skuPackagingRepository,
            SessionMenuRepository sessionMenuRepository, boolean sessionTierRequired,
            KitItemRepository kitItemRepository) {
        this.kitItemRepository = kitItemRepository;
        this.sessionMenuRepository = sessionMenuRepository;
        this.sessionTierRequired = sessionTierRequired;
        this.stockReservationRepository = stockReservationRepository;
        this.defaultReservationTtl = defaultReservationTtl;
        this.productRepository = productRepository;
        this.warehouseRepository = warehouseRepository;
        this.stockBalanceRepository = stockBalanceRepository;
        this.stockMovementRepository = stockMovementRepository;
        this.reorderPointRepository = reorderPointRepository;
        this.stockIntegrityRepository = stockIntegrityRepository;
        this.stockCountRepository = stockCountRepository;
        this.notificationUseCase = notificationUseCase;
        this.userRepository = userRepository;
        this.afterCommitExecutor = afterCommitExecutor;
        this.kitComponentRepository = kitComponentRepository;
        this.stockLotRepository = stockLotRepository;
        this.systemConfigPort = systemConfigPort;
        this.categoryRepository = categoryRepository;
        this.brandRepository = brandRepository;
        this.attributeTypeRepository = attributeTypeRepository;
        this.replenishmentListRepository = replenishmentListRepository;
        this.openPackageRepository = openPackageRepository;
        this.auditEvents = auditEvents;
        this.managerNotifications = managerNotifications;
        this.skuPackagingRepository = skuPackagingRepository;
    }

    @Override
    @Transactional
    public Product createProduct(String sku, String name, String category, List<ProductVariant> variants,
            Pricing pricing, String brand, String imageUrl, boolean onSale, boolean superPromo, String description,
            String videoUrl, List<String> images, List<ProductAttribute> attributes, Long categoryId,
            String barcode, MeasurementUnit unit, boolean sampleProduct, boolean kitComponentEligible,
            Boolean visibleInPos, Boolean visibleInMarketplace, ProductType type, InitialStockCommand initialStock,
            String actorUsername, List<KitComponentCommand> kitComponents, ProductStatus status, Long brandId,
            TableSessionCommand tableSession, KitMode kitMode, List<KitItemCommand> kitItems) {
        TableSessionCommand mesa = TableSessionCommand.orEmpty(tableSession);
        List<ProductVariant> safeVariants = variants == null ? List.of() : variants;
        ProductType resolvedType = type == null ? ProductType.SIMPLES : type;
        ProductStatus resolvedStatus = status == null ? ProductStatus.ATIVO : status;
        // EST-F054 — ARQUIVADO só se alcança por archiveProduct, que é quem grava quando e por quem.
        if (resolvedStatus == ProductStatus.ARQUIVADO) {
            throw new IllegalArgumentException("status ARQUIVADO não é aceito na criação");
        }
        // EST-F023: teto de 5 rascunhos, validado no servidor — o frontend também valida, mas em
        // memória, e duas abas do mesmo operador furariam o limite sem esta checagem aqui.
        if (resolvedStatus == ProductStatus.RASCUNHO && productRepository.countByStatus(ProductStatus.RASCUNHO) >= 5) {
            throw new DraftLimitReachedException();
        }
        // Kit não tem grade nem saldo próprio (EST-F015) — checado ANTES de qualquer escrita, na
        // mesma ordem tanto faça o kit nascer assim ou ser promovido depois via defineKitRecipe,
        // que já lança esta mesma exceção para variants não vazio.
        if (resolvedType == ProductType.KIT && !safeVariants.isEmpty()) {
            throw new KitHasVariantsException(sku);
        }
        // Kit pré-montado: kitMode só existe em KIT; o pré-montado não tem receita (o estoque é do
        // kit inteiro) e nasce com os itens na mesma transação, então exige ao menos um.
        if (kitMode != null && resolvedType != ProductType.KIT) {
            throw new InvalidKitModeException("kitMode só é aceito com type = KIT: " + sku);
        }
        boolean preAssembled = resolvedType == ProductType.KIT && kitMode == KitMode.PRE_MONTADO;
        if (preAssembled && kitComponents != null && !kitComponents.isEmpty()) {
            throw KitPreAssembledNoRecipeException.onCreate(sku);
        }
        if (preAssembled && (kitItems == null || kitItems.isEmpty())) {
            throw new KitItemsEmptyException(sku);
        }
        List<KitItem> preparedItems = preAssembled ? prepareKitItems(kitItems) : null;
        // Estoque inicial só é barrado no kit de receita, que não tem saldo próprio.
        if (resolvedType == ProductType.KIT && !preAssembled && initialStock != null) {
            throw new KitInitialStockNotAllowedException(sku);
        }
        // Criação atômica de kit (Bloco 3.1): valida a receita ANTES de qualquer escrita, com as
        // mesmas regras de defineKitRecipe — inclusive o componente inativo (Bloco 4). Ausente ou
        // vazia preserva o comportamento anterior: kit nasce sem receita, precisa de PUT .../kit
        // depois. Um kit recém-criado nunca tem variações nem pode já ser componente de outro (o
        // SKU não existia até agora), então só o laço por componente se aplica aqui — as
        // invariantes do próprio kit (KitHasVariantsException/KitComponentAlreadyInUseException)
        // já são cobertas acima e não fazem sentido nesse contexto.
        List<KitComponent> recipe = resolvedType == ProductType.KIT && !preAssembled && kitComponents != null
                && !kitComponents.isEmpty() ? validateAndBuildComponents(sku, kitComponents) : null;
        // O SKU pai e os das variações compartilham o mesmo espaço de nomes: uk_product_sku e
        // uk_product_variant_sku. Checar os dois aqui evita que a violação de constraint escape
        // como DataIntegrityViolationException, que o contrato do use case não prevê.
        Set<String> candidates = new LinkedHashSet<>();
        candidates.add(sku);
        for (ProductVariant variant : safeVariants) {
            if (!candidates.add(variant.sku())) {
                throw new DuplicateSkuException(variant.sku());
            }
        }
        for (String candidate : candidates) {
            requireSkuFree(candidate);
        }
        // Mesmo raciocínio acima, para o espaço de nomes de código de barras (pai + variações).
        Set<String> barcodeCandidates = new LinkedHashSet<>();
        if (barcode != null) {
            barcodeCandidates.add(barcode);
        }
        for (ProductVariant variant : safeVariants) {
            if (variant.barcode() != null && !barcodeCandidates.add(variant.barcode())) {
                throw new DuplicateBarcodeException(variant.barcode());
            }
        }
        for (String barcodeCandidate : barcodeCandidates) {
            if (productRepository.existsByBarcode(barcodeCandidate)) {
                throw new DuplicateBarcodeException(barcodeCandidate);
            }
        }
        Category resolvedCategory = resolveCategory(categoryId, category);
        Brand resolvedBrand = resolveBrand(brandId, brand);
        Product product = Product.create(sku, name,
                resolvedCategory == null ? category : resolvedCategory.name(), safeVariants,
                pricing == null ? Pricing.empty() : pricing, resolvedType, false,
                resolvedBrand == null ? brand : resolvedBrand.name(), imageUrl, onSale,
                superPromo, description, videoUrl, images, attributes,
                resolvedCategory == null ? null : resolvedCategory.id(),
                resolvedBrand == null ? null : resolvedBrand.id())
                .withBarcode(barcode)
                .withUnit(unit)
                .withSampleProduct(sampleProduct)
                .withKitComponentEligible(kitComponentEligible)
                .withVisibleInPos(visibleInPos == null || visibleInPos)
                .withVisibleInMarketplace(visibleInMarketplace == null || visibleInMarketplace)
                // PDV-F010: mesma convenção de visibleInPos — omitido resolve para o default da
                // migration (sai na mesa, não é sessão), nunca para false por acidente.
                .withAvailableForTable(mesa.availableForTable() == null || mesa.availableForTable())
                .withSessionProduct(Boolean.TRUE.equals(mesa.sessionProduct()))
                .withSessionsPerUnit(mesa.sessionsPerUnit())
                .withOpenRoshPrice(mesa.openRoshPrice())
                .withSessionTierId(requireSessionTier(mesa.sessionTierId()))
                .withStatus(resolvedStatus)
                .withKitMode(resolvedType == ProductType.KIT ? (preAssembled ? KitMode.PRE_MONTADO : KitMode.LOJA) : null);
        if (preAssembled) {
            // Custo do kit pré-montado = soma dos itens, mesmo que o cliente tenha mandado um costPrice.
            product = product.withPricing(product.pricing().withCostPrice(sumKitItemsCost(preparedItems)));
        }
        requireTierWhenSessionProduct(product);
        Product saved = productRepository.save(product);
        if (preAssembled) {
            kitItemRepository.replaceAll(saved.id(), preparedItems);
        }
        // Mesma transação da criação — se a receita falhar validação em algum item, o rollback
        // desfaz o produto também, fechando a janela de "kit órfão sem receita" do fluxo antigo
        // (POST seguido de PUT .../kit em duas chamadas separadas).
        if (recipe != null) {
            kitComponentRepository.replaceRecipe(sku, recipe);
        }
        // Mesma transação da criação (self-invocation do bean, mesmo idioma de
        // explodeKitMovement): se o depósito não existir ou faltar dado de lote, o rollback
        // desfaz o produto também — não há mais o estado "criado, mas sem estoque" de duas
        // chamadas separadas.
        if (initialStock != null) {
            adjustStock(saved.sku(), initialStock.warehouseCode(), MovementType.ENTRADA, initialStock.quantity(),
                    "Estoque inicial no cadastro", actorUsername, initialStock.lotCode(), initialStock.expiryDate());
        }
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<Product> listProducts(int page, int size, ProductFilter filter,
            ProductSortField sortField, SortDirection direction) {
        return productRepository.findAll(page, size, filter, sortField, direction);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<Product> listActivePricedProducts(int page, int size, Boolean onSale, Long categoryId,
            String search) {
        return productRepository.findAllActiveAndPriced(page, size, onSale, categoryId, search);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<Product> listMarketplaceCatalog(int page, int size, Boolean onSale, Long categoryId,
            String search) {
        return productRepository.findMarketplaceCatalog(page, size, onSale, categoryId, search);
    }

    @Override
    @Transactional
    public void setMarketplaceVisibility(List<String> skus, boolean visible) {
        Set<String> pedidos = new LinkedHashSet<>(skus);
        if (pedidos.isEmpty()) {
            return;
        }
        Set<String> existentes = new java.util.HashSet<>(productRepository.findExistingSkus(pedidos));
        pedidos.stream().filter(sku -> !existentes.contains(sku)).findFirst().ifPresent(sku -> {
            throw new ProductNotFoundException(sku);
        });
        productRepository.updateVisibleInMarketplace(pedidos, visible);
    }

    @Override
    @Transactional
    public boolean setTestProduct(String sku, boolean testProduct) {
        boolean anterior = productRepository.findTestProduct(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
        if (anterior != testProduct) {
            productRepository.updateTestProduct(sku, testProduct);
        }
        return anterior;
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isTestProduct(String sku) {
        return productRepository.findTestProduct(sku).orElse(false);
    }

    @Override
    @Transactional(readOnly = true)
    public List<String> listTestProductSkus() {
        return productRepository.findTestProductSkus();
    }

    @Override
    @Transactional
    public Product updateProduct(String sku, String name, String category, Pricing pricing, String brand,
            String imageUrl, Boolean onSale, Boolean superPromo, String description, String videoUrl,
            List<String> images, List<ProductAttribute> attributes, Long categoryId, String barcode,
            MeasurementUnit unit, Boolean sampleProduct, Boolean kitComponentEligible, Boolean visibleInPos,
            Boolean visibleInMarketplace, ProductStatus status, Long brandId,
            TableSessionCommand tableSession, ProductType type) {
        TableSessionCommand mesa = TableSessionCommand.orEmpty(tableSession);
        Product current = productRepository.findBySku(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
        // EST-F055 — reclassificação SIMPLES ↔ USO_SALAO. Repetir o tipo atual (o form reenvia
        // tudo) passa, inclusive KIT.
        boolean changesType = type != null && type != current.type();
        if (changesType) {
            if (type == ProductType.KIT || current.isKit()) {
                throw new ProductTypeChangeInvalidException(sku, current.type(), type);
            }
            if (type == ProductType.USO_SALAO && isAnySkuUsedAsComponent(current)) {
                throw new ProductIsKitComponentException(sku);
            }
        }
        // EST-F054 — entrar ou sair de ARQUIVADO é archive/restore, nunca PATCH: são eles que gravam e
        // limpam archived_at/by. Repetir o status atual (o form reenvia tudo) passa.
        if (status != null && status != current.status()
                && (status == ProductStatus.ARQUIVADO || current.isArchived())) {
            throw new IllegalArgumentException("status ARQUIVADO só muda por /archive e /restore");
        }
        // EST-F023: só conta contra o teto quem está ENTRANDO em RASCUNHO agora — editar um
        // rascunho que já era rascunho não pode contar duas vezes contra o próprio teto.
        if (status == ProductStatus.RASCUNHO && current.status() != ProductStatus.RASCUNHO
                && productRepository.countByStatus(ProductStatus.RASCUNHO) >= 5) {
            throw new DraftLimitReachedException();
        }
        Product updated = current.withDetails(name, category, brand, imageUrl, description, videoUrl);
        // EST-F055 — o tipo vai antes dos flags: virando USO_SALAO, todo with* seguinte passa pelo
        // construtor de Product, que mantém os flags de canal em false; voltando a SIMPLES, os flags
        // mandados no mesmo PATCH valem.
        if (changesType) {
            updated = updated.withType(type);
        }
        if (status != null) {
            updated = updated.withStatus(status);
        }
        // Categoria muda em par (id + nome denormalizado) ou não muda — nulos nos dois campos
        // mantêm o que já estava, seguindo a semântica de PATCH do resto do método.
        Category resolvedCategory = resolveCategory(categoryId, category);
        if (resolvedCategory != null) {
            updated = updated.withCategory(resolvedCategory.id(), resolvedCategory.name());
        }
        // Marca muda em par (id + nome denormalizado) ou não muda — mesmo raciocínio de categoria.
        Brand resolvedBrand = resolveBrand(brandId, brand);
        if (resolvedBrand != null) {
            updated = updated.withBrand(resolvedBrand.id(), resolvedBrand.name());
        }
        if (onSale != null) {
            updated = updated.withOnSale(onSale);
        }
        if (superPromo != null) {
            updated = updated.withSuperPromo(superPromo);
        }
        if (images != null) {
            updated = updated.withImages(images);
        }
        // Mesma semântica de images: nulo mantém, lista (inclusive vazia) substitui o conjunto.
        if (attributes != null) {
            updated = updated.withAttributes(attributes);
        }
        if (pricing != null) {
            // Custo de kit é sempre derivado da soma dos componentes (EST-F015) — um costPrice
            // digitado aqui viraria dado morto, sobrescrito na próxima leitura de
            // findPricingBySku. Rejeitado, não aceito e ignorado.
            if (current.isKit() && pricing.costPrice() != null) {
                throw new KitCostNotEditableException(sku);
            }
            // withPatch e não substituição: um PATCH que manda só o custo não pode apagar o
            // markup e o preço já cadastrados. Cada campo de Pricing carrega a mesma semântica
            // de "nulo mantém" que name e category têm em withDetails.
            updated = updated.withPricing(current.pricing().withPatch(pricing.costPrice(), pricing.markupPercent(),
                    pricing.salePrice(), pricing.originalPrice(), pricing.causeAmount()));
        }
        // PDV-F045 — vazio LIMPA o código: na conversão de um cigarro antigo o código sai do produto
        // e vai para o maço. Nulo continua "não mexer".
        if (barcode != null && barcode.isEmpty()) {
            updated = updated.withBarcode(null);
        } else if (barcode != null) {
            if (!barcode.equals(current.barcode()) && productRepository.existsByBarcode(barcode)) {
                throw new DuplicateBarcodeException(barcode);
            }
            updated = updated.withBarcode(barcode);
        }
        if (unit != null) {
            updated = updated.withUnit(unit);
        }
        if (sampleProduct != null) {
            updated = updated.withSampleProduct(sampleProduct);
        }
        if (kitComponentEligible != null) {
            updated = updated.withKitComponentEligible(kitComponentEligible);
        }
        if (visibleInPos != null) {
            updated = updated.withVisibleInPos(visibleInPos);
        }
        if (visibleInMarketplace != null) {
            updated = updated.withVisibleInMarketplace(visibleInMarketplace);
        }
        // PDV-F010, mesma semântica de "nulo mantém" do resto deste método.
        if (mesa.availableForTable() != null) {
            updated = updated.withAvailableForTable(mesa.availableForTable());
        }
        if (mesa.sessionProduct() != null) {
            updated = updated.withSessionProduct(mesa.sessionProduct());
        }
        if (mesa.sessionsPerUnit() != null) {
            updated = updated.withSessionsPerUnit(mesa.sessionsPerUnit());
        }
        if (mesa.openRoshPrice() != null) {
            updated = updated.withOpenRoshPrice(mesa.openRoshPrice());
        }
        // PDV-F048 — limpar vence: pedir as duas coisas juntas é contraditório, e apagar é o que
        // não deixa dado errado para trás.
        if (mesa.clearSessionTier()) {
            updated = updated.withSessionTierId(null);
        } else if (mesa.sessionTierId() != null) {
            updated = updated.withSessionTierId(requireSessionTier(mesa.sessionTierId()));
        }
        requireTierWhenSessionProduct(updated);
        return productRepository.save(updated);
    }

    /** EST-F055 — o produto ou alguma variação dele entra em receita de kit. */
    private boolean isAnySkuUsedAsComponent(Product product) {
        if (kitComponentRepository.isUsedAsComponent(product.sku())) {
            return true;
        }
        return product.variants().stream().anyMatch(v -> kitComponentRepository.isUsedAsComponent(v.sku()));
    }

    @Override
    @Transactional
    public Product addVariants(String sku, List<ProductVariant> newVariants) {
        Product current = productRepository.findBySku(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
        // Kit não tem grade (EST-F015) — mesma invariante de createProduct, aqui contra a porta
        // dos fundos de acrescentar variação a um kit já existente.
        if (current.isKit()) {
            throw new KitHasVariantsException(sku);
        }
        List<ProductVariant> safeNewVariants = newVariants == null ? List.of() : newVariants;
        // Mesma checagem de duplicidade de createProduct — as novas variações entram no mesmo
        // espaço de nomes compartilhado por todo o catálogo (SKU e barcode).
        Set<String> skuCandidates = new LinkedHashSet<>();
        for (ProductVariant variant : safeNewVariants) {
            if (!skuCandidates.add(variant.sku())) {
                throw new DuplicateSkuException(variant.sku());
            }
        }
        for (String candidate : skuCandidates) {
            requireSkuFree(candidate);
        }
        Set<String> barcodeCandidates = new LinkedHashSet<>();
        for (ProductVariant variant : safeNewVariants) {
            if (variant.barcode() != null && !barcodeCandidates.add(variant.barcode())) {
                throw new DuplicateBarcodeException(variant.barcode());
            }
        }
        for (String barcodeCandidate : barcodeCandidates) {
            if (productRepository.existsByBarcode(barcodeCandidate)) {
                throw new DuplicateBarcodeException(barcodeCandidate);
            }
        }
        // Append, nunca substituição: toda variação já existente precisa continuar presente na
        // lista, ou o rebuild completo de ProductRepositoryImpl.save() a apagaria (EST-C011).
        List<ProductVariant> merged = new ArrayList<>(current.variants());
        merged.addAll(safeNewVariants);
        return productRepository.save(current.withVariants(merged));
    }

    @Override
    @Transactional
    public Product updateVariant(String productSku, String variantSku, Boolean active,
            List<ProductAttribute> attributes, Pricing pricing, String barcode, String imageUrl) {
        Product current = productRepository.findBySku(productSku)
                .orElseThrow(() -> new ProductNotFoundException(productSku));
        ProductVariant target = current.variants().stream()
                .filter(v -> v.sku().equals(variantSku))
                .findFirst()
                .orElseThrow(() -> new ProductVariantNotFoundException(productSku, variantSku));
        // EST-F059 — vazio LIMPA o código, mesma convenção do PATCH do produto (PDV-F045).
        boolean clearBarcode = barcode != null && barcode.isEmpty();
        if (barcode != null && !clearBarcode && !barcode.equals(target.barcode())
                && productRepository.existsByBarcode(barcode)) {
            throw new DuplicateBarcodeException(barcode);
        }
        ProductVariant updated = target;
        if (active != null) {
            updated = updated.withActive(active);
        }
        if (attributes != null) {
            updated = updated.withAttributes(attributes);
        }
        if (clearBarcode) {
            updated = updated.withBarcode(null);
        } else if (barcode != null) {
            updated = updated.withBarcode(barcode);
        }
        // EST-F056 — foto da variação: nulo mantém, vazio apaga (o canal volta a usar a capa).
        if (imageUrl != null) {
            updated = updated.withImageUrl(imageUrl.isEmpty() ? null : imageUrl);
        }
        if (pricing != null) {
            // withPatch e não substituição, mesma razão de updateProduct: um PATCH que manda só
            // o custo não pode apagar o preço de venda próprio já cadastrado na variação.
            Pricing basePricing = target.pricing() == null ? Pricing.empty() : target.pricing();
            updated = updated.withPricing(basePricing.withPatch(pricing.costPrice(), pricing.markupPercent(),
                    pricing.salePrice(), pricing.originalPrice(), pricing.causeAmount()));
        }
        ProductVariant finalUpdated = updated;
        List<ProductVariant> merged = current.variants().stream()
                .map(v -> v.sku().equals(variantSku) ? finalUpdated : v)
                .toList();
        return productRepository.save(current.withVariants(merged));
    }

    @Override
    @Transactional
    public Product deleteVariant(String productSku, String variantSku) {
        Product current = productRepository.findBySku(productSku)
                .orElseThrow(() -> new ProductNotFoundException(productSku));
        current.variants().stream()
                .filter(v -> v.sku().equals(variantSku))
                .findFirst()
                .orElseThrow(() -> new ProductVariantNotFoundException(productSku, variantSku));
        // stock_balance/stock_movement referenciam o SKU como texto livre, sem FK (EST-C011) —
        // apagar a variante deixaria esse histórico órfão. active:false preserva o histórico.
        if (stockBalanceRepository.existsBySku(variantSku) || stockMovementRepository.existsBySku(variantSku)) {
            throw new VariantHasStockHistoryException(productSku, variantSku);
        }
        // open_package também guarda o SKU sem FK, e a lata cadastrada como "já aberta" (sem baixa)
        // não tem saldo nem movimento: passava pela checagem acima e ficava órfã. Fechada também
        // conta — é o histórico e o rendimento do sabor.
        if (openPackageRepository.existsBySku(variantSku)) {
            throw VariantHasStockHistoryException.comLataRegistrada(productSku, variantSku);
        }
        List<ProductVariant> remaining = current.variants().stream()
                .filter(v -> !v.sku().equals(variantSku))
                .toList();
        return productRepository.save(current.withVariants(remaining));
    }

    @Override
    @Transactional
    public void deleteProduct(String sku) {
        Product current = productRepository.findBySku(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
        if (current.status() != ProductStatus.RASCUNHO) {
            throw new ProductNotDraftException(sku);
        }
        // A grade inteira precisa estar limpa, não só o SKU pai: criação atômica com estoque
        // inicial grava ENTRADA, e um rascunho que chegou a ser movimentado tem histórico que
        // ficaria órfão — stock_balance/stock_movement referenciam SKU como texto livre, sem FK
        // (EST-C011). Mesma régua de deleteVariant, aplicada ao agregado.
        if (hasStockHistory(sku)) {
            throw new ProductHasStockHistoryException(sku);
        }
        for (ProductVariant variant : current.variants()) {
            if (hasStockHistory(variant.sku())) {
                throw new ProductHasStockHistoryException(variant.sku());
            }
        }
        // Lata de essência (open_package): mesma régua de deleteVariant, no pai e em cada variação.
        if (openPackageRepository.existsBySku(sku)) {
            throw ProductHasStockHistoryException.comLataRegistrada(sku);
        }
        for (ProductVariant variant : current.variants()) {
            if (openPackageRepository.existsBySku(variant.sku())) {
                throw ProductHasStockHistoryException.comLataRegistrada(variant.sku());
            }
        }
        productRepository.deleteBySku(sku);
    }

    private boolean hasStockHistory(String sku) {
        return stockBalanceRepository.existsBySku(sku) || stockMovementRepository.existsBySku(sku);
    }

    /**
     * SKU livre para um cadastro novo, de pai ou variação. O de produto arquivado (EST-F054) sai
     * com erro próprio: não está em uso, está reservado — a saída é restaurar, não renomear.
     */
    private void requireSkuFree(String sku) {
        if (productRepository.existsBySku(sku)) {
            if (productRepository.isArchived(sku)) {
                throw new SkuArchivedException(sku);
            }
            throw new DuplicateSkuException(sku);
        }
    }

    @Override
    @Transactional
    public Product archiveProduct(String sku, String username) {
        Product current = productRepository.findBySku(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
        // Rascunho não tem histórico a preservar: a exclusão dele é a de verdade (deleteProduct).
        if (current.isDraft()) {
            throw new ProductIsDraftException(sku);
        }
        if (!current.isArchived()) {
            productRepository.archive(sku, Instant.now(), username);
        }
        return current;
    }

    @Override
    @Transactional(readOnly = true)
    public void requireNotArchived(String sku) {
        if (productRepository.isArchived(sku)) {
            throw new ProductArchivedException(sku);
        }
    }

    @Override
    @Transactional
    public Product restoreProduct(String sku) {
        Product current = productRepository.findBySku(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
        if (current.isArchived()) {
            productRepository.restore(sku);
        }
        return current;
    }

    // ── Categorias do catálogo ───────────────────────────────────────────────

    @Override
    @Transactional
    public Category createCategory(String name, boolean featured, int displayOrder, boolean cigarette,
            boolean cashbackExcluded, String color, boolean essencia) {
        categoryRepository.findByName(name).ifPresent(existing -> {
            throw new DuplicateCategoryNameException(name);
        });
        return categoryRepository.save(Category.create(name, featured, displayOrder, cigarette, cashbackExcluded,
                color, essencia));
    }

    @Override
    @Transactional
    public Category updateCategory(Long id, String name, Boolean featured, Integer displayOrder,
            Boolean cigarette, Boolean cashbackExcluded, String color, Boolean essencia) {
        Category current = categoryRepository.findById(id)
                .orElseThrow(() -> new CategoryNotFoundException(id));
        if (name != null) {
            // O nome é único; deixar passar um rename que colide daria erro de constraint no
            // flush, longe daqui e sem o errorCode que o contrato promete.
            categoryRepository.findByName(name)
                    .filter(other -> !other.id().equals(id))
                    .ifPresent(other -> {
                        throw new DuplicateCategoryNameException(name);
                    });
        }
        Category updated = categoryRepository.save(current.withDetails(name, featured, displayOrder, cigarette,
                cashbackExcluded, color, essencia));
        if (name != null && !name.equals(current.name())) {
            // Propaga para a coluna denormalizada dos produtos vinculados. Sem isso a vitrine
            // passaria a exibir o nome antigo e a ordenar pelo novo.
            productRepository.renameCategory(id, updated.name());
        }
        return updated;
    }

    @Override
    @Transactional
    public Category setCategoryActive(Long id, boolean active) {
        Category current = categoryRepository.findById(id)
                .orElseThrow(() -> new CategoryNotFoundException(id));
        // Deliberadamente NÃO mexe nos produtos: categoria é organização de vitrine, não permissão
        // de venda. Desativá-la a tira das listas públicas; os produtos seguem à venda.
        return categoryRepository.save(current.withActive(active));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<Category> listCategories(String search, int page, int size) {
        return search == null || search.isBlank()
                ? categoryRepository.findAll(page, size)
                : categoryRepository.findByNameContaining(search, page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Category> listActiveCategories() {
        return categoryRepository.findActiveOrdered();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Long> countProductsByCategoryIds(List<Long> categoryIds) {
        return productRepository.countProductsByCategoryIds(categoryIds);
    }

    @Override
    @Transactional
    public void deleteCategory(Long id) {
        categoryRepository.findById(id).orElseThrow(() -> new CategoryNotFoundException(id));
        long productCount = productRepository.countByCategoryId(id);
        if (productCount > 0) {
            throw new CategoryHasProductsException(id, productCount);
        }
        categoryRepository.deleteById(id);
    }

    @Override
    @Transactional
    public int mergeCategory(Long sourceId, Long targetId, String username) {
        if (sourceId.equals(targetId)) {
            throw new MergeIntoSelfException(MergeIntoSelfException.Kind.CATEGORY, sourceId);
        }
        Category source = categoryRepository.findById(sourceId)
                .orElseThrow(() -> new CategoryNotFoundException(sourceId));
        Category target = categoryRepository.findById(targetId)
                .orElseThrow(() -> new CategoryNotFoundException(targetId));
        // EST-F057 — mesmo efeito do rename sobre os produtos, mais os legados só com o texto. As FKs
        // de kit e de pedido de produto vão antes do delete, senão ele falha (kit_template_step é
        // NOT NULL sem ON DELETE).
        int moved = productRepository.moveCategory(source.id(), source.name(), target.id(), target.name());
        categoryRepository.reassignReferences(source.id(), target.id());
        categoryRepository.deleteById(source.id());
        auditEvents.publish(AuditEvent.of(AuditEvent.EventType.CATEGORY_MERGED, username,
                mergeDetails(source.id(), source.name(), target.id(), target.name(), moved)));
        return moved;
    }

    private static Map<String, Object> mergeDetails(Long fromId, String fromName, Long toId, String toName,
            int moved) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("fromId", String.valueOf(fromId));
        details.put("fromName", fromName);
        details.put("toId", String.valueOf(toId));
        details.put("toName", toName);
        details.put("produtosMovidos", moved);
        return details;
    }

    /**
     * Resolve o par (id, nome) de categoria de um produto, aceitando os <b>dois</b> caminhos.
     *
     * <p>É a peça que mantém o cadastro atual do admin funcionando sem nenhuma mudança: ele
     * continua mandando {@code category} como texto livre, e aqui esse texto vira — ou reencontra
     * — uma categoria de verdade. Quem já souber o id manda {@code categoryId} e o nome sai
     * resolvido a partir dele.</p>
     *
     * <p>Texto desconhecido <b>cria</b> a categoria, em vez de ser recusado. Recusar quebraria o
     * fluxo "Nova categoria..." do formulário e transformaria uma feature aditiva em mudança de
     * contrato; e o efeito colateral de um erro de digitação criar uma categoria a mais é
     * exatamente o que já acontecia quando categoria era texto puro — só que agora é visível e
     * editável na tela de categorias.</p>
     *
     * @return {@code null} quando não há categoria nenhuma a resolver (produto sem categoria
     *         segue sendo estado válido).
     */
    private Category resolveCategory(Long categoryId, String categoryName) {
        if (categoryId != null) {
            return categoryRepository.findById(categoryId)
                    .orElseThrow(() -> new CategoryNotFoundException(categoryId));
        }
        if (categoryName == null || categoryName.isBlank()) {
            return null;
        }
        return categoryRepository.findByName(categoryName)
                .orElseGet(() -> categoryRepository.save(Category.create(categoryName)));
    }

    // ── Marcas do catálogo ────────────────────────────────────────────────────

    @Override
    @Transactional
    public Brand createBrand(String name) {
        brandRepository.findByName(name).ifPresent(existing -> {
            throw new DuplicateBrandNameException(name);
        });
        return brandRepository.save(Brand.create(name));
    }

    @Override
    @Transactional
    public Brand updateBrand(Long id, String name) {
        Brand current = brandRepository.findById(id)
                .orElseThrow(() -> new BrandNotFoundException(id));
        if (name != null) {
            brandRepository.findByName(name)
                    .filter(other -> !other.id().equals(id))
                    .ifPresent(other -> {
                        throw new DuplicateBrandNameException(name);
                    });
        }
        Brand updated = brandRepository.save(current.withDetails(name));
        if (name != null && !name.equals(current.name())) {
            productRepository.renameBrand(id, updated.name());
        }
        return updated;
    }

    @Override
    @Transactional
    public Brand setBrandActive(Long id, boolean active) {
        Brand current = brandRepository.findById(id)
                .orElseThrow(() -> new BrandNotFoundException(id));
        return brandRepository.save(current.withActive(active));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<Brand> listBrands(String search, int page, int size) {
        return search == null || search.isBlank()
                ? brandRepository.findAll(page, size)
                : brandRepository.findByNameContaining(search, page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Brand> listActiveBrands() {
        return brandRepository.findActiveOrdered();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, Long> countProductsByBrandIds(List<Long> brandIds) {
        return productRepository.countProductsByBrandIds(brandIds);
    }

    @Override
    @Transactional
    public void deleteBrand(Long id) {
        brandRepository.findById(id).orElseThrow(() -> new BrandNotFoundException(id));
        long productCount = productRepository.countByBrandId(id);
        if (productCount > 0) {
            throw new BrandHasProductsException(id, productCount);
        }
        brandRepository.deleteById(id);
    }

    @Override
    @Transactional
    public int mergeBrand(Long sourceId, Long targetId, String username) {
        if (sourceId.equals(targetId)) {
            throw new MergeIntoSelfException(MergeIntoSelfException.Kind.BRAND, sourceId);
        }
        Brand source = brandRepository.findById(sourceId).orElseThrow(() -> new BrandNotFoundException(sourceId));
        Brand target = brandRepository.findById(targetId).orElseThrow(() -> new BrandNotFoundException(targetId));
        // EST-F057 — mesma régua de mergeCategory.
        int moved = productRepository.moveBrand(source.id(), source.name(), target.id(), target.name());
        brandRepository.reassignReferences(source.id(), target.id());
        brandRepository.deleteById(source.id());
        auditEvents.publish(AuditEvent.of(AuditEvent.EventType.BRAND_MERGED, username,
                mergeDetails(source.id(), source.name(), target.id(), target.name(), moved)));
        return moved;
    }

    /**
     * Resolve o par (id, nome) de marca de um produto — mesmo raciocínio de
     * {@link #resolveCategory}, com a mesma leniência de criar a marca quando o texto não bate com
     * nenhuma existente.
     *
     * @return {@code null} quando não há marca nenhuma a resolver (produto sem marca segue sendo
     *         estado válido).
     */
    private Brand resolveBrand(Long brandId, String brandName) {
        if (brandId != null) {
            return brandRepository.findById(brandId)
                    .orElseThrow(() -> new BrandNotFoundException(brandId));
        }
        if (brandName == null || brandName.isBlank()) {
            return null;
        }
        return brandRepository.findByName(brandName)
                .orElseGet(() -> brandRepository.save(Brand.create(brandName)));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> averageMarginPercentByCategoryIds(List<Long> categoryIds) {
        Map<Long, BigDecimal> result = new LinkedHashMap<>();
        for (Long id : categoryIds) {
            result.put(id, averageMarginPercent(productRepository.findAllByCategoryId(id)));
        }
        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, BigDecimal> averageMarginPercentByBrandIds(List<Long> brandIds) {
        Map<Long, BigDecimal> result = new LinkedHashMap<>();
        for (Long id : brandIds) {
            result.put(id, averageMarginPercent(productRepository.findAllByBrandId(id)));
        }
        return result;
    }

    /**
     * Média simples de {@code Pricing#marginPercent()} entre os produtos informados, ignorando os
     * que não têm margem calculável (sem custo, sem preço efetivo, ou preço efetivo zero — mesmas
     * condições de {@code marginPercent()}). Mesma fórmula do relatório de margem do financeiro
     * ({@code OrderReportRepositoryImpl.summarizeMargin}), aqui promediada por produto do catálogo
     * em vez de agregada sobre histórico de vendas.
     *
     * @return {@code null} se nenhum produto contribui com margem calculável.
     */
    private BigDecimal averageMarginPercent(List<Product> products) {
        List<BigDecimal> margins = products.stream()
                .map(p -> p.pricing().marginPercent())
                .filter(Objects::nonNull)
                .toList();
        if (margins.isEmpty()) {
            return null;
        }
        BigDecimal sum = margins.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(margins.size()), 2, RoundingMode.HALF_UP);
    }

    // ── Vocabulário de atributos ─────────────────────────────────────────────

    @Override
    @Transactional
    public AttributeType createAttributeType(String name) {
        attributeTypeRepository.findByName(name).ifPresent(existing -> {
            throw new DuplicateAttributeTypeNameException(name);
        });
        return attributeTypeRepository.save(AttributeType.create(name));
    }

    @Override
    @Transactional(readOnly = true)
    public List<AttributeType> listAttributeTypes() {
        return attributeTypeRepository.findAllOrderByName();
    }

    // ── Lista de Reposição ────────────────────────────────────────────────────

    @Override
    @Transactional
    public ReplenishmentListItem upsertReplenishmentItem(String sku, String warehouseCode, BigDecimal quantity,
            String note, String actorUsername) {
        Warehouse warehouse = requireWarehouse(warehouseCode);
        Product product = productRepository.findByAnySku(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
        // EST-F054 — produto excluído não se repõe.
        if (product.isArchived()) {
            throw new ProductArchivedException(sku);
        }
        BigDecimal currentStock = stockBalanceRepository.findBySkuAndWarehouseId(sku, warehouse.id())
                .map(StockBalance::quantity)
                .orElse(BigDecimal.ZERO);
        BigDecimal minStock = reorderPointRepository.findBySkuAndWarehouseId(sku, warehouse.id())
                .map(ReorderPoint::minQuantity)
                .orElse(null);
        BigDecimal suggestedQuantity = minStock == null ? null
                : minStock.subtract(currentStock).max(BigDecimal.ZERO);
        // Custo efetivo do SKU específico (EST-F020: variação pode ter custo próprio), não sempre
        // o do pai — mesma resolução que o PDV e a vitrine já usam.
        BigDecimal unitCost = product.effectivePricingFor(sku).costPrice();
        // Última ENTRADA deste SKU/depósito — mesma consulta usada pelo histórico de compras
        // (item 2), reaproveitada para não duplicar a lógica de "última compra".
        PageResult<StockMovement> lastPurchase = stockMovementRepository
                .findEntradasBySkuAndWarehouseId(sku, warehouse.id(), 0, 1);
        StockMovement previous = lastPurchase.content().isEmpty() ? null : lastPurchase.content().get(0);

        ReplenishmentListItem item = ReplenishmentListItem.create(sku, warehouse.id(), product.name(),
                product.category(), product.brand(), product.unit(), currentStock, minStock, suggestedQuantity,
                quantity, unitCost,
                previous == null ? null : previous.quantity(),
                previous == null ? null : previous.unitCost(),
                previous == null ? null : previous.createdAt(),
                note, actorUsername);
        return replenishmentListRepository.save(item);
    }

    @Override
    @Transactional
    public ReplenishmentListItem updateReplenishmentItem(String sku, String warehouseCode, BigDecimal quantity,
            String note) {
        Warehouse warehouse = requireWarehouse(warehouseCode);
        ReplenishmentListItem current = replenishmentListRepository.findBySkuAndWarehouseId(sku, warehouse.id())
                .orElseThrow(() -> new ReplenishmentItemNotFoundException(sku, warehouseCode));
        return replenishmentListRepository.save(current.withQuantityAndNote(quantity, note));
    }

    @Override
    @Transactional
    public void deleteReplenishmentItem(String sku, String warehouseCode) {
        Warehouse warehouse = requireWarehouse(warehouseCode);
        replenishmentListRepository.deleteBySkuAndWarehouseId(sku, warehouse.id());
    }

    @Override
    @Transactional
    public void clearReplenishmentList(String warehouseCode) {
        Warehouse warehouse = requireWarehouse(warehouseCode);
        replenishmentListRepository.deleteByWarehouseId(warehouse.id());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReplenishmentListItem> listReplenishmentItems(String warehouseCode) {
        Warehouse warehouse = requireWarehouse(warehouseCode);
        List<ReplenishmentListItem> items = replenishmentListRepository.findByWarehouseId(warehouse.id());
        // EST-F054 — item que já estava na lista quando o produto foi arquivado some dela (a linha
        // fica, e volta se o produto for restaurado). Lista curta: uma consulta em lote resolve.
        Set<String> archived = archivedSkusAmong(items.stream().map(ReplenishmentListItem::sku).toList());
        return archived.isEmpty() ? items : items.stream().filter(i -> !archived.contains(i.sku())).toList();
    }

    /** Dos SKUs informados (pai ou variação), os que pertencem a produto arquivado (EST-F054). */
    private Set<String> archivedSkusAmong(Collection<String> skus) {
        if (skus.isEmpty()) {
            return Set.of();
        }
        Set<String> archived = new HashSet<>();
        for (Product product : productRepository.findByAnySkuIn(skus)) {
            if (product.isArchived()) {
                archived.add(product.sku());
                product.variants().forEach(v -> archived.add(v.sku()));
            }
        }
        return archived;
    }

    @Override
    @Transactional(readOnly = true)
    public Pricing findPricingBySku(String sku) {
        // findByAnySku e não findBySku: o SKU lido no balcão pode ser o do pai ou o de uma
        // variação, e o chamador não precisa saber qual — a resolução acontece aqui.
        Product product = productRepository.findByAnySku(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
        // Kit nunca tem variação (KitHasVariantsException), então a precedência não se aplica.
        return product.isRecipeKit() ? derivedKitPricing(product) : product.effectivePricingFor(sku);
    }

    @Override
    @Transactional(readOnly = true)
    public CatalogSaleInfo resolveSaleInfo(String sku) {
        // Mesma resolução de findPricingBySku, numa consulta só — nome não precisa de derivação
        // (mora sempre no pai, kit ou não), só a precificação precisa.
        Product product = productRepository.findByAnySku(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
        // EST-F054 — produto excluído não entra em venda nova. Mesmo ponto único do EST-F036: todo
        // caminho de venda (PDV, comanda, loja, troca) passa por aqui antes de gravar.
        if (product.isArchived()) {
            throw new ProductArchivedException(sku);
        }
        // EST-F055 — item de uso do salão tem estoque, mas não é vendido: mesmo ponto único.
        if (product.isUsoSalao()) {
            throw new ProductNotForSaleException(sku);
        }
        // EST-F036 — a base de um produto com variações não se vende (PDV, mesa, checkout): todos os
        // caminhos de venda resolvem o item por aqui, e a recusa sai antes de qualquer gravação.
        if (!product.isSellable(sku)) {
            throw new ParentNotSellableException(sku);
        }
        Pricing pricing = product.isRecipeKit() ? derivedKitPricing(product) : product.effectivePricingFor(sku);
        // availableForTable/sessionProduct/openRoshPrice vêm do PAI, mesmo quando o SKU pedido é o
        // de uma variação: disponibilidade na mesa e preço de open rosh não têm versão por sabor.
        // PDV-F042 — o SKU pedido é a BASE de um produto com variações: o estoque real está nos
        // sabores/cores, e quem precisa saber disso (a essência da sessão) recusa a base.
        boolean parentWithVariants = product.sku().equals(sku) && !product.variants().isEmpty();
        return new CatalogSaleInfo(product.name(), pricing, product.availableForTable(),
                product.sessionProduct(), product.openRoshPrice(), product.sessionsPerUnit(),
                product.isKit(), parentWithVariants, product.sessionTierId(), product.category(),
                product.sessionFlagsFor(sku), isBenefitsExcluded(product));
    }

    /**
     * V197 — a categoria do produto está fora dos benefícios (sem cashback, sem resgate, sem desconto do
     * chefe)? Pelo vínculo {@code categoryId}; produto legado só com o texto da categoria cai no nome.
     */
    private boolean isBenefitsExcluded(Product product) {
        Optional<Category> category = product.categoryId() != null
                ? categoryRepository.findById(product.categoryId())
                : product.category() == null || product.category().isBlank()
                        ? Optional.empty()
                        : categoryRepository.findByName(product.category());
        return category.map(Category::cashbackExcluded).orElse(false);
    }



    /**
     * Custo do kit é a soma de {@code costPrice * quantity} dos componentes — nunca digitado
     * (EST-F015, §2.10). O {@code salePrice} continua sendo o do kit; {@code markupPercent} é
     * sempre nulo no derivado, porque não é input de ninguém para um kit.
     *
     * <p>Um componente sem custo próprio torna o custo do kit inteiro {@code null} — seguindo a
     * convenção já estabelecida em {@link Pricing} de que ausência é "desconhecido", nunca zero.
     * Isso propaga honestamente: {@code marginPercent()}/{@code marginAmount()}/
     * {@code isBelowCost()} do kit também viram {@code null}, sem precisar de matemática nova.</p>
     */
    private Pricing derivedKitPricing(Product kit) {
        List<KitComponent> recipe = kitComponentRepository.findByKitSku(kit.sku());
        BigDecimal totalCost = BigDecimal.ZERO;
        for (KitComponent component : recipe) {
            // Componente é garantidamente SIMPLES (validado em defineKitRecipe) — lê o Pricing
            // próprio dele direto, sem reentrar em findPricingBySku.
            Product componentProduct = productRepository.findByAnySku(component.componentSku())
                    .orElseThrow(() -> new ProductNotFoundException(component.componentSku()));
            // Pela mesma precedência de findPricingBySku: se o componente é uma variação com
            // custo próprio, é esse custo que entra na soma do kit — não o do pai dela.
            BigDecimal componentCost =
                    componentProduct.effectivePricingFor(component.componentSku()).costPrice();
            if (componentCost == null) {
                totalCost = null;
                break;
            }
            totalCost = totalCost.add(componentCost.multiply(component.quantity()));
        }
        return Pricing.of(totalCost, null, kit.pricing().salePrice());
    }

    @Override
    @Transactional
    public Product changeSku(String currentSku, String newSku) {
        String target = newSku == null ? null : newSku.trim();
        if (target == null || target.isEmpty()) {
            throw new IllegalArgumentException("newSku é obrigatório");
        }
        if (!productRepository.existsBySku(currentSku)) {
            throw new ProductNotFoundException(currentSku);
        }
        if (!target.equals(currentSku)) {
            // Pai e variações dividem o espaço de nomes (uk_product_sku e uk_product_variant_sku),
            // e existsBySku olha os dois — mesma checagem do createProduct.
            requireSkuFree(target);
            productRepository.renameSku(currentSku, target);
        }
        return productRepository.findByAnySku(target)
                .orElseThrow(() -> new ProductNotFoundException(target));
    }

    @Override
    @Transactional(readOnly = true)
    public Product findProductBySku(String sku) {
        // Mesma razão de findPricingBySku: a variação não tem categoria própria, herda a do pai.
        return productRepository.findByAnySku(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Product> findProductsByAnySku(Collection<String> skus) {
        return skus == null || skus.isEmpty() ? List.of() : productRepository.findByAnySkuIn(skus);
    }

    @Override
    @Transactional(readOnly = true)
    public EstoqueSummary getSummary() {
        ReorderAlertCounts alerts = reorderPointRepository.countAlerts();
        // EST-F055 — totalProdutos conta só o que se vende; item do salão vai para o próprio total.
        // O valor em estoque continua somando tudo: é patrimônio guardado, vendido ou não.
        return new EstoqueSummary(
                productRepository.countProducts(),
                productRepository.countVariants(),
                stockBalanceRepository.sumInventoryValueAtCost(),
                alerts.criticos(),
                alerts.atencao(),
                productRepository.findCategoryWithMostProducts().orElse(null),
                productRepository.countUsoSalao());
    }

    @Override
    @Transactional(readOnly = true)
    public Product findProductByBarcode(String barcode) {
        // EST-F054 — arquivado some do leitor (PDV, conferência de recebimento). O código de barras
        // continua reservado: existsByBarcode ainda o enxerga.
        return productRepository.findByBarcode(barcode)
                .filter(product -> !product.isArchived())
                .orElseThrow(() -> new BarcodeNotFoundException(barcode));
    }

    @Override
    @Transactional(readOnly = true)
    public ProductAvailability checkAvailability(String sku, String barcode) {
        // EST-F058 — arquivados entram de propósito: continuam reservando SKU e código de barras, e
        // o operador só descobria isso no 409 do salvar. findByAnySku já os enxerga; o by-barcode
        // público os filtra, por isso aqui vai direto ao repositório.
        ProductAvailability.Check skuCheck = sku == null ? null
                : productRepository.findByAnySku(sku)
                        .map(p -> ProductAvailability.Check.ocupado(usedBy(p, sku, null)))
                        .orElseGet(ProductAvailability.Check::livre);
        ProductAvailability.Check barcodeCheck = barcode == null ? null
                : productRepository.findByBarcode(barcode)
                        .map(p -> ProductAvailability.Check.ocupado(usedBy(p, null, barcode)))
                        .orElseGet(ProductAvailability.Check::livre);
        return new ProductAvailability(skuCheck, barcodeCheck);
    }

    /** O SKU que de fato ocupa o valor: o da variação quando é ela, senão o do pai. */
    private static ProductAvailability.UsedBy usedBy(Product product, String sku, String barcode) {
        String holder = product.sku();
        for (ProductVariant variant : product.variants()) {
            if ((sku != null && sku.equals(variant.sku())) || (barcode != null && barcode.equals(variant.barcode()))) {
                holder = variant.sku();
                break;
            }
        }
        return new ProductAvailability.UsedBy(holder, product.name(), product.isArchived());
    }

    @Override
    @Transactional
    public Product setProductActive(String sku, boolean active) {
        Product current = productRepository.findBySku(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
        return productRepository.save(current.withActive(active));
    }

    @Override
    @Transactional
    public Product setParentSellable(String sku, boolean parentSellable) {
        Product current = productRepository.findBySku(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
        return productRepository.save(current.withParentSellable(parentSellable));
    }

    @Override
    @Transactional
    public Product setProductLotTracked(String sku, boolean lotTracked) {
        Product current = productRepository.findBySku(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
        // Kit x lote-rastreado é mutuamente exclusivo — o compact constructor de Product já barra
        // isso, então não há checagem duplicada aqui.
        return productRepository.save(current.withLotTracked(lotTracked));
    }

    @Override
    @Transactional
    public Warehouse updateWarehouse(String code, String name, WarehouseType type) {
        Warehouse current = warehouseRepository.findByCode(code)
                .orElseThrow(() -> new WarehouseNotFoundException(code));
        Warehouse updated = current.withDetails(name, type);
        boolean becameSalao = updated.active() && updated.type() == WarehouseType.SALAO
                && current.type() != WarehouseType.SALAO;
        if (becameSalao) {
            requireNoOtherActiveSalao(code);
        }
        Warehouse saved = warehouseRepository.save(updated);
        if (becameSalao) {
            moveOpenPackagesToSalao(saved);
        }
        return saved;
    }

    @Override
    @Transactional
    public Warehouse setWarehouseActive(String code, boolean active) {
        Warehouse current = warehouseRepository.findByCode(code)
                .orElseThrow(() -> new WarehouseNotFoundException(code));
        boolean salaoReactivated = active && !current.active() && current.type() == WarehouseType.SALAO;
        if (salaoReactivated) {
            requireNoOtherActiveSalao(code);
        }
        Warehouse saved = warehouseRepository.save(current.withActive(active));
        if (salaoReactivated) {
            moveOpenPackagesToSalao(saved);
        }
        return saved;
    }

    @Override
    @Transactional
    public Warehouse createWarehouse(String code, String name, WarehouseType type) {
        warehouseRepository.findByCode(code).ifPresent(w -> {
            throw new DuplicateWarehouseCodeException(code);
        });
        if (type == WarehouseType.SALAO) {
            requireNoOtherActiveSalao(code);
        }
        Warehouse saved = warehouseRepository.save(Warehouse.create(code, name, type));
        if (type == WarehouseType.SALAO) {
            moveOpenPackagesToSalao(saved);
        }
        return saved;
    }

    /**
     * PDV-F052 — com a trava ligada, essência de sessão sem faixa não é gravada: sem faixa, a sessão
     * com ela não tem preço (PDV-F050). Vale para o estado final do POST/PATCH.
     */
    private void requireTierWhenSessionProduct(Product product) {
        if (sessionTierRequired && product.sessionProduct() && product.sessionTierId() == null) {
            throw new SessionTierRequiredException(product.sku());
        }
    }

    /** PDV-F048 — a faixa sugerida tem de existir; nulo passa (produto sem faixa). */
    private Long requireSessionTier(Long sessionTierId) {
        if (sessionTierId != null && sessionMenuRepository != null
                && sessionMenuRepository.findTierById(sessionTierId).isEmpty()) {
            throw new SessionTierNotFoundException(sessionTierId);
        }
        return sessionTierId;
    }

    /** EST-F038 — um Salão ativo por vez; a corrida é barrada pelo índice parcial da V157. */
    private void requireNoOtherActiveSalao(String code) {
        warehouseRepository.findActiveByType(WarehouseType.SALAO)
                .filter(existing -> !existing.code().equals(code))
                .ifPresent(existing -> {
                    throw new SalaoWarehouseAlreadyExistsException(existing.code());
                });
    }

    /**
     * EST-F038 — ligar o Salão leva para ele as latas em uso: a partir daqui é dele que a sessão
     * consome, e uma lata deixada no caixa nunca mais receberia uso. Sem movimento de estoque.
     */
    private void moveOpenPackagesToSalao(Warehouse salao) {
        int moved = openPackageRepository.moveAllOpenTo(salao.id(), Instant.now());
        log.info("Depósito do Salão {} ligado: {} lata(s) aberta(s) movida(s) para ele", salao.code(), moved);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<Warehouse> listWarehouses(int page, int size) {
        return warehouseRepository.findAll(page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public StockBalance getStockBalance(String sku, String warehouseCode) {
        Warehouse warehouse = requireWarehouse(warehouseCode);
        Optional<Product> product = productRepository.findByAnySku(sku);
        if (product.isPresent() && product.get().isRecipeKit()) {
            return derivedKitBalance(product.get(), warehouse.id());
        }
        return stockBalanceRepository.findBySkuAndWarehouseId(sku, warehouse.id())
                .orElseGet(() -> StockBalance.zero(sku, warehouse.id()));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<StockBalance> listStockBalances(String warehouseCode, int page, int size) {
        Warehouse warehouse = requireWarehouse(warehouseCode);
        return stockBalanceRepository.findByWarehouseId(warehouse.id(), page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public Set<String> listSkusWithFreeStock(String warehouseCode, Collection<String> skus) {
        Warehouse warehouse = requireWarehouse(warehouseCode);
        return skus == null || skus.isEmpty() ? Set.of()
                : stockBalanceRepository.findSkusWithFreeStock(warehouse.id(), skus);
    }

    @Override
    @Transactional(readOnly = true)
    public List<StockLot> listStockLots(String sku, String warehouseCode) {
        Warehouse warehouse = requireWarehouse(warehouseCode);
        return stockLotRepository.findBySkuAndWarehouseId(sku, warehouse.id());
    }

    /**
     * {@code min(floor(saldo_componente_disponível / quantidade_na_receita))} sobre os
     * componentes (EST-F015, §2.10). Usa o <b>disponível</b>, não o físico bruto — consistente
     * com a regra já estabelecida em EST-F021 de que toda saída nova valida contra o disponível:
     * um componente reservado para outro pedido não está de fato livre para montar este kit
     * agora. Recipe vazia (produto ainda não teve receita definida) devolve zero.
     */
    private StockBalance derivedKitBalance(Product kit, Long warehouseId) {
        return StockBalance.derived(kit.sku(), warehouseId, computeKitAvailability(kit, warehouseId).buildableQuantity());
    }

    /**
     * Mesmo cálculo de {@link #derivedKitBalance}, com o detalhamento por componente exposto —
     * base de {@code GET /estoque/kits/availability} (Bloco 1.1) e da detecção de transição
     * "kit ficou bloqueado" (Bloco 1.2). Extraído para não duplicar a regra em dois lugares.
     */
    private KitAvailability computeKitAvailability(Product kit, Long warehouseId) {
        // Kit pré-montado: o "montável" é o saldo disponível do próprio kit, sem receita.
        if (kit.isPreAssembledKit()) {
            BigDecimal available = stockBalanceRepository.findBySkuAndWarehouseId(kit.sku(), warehouseId)
                    .map(StockBalance::availableQuantity).orElse(BigDecimal.ZERO);
            return new KitAvailability(kit.sku(), kit.name(), available, false, List.of());
        }
        List<KitComponent> recipe = kitComponentRepository.findByKitSku(kit.sku());
        if (recipe.isEmpty()) {
            return new KitAvailability(kit.sku(), kit.name(), BigDecimal.ZERO, true, List.of());
        }
        List<KitComponentAvailability> components = new ArrayList<>();
        BigDecimal minKits = null;
        for (KitComponent component : recipe) {
            // EST-F054 — componente arquivado conta como inexistente: o saldo dele continua na
            // prateleira, mas não sai mais como parte de kit, então o kit fica bloqueado.
            StockBalance componentBalance = productRepository.isArchived(component.componentSku())
                    ? StockBalance.zero(component.componentSku(), warehouseId)
                    : stockBalanceRepository.findBySkuAndWarehouseId(component.componentSku(), warehouseId)
                            .orElseGet(() -> StockBalance.zero(component.componentSku(), warehouseId));
            BigDecimal possibleKits = componentBalance.availableQuantity()
                    .divide(component.quantity(), 0, RoundingMode.FLOOR);
            components.add(new KitComponentAvailability(component.componentSku(), component.quantity(),
                    componentBalance.availableQuantity(), possibleKits));
            if (minKits == null || possibleKits.compareTo(minKits) < 0) {
                minKits = possibleKits;
            }
        }
        return new KitAvailability(kit.sku(), kit.name(), minKits, minKits.signum() == 0, components);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<KitAvailability> getKitAvailability(String warehouseCode, Boolean blocked, int page, int size) {
        Warehouse warehouse = requireWarehouse(warehouseCode);
        List<KitAvailability> all = productRepository.findAllByType(ProductType.KIT).stream()
                .map(kit -> computeKitAvailability(kit, warehouse.id()))
                .toList();
        List<KitAvailability> filtered = blocked == null ? all
                : all.stream().filter(k -> k.blocked() == blocked).toList();
        int total = filtered.size();
        int totalPages = size == 0 ? 0 : (int) Math.ceil(total / (double) size);
        int from = Math.min(page * size, total);
        int to = Math.min(from + size, total);
        return new PageResult<>(filtered.subList(from, to), page, size, total, totalPages);
    }

    @Override
    @Transactional
    public StockBalance adjustStock(String sku, String warehouseCode, MovementType type, BigDecimal quantity,
            String reason, String username) {
        return adjustStock(sku, warehouseCode, type, quantity, reason, username, null, null);
    }

    /**
     * EST-F025 — conversão entre SKUs. Ver o javadoc de {@link EstoqueUseCase#convertStock}.
     *
     * <p><b>A SAIDA vem primeiro de propósito.</b> É o lado que pode faltar saldo; falhar antes de
     * criar a entrada mantém a regra de "valida tudo antes de escrever" que {@code registerSale} e
     * {@code ComandaService.addItem} já seguem, e deixa o erro apontando para o problema real (não há
     * lata) em vez de para um estado meio aplicado.</p>
     *
     * <p>As duas chamadas a {@link #adjustStock} são <b>autoinvocação do próprio bean</b>: não passam
     * pelo proxy Spring e por isso correm na MESMA transação aberta aqui, que é exatamente a
     * atomicidade que esta operação existe para dar. Mesmo idioma, e mesma razão, de
     * {@link #explodeKitMovement} — parece descuido e não é.</p>
     *
     * <p>Nada mais precisa ser validado aqui: existência de SKU e depósito, {@code @Version}, alerta
     * de reposição, explosão de kit e FEFO já moram dentro de {@code adjustStock}, e cada lado da
     * conversão passa por todos eles.</p>
     */
    /**
     * EST-F011 — curva ABC. O service faz o mínimo: resolve o depósito, pede as linhas agregadas e
     * entrega a {@link AbcAnalysis}. A classificação é aritmética pura de domínio, e mantê-la fora
     * daqui é o que a torna testável sem banco — mesma divisão de {@code DiscountProration}.
     */
    @Override
    @Transactional(readOnly = true)
    public List<AbcAnalysis.AbcEntry> findAbcAnalysis(String warehouseCode, Instant from, Instant to) {
        Long warehouseId = warehouseCode == null ? null : requireWarehouse(warehouseCode).id();
        return AbcAnalysis.classify(stockMovementRepository.findConsumptionByPeriod(warehouseId, from, to));
    }

    @Override
    @Transactional
    public StockConversionResult convertStock(String fromSku, String toSku, BigDecimal fromQuantity,
            BigDecimal toQuantity, String warehouseCode, String reason, String username) {
        if (fromSku != null && fromSku.equals(toSku)) {
            throw new SameSkuConversionException(fromSku);
        }
        StockBalance from = adjustStock(fromSku, warehouseCode, MovementType.SAIDA, fromQuantity,
                "Conversão para " + toSku + " — " + reason, username);
        StockBalance to = adjustStock(toSku, warehouseCode, MovementType.ENTRADA, toQuantity,
                "Conversão de " + fromSku + " — " + reason, username);
        return new StockConversionResult(from, to);
    }

    /**
     * EST-F039 — ver o javadoc de {@link EstoqueUseCase#transferStock}. Mesmo idioma de
     * {@link #convertStock}: a SAIDA primeiro, porque é o lado que pode faltar, e as duas pontas por
     * autoinvocação, na transação aberta aqui.
     */
    @Override
    @Transactional
    public StockTransferResult transferStock(String sku, String fromWarehouseCode, String toWarehouseCode,
            int quantity, String reason, String username) {
        if (fromWarehouseCode != null && fromWarehouseCode.equals(toWarehouseCode)) {
            throw new SameWarehouseTransferException(fromWarehouseCode);
        }
        if (quantity < 1) {
            throw new IllegalArgumentException("quantidade da transferência deve ser maior que zero");
        }
        Product product = productRepository.findByAnySku(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
        if (product.isRecipeKit()) {
            throw new KitDirectAdjustmentException(sku);
        }
        if (!product.isSellable(sku)) {
            throw new ParentNotSellableException(sku);
        }
        if (product.lotTracked()) {
            throw new LotTrackedTransferUnsupportedException(sku);
        }
        Warehouse from = requireWarehouse(fromWarehouseCode);
        Warehouse to = requireWarehouse(toWarehouseCode);
        // Conferido antes da SAIDA: a ENTRADA também barraria, mas depois de uma escrita desfeita
        // e com a mensagem apontando para o lado errado.
        if (!to.active()) {
            throw new InactiveWarehouseException(to.code());
        }

        BigDecimal qty = BigDecimal.valueOf(quantity);
        BigDecimal unitCost = stockBalanceRepository.findBySkuAndWarehouseId(sku, from.id())
                .map(StockBalance::averageCost)
                .filter(cost -> cost.signum() > 0)
                .orElseGet(() -> product.effectivePricingFor(sku).costPrice());
        StockBalance fromBalance = applyMovement(sku, from.code(), MovementType.SAIDA, qty,
                reason + " → " + to.code(), username, null, null, null, null, false, to.id());
        StockBalance toBalance = applyMovement(sku, to.code(), MovementType.ENTRADA, qty,
                reason + " ← " + from.code(), username, null, null, unitCost, null, true, from.id());
        return new StockTransferResult(sku, fromBalance, toBalance, unitCost,
                unitCost == null ? null : unitCost.multiply(qty).setScale(Money.MONEY_SCALE, Money.ROUNDING));
    }

    @Override
    @Transactional(readOnly = true)
    public List<TransferSummaryLine> transferSummary(String toWarehouseCode, Instant from, Instant to) {
        Warehouse warehouse = requireWarehouse(toWarehouseCode);
        return stockMovementRepository.transferredInto(warehouse.id(),
                        from == null ? Instant.EPOCH : from, to == null ? YIELD_UPPER_BOUND : to)
                .stream()
                .map(row -> new TransferSummaryLine(row.sku(),
                        productRepository.findByAnySku(row.sku()).map(Product::name).orElse(row.sku()),
                        row.quantity(), row.totalCost().setScale(Money.MONEY_SCALE, Money.ROUNDING)))
                .toList();
    }

    // ── Lata aberta (EST-F027) ───────────────────────────────────────────────
    //
    // A conversão acima (EST-F025) e a lata resolvem o mesmo problema físico por caminhos
    // diferentes, e a fronteira precisa ficar escrita para o operador não terminar com duas
    // verdades sobre a mesma lata: `POST /estoque/conversions` continua sendo a ferramenta
    // GENÉRICA de reembalagem entre dois SKUs distintos (comprei em fardo, vendo em unidade), e a
    // lata é o caminho da ESSÊNCIA, onde origem e sessão são o MESMO SKU — o produto de sessão,
    // com openRoshPrice e sessionsPerUnit próprios. Essência não passa mais pela conversão.

    @Override
    @Transactional
    public OpenPackage consumeSession(String sku, String warehouseCode, BigDecimal quantity, String username) {
        Product product = productRepository.findByAnySku(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
        if (!product.sessionProduct() || product.sessionsPerUnit() == null || product.sessionsPerUnit() <= 0) {
            throw new NotAPackagedSessionProductException(sku);
        }
        Warehouse warehouse = sessionWarehouse(warehouseCode);
        int sessions = sessionsFor(quantity);

        OpenPackage current = openPackageRepository.findOpenForUpdate(sku, warehouse.id()).orElse(null);
        // EST-F037 — a lata NÃO fecha mais aqui ao atingir sessionsPerUnit: é estimativa, e a lata
        // segue recebendo sessões até o atendente marcar "Acabou" ou repor.
        if (current == null) {
            current = warehouse.type() == WarehouseType.SALAO
                    ? openSalaoPackage(sku, warehouse, product.sessionsPerUnit(), username)
                    : openPackage(sku, warehouse, product.sessionsPerUnit(), username);
        }
        // A lata nunca troca sozinha (2026-11-13): ao chegar no limite, o PDV pergunta "Essa lata
        // acabou?" e, se for o caso, chama /replace antes de lançar. Aqui só se conta a sessão.
        return openPackageRepository.save(current.withUses(sessions));
    }

    @Override
    @Transactional
    public void releaseSession(String sku, String warehouseCode, BigDecimal quantity) {
        Warehouse warehouse = sessionWarehouse(warehouseCode);
        openPackageRepository.findOpenForUpdate(sku, warehouse.id())
                .ifPresent(open -> openPackageRepository.save(open.withoutUses(sessionsFor(quantity))));
    }

    @Override
    @Transactional(readOnly = true)
    public boolean hasOpenPackage(String sku, String warehouseCode) {
        Warehouse warehouse = sessionWarehouse(warehouseCode);
        return openPackageRepository.findOpen(sku, warehouse.id()).isPresent();
    }

    @Override
    @Transactional(readOnly = true)
    public List<SessionEssence> listSessionEssences() {
        // EST-F054 — só publicado e ativo, vendido por sessão: o mesmo filtro do cardápio do Salão.
        ProductFilter filtro = new ProductFilter(null, null, null, true, null, null, ProductStatus.ATIVO, true);
        List<SessionEssence> lista = new ArrayList<>();
        for (int page = 0; ; page++) {
            PageResult<Product> pagina = listProducts(page, SESSION_ESSENCE_PAGE, filtro, ProductSortField.ID,
                    SortDirection.ASC);
            for (Product p : pagina.content()) {
                SalaoAutoatendimentoService.skusVendaveis(p).forEach((sku, sabor) ->
                        lista.add(sessionEssence(p, sku, sabor)));
            }
            if (page + 1 >= pagina.totalPages() || pagina.content().isEmpty()) {
                break;
            }
        }
        lista.sort(java.util.Comparator.comparing((SessionEssence e) -> Objects.toString(e.marca(), ""),
                        String.CASE_INSENSITIVE_ORDER)
                .thenComparing(SessionEssence::nome, String.CASE_INSENSITIVE_ORDER));
        return lista;
    }

    @Override
    @Transactional
    public SessionEssence setSessionFlags(String sku, Boolean compraEssencia, Boolean itensPessoais,
            Boolean promoEssencia) {
        Product product = productRepository.findByAnySku(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
        if (!product.sessionProduct()) {
            throw new NotAPackagedSessionProductException(sku);
        }
        SessionModalityFlags atuais = product.sessionFlagsFor(sku);
        boolean compra = compraEssencia != null ? compraEssencia : atuais.compraEssencia();
        boolean pessoais = itensPessoais != null ? itensPessoais : atuais.itensPessoais();
        boolean promo = promoEssencia != null ? promoEssencia : atuais.promoEssencia();
        Product atualizado;
        if (product.sku().equals(sku)) {
            atualizado = product.withSessionFlags(new SessionModalityFlags(compra, pessoais, promo));
        } else {
            atualizado = product.withVariants(product.variants().stream()
                    .map(v -> v.sku().equals(sku) ? v.withSessionFlags(compra, pessoais, promo) : v)
                    .toList());
        }
        Product salvo = productRepository.save(atualizado);
        String sabor = SalaoAutoatendimentoService.skusVendaveis(salvo).getOrDefault(sku, salvo.name());
        return sessionEssence(salvo, sku, sabor);
    }

    private static SessionEssence sessionEssence(Product p, String sku, String sabor) {
        String nome = sku.equals(p.sku()) || sabor.equals(p.name()) ? p.name() : p.name() + " " + sabor;
        SessionModalityFlags flags = p.sessionFlagsFor(sku);
        return new SessionEssence(sku, nome, p.brand(), p.sessionTierId(), flags.compraEssencia(),
                flags.itensPessoais(), flags.promoEssencia());
    }

    /** Página da leitura do catálogo de sessão (PDV-F061): dezenas de produtos, não o catálogo inteiro. */
    private static final int SESSION_ESSENCE_PAGE = 100;

    @Override
    @Transactional
    public OpenPackage replaceOpenPackage(String sku, String warehouseCode, String username) {
        Product product = productRepository.findByAnySku(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
        if (!product.sessionProduct() || product.sessionsPerUnit() == null || product.sessionsPerUnit() <= 0) {
            throw new NotAPackagedSessionProductException(sku);
        }
        Warehouse warehouse = warehouseRepository.findByCode(warehouseCode)
                .orElseThrow(() -> new WarehouseNotFoundException(warehouseCode));

        Optional<OpenPackage> current = openPackageRepository.findOpenForUpdate(sku, warehouse.id());
        // A nova é aberta ANTES de fechar a velha, e a ordem importa: abrir baixa estoque e pode
        // faltar saldo. Falhar depois de fechar deixaria o atendente sem lata nenhuma no sistema,
        // com uma na mão. Mesma razão pela qual convertStock faz a SAIDA primeiro.
        // No Salão, o mesmo caminho da sessão: SALAO_SEM_ESTOQUE claro e sem quebra de embalagem.
        OpenPackage replacement = warehouse.type() == WarehouseType.SALAO
                ? openSalaoPackage(sku, warehouse, product.sessionsPerUnit(), username)
                : openPackage(sku, warehouse, product.sessionsPerUnit(), username);
        // Fechada e gravada já: o INSERT da nova sai na hora (IDENTITY) e colidiria no índice
        // parcial da V124 com a velha ainda aberta, à espera do flush.
        current.ifPresent(open ->
                openPackageRepository.saveAndFlush(open.closed(OpenPackageCloseReason.REPLACED, Instant.now())));
        return openPackageRepository.save(replacement);
    }

    /** Teto da página do histórico de latas: a tela pede 50; acima disso é varredura, não leitura. */
    private static final int OPEN_PACKAGE_HISTORY_MAX_SIZE = 200;

    @Override
    @Transactional(readOnly = true)
    public PageResult<OpenPackage> closedPackageHistory(String sku, String warehouseCode, java.time.LocalDate from,
            java.time.LocalDate to, int page, int size) {
        Warehouse warehouse = warehouseRepository.findByCode(warehouseCode)
                .orElseThrow(() -> new WarehouseNotFoundException(warehouseCode));
        // Dias inclusivos no fuso da loja; sem limite = EPOCH/teto, nunca parâmetro nulo (EST-C024).
        Instant lower = from == null ? Instant.EPOCH : from.atStartOfDay(ZONA_LOJA).toInstant();
        Instant upper = to == null ? YIELD_UPPER_BOUND
                : to.plusDays(1).atStartOfDay(ZONA_LOJA).toInstant().minusNanos(1);
        // EST-F038 — o Salão herda o histórico das latas fechadas no caixa, como no rendimento.
        Long warehouseId = warehouse.type() == WarehouseType.SALAO ? null : warehouse.id();
        return openPackageRepository.findClosed(sku, warehouseId, lower, upper, Math.max(0, page),
                Math.min(Math.max(1, size), OPEN_PACKAGE_HISTORY_MAX_SIZE));
    }

    @Override
    @Transactional
    public Product setAutoReplace(String sku, boolean enabled, Integer limit) {
        Product product = productRepository.findByAnySku(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
        if (!product.sessionProduct()) {
            throw new NotAPackagedSessionProductException(sku);
        }
        if (!Product.isValidAutoReplaceLimit(limit)) {
            throw new AutoReplaceInvalidLimitException("O limite da lata deve estar entre "
                    + Product.AUTO_REPLACE_LIMIT_MIN + " e " + Product.AUTO_REPLACE_LIMIT_MAX + ": " + limit);
        }
        // A troca automática saiu (2026-11-13): `enabled` é ignorado e grava sempre false, para um
        // front antigo não religar. Só o limite vale — é nele que o PDV pergunta se a lata acabou.
        return productRepository.save(product.withAutoReplace(false, limit));
    }

    /** EST-F037 — "Acabou". Ver {@link EstoqueUseCase#finishOpenPackage}. */
    @Override
    @Transactional
    public OpenPackage finishOpenPackage(String sku, String warehouseCode, String username) {
        Warehouse warehouse = warehouseRepository.findByCode(warehouseCode)
                .orElseThrow(() -> new WarehouseNotFoundException(warehouseCode));
        // Pela trava, como toda escrita na lata (EST-C025): fechar no meio de um lançamento do mesmo
        // sabor faria a sessão cair numa lata já fechada.
        OpenPackage current = openPackageRepository.findOpenForUpdate(sku, warehouse.id())
                .orElseThrow(() -> new OpenPackageNotFoundException(sku, warehouseCode));
        return openPackageRepository.save(current.closed(OpenPackageCloseReason.FINISHED, Instant.now()));
    }

    /** Correção dos usos da lata aberta pelo gerente. Ver {@link EstoqueUseCase#adjustOpenPackageUses}. */
    @Override
    @Transactional
    public OpenPackage adjustOpenPackageUses(String sku, String warehouseCode, int uses, String reason,
            String username) {
        Warehouse warehouse = warehouseRepository.findByCode(warehouseCode)
                .orElseThrow(() -> new WarehouseNotFoundException(warehouseCode));
        // Pela trava, como toda escrita na lata (EST-C025): uma sessão lançada no meio somaria em
        // cima do valor velho e a correção a apagaria.
        OpenPackage current = openPackageRepository.findOpenForUpdate(sku, warehouse.id())
                .orElseThrow(() -> new OpenPackageNotFoundException(sku, warehouseCode));
        OpenPackage adjusted = openPackageRepository.save(current.withUsesAdjustedTo(uses));
        // Só a contagem muda, sem stock_movement: este evento é a única trilha de quem corrigiu.
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("sku", sku);
        details.put("warehouseCode", warehouseCode);
        details.put("usesBefore", current.uses());
        details.put("usesAfter", adjusted.uses());
        details.put("reason", reason == null || reason.isBlank() ? "" : reason.strip());
        auditEvents.publish(AuditEvent.of(AuditEvent.EventType.OPEN_PACKAGE_USES_ADJUSTED, username, details));
        return adjusted;
    }

    /**
     * EST-F038 — de onde a sessão consome: o Salão ativo, se houver; senão o depósito do caixa. Uma
     * leitura por sessão lançada, e por isso sem cache: desligar o Salão tem de valer na hora.
     */
    private Warehouse sessionWarehouse(String fallbackCode) {
        return warehouseRepository.findActiveByType(WarehouseType.SALAO)
                .orElseGet(() -> requireWarehouse(fallbackCode));
    }

    /**
     * EST-F038 — abre a lata do Salão. Conferido contra o disponível antes da SAIDA, para a falta
     * ser o {@code SALAO_SEM_ESTOQUE} que o PDV explica ao atendente (e não o genérico), e sem
     * quebra de embalagem: o Salão só tem o que a loja transferiu.
     */
    private OpenPackage openSalaoPackage(String sku, Warehouse salao, int sessionsPerUnit, String username) {
        requireSalaoUnit(sku, salao);
        applyMovement(sku, salao.code(), MovementType.SAIDA, BigDecimal.ONE,
                "Abertura de lata (" + sessionsPerUnit + " sessões)", username, null, null, null, null, false, null);
        return OpenPackage.open(sku, salao.id(), sessionsPerUnit, username, Instant.now());
    }

    /** Uma unidade fechada livre do sabor no Salão, ou {@code SALAO_SEM_ESTOQUE} (EST-F038). */
    private void requireSalaoUnit(String sku, Warehouse salao) {
        BigDecimal closed = stockBalanceRepository.findBySkuAndWarehouseId(sku, salao.id())
                .map(StockBalance::availableQuantity).orElse(BigDecimal.ZERO);
        if (closed.compareTo(BigDecimal.ONE) < 0) {
            throw new SalaoSemEstoqueException(sku);
        }
    }

    /** Teto do período aberto no rendimento — o Postgres aceita, e evita parâmetro nulo (EST-C024). */
    private static final Instant YIELD_UPPER_BOUND = Instant.parse("9999-12-31T23:59:59Z");

    /** Fuso da loja: o dia de abertura informado na lata (EST-F040) começa à meia-noite daqui. */
    private static final java.time.ZoneId ZONA_LOJA = java.time.ZoneId.of("America/Sao_Paulo");

    @Override
    @Transactional(readOnly = true)
    public List<EstoqueUseCase.OpenPackageYield> openPackageYield(String warehouseCode, Instant from, Instant to) {
        Warehouse warehouse = warehouseRepository.findByCode(warehouseCode)
                .orElseThrow(() -> new WarehouseNotFoundException(warehouseCode));
        Instant lower = from == null ? Instant.EPOCH : from;
        Instant upper = to == null ? YIELD_UPPER_BOUND : to;
        // EST-F038 — o Salão herda o histórico: ver o javadoc do port.
        List<OpenPackageRepository.ClosedYield> rows = warehouse.type() == WarehouseType.SALAO
                ? openPackageRepository.closedYieldAllWarehouses(lower, upper)
                : openPackageRepository.closedYield(warehouse.id(), lower, upper);
        // Uma leitura de produto por sabor — dezenas, não o catálogo; mesmo N+1 assumido das latas.
        return rows.stream().map(row -> {
            Optional<Product> product = productRepository.findByAnySku(row.sku());
            return new EstoqueUseCase.OpenPackageYield(row.sku(),
                    product.map(Product::name).orElse(row.sku()),
                    row.closedCount(),
                    BigDecimal.valueOf(row.totalSessions())
                            .divide(BigDecimal.valueOf(row.closedCount()), 1, java.math.RoundingMode.HALF_UP),
                    row.totalSessions(),
                    product.map(Product::sessionsPerUnit).orElse(null));
        }).toList();
    }

    @Override
    @Transactional
    public OpenPackage registerOpenPackage(String sku, String warehouseCode, int usesRemaining,
            LocalDate openedAt, boolean withdraw, String username) {
        Product product = productRepository.findByAnySku(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
        if (!product.sessionProduct() || product.sessionsPerUnit() == null || product.sessionsPerUnit() <= 0) {
            throw new NotAPackagedSessionProductException(sku);
        }
        Warehouse warehouse = warehouseRepository.findByCode(warehouseCode)
                .orElseThrow(() -> new WarehouseNotFoundException(warehouseCode));
        // A checagem dá a mensagem certa no caso comum; a corrida entre dois cadastros simultâneos
        // é barrada pelo índice parcial da V124 e traduzida no GlobalExceptionHandler.
        if (openPackageRepository.findOpenForUpdate(sku, warehouse.id()).isPresent()) {
            throw new OpenPackageAlreadyOpenException(sku, warehouseCode);
        }
        // Por padrão sem adjustStock, de propósito: ver o javadoc do port. Com withdraw (EST-F040), a
        // SAIDA vem antes do save, para a falta de saldo não deixar lata cadastrada.
        if (withdraw) {
            adjustStock(sku, warehouse.code(), MovementType.SAIDA, BigDecimal.ONE,
                    "Abertura de lata (cadastro de lata já em uso)", username);
        }
        Instant opened = openedAt == null ? Instant.now() : openedAt.atStartOfDay(ZONA_LOJA).toInstant();
        return openPackageRepository.save(OpenPackage.registered(sku, warehouse.id(), product.sessionsPerUnit(),
                usesRemaining, username, opened));
    }

    @Override
    @Transactional(readOnly = true)
    public List<OpenPackage> listOpenPackages(String warehouseCode) {
        Warehouse warehouse = warehouseRepository.findByCode(warehouseCode)
                .orElseThrow(() -> new WarehouseNotFoundException(warehouseCode));
        return openPackageRepository.findAllOpen(warehouse.id());
    }

    @Override
    @Transactional(readOnly = true)
    public OpenPackage findOpenPackage(String sku, String warehouseCode) {
        Warehouse warehouse = warehouseRepository.findByCode(warehouseCode)
                .orElseThrow(() -> new WarehouseNotFoundException(warehouseCode));
        return openPackageRepository.findOpen(sku, warehouse.id())
                .orElseThrow(() -> new OpenPackageNotFoundException(sku, warehouseCode));
    }

    /**
     * Tira uma unidade da prateleira e devolve a lata nova, ainda zerada. A {@code SAIDA} é
     * autoinvocação do próprio bean — mesma transação, mesmo idioma de {@code convertStock} e
     * {@code explodeKitMovement} —, então validação de SKU, {@code @Version}, alerta de reposição e
     * FEFO acontecem normalmente.
     */
    private OpenPackage openPackage(String sku, Warehouse warehouse, int sessionsPerUnit, String username) {
        adjustStock(sku, warehouse.code(), MovementType.SAIDA, BigDecimal.ONE,
                "Abertura de lata (" + sessionsPerUnit + " sessões)", username);
        return OpenPackage.open(sku, warehouse.id(), sessionsPerUnit, username, Instant.now());
    }

    /**
     * Quantidade de sessões que uma linha consome. Arredonda para <b>cima</b>: não existe meia lata
     * aberta, e meia sessão gasta um uso inteiro. Piso em 1 para quantidade positiva menor que um.
     */
    private static int sessionsFor(BigDecimal quantity) {
        if (quantity == null || quantity.signum() <= 0) {
            throw new IllegalArgumentException("quantidade de sessões deve ser maior que zero");
        }
        return Math.max(1, quantity.setScale(0, RoundingMode.CEILING).intValueExact());
    }

    @Override
    @Transactional
    public StockBalance adjustStock(String sku, String warehouseCode, MovementType type, BigDecimal quantity,
            String reason, String username, String lotCode, LocalDate expiryDate) {
        return adjustStock(sku, warehouseCode, type, quantity, reason, username, lotCode, expiryDate, null);
    }

    @Override
    @Transactional
    public StockBalance adjustStock(String sku, String warehouseCode, MovementType type, BigDecimal quantity,
            String reason, String username, String lotCode, LocalDate expiryDate, BigDecimal unitCost,
            Long goodsReceiptId) {
        return applyMovement(sku, warehouseCode, type, quantity, reason, username, lotCode, expiryDate, unitCost,
                goodsReceiptId, true);
    }

    @Override
    @Transactional
    public EstoqueUseCase.EntradaComCaixas adjustStockWithBoxes(String sku, String warehouseCode,
            BigDecimal quantity, com.cernecommerce.core.domain.model.estoque.caixa.BoxComposition composition,
            String reason, String username, BigDecimal unitCost, Long goodsReceiptId) {
        composition.exigirTotal(quantity);
        if (stockBoxRepository == null || !stockBoxRepository.isBoxControlled(sku)) {
            throw new com.cernecommerce.core.domain.exception.estoque.BoxControlDisabledException(sku);
        }
        Aplicacao aplicada = aplicar(sku, warehouseCode, MovementType.ENTRADA, quantity, reason, username, null,
                null, unitCost, goodsReceiptId, true, null);
        Long warehouseId = aplicada.saldo().warehouseId();
        Instant agora = Instant.now();
        List<com.cernecommerce.core.domain.model.estoque.caixa.StockBox> criadas = new ArrayList<>();
        for (Integer units : composition.boxes()) {
            criadas.add(stockBoxRepository.save(com.cernecommerce.core.domain.model.estoque.caixa.StockBox.fechada(
                    sku, warehouseId, units, aplicada.movimentoId(), goodsReceiptId, agora)));
        }
        return new EstoqueUseCase.EntradaComCaixas(aplicada.saldo(), List.copyOf(criadas));
    }

    /** V223/V224 — liga as caixas (ver {@code CoreBeanConfig}). */
    public void setStockBoxRepository(com.cernecommerce.core.ports.out.estoque.StockBoxRepository repository) {
        this.stockBoxRepository = repository;
    }

    /** O saldo gravado e a movimentação que o gravou (a caixa nova aponta para ela). */
    private record Aplicacao(StockBalance saldo, Long movimentoId) {
    }

    /**
     * O corpo de {@link #adjustStock}. {@code breakPackaging} falso só na abertura à mão (PDV-F045):
     * abrir 1 maço não pode abrir uma carteira para cobrir a falta do próprio maço.
     */
    private StockBalance applyMovement(String sku, String warehouseCode, MovementType type, BigDecimal quantity,
            String reason, String username, String lotCode, LocalDate expiryDate, BigDecimal unitCost,
            Long goodsReceiptId, boolean breakPackaging) {
        return applyMovement(sku, warehouseCode, type, quantity, reason, username, lotCode, expiryDate, unitCost,
                goodsReceiptId, breakPackaging, null);
    }

    /** {@code counterpartWarehouseId}: o depósito do outro lado, só na transferência (EST-F039). */
    private StockBalance applyMovement(String sku, String warehouseCode, MovementType type, BigDecimal quantity,
            String reason, String username, String lotCode, LocalDate expiryDate, BigDecimal unitCost,
            Long goodsReceiptId, boolean breakPackaging, Long counterpartWarehouseId) {
        return aplicar(sku, warehouseCode, type, quantity, reason, username, lotCode, expiryDate, unitCost,
                goodsReceiptId, breakPackaging, counterpartWarehouseId).saldo();
    }

    private Aplicacao aplicar(String sku, String warehouseCode, MovementType type, BigDecimal quantity,
            String reason, String username, String lotCode, LocalDate expiryDate, BigDecimal unitCost,
            Long goodsReceiptId, boolean breakPackaging, Long counterpartWarehouseId) {
        requireKnownSku(sku);
        Warehouse warehouse = warehouseRepository.findByCode(warehouseCode)
                .orElseThrow(() -> new WarehouseNotFoundException(warehouseCode));
        Optional<Product> product = productRepository.findByAnySku(sku);
        if (product.isPresent() && product.get().isRecipeKit()) {
            // Kit de receita não tem lote próprio (EST-F015: sem saldo físico próprio, e Product já barra
            // lotTracked num kit) — recusar explicitamente em vez de explodeKitMovement descartar
            // lotCode/expiryDate em silêncio na recursão para os componentes.
            if ((lotCode != null && !lotCode.isBlank()) || expiryDate != null) {
                throw new UnexpectedLotInfoException(sku, "kit não tem lote próprio");
            }
            if (unitCost != null) {
                throw new UnexpectedUnitCostException(sku, "kit não tem saldo próprio, não acumula custo médio");
            }
            return new Aplicacao(explodeKitMovement(product.get(), warehouse, type, quantity, reason, username),
                    null);
        }
        requireActiveForInbound(sku, warehouse, type);
        // V223 — o ajuste absoluto não sabe quais caixas mexer: a correção vem pela contagem ou por
        // entrada/saída (PROMPT_BACKEND_CAIXAS_CONTAGEM §1.4).
        boolean porCaixas = stockBoxRepository != null && stockBoxRepository.isBoxControlled(sku);
        if (porCaixas && type == MovementType.AJUSTE) {
            throw new com.cernecommerce.core.domain.exception.estoque.BoxControlledAbsoluteAdjustException(sku);
        }
        // EST-F036 — entrada na base de um produto com variações também é recusada: a compra entra
        // nas variações. SAIDA e AJUSTE passam, para escoar e corrigir no balanço o que ficou na base.
        if (type == MovementType.ENTRADA && product.isPresent() && !product.get().isSellable(sku)) {
            throw new ParentNotSellableException(sku);
        }
        boolean lotTracked = product.map(Product::lotTracked).orElse(false);
        validateLotInfo(sku, type, lotTracked, lotCode, expiryDate);
        validateUnitCost(sku, type, unitCost);

        // Fotografado ANTES da mutação — é o que permite detectar depois a transição "kit ficou
        // sem estoque de componente" (Bloco 1.2), comparando contra o buildable recalculado após
        // salvar. Kit vendido via explodeKitMovement recursa por componente até este mesmo método,
        // então a checagem cobre a cascata sem precisar de tratamento especial.
        Map<String, BigDecimal> kitBuildableBefore = kitBuildableSnapshot(sku, warehouse.id());

        StockBalance current = stockBalanceRepository.findBySkuAndWarehouseId(sku, warehouse.id())
                .orElseGet(() -> StockBalance.zero(sku, warehouse.id()));
        // EST-F032 — se o filho não cobre a saída, abre embalagens pai até cobrir, e a saída segue
        // sobre o saldo já reposto. Só relê quando houve quebra: o caminho comum não paga nada a mais.
        boolean brokePackaging;
        // A abertura automática de embalagem é movimentação própria (PACKAGING), não da venda que a
        // provocou: escopo de dentro, que também impede a venda de recarimbar essas linhas depois.
        try (var ignored = StockMovementOriginContext.open(
                new StockMovementOrigin(StockMovementOriginType.PACKAGING, null))) {
            brokePackaging = breakPackaging && type == MovementType.SAIDA
                    && breakPackagingIfShort(sku, warehouse, current, quantity, username);
        }
        if (brokePackaging) {
            current = stockBalanceRepository.findBySkuAndWarehouseId(sku, warehouse.id())
                    .orElseGet(() -> StockBalance.zero(sku, warehouse.id()));
        }
        StockBalance updated = current.apply(type, quantity, unitCost);

        String movementLotCode = null;
        if (lotTracked && type == MovementType.ENTRADA) {
            receiveIntoLot(sku, warehouse.id(), lotCode, expiryDate, quantity);
            movementLotCode = lotCode;
        }

        StockMovement movement = stockMovementRepository.save(StockMovement.create(sku, warehouse.id(), type, quantity,
                        reason, username, movementLotCode, unitCost, goodsReceiptId, counterpartWarehouseId)
                .withTrace(resolveOrigin(goodsReceiptId, counterpartWarehouseId), current.quantity(),
                        updated.quantity()));
        StockMovementOriginContext.recordMovement(movement == null ? null : movement.id());
        StockBalance saved = stockBalanceRepository.save(updated);

        if (lotTracked && type == MovementType.SAIDA) {
            consumeLotsFefo(sku, warehouse.id(), quantity);
        }
        if (porCaixas && type == MovementType.SAIDA) {
            consumirCaixas(sku, warehouse, current.quantity(), quantity, movement == null ? null : movement.id(),
                    username, StockMovementOriginContext.current());
        }

        notifyIfBelowReorderPoint(saved);
        notifyIfKitsNewlyBlocked(kitBuildableBefore, warehouse.id());
        notifyStockEntry(type, sku, product);
        notifyMovimentacao(sku, product);
        return new Aplicacao(saved, movement == null ? null : movement.id());
    }

    /**
     * V224 — a SAIDA tira das soltas, depois da caixa aberta mais antiga e, se faltar, abre a fechada mais antiga
     * ({@link com.cernecommerce.core.domain.model.estoque.caixa.ConsumoCaixas}). Na venda (pedido, comanda,
     * reserva) a caixa abre com motivo {@code VENDA} e o pedido; nas outras saídas, {@code MANUAL}. O pedido do PDV
     * só tem id depois da baixa: chega pela {@code openMovementId} em {@link #assignMovementOrigin}.
     * V238 — grava também de que caixa saiu cada unidade, inclusive quando saiu tudo das avulsas.
     */
    private void consumirCaixas(String sku, Warehouse warehouse, BigDecimal saldoAntes, BigDecimal saida,
            Long movimentoId, String username, StockMovementOrigin origem) {
        List<com.cernecommerce.core.domain.model.estoque.caixa.StockBox> ativas =
                stockBoxRepository.findActive(sku, warehouse.id());
        boolean venda = origem != null && (origem.type() == StockMovementOriginType.ORDER
                || origem.type() == StockMovementOriginType.COMANDA
                || origem.type() == StockMovementOriginType.RESERVATION);
        Long pedidoId = origem != null && origem.type() == StockMovementOriginType.ORDER ? origem.id() : null;
        var motivo = venda ? com.cernecommerce.core.domain.model.estoque.caixa.BoxOpenReason.VENDA
                : com.cernecommerce.core.domain.model.estoque.caixa.BoxOpenReason.MANUAL;
        var resultado = com.cernecommerce.core.domain.model.estoque.caixa.ConsumoCaixas.consumir(saldoAntes, saida,
                ativas, new com.cernecommerce.core.domain.model.estoque.caixa.ConsumoCaixas.Abertura(motivo, username,
                        pedidoId, movimentoId, Instant.now()));
        stockBoxRepository.registrarSaidas(movimentoId, resultado.saidas());
        if (resultado.alteradas().isEmpty()) {
            return;
        }
        stockBoxRepository.saveAll(resultado.alteradas());
        for (var aberta : resultado.abertasAgora()) {
            Map<String, Object> detalhe = new LinkedHashMap<>();
            detalhe.put("sku", sku);
            detalhe.put("code", aberta.code());
            detalhe.put("warehouseCode", warehouse.code());
            detalhe.put("reason", motivo.name());
            detalhe.put("units", aberta.initialUnits());
            if (pedidoId != null) {
                detalhe.put("orderId", pedidoId);
            }
            if (origem != null && origem.type() == StockMovementOriginType.COMANDA && origem.id() != null) {
                detalhe.put("comandaId", origem.id());
            }
            auditEvents.publish(AuditEvent.of(AuditEvent.EventType.STOCK_BOX_OPENED, username, detalhe));
        }
    }

    /**
     * Pedidos de clientes: liga o aviso de ENTRADA, despachado depois do commit. Ligado pelo
     * {@code CoreBeanConfig} só com {@code estoque.product-requests.auto-arrive-on-stock-entry=true}.
     */
    public void setStockEntryListener(com.cernecommerce.core.ports.out.estoque.StockEntryListener listener) {
        this.stockEntryListener = listener;
    }

    private void notifyStockEntry(MovementType type, String sku, Optional<Product> product) {
        if (stockEntryListener == null || type != MovementType.ENTRADA) {
            return;
        }
        // O pedido pode estar vinculado ao SKU da variação ou ao do pai.
        afterCommitExecutor.accumulate(STOCK_ENTRY_BATCH, sku, this::dispatchStockEntries);
        product.map(Product::sku).filter(parent -> !parent.equals(sku))
                .ifPresent(parent -> afterCommitExecutor.accumulate(STOCK_ENTRY_BATCH, parent,
                        this::dispatchStockEntries));
    }

    /** V222 — liga o gancho dos produtos em teste ({@code ProdutoTesteUseCase#aposMovimentacao}). */
    public void setMovimentacaoListener(java.util.function.Consumer<Set<String>> listener) {
        this.movimentacaoListener = listener;
    }

    /** Acumula o SKU pai da movimentação; o gancho roda uma vez, depois do commit, com todos. */
    private void notifyMovimentacao(String sku, Optional<Product> product) {
        if (movimentacaoListener == null) {
            return;
        }
        afterCommitExecutor.accumulate(MOVIMENTACAO_BATCH, product.map(Product::sku).orElse(sku),
                skus -> movimentacaoListener.accept(new LinkedHashSet<>(skus)));
    }

    private void dispatchStockEntries(List<String> skus) {
        stockEntryListener.onStockEntry(new LinkedHashSet<>(skus));
    }

    @Override
    @Transactional
    public void assignMovementOrigin(List<Long> movementIds, StockMovementOrigin origin) {
        stockMovementRepository.assignOrigin(movementIds, origin);
        // V224 — a caixa que a venda de balcão abriu ganha o pedido junto com a movimentação.
        if (stockBoxRepository != null && origin != null && origin.type() == StockMovementOriginType.ORDER
                && origin.id() != null && movementIds != null && !movementIds.isEmpty()) {
            stockBoxRepository.assignOrder(movementIds, origin.id());
        }
    }

    /**
     * V181 — a origem da movimentação: a do escopo aberto por quem chamou (venda, comanda, pedido,
     * ajuste manual) e, sem escopo, o que a própria movimentação revela (recebimento, transferência).
     * O vínculo com o recebimento vence o escopo: é o dado mais específico que existe.
     */
    private static StockMovementOrigin resolveOrigin(Long goodsReceiptId, Long counterpartWarehouseId) {
        if (goodsReceiptId != null) {
            return new StockMovementOrigin(StockMovementOriginType.GOODS_RECEIPT, goodsReceiptId);
        }
        StockMovementOrigin scoped = StockMovementOriginContext.current();
        if (scoped != null) {
            return scoped;
        }
        return counterpartWarehouseId != null
                ? new StockMovementOrigin(StockMovementOriginType.TRANSFER, null)
                : null;
    }

    // ── Embalagem (EST-F032) ────────────────────────────────────────────────────────────────

    /** Teto da cadeia: fardo → carteira → maço → unidade. */
    private static final int MAX_PACKAGING_LINKS = 3;

    /**
     * Quebra automática de embalagem (EST-F032): a saída de {@code quantity} não cabe no
     * <b>disponível</b> do SKU, e ele está dentro de uma embalagem — abre-se o necessário do pai,
     * para cima (não existe meio maço), e o filho recebe o conteúdo.
     *
     * <p>As duas pontas são autoinvocação de {@link #adjustStock}: mesma transação da saída que
     * disparou a quebra, e é isso que faz a cascata acontecer sozinha — o maço que não tem saldo
     * abre a carteira pelo mesmo caminho. Se nem a cadeia inteira cobre, a {@code SAIDA} do pai
     * lança {@code InsufficientStockException} e a venda reverte junto. O filho entra com o custo
     * médio do pai dividido pelo fator, para o custo médio dele não sair do ar.</p>
     *
     * <p>Olha o <b>disponível</b>, não o físico: unidade reservada para um pedido online não está à
     * venda, e a quebra cobre só o que falta além dela.</p>
     *
     * @return se abriu alguma embalagem — o chamador relê o saldo do filho só nesse caso
     */
    private boolean breakPackagingIfShort(String sku, Warehouse warehouse, StockBalance current, BigDecimal quantity,
            String username) {
        BigDecimal missing = quantity.subtract(current.availableQuantity());
        if (missing.signum() <= 0) {
            return false;
        }
        Optional<SkuPackaging> link = skuPackagingRepository.findByChild(sku);
        if (link.isEmpty()) {
            return false;
        }
        SkuPackaging packaging = link.get();
        BigDecimal parents = packaging.parentsToOpen(missing);
        StockBalance parent = adjustStock(packaging.parentSku(), warehouse.code(), MovementType.SAIDA, parents,
                "Quebra automática de embalagem → " + sku, username);
        BigDecimal unitCost = parent.averageCost() == null ? null
                : parent.averageCost().divide(BigDecimal.valueOf(packaging.unitsPerParent()),
                        Money.INTERMEDIATE_SCALE, Money.ROUNDING);
        BigDecimal childUnits = packaging.childUnits(parents);
        adjustStock(sku, warehouse.code(), MovementType.ENTRADA, childUnits,
                "Quebra automática de embalagem ← " + packaging.parentSku(), username, null, null, unitCost, null);
        // A venda que disparou a quebra publica o que sempre publicou; este evento guarda a decisão
        // do SISTEMA de abrir a embalagem, que não tem autor humano.
        auditEvents.publish(AuditEvent.of(AuditEvent.EventType.STOCK_PACKAGE_BROKEN, username, Map.of(
                "parentSku", packaging.parentSku(),
                "childSku", sku,
                "warehouseCode", warehouse.code(),
                "parentsOpened", parents,
                "childUnits", childUnits)));
        return true;
    }

    /**
     * PDV-F045 — abrir à mão na Central de cigarros. Ver {@link EstoqueUseCase#openPackagingManually}.
     *
     * <p>Mesmo par de movimentos da quebra automática, com duas diferenças: a {@code SAIDA} do pai não
     * sobe a cadeia (falta de carteira fechada é 409, não abre fardo), e o evento leva o autor e o
     * motivo, porque aqui a decisão de abrir é humana.</p>
     */
    @Override
    @Transactional
    public EstoqueUseCase.OpenedPackaging openPackagingManually(String parentSku, BigDecimal quantity,
            String warehouseCode, String username) {
        Warehouse warehouse = requireWarehouse(warehouseCode);
        SkuPackaging packaging = firstChild(parentSku)
                .orElseThrow(() -> PackagingNotFoundException.containsNothing(parentSku));
        // Conferido aqui, contra o disponível: a falta é 409 com o código do contrato do PDV, e a
        // SAIDA abaixo não quebra o nível de cima de qualquer jeito.
        BigDecimal closed = stockBalanceRepository.findBySkuAndWarehouseId(parentSku, warehouse.id())
                .map(StockBalance::availableQuantity).orElse(BigDecimal.ZERO);
        if (closed.compareTo(quantity) < 0) {
            throw new NotEnoughClosedPackagingException(parentSku, closed, quantity);
        }
        StockBalance parent = applyMovement(parentSku, warehouse.code(), MovementType.SAIDA, quantity,
                "Aberto no balcão (PDV) → " + packaging.childSku(), username, null, null, null, null, false);
        BigDecimal unitCost = parent.averageCost() == null ? null
                : parent.averageCost().divide(BigDecimal.valueOf(packaging.unitsPerParent()),
                        Money.INTERMEDIATE_SCALE, Money.ROUNDING);
        BigDecimal childUnits = packaging.childUnits(quantity);
        StockBalance child = adjustStock(packaging.childSku(), warehouse.code(), MovementType.ENTRADA, childUnits,
                "Aberto no balcão (PDV) ← " + parentSku, username, null, null, unitCost, null);
        auditEvents.publish(AuditEvent.of(AuditEvent.EventType.STOCK_PACKAGE_BROKEN, username, Map.of(
                "parentSku", parentSku,
                "childSku", packaging.childSku(),
                "warehouseCode", warehouse.code(),
                "parentsOpened", quantity,
                "childUnits", childUnits,
                "reason", "aberto no balcão (PDV)")));
        return new EstoqueUseCase.OpenedPackaging(parentSku, parent.availableQuantity(), packaging.childSku(),
                child.availableQuantity());
    }

    @Override
    @Transactional
    public SkuPackaging definePackaging(String childSku, String parentSku, int unitsPerParent) {
        SkuPackaging packaging = new SkuPackaging(childSku, parentSku, unitsPerParent);
        requirePackageableSku(childSku);
        requirePackageableSku(parentSku);

        // Sobe a cadeia a partir do pai: chegar no filho é ciclo, e a quebra recursaria para sempre.
        int linksAbove = 0;
        String current = parentSku;
        Optional<SkuPackaging> up = skuPackagingRepository.findByChild(current);
        while (up.isPresent()) {
            if (up.get().parentSku().equals(childSku)) {
                throw new InvalidPackagingException("ligação criaria um ciclo: " + childSku
                        + " já está acima de " + parentSku);
            }
            linksAbove++;
            current = up.get().parentSku();
            up = skuPackagingRepository.findByChild(current);
        }
        if (linksAbove + 1 + linksBelow(childSku, 0) > MAX_PACKAGING_LINKS) {
            throw new InvalidPackagingException("a cadeia de embalagem passaria de " + (MAX_PACKAGING_LINKS + 1)
                    + " níveis (ex.: fardo → carteira → maço → unidade)");
        }
        return skuPackagingRepository.save(packaging);
    }

    @Override
    @Transactional
    public void removePackaging(String childSku) {
        if (skuPackagingRepository.findByChild(childSku).isEmpty()) {
            throw new PackagingNotFoundException(childSku);
        }
        skuPackagingRepository.deleteByChild(childSku);
    }

    @Override
    @Transactional(readOnly = true)
    public List<EstoqueUseCase.PackagingLevel> getPackagingChain(String sku, String warehouseCode) {
        requireKnownSku(sku);
        Warehouse warehouse = warehouseCode == null ? null : requireWarehouse(warehouseCode);
        // De cima para baixo: sobe até a embalagem mais externa e desce pelo primeiro filho de cada
        // nível. Na prática a cadeia é uma linha (carteira → maço → unidade); um pai com dois
        // filhos aparece pelo de menor SKU.
        java.util.Deque<String> chain = new java.util.ArrayDeque<>();
        chain.add(sku);
        Optional<SkuPackaging> up = skuPackagingRepository.findByChild(sku);
        while (up.isPresent()) {
            chain.addFirst(up.get().parentSku());
            up = skuPackagingRepository.findByChild(up.get().parentSku());
        }
        String below = sku;
        Optional<SkuPackaging> down = firstChild(below);
        while (down.isPresent()) {
            chain.addLast(down.get().childSku());
            down = firstChild(down.get().childSku());
        }
        List<EstoqueUseCase.PackagingLevel> levels = new ArrayList<>();
        for (String level : chain) {
            Optional<SkuPackaging> contains = firstChild(level);
            BigDecimal available = warehouse == null ? null
                    : stockBalanceRepository.findBySkuAndWarehouseId(level, warehouse.id())
                            .map(StockBalance::availableQuantity).orElse(BigDecimal.ZERO);
            levels.add(new EstoqueUseCase.PackagingLevel(level, contains.map(SkuPackaging::childSku).orElse(null),
                    contains.map(SkuPackaging::unitsPerParent).orElse(null), available));
        }
        return levels;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EstoqueUseCase.PackagedFamily> listPackagedFamilies(String warehouseCode) {
        Warehouse warehouse = requireWarehouse(warehouseCode);
        List<SkuPackaging> links = skuPackagingRepository.findAll();
        Set<String> children = new LinkedHashSet<>();
        links.forEach(l -> children.add(l.childSku()));
        // Raiz = embalagem que não está dentro de nenhuma outra (a carteira, ou o fardo).
        List<String> roots = links.stream().map(SkuPackaging::parentSku)
                .filter(sku -> !children.contains(sku))
                .distinct().sorted().toList();

        // Uma consulta de produto e uma de saldo por nível — N+1 assumido, como o de toResponse das
        // latas: a central tem algumas dezenas de SKUs, não o catálogo inteiro.
        Map<String, Product> products = new LinkedHashMap<>();
        Map<String, List<EstoqueUseCase.PackagedLine>> lines = new LinkedHashMap<>();
        for (String root : roots) {
            Optional<Product> product = productRepository.findByAnySku(root);
            if (product.isEmpty() || !product.get().active()) {
                continue;
            }
            Product p = product.get();
            List<EstoqueUseCase.PackagedLevel> levels = new ArrayList<>();
            String level = root;
            while (level != null) {
                Optional<SkuPackaging> contains = firstChild(level);
                BigDecimal available = stockBalanceRepository.findBySkuAndWarehouseId(level, warehouse.id())
                        .map(StockBalance::availableQuantity).orElse(BigDecimal.ZERO);
                levels.add(new EstoqueUseCase.PackagedLevel(level, packagedLabel(p, level),
                        p.effectivePricingFor(level).effectivePrice(), available,
                        contains.map(SkuPackaging::childSku).orElse(null),
                        contains.map(SkuPackaging::unitsPerParent).orElse(null)));
                level = contains.map(SkuPackaging::childSku).orElse(null);
            }
            products.putIfAbsent(p.sku(), p);
            lines.computeIfAbsent(p.sku(), k -> new ArrayList<>()).add(new EstoqueUseCase.PackagedLine(levels));
        }
        // PDV-F045 — produto de categoria de cigarros ainda sem embalagem (o cigarro antigo, antes da
        // conversão): entra assim mesmo, com cada SKU vendável numa cadeia de um nível só. Quem já
        // tem embalagem saiu acima, pela cadeia — mas o cadastro misto (só alguns modelos com embalagem
        // ligada) ganha aqui os modelos que ficaram fora de toda cadeia, senão eles somem da central.
        for (Category categoria : categoryRepository.findCigarette()) {
            for (Product p : productRepository.findAllByCategoryId(categoria.id())) {
                if (!p.active() || p.isKit()) {
                    continue;
                }
                boolean jaNaCentral = products.containsKey(p.sku());
                if (jaNaCentral && p.variants().isEmpty()) {
                    continue;
                }
                Set<String> nasCadeias = jaNaCentral
                        ? lines.get(p.sku()).stream().flatMap(l -> l.levels().stream())
                                .map(EstoqueUseCase.PackagedLevel::sku)
                                .collect(java.util.stream.Collectors.toSet())
                        : Set.of();
                List<String> skus = p.variants().isEmpty() ? List.of(p.sku())
                        : p.variants().stream().filter(ProductVariant::active).map(ProductVariant::sku)
                                .filter(sku -> !nasCadeias.contains(sku)).toList();
                List<EstoqueUseCase.PackagedLine> single = new ArrayList<>();
                for (String sku : skus) {
                    BigDecimal available = stockBalanceRepository.findBySkuAndWarehouseId(sku, warehouse.id())
                            .map(StockBalance::availableQuantity).orElse(BigDecimal.ZERO);
                    single.add(new EstoqueUseCase.PackagedLine(List.of(new EstoqueUseCase.PackagedLevel(sku,
                            packagedLabel(p, sku), p.effectivePricingFor(sku).effectivePrice(), available, null,
                            null))));
                }
                if (!single.isEmpty()) {
                    products.putIfAbsent(p.sku(), p);
                    lines.computeIfAbsent(p.sku(), k -> new ArrayList<>()).addAll(single);
                }
            }
        }
        return products.values().stream()
                .sorted(java.util.Comparator.comparing(Product::name, String.CASE_INSENSITIVE_ORDER))
                .map(p -> new EstoqueUseCase.PackagedFamily(p.sku(), p.name(), lines.get(p.sku())))
                .toList();
    }

    /** "azul · maço": os atributos da variação, na ordem cadastrada; o nome do produto sem variação. */
    private static String packagedLabel(Product product, String sku) {
        return product.variants().stream()
                .filter(v -> v.sku().equals(sku))
                .findFirst()
                .filter(v -> !v.attributes().isEmpty())
                .map(v -> v.attributes().stream().map(ProductAttribute::value)
                        .collect(java.util.stream.Collectors.joining(" · ")))
                .orElse(product.name());
    }

    private Optional<SkuPackaging> firstChild(String parentSku) {
        return skuPackagingRepository.findByParent(parentSku).stream()
                .min(java.util.Comparator.comparing(SkuPackaging::childSku));
    }

    /** Ligações abaixo de {@code sku} no ramo mais fundo — o filho já pode conter outros níveis. */
    private int linksBelow(String sku, int guard) {
        if (guard > MAX_PACKAGING_LINKS) {
            return guard;
        }
        int deepest = 0;
        for (SkuPackaging child : skuPackagingRepository.findByParent(sku)) {
            deepest = Math.max(deepest, 1 + linksBelow(child.childSku(), guard + 1));
        }
        return deepest;
    }

    /**
     * Só entra em embalagem o que tem saldo próprio na prateleira: variação, ou produto simples
     * sem variações. Kit não tem saldo; o produto base com variações também não (o estoque está
     * nas variações); e lote atravessando embalagem não tem regra definida — a quebra teria de
     * decidir de que lote do maço saíram os cigarros soltos.
     */
    private void requirePackageableSku(String sku) {
        Product product = productRepository.findByAnySku(sku).orElseThrow(() -> new ProductNotFoundException(sku));
        if (product.isKit()) {
            throw new InvalidPackagingException("kit não tem saldo próprio e não entra em embalagem: " + sku);
        }
        if (product.sku().equals(sku) && !product.variants().isEmpty()) {
            throw new InvalidPackagingException("o produto base " + sku
                    + " tem variações: ligue as variações (cor × embalagem), não a base");
        }
        if (product.lotTracked()) {
            throw new InvalidPackagingException("produto com controle de lote não entra em embalagem: " + sku);
        }
    }

    /**
     * Lote/validade só fazem sentido numa {@code ENTRADA} de SKU lote-rastreado (EST-F008):
     * {@code SAIDA} consome por FEFO automaticamente — o chamador não escolhe o lote — e
     * {@code AJUSTE} direto num SKU lote-rastreado é barrado à parte (ver
     * {@code requireActiveForInbound}-like check em bloco futuro). Ausência/presença fora do
     * esperado é rejeitada explicitamente, não ignorada silenciosamente — mesma régua que
     * {@code Pricing} usa para "nulo é desconhecido, não é ausência sem consequência".
     */
    private void validateLotInfo(String sku, MovementType type, boolean lotTracked, String lotCode,
            LocalDate expiryDate) {
        boolean lotInfoProvided = (lotCode != null && !lotCode.isBlank()) || expiryDate != null;
        if (lotInfoProvided && !lotTracked) {
            throw new UnexpectedLotInfoException(sku, "produto não é lote-rastreado");
        }
        if (lotInfoProvided && type != MovementType.ENTRADA) {
            throw new UnexpectedLotInfoException(sku, "lote só se aplica a ENTRADA — SAIDA consome por FEFO");
        }
        if (lotTracked && type == MovementType.ENTRADA
                && (lotCode == null || lotCode.isBlank() || expiryDate == null)) {
            throw new MissingLotInfoException(sku);
        }
    }

    /**
     * Custo unitário só se aplica a {@code ENTRADA} (EST-F007) — {@code SAIDA}/{@code AJUSTE} não
     * recalculam custo médio. Ausência é sempre válida (entrada sem custo conhecido); presença
     * fora de {@code ENTRADA} é rejeitada explicitamente, mesma régua de {@code validateLotInfo}.
     */
    private void validateUnitCost(String sku, MovementType type, BigDecimal unitCost) {
        if (unitCost != null && type != MovementType.ENTRADA) {
            throw new UnexpectedUnitCostException(sku, "custo só se aplica a ENTRADA");
        }
    }

    /**
     * Upsert no lote (EST-F008): soma a quantidade recebida, criando a linha se for a primeira
     * entrada daquele {@code lotCode}. A validade grava na criação e não muda depois — um
     * reabastecimento do mesmo lote informando outra validade é erro de digitação.
     */
    private void receiveIntoLot(String sku, Long warehouseId, String lotCode, LocalDate expiryDate,
            BigDecimal quantity) {
        StockLot lot = stockLotRepository.findBySkuAndWarehouseIdAndLotCode(sku, warehouseId, lotCode)
                .orElseGet(() -> StockLot.create(sku, warehouseId, lotCode, expiryDate));
        if (!lot.expiryDate().equals(expiryDate)) {
            throw new LotExpiryDateMismatchException(sku, lotCode, lot.expiryDate(), expiryDate);
        }
        stockLotRepository.save(lot.receive(quantity));
    }

    /**
     * Consome os lotes do par SKU/depósito por FEFO — do que vence primeiro em diante — até cobrir
     * {@code quantity}. Quem valida se existe saldo suficiente é {@code stock_balance}, já aplicado
     * antes desta chamada; se os lotes não cobrirem o total (descompasso entre o agregado e a soma
     * dos lotes — só possível por drift externo), consome o que existe e não lança erro: a venda já
     * foi validada contra o agregado, e o descompasso fica visível em
     * {@code GET /estoque/integrity/lot-mismatch} em vez de derrubar a operação.
     */
    private void consumeLotsFefo(String sku, Long warehouseId, BigDecimal quantity) {
        BigDecimal remaining = quantity;
        for (StockLot lot : stockLotRepository.findBySkuAndWarehouseId(sku, warehouseId)) {
            if (remaining.signum() <= 0) {
                break;
            }
            if (lot.quantity().signum() <= 0) {
                continue;
            }
            BigDecimal drawn = lot.quantity().min(remaining);
            stockLotRepository.save(lot.consume(drawn));
            remaining = remaining.subtract(drawn);
        }
    }

    /**
     * Explode a movimentação de um kit em uma por componente (EST-F015, §2.10) — venda e
     * estorno passam por aqui transparentemente, sem que {@code PdvService}/{@code OrderService}
     * precisem saber que o SKU vendido é um kit. Autoinvocação de {@link #adjustStock} dentro da
     * mesma classe não passa pelo proxy Spring, então continua na MESMA transação ambiente: a
     * venda/estorno do kit é atômica com o resto do pedido.
     */
    private StockBalance explodeKitMovement(Product kit, Warehouse warehouse, MovementType type,
            BigDecimal kitQuantity, String reason, String username) {
        if (type == MovementType.AJUSTE) {
            // Kit não tem saldo próprio nem contagem física própria — nada para ajustar
            // diretamente. Balanço de inventário deve contar os componentes.
            throw new KitDirectAdjustmentException(kit.sku());
        }
        List<KitComponent> recipe = kitComponentRepository.findByKitSku(kit.sku());
        if (recipe.isEmpty()) {
            throw new EmptyKitRecipeException(kit.sku());
        }
        String kitReason = reason + " (kit " + kit.sku() + ")";
        for (KitComponent component : recipe) {
            BigDecimal componentQuantity = component.quantity().multiply(kitQuantity);
            adjustStock(component.componentSku(), warehouse.code(), type, componentQuantity, kitReason, username);
        }
        // Kit não tem linha própria em stock_balance: devolve o saldo derivado recalculado,
        // nunca o de um componente qualquer (seria a unidade errada).
        return derivedKitBalance(kit, warehouse.id());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<StockMovement> listMovements(String sku, String warehouseCode, MovementType type,
            Instant from, Instant to, int page, int size) {
        Long warehouseId = warehouseCode == null ? null : requireWarehouse(warehouseCode).id();
        return stockMovementRepository.findBySkuAndWarehouseId(sku, warehouseId, type, from, to, page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<StockMovement> searchMovements(String q, String warehouseCode, MovementType type,
            Instant from, Instant to, int page, int size) {
        Long warehouseId = warehouseCode == null ? null : requireWarehouse(warehouseCode).id();
        List<String> terms = searchTerms(q);
        if (terms.isEmpty()) {
            return stockMovementRepository.findBySkuAndWarehouseId(null, warehouseId, type, from, to, page, size);
        }
        return stockMovementRepository.searchByText(terms, warehouseId, type, from, to, page, size);
    }

    /** Palavras distintas do termo, em minúsculas — a ordem não importa, todas têm de aparecer. */
    static List<String> searchTerms(String q) {
        if (q == null || q.isBlank()) {
            return List.of();
        }
        return java.util.Arrays.stream(q.trim().toLowerCase(java.util.Locale.ROOT).split("\\s+"))
                .filter(t -> !t.isBlank())
                .distinct()
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<StockMovement> listPurchaseHistory(String sku, String warehouseCode, int page, int size) {
        Warehouse warehouse = requireWarehouse(warehouseCode);
        return stockMovementRepository.findEntradasBySkuAndWarehouseId(sku, warehouse.id(), page, size);
    }

    @Override
    @Transactional
    public void setReorderPoint(String sku, String warehouseCode, BigDecimal minQuantity,
            boolean criticalQuantityPresent, BigDecimal criticalQuantity) {
        requireKnownSku(sku);
        // EST-F053 — o mínimo de produto com variações vai em cada variação: a base não tem saldo.
        if (productRepository.findByAnySku(sku).filter(p -> !p.isSellable(sku)).isPresent()) {
            throw new ParentNotSellableException(sku);
        }
        Warehouse warehouse = warehouseRepository.findByCode(warehouseCode)
                .orElseThrow(() -> new WarehouseNotFoundException(warehouseCode));
        Optional<ReorderPoint> existing = reorderPointRepository.findBySkuAndWarehouseId(sku, warehouse.id());
        Long existingId = existing.map(ReorderPoint::id).orElse(null);
        // Ausente: o formulário de produto só mexe no limite — preserva o crítico salvo enquanto
        // ele continuar válido para o mínimo novo; se deixou de ser, volta ao padrão em silêncio.
        // Presente (inclusive null): o modal do alerta decidiu — grava como veio, e o construtor
        // de ReorderPoint recusa crítico inválido com 422.
        BigDecimal critical = criticalQuantityPresent ? criticalQuantity
                : existing.map(ReorderPoint::criticalQuantity)
                        .filter(saved -> minQuantity != null && ReorderPoint.isValidCritical(saved, minQuantity))
                        .orElse(null);
        reorderPointRepository.save(new ReorderPoint(existingId, sku, warehouse.id(), minQuantity, critical));
    }

    @Override
    @Transactional
    public void deleteReorderPoint(String sku, String warehouseCode) {
        Warehouse warehouse = requireWarehouse(warehouseCode);
        reorderPointRepository.deleteBySkuAndWarehouseId(sku, warehouse.id());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ReorderPoint> getReorderPoint(String sku, String warehouseCode) {
        Warehouse warehouse = requireWarehouse(warehouseCode);
        return reorderPointRepository.findBySkuAndWarehouseId(sku, warehouse.id());
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<ReorderPoint> listReorderPoints(String warehouseCode, int page, int size) {
        Warehouse warehouse = requireWarehouse(warehouseCode);
        return reorderPointRepository.findByWarehouseId(warehouse.id(), page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<OrphanSku> listOrphanSkus(int page, int size) {
        return stockIntegrityRepository.findOrphanSkus(page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<ReservationIntegrityMismatch> listReservationMismatches(int page, int size) {
        return stockIntegrityRepository.findReservationMismatches(page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<LotIntegrityMismatch> listLotMismatches(int page, int size) {
        return stockIntegrityRepository.findLotMismatches(page, size);
    }

    // ---------------------------------------------------------------------------------------
    // Balanço de inventário (EST-F006)
    // ---------------------------------------------------------------------------------------

    @Override
    @Transactional
    public StockCount openStockCount(String warehouseCode, String username) {
        Warehouse warehouse = requireWarehouse(warehouseCode);
        stockCountRepository.findOpenByWarehouseId(warehouse.id()).ifPresent(open -> {
            throw new StockCountAlreadyOpenException(warehouseCode, open.id());
        });
        return stockCountRepository.save(StockCount.open(warehouse.id(), username));
    }

    @Override
    @Transactional
    public StockCount recordCountedItem(Long stockCountId, String sku, BigDecimal countedQuantity) {
        return recordCountedItem(stockCountId, sku, countedQuantity, null);
    }

    @Override
    @Transactional
    public StockCount recordCountedItem(Long stockCountId, String sku, BigDecimal countedQuantity, String lotCode) {
        StockCount count = requireOpenStockCount(stockCountId);
        // V225 — a contagem cega conta pelo PUT /items/{sku} (com recontagem e esperado no momento).
        if (stockCountRepository.isBlind(stockCountId)) {
            throw new com.cernecommerce.core.domain.exception.estoque.BlindStockCountException(stockCountId,
                    "USE_PUT");
        }
        // Mesma pré-condição de adjustStock (EST-C002): não adianta contar um SKU que o
        // fechamento não conseguiria ajustar.
        requireKnownSku(sku);
        Optional<Product> product = productRepository.findByAnySku(sku);
        // Kit não tem contagem física própria (EST-F015) — rejeitar aqui, na hora do registro,
        // em vez de deixar o erro só aparecer confusamente quando closeStockCount tentar um
        // AJUSTE direto no kit e abortar o fechamento inteiro.
        product.filter(Product::isKit).ifPresent(kit -> { throw new KitDirectAdjustmentException(sku); });

        // EST-F008: SKU lote-rastreado é contado por lote, não agregado — mesma régua condicional
        // de validateLotInfo, mas aqui não há tipo de movimento: a contagem em si já é a operação.
        boolean lotTracked = product.map(Product::lotTracked).orElse(false);
        boolean lotInfoProvided = lotCode != null && !lotCode.isBlank();
        if (lotTracked && !lotInfoProvided) {
            throw new MissingLotInfoException(sku);
        }
        if (!lotTracked && lotInfoProvided) {
            throw new UnexpectedLotInfoException(sku, "produto não é lote-rastreado");
        }
        // EST-C0xx: o saldo esperado é carimbado AGORA, no registro — não recalculado no
        // fechamento. É o retrato do saldo do sistema no instante em que o contador viu a
        // prateleira; comparar contra ele (não contra o saldo do fechamento) é o que permite ao
        // fechamento aplicar só a divergência de verdade, sem apagar movimentação legítima que
        // aconteça depois da contagem e antes do balanço fechar.
        BigDecimal systemQuantity;
        if (lotInfoProvided) {
            StockLot lot = stockLotRepository.findBySkuAndWarehouseIdAndLotCode(sku, count.warehouseId(), lotCode)
                    .orElseThrow(() -> new StockLotNotFoundException(sku, lotCode));
            systemQuantity = lot.quantity();
        } else {
            systemQuantity = stockBalanceRepository.findBySkuAndWarehouseId(sku, count.warehouseId())
                    .map(StockBalance::quantity)
                    .orElse(BigDecimal.ZERO);
        }
        StockCount counted = count.withCountedItem(sku, countedQuantity, lotCode)
                .withReconciledItem(sku, lotCode, systemQuantity);
        return stockCountRepository.save(counted);
    }

    @Override
    @Transactional
    public StockCount closeStockCount(Long stockCountId, String username) {
        // V225 — a contagem cega não fecha aqui: vai para revisão (/submit) e fecha pela aprovação.
        if (stockCountRepository.isBlind(stockCountId)) {
            throw new com.cernecommerce.core.domain.exception.estoque.BlindStockCountException(stockCountId,
                    "USE_APPROVE");
        }
        StockCount count = requireOpenStockCount(stockCountId);
        Warehouse warehouse = getWarehouse(count.warehouseId());

        Map<String, List<StockCountItem>> bySku = new LinkedHashMap<>();
        count.items().forEach(item -> bySku.computeIfAbsent(item.sku(), k -> new ArrayList<>()).add(item));

        List<StockCountItem> reconciled = new ArrayList<>();
        for (Map.Entry<String, List<StockCountItem>> entry : bySku.entrySet()) {
            String sku = entry.getKey();
            List<StockCountItem> items = entry.getValue();
            boolean lotTracked = items.stream().anyMatch(i -> i.lotCode() != null);
            if (lotTracked) {
                reconciled.addAll(closeLotTrackedSku(stockCountId, warehouse, sku, items, username));
            } else {
                reconciled.add(closeAggregateSku(stockCountId, warehouse, items.get(0), username));
            }
        }
        return stockCountRepository.save(count.withReconciledItems(reconciled).closed());
    }

    /**
     * Fechamento de um SKU não lote-rastreado: confronta contra o agregado de
     * {@code stock_balance}, como sempre foi. Contagem que bateu não vira movimentação — um AJUSTE
     * de saldo para ele mesmo só faria ruído no ledger.
     *
     * <p>{@code item} já chega reconciliado desde {@code recordCountedItem} — {@code
     * expectedQuantity}/{@code difference} são o retrato do saldo no instante da CONTAGEM, não
     * deste fechamento. Por isso o AJUSTE aplicado aqui soma {@code item.difference()} ao saldo
     * ATUAL (lido agora), em vez de substituir o saldo pelo valor contado direto: se uma venda
     * aconteceu entre a contagem e o fechamento, ela continua refletida — só a divergência que a
     * contagem de fato encontrou é corrigida.</p>
     */
    private StockCountItem closeAggregateSku(Long stockCountId, Warehouse warehouse, StockCountItem item,
            String username) {
        if (item.diverges()) {
            BigDecimal currentSystemQuantity = stockBalanceRepository
                    .findBySkuAndWarehouseId(item.sku(), warehouse.id())
                    .map(StockBalance::quantity)
                    .orElse(BigDecimal.ZERO);
            BigDecimal target = currentSystemQuantity.add(item.difference());
            adjustStock(item.sku(), warehouse.code(), MovementType.AJUSTE, target,
                    "Balanço de inventário #" + stockCountId, username);
        }
        return item;
    }

    /**
     * Fechamento de um SKU lote-rastreado (EST-F008): cada lote contado é confrontado e
     * reconciliado contra o próprio {@code StockLot}, não contra o agregado — é isto que mantém
     * {@code SUM(stock_lot.quantity) == stock_balance.quantity} depois de um balanço, em vez de
     * deixar a soma dos lotes derivar silenciosamente do agregado (o gap que {@code
     * StockLot.reconciledTo} existia para fechar e ninguém chamava). Só depois de reconciliar todo
     * lote do grupo é que o agregado recebe UM AJUSTE para a soma — mesmo formato de ledger que o
     * SKU não lote-rastreado, um evento por SKU por fechamento, não um por lote.
     */
    private List<StockCountItem> closeLotTrackedSku(Long stockCountId, Warehouse warehouse, String sku,
            List<StockCountItem> items, String username) {
        List<StockCountItem> reconciled = new ArrayList<>();
        BigDecimal newTotal = BigDecimal.ZERO;
        for (StockCountItem item : items) {
            // Mesmo raciocínio de closeAggregateSku: item já reconciliado no registro, o ajuste
            // soma a divergência encontrada à quantidade ATUAL do lote, não substitui pelo valor
            // contado — uma consumição FEFO entre a contagem e o fechamento não é apagada.
            if (item.diverges()) {
                StockLot lot = stockLotRepository
                        .findBySkuAndWarehouseIdAndLotCode(sku, warehouse.id(), item.lotCode())
                        .orElseThrow(() -> new StockLotNotFoundException(sku, item.lotCode()));
                BigDecimal target = lot.quantity().add(item.difference());
                stockLotRepository.save(lot.reconciledTo(target));
            }
            reconciled.add(item);
            newTotal = newTotal.add(item.countedQuantity());
        }

        // Este confronto do agregado contra a SOMA dos lotes contados continua lido no fechamento
        // (não tem um "instante da contagem" único: cada lote pode ter sido contado em momento
        // diferente). Ainda sujeito à mesma classe de corrida que motivou o fix acima, só que numa
        // janela menor (entre o último lote contado e o fechamento) — gap residual conhecido, não
        // corrigido nesta rodada.
        BigDecimal systemQuantity = stockBalanceRepository.findBySkuAndWarehouseId(sku, warehouse.id())
                .map(StockBalance::quantity)
                .orElse(BigDecimal.ZERO);
        if (newTotal.compareTo(systemQuantity) != 0) {
            adjustStock(sku, warehouse.code(), MovementType.AJUSTE, newTotal,
                    "Balanço de inventário #" + stockCountId, username);
        }
        return reconciled;
    }

    @Override
    @Transactional
    public StockCount cancelStockCount(Long stockCountId) {
        // V225 — a cega cancela pelo ContagemCegaUseCase (o save daqui reconstrói os itens e apagaria os pendentes).
        if (stockCountRepository.isBlind(stockCountId)) {
            throw new com.cernecommerce.core.domain.exception.estoque.BlindStockCountException(stockCountId,
                    "USE_BLIND_CANCEL");
        }
        return stockCountRepository.save(requireOpenStockCount(stockCountId).cancelled());
    }

    @Override
    @Transactional(readOnly = true)
    public StockCount getStockCount(Long stockCountId) {
        return stockCountRepository.findById(stockCountId)
                .orElseThrow(() -> new StockCountNotFoundException(stockCountId));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<StockCount> listStockCounts(String warehouseCode, int page, int size) {
        return stockCountRepository.findByWarehouseId(requireWarehouse(warehouseCode).id(), page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<StockCount> listStockCounts(String warehouseCode, StockCountStatus status, int page,
            int size) {
        Long warehouseId = requireWarehouse(warehouseCode).id();
        return status == null ? stockCountRepository.findByWarehouseId(warehouseId, page, size)
                : stockCountRepository.findByWarehouseIdAndStatus(warehouseId, status, page, size);
    }

    @Override
    @Transactional(readOnly = true)
    public Warehouse getWarehouse(Long warehouseId) {
        return warehouseRepository.findById(warehouseId)
                .orElseThrow(() -> new WarehouseNotFoundException(String.valueOf(warehouseId)));
    }

    @Override
    @Transactional(readOnly = true)
    public Warehouse getWarehouseByCode(String code) {
        return requireWarehouse(code);
    }

    @Override
    @Transactional(readOnly = true)
    public Warehouse getDefaultWarehouse() {
        String code = systemConfigPort.findByKey(DEFAULT_WAREHOUSE_CONFIG_KEY)
                .map(SystemConfig::value)
                .filter(value -> !value.isBlank())
                .orElseThrow(DefaultWarehouseNotConfiguredException::new);
        return requireWarehouse(code);
    }

    // ---------------------------------------------------------------------------------------
    // Reserva de estoque (EST-F021)
    // ---------------------------------------------------------------------------------------

    @Override
    @Transactional
    public StockReservation reserveStock(String sku, String warehouseCode, BigDecimal quantity,
            String ownerReference, Duration ttl, String username) {
        // Mesmas pré-condições de adjustStock (EST-C002): não adianta reservar um SKU que a baixa
        // depois não conseguiria movimentar.
        requireKnownSku(sku);
        Warehouse warehouse = requireWarehouse(warehouseCode);

        Map<String, BigDecimal> kitBuildableBefore = kitBuildableSnapshot(sku, warehouse.id());

        StockBalance current = stockBalanceRepository.findBySkuAndWarehouseId(sku, warehouse.id())
                .orElseGet(() -> StockBalance.zero(sku, warehouse.id()));
        // A escrita do contador é o que serializa: duas reservas concorrentes do mesmo SKU disputam
        // esta linha e uma delas sai em 409, em vez de as duas passarem e o disponível ficar negativo.
        StockBalance reserved = stockBalanceRepository.save(current.reserve(quantity));

        Duration effectiveTtl = ttl == null ? defaultReservationTtl : ttl;
        StockReservation reservation = stockReservationRepository.save(StockReservation.create(
                sku, warehouse.id(), quantity, ownerReference,
                Instant.now().plus(effectiveTtl), username));

        // O alerta de reposição olha o disponível, não o físico: quando um pedido online segura a
        // última unidade, é nesse instante que se precisa repor — não quando ela for despachada.
        // Mesmo raciocínio vale para o kit ficar sem estoque de componente (Bloco 1.2).
        notifyIfBelowReorderPoint(reserved);
        notifyIfKitsNewlyBlocked(kitBuildableBefore, warehouse.id());
        return reservation;
    }

    @Override
    @Transactional
    public StockReservation consumeReservation(Long reservationId, String username) {
        StockReservation reservation = requireActiveReservation(reservationId);
        Warehouse warehouse = getWarehouse(reservation.warehouseId());

        Map<String, BigDecimal> kitBuildableBefore = kitBuildableSnapshot(reservation.sku(), warehouse.id());

        StockBalance current = stockBalanceRepository.findBySkuAndWarehouseId(
                        reservation.sku(), reservation.warehouseId())
                .orElseGet(() -> StockBalance.zero(reservation.sku(), reservation.warehouseId()));

        // Não passa por apply(SAIDA): aquele caminho valida contra o disponível, e o disponível
        // aqui já está descontado desde a reserva — validá-lo de novo recusaria a própria reserva
        // que estamos consumindo. O físico e o reservado caem juntos.
        StockBalance updated = stockBalanceRepository.save(current.consumeReservation(reservation.quantity()));

        // A mercadoria saiu de verdade: o ledger tem que registrar, com o mesmo formato das outras
        // saídas, senão o histórico do SKU fica com um buraco do tamanho das vendas online.
        StockMovementOrigin scoped = StockMovementOriginContext.current();
        StockMovementOrigin origem = scoped != null ? scoped
                : new StockMovementOrigin(StockMovementOriginType.RESERVATION, reservationId);
        StockMovement movement = stockMovementRepository.save(StockMovement.create(reservation.sku(),
                        reservation.warehouseId(), MovementType.SAIDA, reservation.quantity(),
                        "Consumo da reserva #" + reservationId + " (" + reservation.ownerReference() + ")", username)
                .withTrace(origem, current.quantity(), updated.quantity()));
        StockMovementOriginContext.recordMovement(movement == null ? null : movement.id());

        // EST-F008: a mercadoria reservada também sai de um lote de verdade quando o SKU é
        // lote-rastreado — este caminho não passa por adjustStock, então o FEFO precisa ser
        // disparado aqui também, senão stock_lot nunca desconta a venda do marketplace.
        productRepository.findByAnySku(reservation.sku())
                .filter(Product::lotTracked)
                .ifPresent(p -> consumeLotsFefo(reservation.sku(), reservation.warehouseId(), reservation.quantity()));

        // Pelo mesmo motivo, as caixas: sem isto a venda do app baixava o saldo e a caixa continuava cheia.
        if (stockBoxRepository != null && stockBoxRepository.isBoxControlled(reservation.sku())) {
            consumirCaixas(reservation.sku(), warehouse, current.quantity(), reservation.quantity(),
                    movement == null ? null : movement.id(), username, origem);
        }

        notifyIfBelowReorderPoint(updated);
        notifyIfKitsNewlyBlocked(kitBuildableBefore, warehouse.id());
        return stockReservationRepository.save(reservation.consumed());
    }

    @Override
    @Transactional
    public StockReservation releaseReservation(Long reservationId, String username) {
        return stockReservationRepository.save(releaseInternal(requireActiveReservation(reservationId)));
    }

    @Override
    @Transactional
    public int releaseReservationsByOwner(String ownerReference, String username) {
        List<StockReservation> active = stockReservationRepository.findActiveByOwnerReference(ownerReference);
        active.forEach(reservation -> stockReservationRepository.save(releaseInternal(reservation)));
        return active.size();
    }

    @Override
    @Transactional
    public int consumeReservationsByOwner(String ownerReference, String username) {
        List<StockReservation> active = stockReservationRepository.findActiveByOwnerReference(ownerReference);
        active.forEach(reservation -> consumeReservation(reservation.id(), username));
        return active.size();
    }

    @Override
    @Transactional(readOnly = true)
    public StockReservation getStockReservation(Long reservationId) {
        return stockReservationRepository.findById(reservationId)
                .orElseThrow(() -> new StockReservationNotFoundException(reservationId));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResult<StockReservation> listReservations(String sku, String warehouseCode,
            ReservationStatus status, int page, int size) {
        Long warehouseId = warehouseCode == null ? null : requireWarehouse(warehouseCode).id();
        return stockReservationRepository.findByFilters(sku, warehouseId, status, page, size);
    }

    @Override
    @Transactional
    public int expireReservations(int batchSize) {
        List<StockReservation> expired = stockReservationRepository.findExpired(Instant.now(), batchSize);
        for (StockReservation reservation : expired) {
            devolveReservedQuantity(reservation);
            stockReservationRepository.save(reservation.expired());
        }
        return expired.size();
    }

    @Override
    @Transactional
    public int alertExpiringLots(int cutoffDays, int batchSize) {
        List<StockLot> expiring = stockLotRepository.findExpiringSoon(LocalDate.now().plusDays(cutoffDays), batchSize);
        if (expiring.isEmpty()) {
            return 0;
        }
        dispatchLotExpiryAlerts(expiring);
        expiring.forEach(lot -> stockLotRepository.save(lot.alerted()));
        return expiring.size();
    }

    /**
     * Uma notificação por passada do varredor, não uma por lote — quem recebe não precisa de N
     * notificações separadas para N lotes vencendo na mesma manhã. Mesmo formato de
     * {@link #dispatchReorderAlerts}, mas sem passar pelo {@code afterCommitExecutor}: aquele
     * existe para agrupar chamadas que acontecem no meio de uma transação de negócio maior (venda,
     * reserva) e só disparar depois do commit; aqui o próprio método já É a transação de topo do
     * varredor, não há nada maior para esperar committar.
     */
    private void dispatchLotExpiryAlerts(List<StockLot> lots) {
        String title = "Lote de estoque vencendo";
        StringBuilder body = new StringBuilder(lots.size() == 1
                ? "O lote a seguir está vencendo:"
                : lots.size() + " lotes estão vencendo:");
        lots.forEach(lot -> body.append("\n- ").append(lot.sku())
                .append(" (lote ").append(lot.lotCode()).append("): vence em ").append(lot.expiryDate())
                .append(", saldo ").append(lot.quantity()));

        userRepository.findUsernamesByPermission(STOCK_MANAGE_PERMISSION)
                .forEach(username -> notificationUseCase.notify(username, NotificationType.SYSTEM,
                        title, body.toString()));
    }

    // ---------------------------------------------------------------------------------------
    // Kit pré-montado — itens descritivos, estoque do kit inteiro
    // ---------------------------------------------------------------------------------------

    @Override
    @Transactional(readOnly = true)
    public List<KitItem> listKitItems(String kitSku) {
        Product kit = requirePreAssembledKit(kitSku);
        return withCatalogNames(kitItemRepository.findByKitProductId(kit.id()));
    }

    @Override
    @Transactional
    public List<KitItem> replaceKitItems(String kitSku, List<KitItemCommand> items) {
        Product kit = requirePreAssembledKit(kitSku);
        if (items == null || items.isEmpty()) {
            throw new KitItemsEmptyException(kitSku);
        }
        List<KitItem> prepared = prepareKitItems(items);
        List<KitItem> saved = kitItemRepository.replaceAll(kit.id(), prepared);
        productRepository.save(kit.withPricing(kit.pricing().withCostPrice(sumKitItemsCost(saved))));
        return withCatalogNames(saved);
    }

    private Product requirePreAssembledKit(String kitSku) {
        Product kit = productRepository.findBySku(kitSku).orElseThrow(() -> new ProductNotFoundException(kitSku));
        if (!kit.isPreAssembledKit()) {
            throw new KitNotPreAssembledException(kitSku);
        }
        return kit;
    }

    /**
     * Valida e converte os itens: posição = índice na lista; categoria e marca, quando informadas,
     * precisam existir (404 como no produto). As regras de nome/quantidade/custo moram em {@link KitItem}.
     */
    private List<KitItem> prepareKitItems(List<KitItemCommand> items) {
        List<KitItem> prepared = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            KitItemCommand c = items.get(i);
            if (c.categoryId() != null) {
                categoryRepository.findById(c.categoryId())
                        .orElseThrow(() -> new CategoryNotFoundException(c.categoryId()));
            }
            if (c.brandId() != null) {
                brandRepository.findById(c.brandId()).orElseThrow(() -> new BrandNotFoundException(c.brandId()));
            }
            prepared.add(new KitItem(c.id(), null, c.name(), c.quantity(), c.unitCost(), c.categoryId(), null,
                    c.brandId(), null, blankToNull(c.description()), blankToNull(c.imageUrl()), i));
        }
        return prepared;
    }

    /** {@code Σ unitCost × quantity}; nulo se algum item não tiver custo (custo desconhecido, nunca zero). */
    private static BigDecimal sumKitItemsCost(List<KitItem> items) {
        BigDecimal total = BigDecimal.ZERO;
        for (KitItem item : items) {
            BigDecimal line = item.lineCost();
            if (line == null) {
                return null;
            }
            total = total.add(line);
        }
        return total;
    }

    private List<KitItem> withCatalogNames(List<KitItem> items) {
        return items.stream().map(item -> item.withNames(
                item.categoryId() == null ? null
                        : categoryRepository.findById(item.categoryId()).map(Category::name).orElse(null),
                item.brandId() == null ? null
                        : brandRepository.findById(item.brandId()).map(Brand::name).orElse(null)))
                .toList();
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.strip();
    }

    // ---------------------------------------------------------------------------------------
    // Kits (EST-F015) — virtuais, de um nível só (§2.10 do plano)
    // ---------------------------------------------------------------------------------------

    @Override
    @Transactional
    public Product defineKitRecipe(String kitSku, List<KitComponentCommand> components) {
        // findBySku, não findByAnySku: kit é sempre SKU pai, nunca uma variação.
        Product kit = productRepository.findBySku(kitSku)
                .orElseThrow(() -> new ProductNotFoundException(kitSku));
        if (kit.isPreAssembledKit()) {
            throw KitPreAssembledNoRecipeException.onExisting(kitSku);
        }
        // EST-F055 — item do salão não é vendido, então não vira kit.
        if (kit.isUsoSalao()) {
            throw new ProductTypeChangeInvalidException(kitSku, kit.type(), ProductType.KIT);
        }
        if (components == null || components.isEmpty()) {
            throw new EmptyKitRecipeException(kitSku);
        }
        // Kit e variações são mutuamente exclusivos: não há endpoint para adicionar variação
        // depois da criação (ver Product.withDetails), então checar aqui, na promoção, fecha o
        // espaço todo com uma linha só.
        if (!kit.variants().isEmpty()) {
            throw new KitHasVariantsException(kitSku);
        }
        // Sustenta a invariante de um nível só contra a porta dos fundos: sem isto, promover a
        // KIT um SKU que já é componente de outro kit criaria kit-dentro-de-kit sem nunca passar
        // pela checagem "componente precisa ser SIMPLES", que só roda no sentido contrário.
        if (kitComponentRepository.isUsedAsComponent(kitSku)) {
            throw new KitComponentAlreadyInUseException(kitSku);
        }

        List<KitComponent> recipe = validateAndBuildComponents(kitSku, components);

        kitComponentRepository.replaceRecipe(kitSku, recipe);
        return productRepository.save(kit.withType(ProductType.KIT));
    }

    /**
     * Valida cada linha da receita e monta a lista de {@link KitComponent} — reaproveitado tanto
     * por {@link #defineKitRecipe} (promoção via PUT) quanto pela criação atômica de kit em
     * {@link #createProduct}. Não valida receita vazia nem invariantes do PRÓPRIO kit (variações,
     * já-é-componente) — isso cada chamador decide no seu contexto, porque um kit recém-criado
     * nunca tem variações e nunca pode já ser componente de outro (SKU não existia até agora).
     */
    private List<KitComponent> validateAndBuildComponents(String kitSku, List<KitComponentCommand> components) {
        Set<String> seen = new LinkedHashSet<>();
        List<KitComponent> recipe = new ArrayList<>();
        for (KitComponentCommand command : components) {
            String componentSku = command.componentSku();
            if (componentSku.equals(kitSku)) {
                throw new KitSelfReferenceException(kitSku);
            }
            if (!seen.add(componentSku)) {
                throw new DuplicateKitComponentException(kitSku, componentSku);
            }
            Product component = productRepository.findByAnySku(componentSku)
                    .orElseThrow(() -> new ProductNotFoundException(componentSku));
            // EST-F055 — componente é SIMPLES: nem kit nem item do salão.
            if (component.type() != ProductType.SIMPLES) {
                throw new KitComponentNotSimpleException(kitSku, componentSku, component.type());
            }
            if (!component.kitComponentEligible()) {
                throw new KitComponentNotEligibleException(kitSku, componentSku);
            }
            if (component.isArchived()) {
                throw new ProductArchivedException(componentSku);
            }
            // EST-F054 — rascunho também não entra: não é mercadoria publicada.
            if (!component.active() || component.isDraft()) {
                throw new KitComponentInactiveException(kitSku, componentSku);
            }
            recipe.add(KitComponent.create(kitSku, componentSku, command.quantity()));
        }
        return recipe;
    }

    @Override
    @Transactional(readOnly = true)
    public List<KitComponent> getKitRecipe(String kitSku) {
        // Confirma que o SKU existe antes de devolver lista vazia — SKU desconhecido é 404, SKU
        // que existe mas nunca foi kit é lista vazia. Duas coisas diferentes.
        productRepository.findBySku(kitSku).orElseThrow(() -> new ProductNotFoundException(kitSku));
        return kitComponentRepository.findByKitSku(kitSku);
    }

    /**
     * Cruza {@link #getKitRecipe} com o catálogo para trazer nome/imagem/preço/status de cada
     * componente (Bloco 3.3) — defensivo contra componente ausente (não deveria acontecer, já que
     * {@code defineKitRecipe}/{@code createProduct} validam existência antes de gravar, mas segue
     * o mesmo estilo defensivo de {@link #derivedKitBalance}).
     */
    @Override
    @Transactional(readOnly = true)
    public List<KitComponentDetail> getKitRecipeDetailed(String kitSku) {
        return getKitRecipe(kitSku).stream().map(component -> {
            Product componentProduct = productRepository.findByAnySku(component.componentSku()).orElse(null);
            return new KitComponentDetail(component.componentSku(), component.quantity(),
                    componentProduct == null ? null : componentProduct.name(),
                    componentProduct == null ? null : componentProduct.imageUrl(),
                    componentProduct == null ? null : componentProduct.pricing().salePrice(),
                    componentProduct != null && componentProduct.active());
        }).toList();
    }

    @Override
    @Transactional
    public Product clearKitRecipe(String kitSku) {
        Product kit = productRepository.findBySku(kitSku).orElseThrow(() -> new ProductNotFoundException(kitSku));
        if (!kit.isKit()) {
            return kit;
        }
        if (kit.isPreAssembledKit()) {
            throw KitPreAssembledNoRecipeException.onExisting(kitSku);
        }
        kitComponentRepository.replaceRecipe(kitSku, List.of());
        return productRepository.save(kit.withType(ProductType.SIMPLES));
    }

    private StockReservation releaseInternal(StockReservation reservation) {
        devolveReservedQuantity(reservation);
        return reservation.released();
    }

    /**
     * Devolve a quantidade ao disponível sem tocar no físico — nada entrou nem saiu da prateleira,
     * então <b>não</b> gera {@link StockMovement}. Registrar uma movimentação aqui inflaria o ledger
     * com entradas de mercadoria que nunca se moveu.
     */
    private void devolveReservedQuantity(StockReservation reservation) {
        stockBalanceRepository.findBySkuAndWarehouseId(reservation.sku(), reservation.warehouseId())
                .ifPresent(balance -> stockBalanceRepository.save(
                        balance.releaseReservation(reservation.quantity())));
    }

    private StockReservation requireActiveReservation(Long reservationId) {
        StockReservation reservation = stockReservationRepository.findById(reservationId)
                .orElseThrow(() -> new StockReservationNotFoundException(reservationId));
        if (!reservation.isActive()) {
            throw new StockReservationNotActiveException(reservationId, reservation.status());
        }
        return reservation;
    }

    private Warehouse requireWarehouse(String warehouseCode) {
        return warehouseRepository.findByCode(warehouseCode)
                .orElseThrow(() -> new WarehouseNotFoundException(warehouseCode));
    }

    private StockCount requireOpenStockCount(Long stockCountId) {
        StockCount count = stockCountRepository.findById(stockCountId)
                .orElseThrow(() -> new StockCountNotFoundException(stockCountId));
        if (!count.isOpen()) {
            throw new StockCountNotOpenException(stockCountId, count.status());
        }
        return count;
    }

    /**
     * Barra SKU que não existe no catálogo antes de qualquer escrita. Sem isso — e não há FK de
     * {@code stock_balance}/{@code stock_movement} para {@code product} — um SKU digitado errado
     * vindo do PDV ou de Compras cria saldo e ledger órfãos silenciosamente.
     */
    private void requireKnownSku(String sku) {
        if (!productRepository.existsBySku(sku)) {
            throw new ProductNotFoundException(sku);
        }
    }

    /**
     * Produto ou depósito desativado recusa <b>entrada</b> de estoque (EST-F018), seja ela manual
     * ou vinda de um recebimento de Compras.
     *
     * <p>Só {@code ENTRADA} é barrada. {@code SAIDA} continua livre de propósito — desativar
     * significa "não reponho mais", e bloquear a saída deixaria preso o saldo que ainda existe na
     * prateleira. {@code AJUSTE} também passa: é o caminho de correção de inventário, e um
     * produto desativado com contagem errada precisa poder ser acertado.</p>
     *
     * <p>Produto arquivado (EST-F054) <b>não</b> é barrado aqui: estorno de venda e transferência
     * também chegam como {@code ENTRADA} e precisam continuar. A recusa dele mora em
     * {@link #requireNotArchived}, chamada só pelas entradas de origem externa.</p>
     */
    private void requireActiveForInbound(String sku, Warehouse warehouse, MovementType type) {
        if (type != MovementType.ENTRADA) {
            return;
        }
        if (!warehouse.active()) {
            throw new InactiveWarehouseException(warehouse.code());
        }
        if (!productRepository.isSkuActive(sku)) {
            throw new InactiveProductException(sku);
        }
    }

    /**
     * Acumula o alerta em vez de enviá-lo na hora. Uma venda que derruba N SKUs abaixo do mínimo
     * registra N alertas, mas gera <b>uma</b> notificação por destinatário, despachada depois do
     * commit — nem a transação de venda espera o envio, nem alguém é avisado sobre uma venda que
     * acabou revertida.
     */
    private void notifyIfBelowReorderPoint(StockBalance balance) {
        // Compara contra o DISPONÍVEL, não o físico (EST-F021): unidade reservada para um pedido
        // online não está à venda, e esperar o despacho para avisar atrasaria a reposição em todo o
        // tempo de separação. Enquanto não houver reserva, disponível == físico e o comportamento
        // anterior fica idêntico.
        BigDecimal available = balance.availableQuantity();
        // EST-F054 — baixa do que sobrou de um produto arquivado não pede reposição. O isArchived
        // só roda quando o saldo de fato caiu abaixo do ponto, não em toda movimentação.
        reorderPointRepository.findBySkuAndWarehouseId(balance.sku(), balance.warehouseId())
                .filter(reorderPoint -> reorderPoint.isAtOrBelow(available))
                .filter(reorderPoint -> !productRepository.isArchived(balance.sku()))
                // V222 — produto em teste dispensa o mínimo até a decisão do teste.
                .filter(reorderPoint -> !emTeste(balance.sku()))
                .ifPresent(reorderPoint -> afterCommitExecutor.accumulate(REORDER_ALERT_BATCH,
                        new ReorderAlert(balance.sku(), available, reorderPoint.minQuantity()),
                        this::dispatchReorderAlerts));
    }

    /** O SKU (do pai ou de uma variação) é de produto em teste. */
    private boolean emTeste(String sku) {
        return productRepository.findByAnySku(sku)
                .flatMap(product -> productRepository.findTestProduct(product.sku()))
                .orElse(false);
    }

    private void dispatchReorderAlerts(List<ReorderAlert> alerts) {
        // O mesmo SKU pode aparecer mais de uma vez na operação (dois itens do mesmo produto na
        // venda); vale o último saldo observado.
        Map<String, ReorderAlert> bySku = new LinkedHashMap<>();
        alerts.forEach(alert -> bySku.put(alert.sku(), alert));

        String title = "Estoque abaixo do ponto de reposição";
        StringBuilder body = new StringBuilder(bySku.size() == 1
                ? "O SKU a seguir está abaixo do ponto de reposição:"
                : bySku.size() + " SKUs estão abaixo do ponto de reposição:");
        bySku.values().forEach(alert -> body.append("\n- ").append(alert.sku())
                .append(": saldo ").append(alert.quantity())
                .append(", mínimo ").append(alert.minQuantity()));

        userRepository.findUsernamesByPermission(STOCK_MANAGE_PERMISSION)
                .forEach(username -> notificationUseCase.notify(username, NotificationType.SYSTEM,
                        title, body.toString()));
        emailReorderAlerts(bySku.values());
        publishReorderEvents(bySku.values());
    }

    /**
     * Um {@code STOCK_BELOW_REORDER_POINT} por SKU — dispara as automações de ESTOQUE_BAIXO. Já
     * estamos depois do commit (callback do {@code afterCommitExecutor}).
     */
    private void publishReorderEvents(Collection<ReorderAlert> alerts) {
        alerts.forEach(alert -> {
            try {
                auditEvents.publish(AuditEvent.of(AuditEvent.EventType.STOCK_BELOW_REORDER_POINT, "system", Map.of(
                        "sku", alert.sku(),
                        "disponivel", alert.quantity(),
                        "minimo", alert.minQuantity())));
            } catch (Exception ex) {
                log.warn("estoque.reorder-alert.event.failed sku={} error={}", alert.sku(), ex.getMessage());
            }
        });
    }

    /**
     * O mesmo lote de alertas, por e-mail, para quem cuida do estoque — um e-mail por operação, não
     * por SKU. Falha no e-mail não pode desfazer o aviso in-app, que já saiu.
     */
    private void emailReorderAlerts(Collection<ReorderAlert> alerts) {
        try {
            List<NotificationEmail.Row> rows = alerts.stream()
                    .map(alert -> productRepository.findBySku(alert.sku())
                            .map(product -> product.name() + " (" + alert.sku() + ")")
                            .map(label -> NotificationEmail.Row.of(label, reorderValue(alert)))
                            .orElseGet(() -> NotificationEmail.Row.of(alert.sku(), reorderValue(alert))))
                    .toList();
            String subject = rows.size() == 1
                    ? rows.get(0).label() + " chegou ao ponto de reposição"
                    : rows.size() + " produtos chegaram ao ponto de reposição";
            managerNotifications.emailPermission(STOCK_MANAGE_PERMISSION, NotificationType.ESTOQUE,
                    NotificationEmail.builder("estoque.reposicao", subject)
                            .tone(NotificationEmail.Tone.WARNING)
                            .intro("O disponível ficou abaixo do mínimo cadastrado. Hora de repor.")
                            .section("Repor", rows)
                            .action("Abrir estoque", "/app/estoque")
                            .build());
        } catch (Exception ex) {
            log.warn("estoque.reorder-alert.email.failed error={}", ex.getMessage());
        }
    }

    private static String reorderValue(ReorderAlert alert) {
        return "disponível " + alert.quantity().stripTrailingZeros().toPlainString()
                + " · mínimo " + alert.minQuantity().stripTrailingZeros().toPlainString();
    }

    /**
     * Fotografa o {@code buildableQuantity} de todo kit que usa {@code componentSku} na receita,
     * ANTES de uma mutação de saldo (Bloco 1.2) — só para esses kits, não o catálogo inteiro, para
     * o custo desta checagem ficar proporcional a "quantos kits dependem deste SKU", não a
     * "quantos kits existem".
     */
    private Map<String, BigDecimal> kitBuildableSnapshot(String componentSku, Long warehouseId) {
        List<String> kitSkus = kitComponentRepository.findKitSkusByComponentSku(componentSku);
        if (kitSkus.isEmpty()) {
            return Map.of();
        }
        Map<String, BigDecimal> snapshot = new LinkedHashMap<>();
        for (String kitSku : kitSkus) {
            productRepository.findBySku(kitSku)
                    .ifPresent(kit -> snapshot.put(kitSku, derivedKitBalance(kit, warehouseId).quantity()));
        }
        return snapshot;
    }

    /**
     * Compara o snapshot capturado por {@link #kitBuildableSnapshot} (ANTES da mutação) contra o
     * {@code buildableQuantity} ATUAL (depois de salvo) e notifica só quem transicionou de
     * {@code >0} para {@code 0} — não em toda movimentação, senão o sino de notificações vira
     * ruído (Bloco 1.2).
     */
    private void notifyIfKitsNewlyBlocked(Map<String, BigDecimal> buildableBefore, Long warehouseId) {
        buildableBefore.forEach((kitSku, before) -> {
            if (before.signum() <= 0) {
                return;
            }
            productRepository.findBySku(kitSku).ifPresent(kit -> {
                BigDecimal after = derivedKitBalance(kit, warehouseId).quantity();
                if (after.signum() == 0) {
                    afterCommitExecutor.accumulate(KIT_BLOCKED_ALERT_BATCH,
                            new KitBlockedAlert(kitSku, kit.name()), this::dispatchKitBlockedAlerts);
                }
            });
        });
    }

    private void dispatchKitBlockedAlerts(List<KitBlockedAlert> alerts) {
        Map<String, KitBlockedAlert> byKit = new LinkedHashMap<>();
        alerts.forEach(alert -> byKit.put(alert.kitSku(), alert));

        String title = byKit.size() == 1 ? "Kit sem componente disponível"
                : byKit.size() + " kits sem componente disponível";
        StringBuilder body = new StringBuilder(byKit.size() == 1
                ? "O kit a seguir não pode ser montado no momento:"
                : "Os kits a seguir não podem ser montados no momento:");
        byKit.values().forEach(alert -> body.append("\n- ").append(alert.kitName())
                .append(" (").append(alert.kitSku()).append(")"));

        String targetUrl = byKit.size() == 1
                ? "/app/estoque/kits/" + byKit.values().iterator().next().kitSku()
                : "/app/estoque/kits?blocked=true";

        userRepository.findUsernamesByPermission(STOCK_MANAGE_PERMISSION)
                .forEach(username -> notificationUseCase.notify(username, NotificationType.ESTOQUE,
                        title, body.toString(), targetUrl));
    }
}
