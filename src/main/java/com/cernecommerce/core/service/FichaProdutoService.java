package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.estoque.InvalidCatalogFilterException;
import com.cernecommerce.core.domain.exception.estoque.ProductNotFoundException;
import com.cernecommerce.core.domain.model.config.SystemConfig;
import com.cernecommerce.core.domain.model.estoque.Pricing;
import com.cernecommerce.core.domain.model.estoque.Product;
import com.cernecommerce.core.domain.model.estoque.ProductAttribute;
import com.cernecommerce.core.domain.model.estoque.ProductVariant;
import com.cernecommerce.core.domain.model.estoque.Warehouse;
import com.cernecommerce.core.domain.model.estoque.busca.CasamentoDaBusca;
import com.cernecommerce.core.domain.model.estoque.caixa.BoxSummary;
import com.cernecommerce.core.domain.model.estoque.caixa.OrigemCaixa;
import com.cernecommerce.core.domain.model.estoque.ficha.MovimentosProduto;
import com.cernecommerce.core.domain.model.estoque.ficha.ResumoProduto;
import com.cernecommerce.core.domain.model.estoque.ficha.ResumoProduto.AtributoProduto;
import com.cernecommerce.core.domain.model.estoque.ficha.ResumoProduto.CaixaAbertaProduto;
import com.cernecommerce.core.domain.model.estoque.ficha.ResumoProduto.CaixasProduto;
import com.cernecommerce.core.domain.model.estoque.ficha.ResumoProduto.EstoqueProduto;
import com.cernecommerce.core.domain.model.estoque.ficha.ResumoProduto.GiroProduto;
import com.cernecommerce.core.domain.model.estoque.ficha.ResumoProduto.SituacaoProduto;
import com.cernecommerce.core.domain.model.estoque.ficha.ResumoProduto.TesteProduto;
import com.cernecommerce.core.domain.model.estoque.ficha.ResumoProduto.Tipo;
import com.cernecommerce.core.domain.model.estoque.ficha.ResumoProduto.VarianteProduto;
import com.cernecommerce.core.domain.model.estoque.ficha.ResumoProduto.VisibilidadeProduto;
import com.cernecommerce.core.domain.model.estoque.ficha.VendasProduto;
import com.cernecommerce.core.domain.model.loja.DiaComercial;
import com.cernecommerce.core.domain.model.loja.HorarioLoja;
import com.cernecommerce.core.domain.model.pedido.OrderSummary.TopProduct;
import com.cernecommerce.core.ports.in.CaixaUseCase;
import com.cernecommerce.core.ports.in.FichaProdutoUseCase;
import com.cernecommerce.core.ports.in.ProdutoTesteUseCase;
import com.cernecommerce.core.ports.out.SystemConfigPort;
import com.cernecommerce.core.ports.out.estoque.FichaProdutoQuery;
import com.cernecommerce.core.ports.out.estoque.ProductRepository;
import com.cernecommerce.core.ports.out.estoque.StockBoxRepository;
import com.cernecommerce.core.ports.out.estoque.WarehouseRepository;
import com.cernecommerce.core.ports.out.loja.HorarioLojaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Ver {@link FichaProdutoUseCase}. Saldo, cobertura e vendas seguem as contas da lista do catálogo. */
@Transactional(readOnly = true)
public class FichaProdutoService implements FichaProdutoUseCase {

    private static final int COMPRADO_JUNTO = 5;

    private final FichaProdutoQuery query;
    private final ProductRepository products;
    private final WarehouseRepository warehouses;
    private final SystemConfigPort systemConfig;
    private final HorarioLojaRepository horarioLoja;
    private final CaixaUseCase caixas;
    private final StockBoxRepository estoqueCaixas;
    private final ProdutoTesteUseCase testes;
    private final Clock clock;

    public FichaProdutoService(FichaProdutoQuery query, ProductRepository products, WarehouseRepository warehouses,
            SystemConfigPort systemConfig, HorarioLojaRepository horarioLoja, CaixaUseCase caixas,
            StockBoxRepository estoqueCaixas, ProdutoTesteUseCase testes, Clock clock) {
        this.query = query;
        this.products = products;
        this.warehouses = warehouses;
        this.systemConfig = systemConfig;
        this.horarioLoja = horarioLoja;
        this.caixas = caixas;
        this.estoqueCaixas = estoqueCaixas;
        this.testes = testes;
        this.clock = clock;
    }

