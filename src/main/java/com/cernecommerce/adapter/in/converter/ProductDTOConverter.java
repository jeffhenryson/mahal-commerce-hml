package com.cernecommerce.adapter.in.converter;

import com.cernecommerce.core.ports.in.EstoqueUseCase;
import com.cernecommerce.adapter.in.dtos.request.KitItemRequest;
import com.cernecommerce.adapter.in.dtos.response.KitItemPublicResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.KitItemResponseDTO;
import com.cernecommerce.core.domain.model.estoque.KitItem;
import com.cernecommerce.adapter.in.dtos.request.KitComponentRequest;
import com.cernecommerce.adapter.in.dtos.request.KitRecipeRequest;
import com.cernecommerce.adapter.in.dtos.request.PricingRequest;
import com.cernecommerce.adapter.in.dtos.request.ProductAttributeRequest;
import com.cernecommerce.adapter.in.dtos.request.ProductVariantRequest;
import com.cernecommerce.adapter.in.dtos.response.EstoqueSummaryResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.KitAvailabilityResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.KitComponentAvailabilityResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.KitComponentResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.LotIntegrityMismatchResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.PricingResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.ProductAttributeResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.ProductResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.ProductVariantResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.StockLotResponseDTO;
import com.cernecommerce.core.domain.model.estoque.EstoqueSummary;
import com.cernecommerce.core.domain.model.estoque.KitAvailability;
import com.cernecommerce.core.domain.model.estoque.KitComponent;
import com.cernecommerce.core.domain.model.estoque.KitComponentAvailability;
import com.cernecommerce.core.domain.model.estoque.KitComponentDetail;
import com.cernecommerce.core.domain.model.estoque.LotIntegrityMismatch;
import com.cernecommerce.core.domain.model.estoque.Pricing;
import com.cernecommerce.core.domain.model.estoque.Product;
import com.cernecommerce.core.domain.model.estoque.ProductAttribute;
import com.cernecommerce.core.domain.model.estoque.ProductVariant;
import com.cernecommerce.core.domain.model.estoque.StockLot;
import com.cernecommerce.core.ports.in.EstoqueUseCase.KitComponentCommand;

import java.util.List;

public class ProductDTOConverter {

    public List<ProductVariant> toVariants(List<ProductVariantRequest> requests) {
        if (requests == null) {
            return List.of();
        }
        return requests.stream()
                .map(r -> ProductVariant.create(r.getSku(), toAttributes(r.getAttributes()),
                        toPricing(r.getPricing()), r.getBarcode()).withImageUrl(r.getImageUrl()))
                .toList();
    }

    /**
     * Converte atributos do request. Usado tanto para os da variação quanto para os do próprio
     * produto — é o mesmo DTO e o mesmo tipo de domínio, só muda onde ficam pendurados.
     *
     * <p>Público porque o controller precisa distinguir "não veio" de "veio vazio" no PATCH: aqui
     * ausência vira lista vazia, e quem precisa do {@code null} de "não mexer" trata antes de
     * chamar.</p>
     */
    public List<ProductAttribute> toAttributes(List<ProductAttributeRequest> requests) {
        if (requests == null) {
            return List.of();
        }
        return requests.stream()
                .map(r -> new ProductAttribute(r.getType(), r.getValue()))
                .toList();
    }

    /**
     * Converte o bloco de precificação do request (EST-F019). Retorna {@code null} quando o
     * bloco não veio — e é justamente esse {@code null} que o {@code updateProduct} lê como
     * "não mexer no preço".
     */
    public Pricing toPricing(PricingRequest request) {
        if (request == null) {
            return null;
        }
        return Pricing.of(request.getCostPrice(), request.getMarkupPercent(), request.getSalePrice(),
                request.getOriginalPrice(), request.getCauseAmount());
    }

