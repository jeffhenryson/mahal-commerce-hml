package com.cernecommerce.adapter.in.dtos.response;

import com.cernecommerce.core.domain.model.estoque.StockCountStatus;
import com.cernecommerce.core.domain.model.estoque.contagem.DecisaoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.FlagRevisao;
import com.cernecommerce.core.domain.model.estoque.contagem.MotivoDiferenca;
import com.cernecommerce.core.domain.model.estoque.contagem.NivelCigarro;
import com.cernecommerce.core.domain.model.estoque.contagem.ResultadoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.TipoItemContagem;
import com.cernecommerce.core.ports.in.ContagemCegaUseCase;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Respostas da contagem cega (PROMPT_BACKEND_CAIXAS_CONTAGEM §2.3, §2.5). As de quem conta ({@link BlindItem},
 * {@link ItemResult}, {@link Progress}, {@link SubmitSummary}) não têm esperado, diferença ou vendas durante; só
 * {@link Review} (gerente) os tem.
 */
public final class ContagemCegaResponses {

    private ContagemCegaResponses() {
    }

    @Schema(name = "BlindItem", description = "Item como quem conta o vê. `counted` é só o que a própria pessoa "
            + "já digitou; `cigarro.skus` traz o SKU de cada nível (CARTEIRA, MACO, UNIDADE) no item CIGARRO")
    public record BlindItem(String sku, String productName, String variantLabel, String brand, String category,
            String barcode, String imageUrl, TipoItemContagem kind, Cigarro cigarro, int position,
            int total, Counted counted, boolean skipped) {

        public static BlindItem from(ContagemCegaUseCase.ItemCego i) {
            ContagemCegaUseCase.Contado c = i.counted();
            return new BlindItem(i.sku(), i.productName(), i.variantLabel(), i.brand(), i.category(), i.barcode(),
                    i.imageUrl(), i.kind(), i.cigarroSkus() == null ? null : new Cigarro(i.cigarroSkus()),
                    i.position(), i.total(),
                    c == null ? null : new Counted(c.units(), c.closedBoxes(), c.loose(), c.scannedBoxCodes(),
                            c.packaging(), c.notFound()),
                    i.skipped());
        }
    }

    @Schema(name = "BlindCigarro")
    public record Cigarro(Map<NivelCigarro, String> skus) {
    }

    @Schema(name = "BlindCounted")
    public record Counted(BigDecimal units, Integer closedBoxes, BigDecimal loose, List<String> scannedBoxCodes,
            Map<NivelCigarro, Integer> packaging, boolean notFound) {
    }

    @Schema(name = "CountItemResult", description = "ACCEPTED, ou RECOUNT_REQUESTED (sem dizer acima ou abaixo)")
    public record ItemResult(ResultadoContagem status) {
    }

    @Schema(name = "StockCountProgress")
    public record Progress(int total, int counted, int skipped, int notFound, List<CategoryProgress> byCategory) {

        public static Progress from(ContagemCegaUseCase.Progresso p) {
            return new Progress(p.total(), p.counted(), p.skipped(), p.notFound(), p.byCategory().stream()
                    .map(c -> new CategoryProgress(c.categoryId(), c.name(), c.total(), c.counted())).toList());
        }
    }

    @Schema(name = "StockCountCategoryProgress")
    public record CategoryProgress(Long categoryId, String name, int total, int counted) {
    }

    @Schema(name = "StockCountSubmitSummary", description = "Resumo cego do envio")
    public record SubmitSummary(int counted, int skipped, int notFound) {

        public static SubmitSummary from(ContagemCegaUseCase.ResumoEnvio r) {
            return new SubmitSummary(r.counted(), r.skipped(), r.notFound());
        }
    }

    // ── Revisão (só ESTOQUE_STOCK_MANAGE) ──────────────────────────────────────────────────────