    @Override
    public ResumoProduto resumo(String sku, String warehouseCode) {
        String codigo = warehouseCode == null || warehouseCode.isBlank() ? null : warehouseCode.trim();
        Long deposito = depositoId(codigo);
        Optional<Product> produto = products.findByAnySku(sku);
        if (produto.isPresent()) {
            return doProduto(produto.get(), sku, codigo, deposito);
        }
        if (TopProduct.Kind.of(sku) == TopProduct.Kind.PRODUTO) {
            throw new ProductNotFoundException(sku);
        }
        return daSessao(sku, query.sessao(sku).orElseThrow(() -> new ProductNotFoundException(sku)));
    }

    @Override
    public VendasProduto vendas(String sku, LocalDate de, LocalDate ate, Long clienteId) {
        DiaComercial dia = diaComercial();
        LocalDate fim = ate == null ? dia.hoje(clock) : ate;
        LocalDate inicio = de == null ? fim.minusDays(29) : de;
        if (fim.isBefore(inicio)) {
            throw new InvalidCatalogFilterException("ate", "vem antes de 'de'");
        }
        long dias = ChronoUnit.DAYS.between(inicio, fim) + 1;
        if (dias > JANELA_MAX_DIAS) {
            throw new InvalidCatalogFilterException("de", "janela de até " + JANELA_MAX_DIAS + " dias");
        }

        Optional<Product> produto = products.findByAnySku(sku);
        List<String> familia;
        List<String> skus;
        if (produto.isPresent()) {
            familia = new ArrayList<>(List.of(produto.get().sku()));
            produto.get().variants().forEach(v -> familia.add(v.sku()));
            skus = produto.get().sku().equals(sku) ? familia : List.of(sku);
        } else {
            if (TopProduct.Kind.of(sku) == TopProduct.Kind.PRODUTO || query.sessao(sku).isEmpty()) {
                throw new ProductNotFoundException(sku);
            }
            familia = List.of(sku);
            skus = familia;
        }

        Instant desde = dia.inicio(inicio);
        Instant antes = dia.inicio(fim.plusDays(1));
        List<VendasProduto.Linha> linhas = query.linhas(skus, dia.inicio(inicio.minusDays(dias)), antes);
        long pedidos = linhas.stream().filter(l -> !l.em().isBefore(desde)).map(VendasProduto.Linha::pedidoId)
                .distinct().count();
        List<VendasProduto.CompradoJunto> junto = pedidos == 0 ? List.of()
                : query.compradoJunto(skus, familia, desde, antes, COMPRADO_JUNTO).stream()
                        .map(j -> compradoJunto(j, pedidos)).toList();
        return VendasProduto.calcular(inicio, fim, dia, linhas, junto,
                clienteId == null ? null : query.cliente(skus, clienteId).orElse(null));
    }

