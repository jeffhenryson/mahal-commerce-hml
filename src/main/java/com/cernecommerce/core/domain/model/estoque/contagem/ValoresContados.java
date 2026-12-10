package com.cernecommerce.core.domain.model.estoque.contagem;

import com.cernecommerce.core.domain.exception.estoque.InvalidCountItemException;

import java.math.BigDecimal;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * O que o operador digitou para um item ({@code CountItemRequest}). Qual campo vale depende do tipo do item:
 * {@code units} em UNIDADES, {@code closedBoxes} + {@code loose} em CAIXAS, {@code packaging} (nível → quantidade:
 * {@code CARTEIRA}, {@code MACO}, {@code UNIDADE}) em CIGARRO. {@code notFound} = zero em tudo.
 */
public record ValoresContados(BigDecimal units, Integer closedBoxes, BigDecimal loose, List<String> scannedBoxCodes,
        Map<String, Integer> packaging, boolean notFound) {

    public ValoresContados {
        if (units != null && units.signum() < 0) {
            throw new InvalidCountItemException("units não pode ser negativo");
        }
        if (closedBoxes != null && closedBoxes < 0) {
            throw new InvalidCountItemException("closedBoxes não pode ser negativo");
        }
        if (loose != null && loose.signum() < 0) {
            throw new InvalidCountItemException("loose não pode ser negativo");
        }
        packaging = packaging == null ? Map.of() : Map.copyOf(packaging);
        for (var e : packaging.entrySet()) {
            nivel(e.getKey());
            if (e.getValue() == null || e.getValue() < 0) {
                throw new InvalidCountItemException("packaging." + e.getKey() + " precisa ser zero ou mais");
            }
        }
        scannedBoxCodes = scannedBoxCodes == null ? List.of() : List.copyOf(scannedBoxCodes);
    }

    public static ValoresContados unidades(BigDecimal units) {
        return new ValoresContados(units, null, null, null, null, false);
    }

    public static ValoresContados caixas(int closedBoxes, BigDecimal loose, List<String> scannedBoxCodes) {
        return new ValoresContados(null, closedBoxes, loose, scannedBoxCodes, null, false);
    }

    public static ValoresContados cigarro(Map<String, Integer> packaging) {
        return new ValoresContados(null, null, null, null, packaging, false);
    }

    public static ValoresContados naoEncontrado() {
        return new ValoresContados(null, null, null, null, null, true);
    }

    /** {@code packaging} com as chaves já como {@link NivelCigarro}. */
    public Map<NivelCigarro, Integer> porNivel() {
        Map<NivelCigarro, Integer> out = new EnumMap<>(NivelCigarro.class);
        packaging.forEach((k, v) -> out.put(nivel(k), v));
        return out;
    }

    private static NivelCigarro nivel(String chave) {
        try {
            return NivelCigarro.valueOf(chave.trim().toUpperCase(Locale.ROOT));
        } catch (RuntimeException e) {
            throw new InvalidCountItemException("nível de cigarro desconhecido: " + chave
                    + " (use CARTEIRA, MACO ou UNIDADE)");
        }
    }
}
