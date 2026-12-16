package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.estoque.InvalidCatalogFilterException;
import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.SortDirection;
import com.cernecommerce.core.domain.model.config.SystemConfig;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta;
import com.cernecommerce.core.domain.model.estoque.CatalogoItem;
import com.cernecommerce.core.domain.model.estoque.CatalogoPagina;
import com.cernecommerce.core.domain.model.estoque.busca.CasamentoDaBusca;
import com.cernecommerce.core.domain.model.estoque.CatalogoMetricas;
import com.cernecommerce.core.domain.model.estoque.Product;
import com.cernecommerce.core.domain.model.estoque.ProductSortField;
import com.cernecommerce.core.domain.model.estoque.Warehouse;
import com.cernecommerce.core.domain.model.loja.DiaComercial;
import com.cernecommerce.core.domain.model.loja.HorarioLoja;
import com.cernecommerce.core.ports.in.CatalogoListaUseCase;
import com.cernecommerce.core.ports.out.SystemConfigPort;
import com.cernecommerce.core.ports.out.compras.SupplierRepository;
import com.cernecommerce.core.ports.out.estoque.CatalogoListaQuery;
import com.cernecommerce.core.ports.out.estoque.ProductRepository;
import com.cernecommerce.core.ports.out.estoque.WarehouseRepository;
import com.cernecommerce.core.ports.out.loja.HorarioLojaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Lista do catálogo no servidor (PROMPT_BACKEND_CATALOGO_LISTA). Resolve o que depende de configuração
 * (armazém padrão, virada do dia, limite de margem baixa), pede a página a {@link CatalogoListaQuery} e
 * junta os campos calculados aos produtos.
 */
public class CatalogoListaService implements CatalogoListaUseCase {

    /** Mesma chave de {@code EstoqueService.getDefaultWarehouse}. */
    static final String DEFAULT_WAREHOUSE_CONFIG_KEY = "estoque.warehouse.default-code";
    /** V221 — limite do filtro "Margem baixa" (Configurações › Precificação). */
    static final String MARGEM_BAIXA_CONFIG_KEY = "precificacao.margem.baixa-percent";
    /** O mesmo {@code MARGEM_LIMITES.baixa} do front, se a chave sumir. */
    static final BigDecimal MARGEM_BAIXA_PADRAO = new BigDecimal("20");

    private final CatalogoListaQuery query;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final SupplierRepository supplierRepository;
    private final SystemConfigPort systemConfig;
    private final HorarioLojaRepository horarioLojaRepository;
    private final Clock clock;
    /** Fatia D da busca: nulo (testes antigos) é busca sem sinônimos. */
    private final com.cernecommerce.core.ports.out.estoque.SinonimoBuscaRepository sinonimoRepository;

    public CatalogoListaService(CatalogoListaQuery query, ProductRepository productRepository,
            WarehouseRepository warehouseRepository, SupplierRepository supplierRepository,
            SystemConfigPort systemConfig, HorarioLojaRepository horarioLojaRepository, Clock clock) {
        this(query, productRepository, warehouseRepository, supplierRepository, systemConfig, horarioLojaRepository,
                clock, null);
    }

