package com.cernecommerce.core.domain.model.estoque.contagem;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * A diferença de um item contado, em unidades: {@code contado − esperado no momento} (§2.6). A revisão mostra este
 * número e a aprovação lança exatamente ele, para as vendas depois da contagem continuarem valendo.
 *
 * <p><b>Caixas.</b> O total contado somou as {@code n} fechadas mais antigas, então as que faltam são as mais
 * recentes e a diferença delas já está no total. As que sobram valem a mediana das fechadas da hora da contagem; sem
 * fechada nenhuma naquela hora o tamanho era desconhecido, e vale {@code tamanhoCaixaExtra} (a mediana da última
 * composição de entrada, ou o informado pelo gerente) — sem ele, as caixas a mais não entram.</p>
 *
 * @param diffUnits             contado − esperado, em unidades (no cigarro, do nível mais baixo)
 * @param caixasFaltando        fechadas a menos (viram PERDIDA na aprovação)
 * @param caixasSobrando        fechadas a mais (viram caixas novas na aprovação, se {@code unidadesPorCaixaExtra > 0})
 * @param unidadesPorCaixaExtra unidades de cada caixa a mais
 * @param diffSoltas            soltas contadas − esperadas (caixas)
 * @param porNivel              cigarro: contado − esperado em cada nível
 */
public record DiferencaItem(BigDecimal diffUnits, int caixasFaltando, int caixasSobrando, int unidadesPorCaixaExtra,
        BigDecimal diffSoltas, Map<NivelCigarro, BigDecimal> porNivel, List<FlagRevisao> flags) {

    public static final DiferencaItem NENHUMA = new DiferencaItem(BigDecimal.ZERO, 0, 0, 0, BigDecimal.ZERO,
            Map.of(), List.of());

    public DiferencaItem {
        porNivel = porNivel == null ? Map.of() : Map.copyOf(porNivel);
        flags = flags == null ? List.of() : List.copyOf(flags);
    }

    public static DiferencaItem de(ItemContagem i, Integer tamanhoCaixaExtra) {
        if (!i.contado()) {
            return NENHUMA;
        }
        BigDecimal contado = zero(i.countedQuantity());
        BigDecimal esperado = zero(i.expectedAtCount());
        return switch (i.kind()) {
            case CAIXAS -> caixas(i, contado.subtract(esperado), tamanhoCaixaExtra);
            case CIGARRO -> {
                Map<NivelCigarro, BigDecimal> porNivel = i.cigarro().diferencaPorNivel();
                BigDecimal diff = i.cigarro().emUnidades(porNivel);
                yield new DiferencaItem(diff, 0, 0, 0, BigDecimal.ZERO, porNivel, sobra(diff, new ArrayList<>()));
            }
            default -> {
                BigDecimal diff = contado.subtract(esperado);
                yield new DiferencaItem(diff, 0, 0, 0, BigDecimal.ZERO, Map.of(), sobra(diff, new ArrayList<>()));
            }
        };
    }

    private static DiferencaItem caixas(ItemContagem i, BigDecimal bruto, Integer tamanhoCaixaExtra) {
        int dc = (i.countedClosedBoxes() == null ? 0 : i.countedClosedBoxes())
                - (i.expectedClosedAtCount() == null ? 0 : i.expectedClosedAtCount());
        BigDecimal dl = zero(i.countedLoose()).subtract(zero(i.expectedLooseAtCount()));
        BigDecimal unidadesDasCaixas = bruto.subtract(dl);
        int faltando = 0;
        int sobrando = 0;
        int porCaixa = 0;
        if (dc < 0) {
            faltando = -dc;
        } else if (dc > 0) {
            sobrando = dc;
            porCaixa = unidadesDasCaixas.divide(BigDecimal.valueOf(dc), 0, RoundingMode.DOWN).intValue();
            if (porCaixa <= 0) {
                porCaixa = tamanhoCaixaExtra == null || tamanhoCaixaExtra < 1 ? 0 : tamanhoCaixaExtra;
            }
            unidadesDasCaixas = BigDecimal.valueOf((long) dc * porCaixa);
        }
        BigDecimal diff = unidadesDasCaixas.add(dl);
        List<FlagRevisao> flags = new ArrayList<>();
        if (faltando > 0) {
            flags.add(FlagRevisao.CAIXA_FECHADA_FALTANDO);
        }
        if (dl.signum() < 0) {
            flags.add(FlagRevisao.SOLTAS_ABAIXO);
        }
        return new DiferencaItem(diff, faltando, sobrando, porCaixa, dl, Map.of(), sobra(diff, flags));
    }

    private static List<FlagRevisao> sobra(BigDecimal diff, List<FlagRevisao> flags) {
        if (diff.signum() > 0) {
            flags.add(FlagRevisao.SOBRA);
        }
        return flags;
    }

    /**
     * A diferença em R$, com o preço (custo ou venda) que {@code precoDoSku} devolver para cada SKU; nulo vale zero.
     * No cigarro a conta é nível a nível, porque cada nível tem o seu SKU e o seu preço.
     */
    public BigDecimal emReais(ItemContagem i, Function<String, BigDecimal> precoDoSku) {
        BigDecimal total = BigDecimal.ZERO;
        if (i.kind() == TipoItemContagem.CIGARRO) {
            for (var e : porNivel.entrySet()) {
                total = total.add(e.getValue().multiply(zero(precoDoSku.apply(i.cigarro().skus().get(e.getKey())))));
            }
        } else {
            total = diffUnits.multiply(zero(precoDoSku.apply(i.sku())));
        }
        return total.setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Falta algo cujo preço é desconhecido (nulo ou zero), e por isso {@link #emReais} mostra menos do que se perdeu.
     * No cigarro basta um nível em falta sem preço.
     */
    public boolean faltaSemPreco(ItemContagem i, Function<String, BigDecimal> precoDoSku) {
        if (i.kind() == TipoItemContagem.CIGARRO) {
            return porNivel.entrySet().stream().anyMatch(e -> e.getValue().signum() < 0
                    && zero(precoDoSku.apply(i.cigarro().skus().get(e.getKey()))).signum() == 0);
        }
        return diffUnits.signum() < 0 && zero(precoDoSku.apply(i.sku())).signum() == 0;
    }

    private static BigDecimal zero(BigDecimal v) {
        return v == null ? BigDecimal.ZERO : v;
    }

    public boolean temDiferenca() {
        return diffUnits.signum() != 0 || caixasFaltando > 0 || caixasSobrando > 0
                || porNivel.values().stream().anyMatch(d -> d.signum() != 0);
    }
}