    /** Item da lista do catálogo no servidor: o produto e os campos calculados (PROMPT_BACKEND_CATALOGO_LISTA §2). */
    public ProductResponseDTO toResponse(com.cernecommerce.core.domain.model.estoque.CatalogoItem item) {
        ProductResponseDTO dto = toResponse(item.product());
        com.cernecommerce.core.domain.model.estoque.CatalogoMetricas m = item.metricas();
        dto.setTestProduct(m.testProduct());
        dto.setEstoqueAtual(m.estoqueAtual());
        dto.setVendidosPeriodo(m.vendidosPeriodo());
        dto.setVendidosPeriodoAnterior(m.vendidosPeriodoAnterior());
        dto.setFaturamentoPeriodo(m.faturamentoPeriodo());
        dto.setUltimaVendaEm(m.ultimaVendaEm());
        dto.setCoberturaDias(m.coberturaDias());
        dto.setLucroUnidade(m.lucroUnidade());
        dto.setValorEstoque(m.valorEstoque());
        dto.setCreatedAt(m.createdAt());
        dto.setUpdatedAt(m.updatedAt());
        dto.setBusca(toResponse(m.busca()));
        return dto;
    }

    private com.cernecommerce.adapter.in.dtos.response.BuscaProdutoResponseDTO toResponse(
            com.cernecommerce.core.domain.model.estoque.busca.BuscaDoItem busca) {
        if (busca == null) {
            return null;
        }
        var v = busca.variacaoCasada();
        return new com.cernecommerce.adapter.in.dtos.response.BuscaProdutoResponseDTO(busca.nota(),
                v == null ? null : new com.cernecommerce.adapter.in.dtos.response.BuscaProdutoResponseDTO
                        .VariacaoCasadaResponseDTO(v.sku(), v.rotulo(), v.estoque()),
                busca.termosCasados());
    }

    public ProductResponseDTO toResponse(Product product) {
        ProductResponseDTO dto = new ProductResponseDTO();
        dto.setId(product.id());
        dto.setSku(product.sku());
        dto.setName(product.name());
        dto.setCategory(product.category());
        dto.setCategoryId(product.categoryId());
        dto.setBrand(product.brand());
        dto.setBrandId(product.brandId());
        dto.setImageUrl(product.imageUrl());
        dto.setOnSale(product.onSale());
        dto.setSuperPromo(product.superPromo());
        dto.setDescription(product.description());
        dto.setVideoUrl(product.videoUrl());
        dto.setImages(product.images());
        dto.setAttributes(product.attributes().stream().map(this::toResponse).toList());
        dto.setActive(product.active());
        dto.setVariants(product.variants().stream().map(variant -> {
            ProductVariantResponseDTO variantDto = toResponse(variant);
            var flags = product.sessionFlagsFor(variant.sku());
            variantDto.setSessionCompraEssencia(flags.compraEssencia());
            variantDto.setSessionItensPessoais(flags.itensPessoais());
            variantDto.setSessionPromoEssencia(flags.promoEssencia());
            variantDto.setAutoReplace(product.autoReplace());
            variantDto.setAutoReplaceLimit(product.autoReplaceLimit());
            return variantDto;
        }).toList());
        dto.setPricing(toResponse(product.pricing()));
        dto.setType(product.type().name());
        dto.setKitMode(product.kitMode() == null ? null : product.kitMode().name());
        dto.setLotTracked(product.lotTracked());
        dto.setParentSellable(product.parentSellable());
        dto.setBarcode(product.barcode());
        dto.setUnit(product.unit().name());
        dto.setSampleProduct(product.sampleProduct());
        dto.setKitComponentEligible(product.kitComponentEligible());
        dto.setVisibleInPos(product.visibleInPos());
        dto.setVisibleInMarketplace(product.visibleInMarketplace());
        dto.setAvailableForTable(product.availableForTable());
        dto.setSessionProduct(product.sessionProduct());
        dto.setSessionsPerUnit(product.sessionsPerUnit());
        dto.setAutoReplace(product.autoReplace());
        dto.setAutoReplaceLimit(product.autoReplaceLimit());
        dto.setOpenRoshPrice(product.openRoshPrice());
        dto.setSessionTierId(product.sessionTierId());
        dto.setSessionCompraEssencia(product.sessionFlags().compraEssencia());
        dto.setSessionItensPessoais(product.sessionFlags().itensPessoais());
        dto.setSessionPromoEssencia(product.sessionFlags().promoEssencia());
        dto.setStatus(product.status().name());
        return dto;
    }

