package com.cernecommerce.core.domain.model.estoque.contagem;

import com.cernecommerce.core.domain.exception.estoque.InvalidCountItemException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Um SKU da contagem cega ({@code stock_count_item} com as colunas da V227/V228). Criado pendente no {@code POST},
 * um por SKU do escopo (no cigarro, um por modelo); a fila é a própria lista de itens.
 *
 * <p>{@code expected*AtCount} são gravados no {@code PUT} e nunca saem para quem conta.</p>
 *
 * @param countedQuantity total contado em unidades (nas caixas, fechadas viram unidades pelas mais antigas; no
 *                        cigarro, em unidades do nível mais baixo)
 * @param firstAttempt    total da primeira tentativa, quando o servidor pediu recontagem
 * @param cigarro         níveis, contado e esperado por nível (só {@link TipoItemContagem#CIGARRO})
 * @param decisao         decisão da revisão (nula até o gerente decidir)
 */
public record ItemContagem(Long id, String sku, TipoItemContagem kind, Long categoryId, String sortKey,
        BigDecimal countedQuantity, Integer countedClosedBoxes, BigDecimal countedLoose, Instant countedAt,
        String countedBy, boolean recounted, BigDecimal firstAttempt, List<String> scannedBoxCodes,
        BigDecimal expectedAtCount, Integer expectedClosedAtCount, BigDecimal expectedLooseAtCount, boolean skipped,
        boolean notFound, String assignedTo, CigarroDoItem cigarro, DecisaoDoItem decisao) {

    public ItemContagem {
        if (sku == null || sku.isBlank()) {
            throw new IllegalArgumentException("sku é obrigatório");
        }
        if (kind == null) {
            throw new IllegalArgumentException("kind é obrigatório");
        }
        if (kind == TipoItemContagem.CIGARRO && cigarro == null) {
            throw new IllegalArgumentException("item de cigarro sem níveis");
        }
        scannedBoxCodes = scannedBoxCodes == null ? List.of() : List.copyOf(scannedBoxCodes);
    }

    /** Item sem cigarro e sem decisão (fatia B). */
    public ItemContagem(Long id, String sku, TipoItemContagem kind, Long categoryId, String sortKey,
            BigDecimal countedQuantity, Integer countedClosedBoxes, BigDecimal countedLoose, Instant countedAt,
            String countedBy, boolean recounted, BigDecimal firstAttempt, List<String> scannedBoxCodes,
            BigDecimal expectedAtCount, Integer expectedClosedAtCount, BigDecimal expectedLooseAtCount,
            boolean skipped, boolean notFound, String assignedTo) {
        this(id, sku, kind, categoryId, sortKey, countedQuantity, countedClosedBoxes, countedLoose, countedAt,
                countedBy, recounted, firstAttempt, scannedBoxCodes, expectedAtCount, expectedClosedAtCount,
                expectedLooseAtCount, skipped, notFound, assignedTo, null, null);
    }

    public static ItemContagem pendente(String sku, TipoItemContagem kind, Long categoryId, String sortKey) {
        return new ItemContagem(null, sku, kind, categoryId, sortKey, null, null, null, null, null, false, null,
                List.of(), null, null, null, false, false, null);
    }

    /** Cigarro por modelo: {@code sku} é o nível mais baixo presente; os níveis vão em {@code cigarro}. */
    public static ItemContagem pendenteCigarro(String sku, CigarroDoItem cigarro, Long categoryId, String sortKey) {
        return new ItemContagem(null, sku, TipoItemContagem.CIGARRO, categoryId, sortKey, null, null, null, null,
                null, false, null, List.of(), null, null, null, false, false, null, cigarro, null);
    }

    public boolean contado() {
        return countedAt != null;
    }

    /** Recontagem pedida pelo gerente e ainda não feita. */
    public boolean aguardandoRecontagem() {
        return decisao != null && decisao.recontagem() && !contado();
    }

    /** Todos os SKUs que este item cobre (o próprio, ou um por nível no cigarro). */
    public List<String> skus() {
        return cigarro == null ? List.of(sku) : List.copyOf(cigarro.skus().values());
    }

    public boolean cobre(String outroSku) {
        return sku.equals(outroSku) || (cigarro != null && cigarro.contem(outroSku));
    }

    public ItemContagem pular() {
        return new ItemContagem(id, sku, kind, categoryId, sortKey, countedQuantity, countedClosedBoxes, countedLoose,
                countedAt, countedBy, recounted, firstAttempt, scannedBoxCodes, expectedAtCount,
                expectedClosedAtCount, expectedLooseAtCount, true, notFound, assignedTo, cigarro, decisao);
    }

    /** Grava a decisão (APROVADO/IGNORADO) sem mexer no que foi contado. */
    public ItemContagem decidir(DecisaoDoItem d) {
        return new ItemContagem(id, sku, kind, categoryId, sortKey, countedQuantity, countedClosedBoxes, countedLoose,
                countedAt, countedBy, recounted, firstAttempt, scannedBoxCodes, expectedAtCount,
                expectedClosedAtCount, expectedLooseAtCount, skipped, notFound, assignedTo, cigarro, d);
    }

    /**
     * RECONTAGEM: zera o contado e o esperado, tira o pulo e devolve o item à fila; com {@code recountFor}, o item
     * passa a ser dessa pessoa (vem primeiro no {@code /next} dela). A recontagem automática volta a valer.
     */
    public ItemContagem pedirRecontagem(DecisaoDoItem d) {
        return new ItemContagem(id, sku, kind, categoryId, sortKey, null, null, null, null, null, false, null,
                List.of(), null, null, null, false, false, d.recountFor() != null ? d.recountFor() : assignedTo,
                cigarro == null ? null : cigarro.limpo(), d);
    }

    public record Registro(ItemContagem item, ResultadoContagem resultado) {
    }

    /**
     * Grava o que foi contado contra o esperado de agora. Divergiu, ainda não foi recontado e a recontagem
     * automática está ligada: guarda a primeira tentativa, marca {@code recounted} e pede de novo — o item volta a
     * ficar pendente. Na segunda vez vale o que vier. Aceito depois de uma RECONTAGEM do gerente, a decisão é
     * limpa: o item volta a esperar decisão.
     */
    public Registro registrar(ValoresContados v, EsperadoNoMomento esperado, boolean recontagemAutomatica,
            String by, Instant at) {
        int fechadas = 0;
        BigDecimal soltas = null;
        BigDecimal total;
        Map<NivelCigarro, Integer> porNivel = Map.of();
        boolean diverge;
        switch (kind) {
            case CAIXAS -> {
                if (v.notFound()) {
                    soltas = BigDecimal.ZERO;
                } else {
                    if (v.units() != null || !v.packaging().isEmpty() || v.closedBoxes() == null
                            || v.loose() == null) {
                        throw new InvalidCountItemException("item de caixas: informe closedBoxes e loose");
                    }
                    fechadas = v.closedBoxes();
                    soltas = v.loose();
                }
                total = soltas.add(BigDecimal.valueOf(esperado.unidadesDe(fechadas)));
                diverge = fechadas != esperado.fechadas() || soltas.compareTo(esperado.soltas()) != 0;
            }
            case CIGARRO -> {
                porNivel = v.notFound() ? zeros() : niveisContados(v);
                total = cigarro.emUnidades(porNivel);
                diverge = false;
                for (NivelCigarro n : cigarro.skus().keySet()) {
                    BigDecimal e = esperado.niveis().getOrDefault(n, BigDecimal.ZERO);
                    if (BigDecimal.valueOf(porNivel.get(n)).compareTo(e) != 0) {
                        diverge = true;
                    }
                }
            }
            default -> {
                if (v.notFound()) {
                    total = BigDecimal.ZERO;
                } else {
                    if (v.units() == null || v.closedBoxes() != null || v.loose() != null
                            || !v.packaging().isEmpty()) {
                        throw new InvalidCountItemException("item de unidades: informe units");
                    }
                    total = v.units();
                }
                diverge = total.compareTo(esperado.total()) != 0;
            }
        }
        boolean caixas = kind == TipoItemContagem.CAIXAS;
        Integer espFechadas = caixas ? esperado.fechadas() : null;
        BigDecimal espSoltas = caixas ? esperado.soltas() : null;

        if (diverge && !recounted && recontagemAutomatica) {
            ItemContagem pedido = new ItemContagem(id, sku, kind, categoryId, sortKey, null, null, null, null, null,
                    true, total, List.of(), esperado.total(), espFechadas, espSoltas, false, false, assignedTo,
                    cigarro == null ? null : cigarro.limpo(), decisao);
            return new Registro(pedido, ResultadoContagem.RECOUNT_REQUESTED);
        }
        DecisaoDoItem depois = decisao != null && decisao.recontagem() ? null : decisao;
        ItemContagem aceito = new ItemContagem(id, sku, kind, categoryId, sortKey, total,
                caixas ? fechadas : null, caixas ? soltas : null, at, by, recounted, firstAttempt,
                v.scannedBoxCodes(), esperado.total(), espFechadas, espSoltas, false, v.notFound(), assignedTo,
                cigarro == null ? null : cigarro.com(porNivel, esperado.niveis()), depois);
        return new Registro(aceito, ResultadoContagem.ACCEPTED);
    }

    private Map<NivelCigarro, Integer> zeros() {
        Map<NivelCigarro, Integer> out = new java.util.EnumMap<>(NivelCigarro.class);
        cigarro.skus().keySet().forEach(n -> out.put(n, 0));
        return out;
    }

    /** Cigarro: um número para cada nível do modelo, e só para eles. */
    private Map<NivelCigarro, Integer> niveisContados(ValoresContados v) {
        if (v.units() != null || v.closedBoxes() != null || v.loose() != null) {
            throw new InvalidCountItemException("item de cigarro: informe packaging por nível");
        }
        Map<NivelCigarro, Integer> porNivel = v.porNivel();
        if (!porNivel.keySet().equals(cigarro.skus().keySet())) {
            throw new InvalidCountItemException("item de cigarro: informe packaging com os níveis "
                    + cigarro.skus().keySet());
        }
        return porNivel;
    }
}