    public CatalogoListaService(CatalogoListaQuery query, ProductRepository productRepository,
            WarehouseRepository warehouseRepository, SupplierRepository supplierRepository,
            SystemConfigPort systemConfig, HorarioLojaRepository horarioLojaRepository, Clock clock,
            com.cernecommerce.core.ports.out.estoque.SinonimoBuscaRepository sinonimoRepository) {
        this.sinonimoRepository = sinonimoRepository;
        this.query = query;
        this.productRepository = productRepository;
        this.warehouseRepository = warehouseRepository;
        this.supplierRepository = supplierRepository;
        this.systemConfig = systemConfig;
        this.horarioLojaRepository = horarioLojaRepository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public CatalogoPagina listar(CatalogoConsulta consulta, int page, int size, ProductSortField sort,
            SortDirection direction) {
        if (consulta.fornecedorId() != null && supplierRepository.findById(consulta.fornecedorId()).isEmpty()) {
            throw new InvalidCatalogFilterException("fornecedorId", "fornecedor " + consulta.fornecedorId()
                    + " não existe");
        }
        DiaComercial dia = diaComercial();

        Instant vendasDe = null;
        Instant vendasAte = null;
        Instant anteriorDe = null;
        int dias = 0;
        if (consulta.temJanela()) {
            if (consulta.vendasAte().isBefore(consulta.vendasDe())) {
                throw new InvalidCatalogFilterException("vendasAte", "vem antes de vendasDe");
            }
            dias = (int) ChronoUnit.DAYS.between(consulta.vendasDe(), consulta.vendasAte()) + 1;
            vendasDe = dia.inicio(consulta.vendasDe());
            vendasAte = dia.inicio(consulta.vendasAte().plusDays(1));
            anteriorDe = dia.inicio(consulta.vendasDe().minusDays(dias));
        }

        CatalogoListaQuery.Pedido pedido = new CatalogoListaQuery.Pedido(
                consulta,
                armazemId(consulta.warehouseCode()),
                vendasDe, vendasAte, anteriorDe, dias,
                inicio(dia, consulta.cadastradoDe()),
                fimExclusivo(dia, consulta.cadastradoAte()),
                inicio(dia, consulta.ultimaVendaDe()),
                fimExclusivo(dia, consulta.ultimaVendaAte()),
                clock.instant(),
                systemConfig.getDecimal(MARGEM_BAIXA_CONFIG_KEY, MARGEM_BAIXA_PADRAO),
                page, size,
                sort == null ? ProductSortField.ID : sort,
                direction == null ? SortDirection.ASC : direction);

        // Busca de produtos §3.2, passo 2 (fatia D): as palavras (ou a raiz) com sinônimo casam também pelas expansões.
        String termo = consulta.base().search();
        List<com.cernecommerce.core.domain.model.estoque.busca.Sinonimos.Aplicado> aplicados = List.of();
        if (sinonimoRepository != null && termo != null && !termo.isBlank()) {
            com.cernecommerce.core.domain.model.estoque.busca.Sinonimos sinonimos =
                    new com.cernecommerce.core.domain.model.estoque.busca.Sinonimos(sinonimoRepository.expansoes(
                            com.cernecommerce.core.domain.model.estoque.busca.Sinonimos.chavesDe(termo)));
            if (!sinonimos.vazio()) {
                pedido = pedido.comSinonimos(sinonimos);
                aplicados = sinonimos.aplicados(termo);
            }
        }

        PageResult<CatalogoMetricas> pagina = query.listar(pedido);
        // Busca de produtos §3.2, passo 4: sem nenhum resultado exato (já com os outros filtros), repete tolerando
        // erro de digitação. A página só vem marcada aproximada se a segunda passada achou algo.
        boolean aproximada = false;
        if (pagina.totalElements() == 0 && termo != null && consulta.aproximada()
                && CasamentoDaBusca.temPalavraParaAproximar(termo)) {
            PageResult<CatalogoMetricas> tolerante = query.listar(pedido.aproximado());
            if (tolerante.totalElements() > 0) {
                pagina = tolerante;
                aproximada = true;
            }
        }
        List<Long> ids = pagina.content().stream().map(CatalogoMetricas::productId).toList();
        Map<Long, Product> produtos = productRepository.findAllByIdsOrdered(ids).stream()
                .collect(Collectors.toMap(Product::id, Function.identity()));
        List<CatalogoItem> itens = pagina.content().stream()
                .filter(m -> produtos.containsKey(m.productId()))
                .map(m -> new CatalogoItem(produtos.get(m.productId()), m))
                .toList();
        return new CatalogoPagina(new PageResult<>(itens, pagina.page(), pagina.size(), pagina.totalElements(),
                pagina.totalPages()), aproximada, aplicados);
    }

    /**
     * Armazém do saldo: o pedido, senão o padrão da loja. Sem padrão configurado, nulo — a consulta soma
     * todos os armazéns, em vez de recusar a lista inteira por uma configuração que falta.
     */
    private Long armazemId(String code) {
        if (code != null) {
            return warehouseRepository.findByCode(code).map(Warehouse::id)
                    .orElseThrow(() -> new InvalidCatalogFilterException("depositoId",
                            "armazém " + code + " não existe"));
        }
        return systemConfig.findByKey(DEFAULT_WAREHOUSE_CONFIG_KEY)
                .map(SystemConfig::value)
                .filter(v -> !v.isBlank())
                .flatMap(warehouseRepository::findByCode)
                .map(Warehouse::id)
                .orElse(null);
    }

    private DiaComercial diaComercial() {
        HorarioLoja h = horarioLojaRepository == null ? null : horarioLojaRepository.carregar();
        return h == null ? DiaComercial.meiaNoite() : h.diaComercial();
    }

    private static Instant inicio(DiaComercial dia, LocalDate data) {
        return data == null ? null : dia.inicio(data);
    }

    private static Instant fimExclusivo(DiaComercial dia, LocalDate data) {
        return data == null ? null : dia.inicio(data.plusDays(1));
    }
}
