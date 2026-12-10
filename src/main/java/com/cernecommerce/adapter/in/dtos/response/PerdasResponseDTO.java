package com.cernecommerce.adapter.in.dtos.response;

import com.cernecommerce.core.domain.model.estoque.contagem.Perdas;
import com.cernecommerce.core.domain.model.estoque.contagem.Turno;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/** {@code GET /estoque/losses}: custo, venda e unidades são positivos (quanto se perdeu). */
@Schema(name = "StockLosses", description = "Perdas apuradas nas contagens aprovadas")
public record PerdasResponseDTO(BigDecimal totalCost, BigDecimal totalSale, List<Day> byPeriod,
        @Schema(description = "Os 10 de maior custo") List<Product> topProducts, List<Category> byCategory,
        @Schema(description = "Quem estava no caixa no intervalo, não quem causou a perda") List<Shift> byShift,
        @Schema(description = "Quem estava no caixa no intervalo, não quem causou a perda") List<Operator> byOperator,
        List<LostBox> lostBoxes,
        @Schema(description = "Quantos produtos têm perda sem custo conhecido (nem médio, nem no cadastro). Maior que "
                + "zero: `totalCost` está menor que o real") int productsWithoutCost) {

    @Schema(name = "StockLossDay")
    public record Day(LocalDate date, BigDecimal cost, BigDecimal sale) {
    }

    @Schema(name = "StockLossProduct", description = "`times`: em quantas contagens faltou")
    public record Product(String sku, String productName, BigDecimal units, BigDecimal cost, BigDecimal sale,
            int times) {
    }

    @Schema(name = "StockLossCategory", description = "`categoryId` nulo: sem categoria")
    public record Category(Long categoryId, String name, BigDecimal units, BigDecimal cost) {
    }

    @Schema(name = "StockLossShift")
    public record Shift(Turno shift, BigDecimal cost) {
    }

    @Schema(name = "StockLossOperator", description = "`name` nulo: o cadastro de usuário só tem o username")
    public record Operator(String username, String name, BigDecimal cost, BigDecimal units) {
    }

    @Schema(name = "StockLossBox")
    public record LostBox(String code, String sku, String productName, int units, Instant lostAt, Long countId) {
    }

    public static PerdasResponseDTO from(Perdas p) {
        return new PerdasResponseDTO(p.totalCost(), p.totalSale(),
                p.byPeriod().stream().map(d -> new Day(d.date(), d.cost(), d.sale())).toList(),
                p.topProducts().stream().map(i -> new Product(i.sku(), i.productName(), i.units(), i.cost(), i.sale(),
                        i.times())).toList(),
                p.byCategory().stream().map(c -> new Category(c.categoryId(), c.name(), c.units(), c.cost())).toList(),
                p.byShift().stream().map(t -> new Shift(t.shift(), t.cost())).toList(),
                p.byOperator().stream().map(o -> new Operator(o.username(), null, o.cost(), o.units())).toList(),
                p.lostBoxes().stream().map(b -> new LostBox(b.code(), b.sku(), b.productName(), b.units(), b.lostAt(),
                        b.countId())).toList(),
                p.productsWithoutCost());
    }
}
