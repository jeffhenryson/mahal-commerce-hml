package com.cernecommerce.core.domain.model.estoque.teste;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;

/** Veredito sugerido (§3) e sugestões do diálogo de decisão (§5) a partir das métricas. */
public final class RegrasTeste {

    private static final BigDecimal CEM = BigDecimal.valueOf(100);

    private RegrasTeste() {
    }

    /**
     * {@code APROVADO} com {@code percentVendido ≥ aprovar} ou lote esgotado antes do prazo; {@code REPROVADO}
     * abaixo de {@code reprovar}; {@code OBSERVAR} entre os dois.
     */
    public static TesteVeredito vereditoSugerido(TesteMetricas m, EstoqueConfig config, Instant venceEm) {
        if (m.esgotouEm() != null && m.esgotouEm().isBefore(venceEm)) {
            return TesteVeredito.APROVADO;
        }
        BigDecimal percent = m.percentVendido() == null ? BigDecimal.ZERO : m.percentVendido();
        if (percent.compareTo(BigDecimal.valueOf(config.testeAprovarPercent())) >= 0) {
            return TesteVeredito.APROVADO;
        }
        if (percent.compareTo(BigDecimal.valueOf(config.testeReprovarPercent())) < 0) {
            return TesteVeredito.REPROVADO;
        }
        return TesteVeredito.OBSERVAR;
    }

    /**
     * @param estoqueMinimo   {@code ceil(ritmoSemanal × reposicaoSemanas)}, mínimo 1
     * @param recompraQtd     {@code max(0, ceil(ritmoSemanal × recompraSemanas − estoqueAtual))}
     * @param precoLiquidacao custo médio do lote / (1 − margem mínima da loja); nulo sem custo
     */
    public record Sugestoes(BigDecimal estoqueMinimo, BigDecimal recompraQtd, BigDecimal precoLiquidacao) {
    }

    public static Sugestoes sugestoes(TesteMetricas m, EstoqueConfig config, BigDecimal estoqueAtual,
            BigDecimal margemMinimaPercent) {
        BigDecimal ritmo = m.ritmoSemanal() == null ? BigDecimal.ZERO : m.ritmoSemanal();
        BigDecimal minimo = ritmo.multiply(BigDecimal.valueOf(config.reposicaoSemanas()))
                .setScale(0, RoundingMode.CEILING).max(BigDecimal.ONE);
        BigDecimal recompra = ritmo.multiply(BigDecimal.valueOf(config.recompraSemanas()))
                .subtract(estoqueAtual == null ? BigDecimal.ZERO : estoqueAtual)
                .setScale(0, RoundingMode.CEILING).max(BigDecimal.ZERO);
        BigDecimal preco = null;
        BigDecimal custo = m.custoUnitarioMedio();
        BigDecimal margem = margemMinimaPercent == null ? BigDecimal.ZERO : margemMinimaPercent;
        if (custo != null && custo.signum() > 0 && margem.compareTo(CEM) < 0) {
            preco = custo.divide(BigDecimal.ONE.subtract(margem.divide(CEM, CalculadoraTeste.MC)),
                    2, RoundingMode.HALF_UP);
        }
        return new Sugestoes(minimo, recompra, preco);
    }

    /** Dias inteiros para as frases ("esgotou em 9 dias"): arredonda, mínimo 1. */
    public static long diasInteiros(BigDecimal dias) {
        if (dias == null) {
            return 0;
        }
        return Math.max(1, dias.setScale(0, RoundingMode.HALF_UP).longValue());
    }
}