    @Override
    public MovimentosProduto movimentos(String sku, ConsultaMovimentos c) {
        if (c.de() != null && c.ate() != null && c.ate().isBefore(c.de())) {
            throw new InvalidCatalogFilterException("ate", "vem antes de 'de'");
        }
        String deposito = c.warehouseCode() == null || c.warehouseCode().isBlank() ? null : c.warehouseCode().trim();
        if (deposito != null) {
            depositoId(deposito);
        }
        Optional<Product> produto = products.findByAnySku(sku);
        List<String> skus = List.of(sku);
        String nomeDaSessao = null;
        if (produto.isPresent()) {
            if (produto.get().sku().equals(sku)) {
                skus = new ArrayList<>(skus);
                produto.get().variants().stream().map(ProductVariant::sku).forEach(skus::add);
            }
        } else {
            if (TopProduct.Kind.of(sku) == TopProduct.Kind.PRODUTO) {
                throw new ProductNotFoundException(sku);
            }
            nomeDaSessao = nomeDaSessao(sku, query.sessao(sku).orElseThrow(() -> new ProductNotFoundException(sku)));
        }
        DiaComercial dia = diaComercial();
        var filtro = new FichaProdutoQuery.FiltroMovimentos(skus, produto.isEmpty(),
                c.de() == null ? null : dia.inicio(c.de()), c.ate() == null ? null : dia.inicio(c.ate().plusDays(1)),
                c.tipos() == null ? Set.of() : c.tipos(), deposito);

        // Com cliente, a lista cabe na memória: são as compras de uma pessoa, de um produto.
        List<FichaProdutoQuery.Movimento> doCliente = c.clienteId() == null ? null
                : soDosPedidos(query.movimentosCandidatos(filtro, null, c.clienteId()),
                        p -> c.clienteId().equals(p.customerId()));
        long total = doCliente != null ? doCliente.size() : query.contarMovimentos(filtro);

        int pagina = c.page();
        boolean achou = false;
        if (c.destacarPedidoId() != null) {
            List<FichaProdutoQuery.Movimento> doPedido = soDosPedidos(doCliente != null ? doCliente
                    : query.movimentosCandidatos(filtro, c.destacarPedidoId(), null),
                    p -> c.destacarPedidoId().equals(p.orderId()));
            if (!doPedido.isEmpty()) {
                achou = true;
                long antes = doCliente != null ? doCliente.indexOf(doPedido.get(0))
                        : query.posicao(filtro, doPedido.get(0));
                pagina = (int) (antes / c.size());
            }
        }
        long inicio = (long) pagina * c.size();
        List<FichaProdutoQuery.Movimento> linhas = doCliente != null
                ? doCliente.stream().skip(inicio).limit(c.size()).toList()
                : query.movimentos(filtro, inicio, c.size());
        List<MovimentosProduto.MovimentoProduto> conteudo = completar(linhas, produto.orElse(null), nomeDaSessao);

        MovimentosProduto.DestaqueMovimento destaque = null;
        if (achou) {
            List<Integer> indices = new ArrayList<>();
            for (int i = 0; i < conteudo.size(); i++) {
                if (c.destacarPedidoId().equals(conteudo.get(i).orderId())) {
                    indices.add(i);
                }
            }
            destaque = new MovimentosProduto.DestaqueMovimento(pagina, List.copyOf(indices));
        }
        return new MovimentosProduto(conteudo, pagina, c.size(), total, (int) Math.ceilDiv(total, (long) c.size()),
                destaque);
    }

    private List<FichaProdutoQuery.Movimento> soDosPedidos(List<FichaProdutoQuery.Movimento> candidatos,
            java.util.function.Predicate<FichaProdutoQuery.PedidoDoMovimento> pedido) {
        Map<Long, FichaProdutoQuery.PedidoDoMovimento> pedidos = query.pedidosDe(candidatos);
        return candidatos.stream().filter(m -> pedidos.containsKey(m.id()) && pedido.test(pedidos.get(m.id())))
                .toList();
    }

    /** @param p nulo na sessão, que não tem unidade nem caixa, e cujo id é o do item vendido */
    private List<MovimentosProduto.MovimentoProduto> completar(List<FichaProdutoQuery.Movimento> linhas, Product p,
            String nomeDaSessao) {
        Map<Long, FichaProdutoQuery.PedidoDoMovimento> pedidos = query.pedidosDe(linhas);
        Map<Long, List<OrigemCaixa>> origens = p == null ? Map.of()
                : estoqueCaixas.origensPorMovimento(linhas.stream().map(FichaProdutoQuery.Movimento::id).toList());
        return linhas.stream().map(m -> {
            var pedido = pedidos.get(m.id());
            return new MovimentosProduto.MovimentoProduto(p == null ? (Object) ("venda-" + m.id()) : m.id(),
                    m.sku(), p == null ? nomeDaSessao : p.name(), p == null ? null : rotuloComTipo(p, m.sku()),
                    m.warehouseCode(), m.type(), limpo(m.quantity()), m.reason(), m.username(), m.createdAt(),
                    m.lotCode(), m.unitCost(), p == null ? null : p.unit().name(), m.originType(), m.originId(),
                    m.goodsReceiptId(), limpo(m.balanceBefore()), limpo(m.balanceAfter()), m.categoria(),
                    pedido == null ? null : pedido.orderId(), pedido == null ? null : pedido.orderNumber(),
                    pedido == null ? null : pedido.customerId(), pedido == null ? null : pedido.customerName(),
                    origens.get(m.id()));
        }).toList();
    }