    @Schema(name = "StockCountReview", description = "Revisão do gerente: a única resposta com esperado e diferença")
    public record Review(Long id, Integer displayNumber, StockCountStatus status, String startedBy, Instant snapshotAt,
            Instant submittedAt, String approvedBy, Instant approvedAt, ReviewTotals totals, List<ReviewItem> items) {

        public static Review from(ContagemCegaUseCase.Revisao r) {
            ContagemCegaUseCase.Totais t = r.totals();
            return new Review(r.id(), r.displayNumber(), r.status(), r.startedBy(), r.snapshotAt(), r.submittedAt(),
                    r.approvedBy(), r.approvedAt(), new ReviewTotals(t.items(), t.withDiff(), t.diffCost(),
                            t.diffSale(), t.closedBoxesMissing()),
                    r.items().stream().map(ReviewItem::from).toList());
        }
    }

    @Schema(name = "StockCountReviewTotals")
    public record ReviewTotals(int items, int withDiff, BigDecimal diffCost, BigDecimal diffSale,
            int closedBoxesMissing) {
    }

    @Schema(name = "StockCountReviewQuantities", description = "`packaging`: cigarro, por nível")
    public record Quantities(BigDecimal total, Integer closedBoxes, BigDecimal loose,
            Map<NivelCigarro, ? extends Number> packaging) {

        static Quantities from(ContagemCegaUseCase.Quantidades q) {
            return q == null ? null : new Quantities(q.total(), q.closedBoxes(), q.loose(),
                    q.packaging() == null || q.packaging().isEmpty() ? null : q.packaging());
        }
    }

    @Schema(name = "StockCountReviewItem", description = "`counted` nulo quando o item não foi contado (pulado)")
    public record ReviewItem(String sku, String productName, String variantLabel, String category,
            TipoItemContagem kind, Quantities expected, Quantities counted, BigDecimal diffUnits, BigDecimal diffCost,
            BigDecimal diffSale, BigDecimal salesDuring, String countedBy, Instant countedAt, boolean recounted,
            BigDecimal firstAttempt, boolean skipped, boolean notFound, List<FlagRevisao> flags,
            DecisaoContagem decision, MotivoDiferenca reason, String reasonText, String decidedBy, String recountBy) {

        static ReviewItem from(ContagemCegaUseCase.ItemRevisao i) {
            return new ReviewItem(i.sku(), i.productName(), i.variantLabel(), i.category(), i.kind(),
                    Quantities.from(i.expected()), Quantities.from(i.counted()), i.diffUnits(), i.diffCost(),
                    i.diffSale(), i.salesDuring(), i.countedBy(), i.countedAt(), i.recounted(), i.firstAttempt(),
                    i.skipped(), i.notFound(), i.flags(), i.decision(), i.reason(), i.reasonText(), i.decidedBy(),
                    i.recountBy());
        }
    }

    @Schema(name = "StockCountLastByCategory", description = "`lastApprovedAt` e `days` nulos: nunca contada. "
            + "`categoryId` nulo: produtos sem categoria")
    public record LastByCategory(Long categoryId, String name, Instant lastApprovedAt, Long days) {

        public static LastByCategory from(ContagemCegaUseCase.UltimaContagem u) {
            return new LastByCategory(u.categoryId(), u.name(), u.lastApprovedAt(), u.days());
        }
    }

    @Schema(name = "StockCountItemMovement", description = "`type`: ENTRADA, SAIDA, AJUSTE, ABERTURA_CAIXA ou "
            + "CAIXA_PERDIDA")
    public record Movement(String id, String sku, String type, BigDecimal quantity, String reason, String username,
            Instant createdAt, String orderNumber, String boxCode) {

        public static Movement from(ContagemCegaUseCase.MovimentoDoItem m) {
            return new Movement(m.id(), m.sku(), m.type(), m.quantity(), m.reason(), m.username(), m.createdAt(),
                    m.orderNumber(), m.boxCode());
        }
    }
}
