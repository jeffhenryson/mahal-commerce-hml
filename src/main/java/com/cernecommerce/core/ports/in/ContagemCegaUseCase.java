package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.estoque.StockCountStatus;
import com.cernecommerce.core.domain.model.estoque.contagem.ContagemCega;
import com.cernecommerce.core.domain.model.estoque.contagem.DecisaoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.FlagRevisao;
import com.cernecommerce.core.domain.model.estoque.contagem.MotivoDiferenca;
import com.cernecommerce.core.domain.model.estoque.contagem.NivelCigarro;
import com.cernecommerce.core.domain.model.estoque.contagem.EscopoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.ResultadoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.TipoItemContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.ValoresContados;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Contagem cega (PROMPT_BACKEND_CAIXAS_CONTAGEM §2): fatia B (até o envio), C (revisão e aprovação) e D
 * (dashboard e última por categoria). Só {@link #revisao}, {@link #aprovar} e {@link #aguardandoAprovacao} revelam
 * esperado ou diferença, e os adapters os expõem apenas a {@code ESTOQUE_STOCK_MANAGE}.
 */
public interface ContagemCegaUseCase {

    /**
     * Abre a contagem cega: escolhe os SKUs do escopo, tira a foto (V226) e cria um item pendente por SKU, tudo na
     * mesma transação. 409 {@code STOCK_COUNT_SCOPE_OVERLAP} quando outra aberta/em revisão já cobre algum SKU;
     * 400 {@code STOCK_COUNT_EMPTY_SCOPE} sem SKU nenhum.
     */
    ContagemCega iniciar(String warehouseCode, EscopoContagem escopo, boolean split, String username);

    Optional<ContagemCega> cabecalho(Long id);

    Map<Long, ContagemCega> cabecalhos(Collection<Long> ids);

    ContagemCega atribuir(Long id, List<Long> categories, String username);

    Progresso progresso(Long id);

    /** O próximo pendente da fila desta pessoa (depois de {@code after}); vazio quando acabou. */
    Optional<ItemCego> proximo(Long id, String after, String username);

    ItemCego item(Long id, String sku, String username);

    ItemCego porCodigo(Long id, String codigo, String username);

    ResultadoContagem contar(Long id, String sku, ValoresContados valores, String username);

    void pular(Long id, String sku, String username);

    ContagemCega pausar(Long id, String username);

    ContagemCega retomar(Long id, String username);

    ResumoEnvio enviar(Long id, String username);

    /** Quem iniciou ou o gerente; aberta ou em revisão. 403 para os outros. */
    ContagemCega cancelar(Long id, String username, boolean gerente);

    /**
     * A revisão do gerente (§2.5): esperado, contado, diferença em unidades e em R$ (custo e venda da foto) e as
     * vendas entre a foto e a contagem de cada item.
     */
    Revisao revisao(Long id);

    /** Os totais de cada contagem {@code EM_REVISAO}, da mais antiga para a mais nova ("Precisa de você"). */
    List<AguardandoAprovacao> aguardandoAprovacao();

    /**
     * Quando cada categoria foi contada pela última vez (contagem encerrada, item contado e não ignorado). Nunca
     * contada: {@code lastApprovedAt} e {@code days} nulos, e vem primeiro. {@code warehouseCode} nulo = todos os
     * depósitos.
     */
    List<UltimaContagem> ultimaPorCategoria(String warehouseCode);

    /** Movimentos do item (todos os níveis, no cigarro) de 7 dias antes da foto até agora, com aberturas de caixa. */
    List<MovimentoDoItem> movimentos(Long id, String sku);

    /**
     * Decisões do gerente (§2.6), aplicadas na hora: APROVADO lança o ajuste (delta contado − esperado no momento,
     * com origem {@code STOCK_COUNT}), marca caixas perdidas e cria as que sobraram; IGNORADO não mexe no estoque;
     * RECONTAGEM devolve o item à fila e reabre a contagem. {@code finish} encerra: APROVADA, ou PARCIAL com
     * ignorado ou recontagem pendente. Devolve a revisão atualizada.
     */
    Revisao aprovar(Long id, List<PedidoDecisao> decisoes, boolean finish, String username);

    /** O item como quem conta o vê: sem esperado. {@code counted} é só o que já foi digitado. */
    record ItemCego(String sku, String productName, String variantLabel, String brand, String category,
            String barcode, String imageUrl, TipoItemContagem kind, Map<NivelCigarro, String> cigarroSkus,
            int position, int total, Contado counted, boolean skipped) {

        public ItemCego(String sku, String productName, String variantLabel, String brand, String category,
                String barcode, String imageUrl, TipoItemContagem kind, int position, int total, Contado counted,
                boolean skipped) {
            this(sku, productName, variantLabel, brand, category, barcode, imageUrl, kind, null, position, total,
                    counted, skipped);
        }
    }

    record Contado(BigDecimal units, Integer closedBoxes, BigDecimal loose, List<String> scannedBoxCodes,
            Map<NivelCigarro, Integer> packaging, boolean notFound) {

        public Contado(BigDecimal units, Integer closedBoxes, BigDecimal loose, List<String> scannedBoxCodes,
                boolean notFound) {
            this(units, closedBoxes, loose, scannedBoxCodes, null, notFound);
        }
    }

    /** Uma decisão do {@code ApproveRequest}. {@code extraBoxUnits}: unidades de cada caixa a mais, se informado. */
    record PedidoDecisao(String sku, DecisaoContagem decision, MotivoDiferenca reason, String reasonText,
            String recountBy, Integer extraBoxUnits) {
    }

    record Revisao(Long id, Integer displayNumber, StockCountStatus status, String startedBy, Instant snapshotAt,
            Instant submittedAt, String approvedBy, Instant approvedAt, Totais totals, List<ItemRevisao> items) {
    }

    record Totais(int items, int withDiff, BigDecimal diffCost, BigDecimal diffSale, int closedBoxesMissing) {
    }

    record AguardandoAprovacao(Long id, Integer displayNumber, Totais totals) {
    }

    /** {@code categoryId} nulo: produtos sem categoria. {@code days}: dias corridos no fuso da loja. */
    record UltimaContagem(Long categoryId, String name, Instant lastApprovedAt, Long days) {
    }

    /** {@code packaging}: cigarro, por nível. */
    record Quantidades(BigDecimal total, Integer closedBoxes, BigDecimal loose,
            Map<NivelCigarro, ? extends Number> packaging) {
    }

    record ItemRevisao(String sku, String productName, String variantLabel, String category, TipoItemContagem kind,
            Quantidades expected, Quantidades counted, BigDecimal diffUnits, BigDecimal diffCost, BigDecimal diffSale,
            BigDecimal salesDuring, String countedBy, Instant countedAt, boolean recounted, BigDecimal firstAttempt,
            boolean skipped, boolean notFound, List<FlagRevisao> flags, DecisaoContagem decision,
            MotivoDiferenca reason, String reasonText, String decidedBy, String recountBy) {
    }

    /**
     * Um movimento do SKU na janela da revisão. {@code type}: o da movimentação ({@code ENTRADA}, {@code SAIDA},
     * {@code AJUSTE}) ou {@code ABERTURA_CAIXA}/{@code CAIXA_PERDIDA}.
     */
    record MovimentoDoItem(String id, String sku, String type, BigDecimal quantity, String reason, String username,
            Instant createdAt, String orderNumber, String boxCode) {
    }

    record Progresso(int total, int counted, int skipped, int notFound, List<PorCategoria> byCategory) {
    }

    record PorCategoria(Long categoryId, String name, int total, int counted) {
    }

    record ResumoEnvio(int counted, int skipped, int notFound) {
    }
}
