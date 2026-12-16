package com.cernecommerce.adapter.in.dtos.response;

import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

@Data
public class ProductResponseDTO {
    private Long id;
    private String sku;
    private String name;
    /** Nome da categoria. Mantido como texto por compatibilidade — ver {@code categoryId}. */
    private String category;

    /**
     * Id da categoria vinculada, ou nulo em produto ainda não vinculado. O nome acima é o desta
     * categoria, denormalizado e mantido em sincronia pelo backend.
     */
    private Long categoryId;
    private String brand;

    /**
     * Id da marca vinculada, ou nulo em produto ainda não vinculado. O nome acima é o desta
     * marca, denormalizado e mantido em sincronia pelo backend.
     */
    private Long brandId;

    /** Estágio 01 do admin — link de imagem cadastrado manualmente pelo lojista. */
    private String imageUrl;

    /** Estágio 01 do admin — produto em promoção. */
    private boolean onSale;

    /** Selo de destaque distinto de {@code onSale}. */
    private boolean superPromo;

    /** Descrição longa do produto, opcional. */
    private String description;

    /** Estágio 01 do admin — link de vídeo cadastrado manualmente. */
    private String videoUrl;

    /** Galeria de até 5 imagens ordenadas. Nunca nula; lista vazia se não cadastrada. */
    private List<String> images;

    /**
     * Atributos descritivos do próprio produto. Nunca nulo; lista vazia se não cadastrados.
     * Distintos dos que vêm dentro de cada item de {@code variants}.
     */
    private List<ProductAttributeResponseDTO> attributes;

    private boolean active;
    private List<ProductVariantResponseDTO> variants;

    /** EST-F019 — nunca nulo; produto sem preço vem com os campos internos nulos. */
    private PricingResponseDTO pricing;

    /** {@code SIMPLES} ou {@code KIT} (EST-F015). */
    private String type;

    /** Só em KIT: {@code LOJA} (receita) ou {@code PRE_MONTADO} (estoque do kit inteiro). Nulo em SIMPLES. */
    private String kitMode;

    /** EST-F008 — opt-in: ENTRADA deste SKU passa a exigir lote e validade. */
    private boolean lotTracked;

    /**
     * EST-F036 — a base deste produto é vendável? Com variações e {@code false}, o SKU base não se
     * vende nem recebe entrada de estoque, e o PDV deve listar só as variações. Sem variações, a base é
     * sempre vendável e o campo não se aplica.
     */
    private boolean parentSellable;

    /** Código de barras/EAN, quando cadastrado. */
    private String barcode;

    /** Unidade de medida. {@code UN} por padrão. */
    private String unit;

    /** Testador/amostra, distinto de produto padrão da Mahal. */
    private boolean sampleProduct;

    /**
     * Produto em teste (em avaliação de compra, V219/V222). Preenchido no detalhe, no PATCH e nas listagens de
     * {@code GET /estoque/products}; nulo nos outros lugares que reaproveitam o DTO.
     */
    private Boolean testProduct;

    /**
     * Busca de produtos (PROMPT_BACKEND_BUSCA_PRODUTOS §3.4): nota, variação casada e termos casados. Só na lista,
     * e só quando há {@code search}; nulo nos outros casos.
     */
    private BuscaProdutoResponseDTO busca;

    /**
     * Apelidos do produto (busca de produtos, fatia C), na ordem gravada. Preenchido na lista, no detalhe, no
     * cadastro e no PATCH de {@code /estoque/products}; nulo nos outros lugares que reaproveitam o DTO.
     */
    private List<String> aliases;

    /**
     * V222 — coluna "Teste: dia 12/30 · 60%" da lista do catálogo no servidor; nulo fora de teste e nas outras
     * respostas.
     */
    private TesteCatalogo teste;

    /** V223 — "Controlar por caixas" no SKU da base. Preenchido no detalhe e nas listas. */
    private Boolean boxControlled;

