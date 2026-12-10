package com.cernecommerce.adapter.in.dtos.response;

import com.cernecommerce.core.domain.model.estoque.caixa.BoxComposition;
import com.cernecommerce.core.domain.model.estoque.caixa.BoxOpenReason;
import com.cernecommerce.core.domain.model.estoque.caixa.BoxSummary;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBox;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBoxStatus;
import com.cernecommerce.core.ports.in.CaixaUseCase;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Respostas das caixas (PROMPT_BACKEND_CAIXAS_CONTAGEM §1, V223/V224). */
public final class StockBoxResponses {

    private StockBoxResponses() {
    }

    @Schema(name = "StockBox", description = "Uma caixa de um SKU num depósito")
    public record Box(Long id, String code, String sku, String warehouseCode, StockBoxStatus status, int initialUnits,
            int remainingUnits, Instant receivedAt, Instant openedAt, String openedBy, BoxOpenReason openReason,
            String openOrderNumber, Instant emptiedAt, Instant lostAt) {

        public static Box from(CaixaUseCase.CaixaVisao v) {
            StockBox b = v.caixa();
            return new Box(b.id(), b.code(), b.sku(), v.warehouseCode(), b.status(), b.initialUnits(),
                    b.remainingUnits(), b.receivedAt(), b.openedAt(), b.openedBy(), b.openReason(),
                    v.openOrderNumber(), b.emptiedAt(), b.lostAt());
        }
    }

    @Schema(name = "BoxSummary", description = "Fechadas, abertas e soltas do SKU; soltas = saldo − caixas")
    public record Summary(int closed, int closedUnits, List<Open> open, BigDecimal loose) {

        public static Summary from(BoxSummary s) {
            return s == null ? null : new Summary(s.closed(), s.closedUnits(),
                    s.open().stream().map(o -> new Open(o.code(), o.remaining(), o.initial())).toList(), s.loose());
        }
    }

    @Schema(name = "BoxSummaryOpen")
    public record Open(String code, int remaining, int initial) {
    }

    @Schema(name = "BoxCreated", description = "Caixa criada pela entrada, para a etiqueta")
    public record Created(Long id, String code, int units) {

        public static Created from(StockBox b) {
            return new Created(b.id(), b.code(), b.initialUnits());
        }
    }

    @Schema(name = "ReceiptBoxCreated", description = "Caixa criada pelo recebimento, para a etiqueta")
    public record ReceiptCreated(Long id, String code, int units, String sku, String productName) {

        public static ReceiptCreated from(CaixaUseCase.CaixaDoRecebimento c) {
            return new ReceiptCreated(c.id(), c.code(), c.units(), c.sku(), c.productName());
        }
    }

    @Schema(name = "BoxOpenedByOrder", description = "Caixa que esta venda abriu (\"Caixa CX-0142 aberta (12 un.)\")")
    public record Opened(String sku, String productName, String code, int units) {

        public static Opened from(CaixaUseCase.CaixaDoPedido c) {
            return new Opened(c.sku(), c.productName(), c.code(), c.units());
        }
    }

    @Schema(name = "BoxLastComposition")
    public record Composition(List<Integer> boxes, BigDecimal loose) {

        public static Composition from(BoxComposition c) {
            return new Composition(c.boxes(), c.loose());
        }
    }

    @Schema(name = "BoxAlert", description = "CAIXA_ABERTA_PARADA (com dias) ou CAIXAS_ABERTAS_MULTIPLAS")
    public record Alert(CaixaUseCase.TipoAlerta tipo, String sku, String productName, String warehouseCode,
            List<String> boxCodes, Long dias) {

        public static Alert from(CaixaUseCase.Alerta a) {
            return new Alert(a.tipo(), a.sku(), a.productName(), a.warehouseCode(), a.boxCodes(), a.dias());
        }
    }
}