    /** "Sabor: Menta", como em {@code GET /estoque/movements}; nulo no SKU do pai. */
    private static String rotuloComTipo(Product p, String sku) {
        return p.variants().stream().filter(v -> v.sku().equals(sku) && !v.attributes().isEmpty()).findFirst()
                .map(v -> porTipo(v.attributes()).stream().map(a -> a.type() + ": " + a.value())
                        .collect(java.util.stream.Collectors.joining(" · ")))
                .orElse(null);
    }

    private VendasProduto.CompradoJunto compradoJunto(FichaProdutoQuery.Junto j, long pedidosDoProduto) {
        boolean sessao = j.kit() == null && TopProduct.Kind.of(j.sku()) != TopProduct.Kind.PRODUTO;
        String nome = !sessao ? TopProduct.nomeLegivel(j.sku(), j.nomeCatalogo(), j.nomeItem())
                : query.sessao(j.sku()).map(s -> nomeDaSessao(j.sku(), s))
                        .orElseGet(() -> TopProduct.nomeLegivel(j.sku(), null, j.nomeItem()));
        Tipo tipo = sessao ? Tipo.SESSAO : Boolean.TRUE.equals(j.kit()) ? Tipo.KIT : Tipo.PRODUTO;
        return new VendasProduto.CompradoJunto(j.sku(), nome, j.imageUrl(), tipo, j.pedidos(),
                VendasProduto.percentual(BigDecimal.valueOf(j.pedidos()), BigDecimal.valueOf(pedidosDoProduto)));
    }

    private ResumoProduto doProduto(Product p, String sku, String codigoDeposito, Long deposito) {
        ProductVariant variacao = p.variants().stream().filter(v -> v.sku().equals(sku)).findFirst().orElse(null);
        List<ProductVariant> naFicha = variacao != null ? List.of(variacao) : p.variants();
        // Saldo: produto com variações é a soma delas, sem o que ficou na base, como na lista do catálogo.
        List<String> skusDoSaldo = naFicha.isEmpty() ? List.of(p.sku())
                : naFicha.stream().map(ProductVariant::sku).toList();
        // Vendas: no pai entram também as feitas no SKU da base.
        List<String> skusDaVenda = new ArrayList<>(skusDoSaldo);
        if (variacao == null && !skusDaVenda.contains(p.sku())) {
            skusDaVenda.add(p.sku());
        }

        Map<String, FichaProdutoQuery.Saldo> saldos = query.saldos(skusDoSaldo, deposito);
        boolean receita = p.isRecipeKit();
        BigDecimal montaveis = receita ? query.montaveis(p.sku(), deposito) : null;
        BigDecimal saldo = receita ? montaveis : somar(saldos, FichaProdutoQuery.Saldo::quantidade);
        BigDecimal disponivel = receita ? montaveis : somar(saldos, FichaProdutoQuery.Saldo::disponivel);
        Optional<FichaProdutoQuery.Reposicao> reposicao = receita ? Optional.empty()
                : query.reposicao(skusDoSaldo, deposito);

        Pricing preco = p.effectivePricingFor(sku);
        var teste = testes.resumoCatalogo(List.of(p.sku())).get(p.sku());
        return new ResumoProduto(p.isKit() ? Tipo.KIT : Tipo.PRODUTO, sku, p.sku(),
                variacao != null ? variacao.barcode() : p.barcode(), p.name(),
                variacao == null ? null : rotulo(variacao), p.brand(), p.category(),
                variacao != null && variacao.imageUrl() != null ? variacao.imageUrl() : p.imageUrl(), p.images(),
                p.description(), preco.effectivePrice(), preco.originalPrice(), preco.costPrice(),
                preco.marginPercent(),
                new SituacaoProduto(p.active() && (variacao == null || variacao.active()), p.isArchived(),
                        products.findTestProduct(p.sku()).orElse(false), p.onSale(), p.superPromo()),
                new VisibilidadeProduto(p.visibleInPos(), p.availableForTable(), p.visibleInMarketplace()),
                new EstoqueProduto(limpo(saldo), limpo(disponivel), p.unit().name(),
                        caixasDe(skusDoSaldo, codigoDeposito)),
                naFicha.stream().map(v -> new VarianteProduto(v.sku(), rotulo(v),
                        p.effectivePricingFor(v.sku()).effectivePrice(),
                        limpo(saldos.containsKey(v.sku()) ? saldos.get(v.sku()).quantidade() : BigDecimal.ZERO),
                        v.active())).toList(),
                porTipo(variacao != null ? variacao.attributes() : p.attributes()).stream()
                        .map(a -> new AtributoProduto(a.type(), a.value())).toList(),
                GiroProduto.de(saldo, query.vendidas(skusDaVenda, trintaDiasAtras()),
                        reposicao.map(r -> limpo(r.minimo())).orElse(null),
                        reposicao.map(r -> limpo(r.falta())).orElse(null)),
                teste == null ? null : new TesteProduto(teste.diaAtual(), teste.prazoDias(), teste.percentVendido()),
                query.ultimaEntrada(skusDaVenda), query.ultimaVenda(skusDaVenda));
    }