    /** Converte a receita do request (EST-F015) no comando que o use case espera. */
    /** {@code null} propaga como {@code null}; posição = índice na lista. */
    public List<EstoqueUseCase.KitItemCommand> toKitItemCommands(List<KitItemRequest> items) {
        if (items == null) {
            return null;
        }
        return items.stream()
                .map(i -> new EstoqueUseCase.KitItemCommand(i.getId(), i.getName(), i.getQuantity(), i.getUnitCost(),
                        i.getCategoryId(), i.getBrandId(), i.getDescription(), i.getImageUrl()))
                .toList();
    }

    public KitItemResponseDTO toKitItemResponse(KitItem item) {
        KitItemResponseDTO dto = new KitItemResponseDTO();
        dto.setId(item.id());
        dto.setName(item.name());
        dto.setQuantity(item.quantity());
        dto.setUnitCost(item.unitCost());
        dto.setCategoryId(item.categoryId());
        dto.setCategoryName(item.categoryName());
        dto.setBrandId(item.brandId());
        dto.setBrandName(item.brandName());
        dto.setDescription(item.description());
        dto.setImageUrl(item.imageUrl());
        return dto;
    }

    public KitItemPublicResponseDTO toKitItemPublicResponse(KitItem item) {
        KitItemPublicResponseDTO dto = new KitItemPublicResponseDTO();
        dto.setName(item.name());
        dto.setQuantity(item.quantity());
        dto.setCategoryName(item.categoryName());
        dto.setBrandName(item.brandName());
        dto.setDescription(item.description());
        dto.setImageUrl(item.imageUrl());
        return dto;
    }

    public List<KitComponentCommand> toKitComponentCommands(KitRecipeRequest request) {
        return toKitComponentCommands(request.getComponents());
    }

    /**
     * Mesma conversão, para a receita opcional embutida em {@link ProductRequest#getComponents()}
     * (criação atômica de kit). {@code null} propaga como {@code null} — distinto de lista vazia:
     * ausência significa "kit nasce sem receita" (comportamento anterior preservado).
     */
    public List<KitComponentCommand> toKitComponentCommands(List<KitComponentRequest> components) {
        if (components == null) {
            return null;
        }
        return components.stream()
                .map(c -> new KitComponentCommand(c.getComponentSku(), c.getQuantity()))
                .toList();
    }

    public KitComponentResponseDTO toKitComponentResponse(KitComponent component) {
        KitComponentResponseDTO dto = new KitComponentResponseDTO();
        dto.setComponentSku(component.componentSku());
        dto.setQuantity(component.quantity());
        return dto;
    }

    /** Mesmo DTO, com os dados de catálogo do componente já embutidos (Bloco 3.3). */
    public KitComponentResponseDTO toKitComponentResponse(KitComponentDetail detail) {
        KitComponentResponseDTO dto = new KitComponentResponseDTO();
        dto.setComponentSku(detail.componentSku());
        dto.setQuantity(detail.quantity());
        dto.setComponentName(detail.componentName());
        dto.setComponentImageUrl(detail.componentImageUrl());
        dto.setUnitPrice(detail.unitPrice());
        dto.setComponentActive(detail.componentActive());
        return dto;
    }

    /** Bloco 1.1 — disponibilidade de montagem de um kit num depósito. */
    public KitAvailabilityResponseDTO toKitAvailabilityResponse(KitAvailability availability) {
        KitAvailabilityResponseDTO dto = new KitAvailabilityResponseDTO();
        dto.setSku(availability.kitSku());
        dto.setName(availability.kitName());
        dto.setBuildableQuantity(availability.buildableQuantity());
        dto.setBlocked(availability.blocked());
        dto.setComponents(availability.components().stream().map(this::toResponse).toList());
        return dto;
    }

    private KitComponentAvailabilityResponseDTO toResponse(KitComponentAvailability availability) {
        KitComponentAvailabilityResponseDTO dto = new KitComponentAvailabilityResponseDTO();
        dto.setComponentSku(availability.componentSku());
        dto.setQuantity(availability.recipeQuantity());
        dto.setAvailableQuantity(availability.availableQuantity());
        dto.setBuildableQuantity(availability.buildableQuantity());
        return dto;
    }

