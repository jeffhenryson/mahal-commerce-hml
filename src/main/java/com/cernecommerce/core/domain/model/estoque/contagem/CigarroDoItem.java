package com.cernecommerce.core.domain.model.estoque.contagem;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.Map;

/**
 * Cigarro contado por modelo (§2.2): os SKUs de cada nível presentes na contagem, quantas unidades de baixo cada um
 * tem (UNIDADE = 1, MACO = 20, CARTEIRA = 200), e o contado e o esperado por nível.
 *
 * @param skus     nível → SKU (só os níveis do escopo)
 * @param fatores  nível → unidades do nível {@link NivelCigarro#UNIDADE} que ele contém
 * @param contado  nível → quantidade contada (vazio enquanto pendente)
 * @param esperado nível → saldo esperado no momento da contagem (vazio enquanto pendente)
 */
public record CigarroDoItem(Map<NivelCigarro, String> skus, Map<NivelCigarro, Integer> fatores,
        Map<NivelCigarro, Integer> contado, Map<NivelCigarro, BigDecimal> esperado) {

    public CigarroDoItem {
        if (skus == null || skus.isEmpty()) {
            throw new IllegalArgumentException("cigarro sem níveis");
        }
        skus = Map.copyOf(skus);
        fatores = fatores == null ? Map.of() : Map.copyOf(fatores);
        for (NivelCigarro n : skus.keySet()) {
            Integer f = fatores.get(n);
            if (f == null || f < 1) {
                throw new IllegalArgumentException("fator do nível " + n + " ausente");
            }
        }
        contado = contado == null ? Map.of() : Map.copyOf(contado);
        esperado = esperado == null ? Map.of() : Map.copyOf(esperado);
    }

    public static CigarroDoItem niveis(Map<NivelCigarro, String> skus, Map<NivelCigarro, Integer> fatores) {
        return new CigarroDoItem(skus, fatores, Map.of(), Map.of());
    }

    public CigarroDoItem com(Map<NivelCigarro, Integer> novoContado, Map<NivelCigarro, BigDecimal> novoEsperado) {
        return new CigarroDoItem(skus, fatores, novoContado, novoEsperado);
    }

    public CigarroDoItem limpo() {
        return new CigarroDoItem(skus, fatores, Map.of(), Map.of());
    }

    /** Σ quantidade × fator, em unidades do nível mais baixo. */
    public BigDecimal emUnidades(Map<NivelCigarro, ? extends Number> porNivel) {
        BigDecimal t = BigDecimal.ZERO;
        for (var e : porNivel.entrySet()) {
            if (e.getValue() != null) {
                t = t.add(new BigDecimal(e.getValue().toString()).multiply(BigDecimal.valueOf(fatores.get(e.getKey()))));
            }
        }
        return t;
    }

    /** contado − esperado em cada nível do item (níveis sem valor contam zero). */
    public Map<NivelCigarro, BigDecimal> diferencaPorNivel() {
        Map<NivelCigarro, BigDecimal> out = new EnumMap<>(NivelCigarro.class);
        for (NivelCigarro n : skus.keySet()) {
            BigDecimal c = contado.get(n) == null ? BigDecimal.ZERO : BigDecimal.valueOf(contado.get(n));
            BigDecimal e = esperado.getOrDefault(n, BigDecimal.ZERO);
            out.put(n, c.subtract(e));
        }
        return out;
    }

    public boolean contem(String sku) {
        return skus.containsValue(sku);
    }
}