    /** V224 — caixas do SKU da base no depósito padrão (ou o da lista); nulo quando não é controlado por caixas. */
    private StockBoxResponses.Summary boxSummary;

    /** O teste aberto do produto, resumido para a lista do catálogo. */
    public record TesteCatalogo(int diaAtual, int prazoDias, java.math.BigDecimal percentVendido) {
    }

    /** Elegível a entrar como componente de kit. */
    private boolean kitComponentEligible;

    /** Aparece no PDV. */
    private boolean visibleInPos;

    /** Aparece no marketplace/app. */
    private boolean visibleInMarketplace;

    /** Pode ser lançado numa comanda de mesa (PDV-F010). */
    private boolean availableForTable;

    /** Vendido por sessão de mesa, não por unidade (PDV-F010). Os sabores são as variações da grade. */
    private boolean sessionProduct;

    /** Quantas sessões saem de uma unidade da origem. Nulo quando não informado. */
    private Integer sessionsPerUnit;

    /**
     * "Repor sozinha" (V202). Desde 2026-11-13 a lata nunca troca sozinha: vem sempre {@code false}.
     * Fica no contrato porque, para o front, ausente quer dizer "servidor sem a função".
     */
    private Boolean autoReplace;

    /** Usos em que o PDV pergunta "Essa lata acabou?" (1..99). Nulo = o sessionsPerUnit da lata. */
    private Integer autoReplaceLimit;

    /** Consumo livre por valor fixo, cobrado uma vez por sessão. Nulo quando o produto não tem open rosh. */
    private BigDecimal openRoshPrice;

    /** PDV-F048 — faixa da sessão sugerida no PDV para esta essência. Nulo = sem faixa. */
    private Long sessionTierId;

    /** PDV-F061 — a essência vale na sessão com compra do pacote. */
    private boolean sessionCompraEssencia;

    /** PDV-F061 — a essência vale na sessão com itens pessoais do cliente. */
    private boolean sessionItensPessoais;

    /** PDV-F062 — a essência vale na "Promo de essência" (false = fora da promo). */
    private boolean sessionPromoEssencia;

    /** {@code RASCUNHO}, {@code ATIVO} ou {@code ARQUIVADO} (EST-F023, EST-F054). */
    private String status;

    // ---- Lista do catálogo no servidor (PROMPT_BACKEND_CATALOGO_LISTA §2) --------------------------
    // Só vêm em GET /estoque/products quando a lista usa um parâmetro novo (vendasDe, situacao, ...)
    // ou uma ordenação nova. Nulos no detalhe e na lista de sempre.

    /** Saldo no armazém; produto com variações = soma delas; kit de receita = quantos dá para montar. */
    private BigDecimal estoqueAtual;

    /** Unidades vendidas na janela {@code vendasDe..vendasAte}; nulo sem janela. */
    private BigDecimal vendidosPeriodo;

    /** Unidades na janela anterior, de mesmo tamanho, logo antes de {@code vendasDe}; nulo sem janela. */
    private BigDecimal vendidosPeriodoAnterior;

    /** Receita líquida dos itens na janela (quantidade × preço − desconto); nulo sem janela. */
    private BigDecimal faturamentoPeriodo;

    /** Última venda de sempre, não só da janela. Nulo se nunca vendeu. */
    private Instant ultimaVendaEm;

    /** {@code estoqueAtual ÷ (vendidosPeriodo ÷ dias da janela)}; nulo sem venda na janela; 0 com saldo &le; 0. */
    private BigDecimal coberturaDias;

    /** Preço efetivo − custo; nulo sem custo. */
    private BigDecimal lucroUnidade;

    /** {@code max(estoqueAtual, 0) × costPrice}; 0 sem custo. */
    private BigDecimal valorEstoque;

    /** Cadastro do produto. */
    private Instant createdAt;

    /** Última alteração do produto. */
    private Instant updatedAt;
}
