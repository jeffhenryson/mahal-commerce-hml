package com.cernecommerce.core.domain.model.estoque.contagem;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * O esperado de um SKU no instante em que foi contado (§2.4). Nunca sai para quem conta: serve à recontagem
 * automática e fica gravado no item para a revisão.
 *
 * <p>O {@code PUT} acontece no instante da contagem, então "saldo da foto + entradas − saídas até agora" é o saldo
 * atual do depósito; as caixas fechadas são as {@code FECHADA} de agora, em ordem de recebimento.</p>
 *
 * @param total   unidades esperadas (saldo); no cigarro, em unidades do nível mais baixo
 * @param caixas  unidades de cada caixa fechada, a mais antiga primeiro (vazio sem caixas)
 * @param niveis  cigarro: saldo de cada nível (vazio nos outros tipos)
 */
public record EsperadoNoMomento(BigDecimal total, List<Integer> caixas, Map<NivelCigarro, BigDecimal> niveis) {

    public EsperadoNoMomento {
        total = total == null ? BigDecimal.ZERO : total;
        caixas = caixas == null ? List.of() : List.copyOf(caixas);
        niveis = niveis == null ? Map.of() : Map.copyOf(niveis);
    }

    public EsperadoNoMomento(BigDecimal total, List<Integer> caixas) {
        this(total, caixas, Map.of());
    }

    public static EsperadoNoMomento unidades(BigDecimal total) {
        return new EsperadoNoMomento(total, List.of());
    }

    public static EsperadoNoMomento comCaixas(BigDecimal total, List<Integer> caixasFechadas) {
        return new EsperadoNoMomento(total, caixasFechadas);
    }

    /** Cigarro: o saldo de cada nível; o total sai em unidades do nível mais baixo. */
    public static EsperadoNoMomento cigarro(CigarroDoItem cigarro, Map<NivelCigarro, BigDecimal> porNivel) {
        return new EsperadoNoMomento(cigarro.emUnidades(porNivel), List.of(), porNivel);
    }

    public int fechadas() {
        return caixas.size();
    }

    /** Soltas esperadas: o que sobra fora das fechadas (abertas + avulsas). */
    public BigDecimal soltas() {
        return total.subtract(BigDecimal.valueOf(caixas.stream().mapToInt(Integer::intValue).sum()));
    }

    /**
     * Unidades de {@code n} caixas fechadas contadas: as {@code n} mais antigas; além das que o sistema tem, cada
     * extra vale a mediana das fechadas (sem fechada nenhuma, zero — o tamanho é desconhecido).
     */
    public int unidadesDe(int n) {
        int soma = 0;
        for (int i = 0; i < Math.min(n, caixas.size()); i++) {
            soma += caixas.get(i);
        }
        if (n > caixas.size()) {
            soma += (n - caixas.size()) * mediana();
        }
        return soma;
    }

    private int mediana() {
        if (caixas.isEmpty()) {
            return 0;
        }
        List<Integer> ordenadas = caixas.stream().sorted().toList();
        return ordenadas.get(ordenadas.size() / 2);
    }
}
