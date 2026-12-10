package com.cernecommerce.adapter.in.converter;

import com.cernecommerce.core.domain.model.estoque.StockCountStatus;
import com.cernecommerce.core.domain.model.estoque.contagem.DecisaoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.MotivoDiferenca;
import com.cernecommerce.core.domain.model.estoque.contagem.TipoItemContagem;
import com.cernecommerce.core.ports.in.ContagemCegaUseCase.ItemRevisao;
import com.cernecommerce.core.ports.in.ContagemCegaUseCase.Quantidades;
import com.cernecommerce.core.ports.in.ContagemCegaUseCase.Revisao;
import com.cernecommerce.core.ports.in.ContagemCegaUseCase.Totais;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Revisão de exemplo para os testes do CSV e do PDF. */
final class RevisaoDeTeste {

    static final Instant T = Instant.parse("2026-12-09T15:00:00Z");

    private RevisaoDeTeste() {
    }

    static ItemRevisao comFalta(String sku, String nome, String texto) {
        return new ItemRevisao(sku, nome, null, "Sedas", TipoItemContagem.UNIDADES,
                new Quantidades(new BigDecimal("10.000"), null, null, null),
                new Quantidades(new BigDecimal("8.500"), null, null, null), new BigDecimal("-1.500"),
                new BigDecimal("-1234.50"), new BigDecimal("-2000.00"), BigDecimal.ZERO, "ana", T, true,
                new BigDecimal("7"), false, false, List.of(), DecisaoContagem.APROVADO, MotivoDiferenca.OUTRO, texto,
                "gerente", null);
    }

    static ItemRevisao semDiferenca(String sku, String nome) {
        Quantidades dez = new Quantidades(BigDecimal.TEN, null, null, null);
        return new ItemRevisao(sku, nome, null, "Sedas", TipoItemContagem.UNIDADES, dez, dez, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, "ana", T, false, null, false, false, List.of(),
                null, null, null, null, null);
    }

    static ItemRevisao naoContado(String sku, String nome) {
        return new ItemRevisao(sku, nome, null, null, TipoItemContagem.UNIDADES,
                new Quantidades(BigDecimal.ONE, null, null, null), null, BigDecimal.ZERO, BigDecimal.ZERO,
                BigDecimal.ZERO, BigDecimal.ZERO, null, null, false, null, true, false, List.of(), null, null, null,
                null, null);
    }

    static Revisao revisao(ItemRevisao... itens) {
        return new Revisao(7L, 12, StockCountStatus.EM_REVISAO, "ana", T, T, null, null,
                new Totais(itens.length, 1, new BigDecimal("-1234.50"), new BigDecimal("-2000.00"), 0),
                List.of(itens));
    }
}