    /** Serializa a precificação com os derivados já calculados pelo domínio. */
    public PricingResponseDTO toResponse(Pricing pricing) {
        PricingResponseDTO dto = new PricingResponseDTO();
        dto.setCostPrice(pricing.costPrice());
        dto.setMarkupPercent(pricing.markupPercent());
        dto.setSalePrice(pricing.salePrice());
        dto.setSuggestedPrice(pricing.suggestedPrice());
        dto.setEffectivePrice(pricing.effectivePrice());
        dto.setMarginAmount(pricing.marginAmount());
        dto.setMarginPercent(pricing.marginPercent());
        dto.setEffectiveMarkupPercent(pricing.effectiveMarkupPercent());
        dto.setPriced(pricing.isPriced());
        dto.setBelowCost(pricing.isBelowCost());
        dto.setOriginalPrice(pricing.originalPrice());
        dto.setHasDiscount(pricing.hasDiscount());
        dto.setDiscountPercent(pricing.discountPercent());
        dto.setCauseAmount(pricing.causeAmount());
        return dto;
    }

    private ProductVariantResponseDTO toResponse(ProductVariant variant) {
        ProductVariantResponseDTO dto = new ProductVariantResponseDTO();
        dto.setId(variant.id());
        dto.setSku(variant.sku());
        dto.setActive(variant.active());
        dto.setAttributes(variant.attributes().stream().map(this::toResponse).toList());
        // Nulo quando a variação herda do pai — a ausência do bloco é o que sinaliza a herança.
        dto.setPricing(variant.pricing() == null ? null : toResponse(variant.pricing()));
        dto.setBarcode(variant.barcode());
        dto.setImageUrl(variant.imageUrl());
        return dto;
    }

    private ProductAttributeResponseDTO toResponse(ProductAttribute attribute) {
        ProductAttributeResponseDTO dto = new ProductAttributeResponseDTO();
        dto.setType(attribute.type());
        dto.setValue(attribute.value());
        return dto;
    }

    /**
     * @param warehouseCode resolvido pelo controller — o domínio guarda {@code warehouseId}, e a
     *        API fala em código de depósito em toda parte (EST-F008)
     */
    public StockLotResponseDTO toResponse(StockLot lot, String warehouseCode) {
        StockLotResponseDTO dto = new StockLotResponseDTO();
        dto.setId(lot.id());
        dto.setSku(lot.sku());
        dto.setWarehouseCode(warehouseCode);
        dto.setLotCode(lot.lotCode());
        dto.setExpiryDate(lot.expiryDate());
        dto.setQuantity(lot.quantity());
        dto.setAlertedAt(lot.alertedAt());
        return dto;
    }

    public EstoqueSummaryResponseDTO toResponse(EstoqueSummary summary) {
        EstoqueSummaryResponseDTO dto = new EstoqueSummaryResponseDTO();
        dto.setTotalProdutos(summary.totalProdutos());
        dto.setTotalVariantes(summary.totalVariantes());
        dto.setValorEstoqueCusto(summary.valorEstoqueCusto());
        dto.setAlertasCriticos(summary.alertasCriticos());
        dto.setAlertasAtencao(summary.alertasAtencao());
        if (summary.categoriaComMaisProdutos() != null) {
            EstoqueSummaryResponseDTO.CategoriaComMaisProdutosDTO categoria =
                    new EstoqueSummaryResponseDTO.CategoriaComMaisProdutosDTO();
            categoria.setNome(summary.categoriaComMaisProdutos().name());
            categoria.setQuantidade(summary.categoriaComMaisProdutos().count());
            dto.setCategoriaComMaisProdutos(categoria);
        }
        dto.setTotalItensSalao(summary.totalItensSalao());
        return dto;
    }

    public LotIntegrityMismatchResponseDTO toResponse(LotIntegrityMismatch mismatch) {
        LotIntegrityMismatchResponseDTO dto = new LotIntegrityMismatchResponseDTO();
        dto.setSku(mismatch.sku());
        dto.setWarehouseCode(mismatch.warehouseCode());
        dto.setBalanceQuantity(mismatch.balanceQuantity());
        dto.setLotsTotal(mismatch.lotsTotal());
        dto.setDifference(mismatch.difference());
        return dto;
    }
}