    private ResumoProduto daSessao(String sku, FichaProdutoQuery.Sessao s) {
        String nome = nomeDaSessao(sku, s);
        List<String> skus = List.of(sku);
        boolean ativo = Boolean.TRUE.equals(s.ativo());
        return new ResumoProduto(Tipo.SESSAO, sku, null, null, nome, null, null, null, null, List.of(), s.marcas(),
                s.preco(), null, null, null, new SituacaoProduto(ativo, false, false, false, false),
                new VisibilidadeProduto(false, ativo, false), null, List.of(), List.of(),
                GiroProduto.de(null, query.vendidas(skus, trintaDiasAtras()), null, null), null, null,
                query.ultimaVenda(skus));
    }

    private static String nomeDaSessao(String sku, FichaProdutoQuery.Sessao s) {
        if (s.nomeCadastro() == null) {
            return TopProduct.nomeLegivel(sku, null, s.nomeItem());
        }
        return TopProduct.Kind.of(sku) == TopProduct.Kind.ADICIONAL ? s.nomeCadastro()
                : TopProduct.NOME_SESSAO + " · " + s.nomeCadastro();
    }

    private CaixasProduto caixasDe(List<String> skus, String codigoDeposito) {
        Map<String, BoxSummary> resumos = caixas.resumos(skus, codigoDeposito);
        if (resumos.isEmpty()) {
            return null;
        }
        BoxSummary s = BoxSummary.somar(List.copyOf(resumos.values()));
        return new CaixasProduto(s.closed(), s.open().stream()
                .map(o -> new CaixaAbertaProduto(o.code(), o.remaining(), o.initial())).toList(), limpo(s.loose()));
    }

    /** Hoje e os 29 dias comerciais anteriores: a janela de 30 dias da lista. */
    private Instant trintaDiasAtras() {
        DiaComercial dia = diaComercial();
        return dia.inicio(dia.hoje(clock).minusDays(29));
    }

    private DiaComercial diaComercial() {
        HorarioLoja h = horarioLoja.carregar();
        return h == null ? DiaComercial.meiaNoite() : h.diaComercial();
    }

    /** O depósito pedido, senão o padrão da loja; sem padrão configurado, nulo (soma todos), como na lista. */
    private Long depositoId(String codigo) {
        if (codigo != null) {
            return warehouses.findByCode(codigo).map(Warehouse::id)
                    .orElseThrow(() -> new InvalidCatalogFilterException("warehouseCode",
                            "armazém " + codigo + " não existe"));
        }
        return systemConfig.findByKey(CatalogoListaService.DEFAULT_WAREHOUSE_CONFIG_KEY)
                .map(SystemConfig::value)
                .filter(v -> !v.isBlank())
                .flatMap(warehouses::findByCode)
                .map(Warehouse::id)
                .orElse(null);
    }

    private static String rotulo(ProductVariant v) {
        return CasamentoDaBusca.rotulo(porTipo(v.attributes()).stream().map(ProductAttribute::value).toList());
    }

    /** Na ordem do tipo, como na busca: os atributos da variação não têm ordem guardada. */
    private static List<ProductAttribute> porTipo(List<ProductAttribute> atributos) {
        return atributos.stream().sorted(java.util.Comparator.comparing(ProductAttribute::type)).toList();
    }

    private static BigDecimal somar(Map<String, FichaProdutoQuery.Saldo> saldos,
            java.util.function.Function<FichaProdutoQuery.Saldo, BigDecimal> campo) {
        return saldos.values().stream().map(campo).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal limpo(BigDecimal v) {
        return VendasProduto.limpo(v);
    }
}
