package com.cernecommerce.core.domain.model.estoque.busca;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Normalização da busca de produtos (PROMPT_BACKEND_BUSCA_PRODUTOS §1), a mesma do motor do navegador
 * ({@code busca.util.ts} no front). Servidor e navegador precisam normalizar igual, senão o mesmo termo acha
 * no PDV e não acha no catálogo.
 *
 * <p>No Postgres, o documento de busca é montado pela função {@code busca_documento} da V233, que espelha
 * {@link #documento}. No H2 do perfil {@code dev}, quem o monta é esta classe (via
 * {@code H2BuscaDocumentoTrigger}). As duas mudam juntas.</p>
 */
public final class BuscaTexto {

    private static final Pattern MARCAS = Pattern.compile("\\p{M}+");
    private static final Pattern ESPACOS = Pattern.compile("\\s+");
    /** Hex de cor no fim do valor de atributo ("Preta #000000"): não é algo que alguém busca. */
    private static final Pattern HEX_COR = Pattern.compile("#[0-9a-f]{3,8}\\b");
    /** Medida com ou sem espaço: o documento leva as duas grafias. */
    private static final Pattern MEDIDA = Pattern.compile("(\\d+(?:[.,]\\d+)?)\\s?(kg|mg|ml|g|l|un|cm|mm)\\b");

    private BuscaTexto() {
    }

    /** {@code lower(unaccent(texto))}, com os espaços juntados e sem as pontas. Nulo vira vazio. */
    public static String normalizar(String texto) {
        if (texto == null) {
            return "";
        }
        String semAcento = MARCAS.matcher(Normalizer.normalize(texto, Normalizer.Form.NFD)).replaceAll("");
        return ESPACOS.matcher(semAcento.toLowerCase(Locale.ROOT)).replaceAll(" ").trim();
    }

    /** As palavras do termo normalizado, na ordem digitada, sem repetidas. */
    public static List<String> palavras(String termo) {
        String n = normalizar(termo);
        if (n.isEmpty()) {
            return List.of();
        }
        return Arrays.stream(n.split(" ")).distinct().toList();
    }

    /**
     * Plural vira singular (§1.3): vale a primeira regra que casar, e só em palavras de 4 letras ou mais.
     * A palavra casa quando ela <b>ou</b> a raiz aparece no documento.
     */
    public static String raiz(String palavra) {
        String p = Objects.requireNonNull(palavra);
        int n = p.length();
        if (n < 4) {
            return p;
        }
        if (p.endsWith("oes") || p.endsWith("aes") || p.endsWith("aos")) {
            return p.substring(0, n - 3) + "ao";
        }
        if (n >= 5 && p.endsWith("ais")) {
            return p.substring(0, n - 3) + "al";
        }
        if (n >= 5 && p.endsWith("eis")) {
            return p.substring(0, n - 3) + "el";
        }
        if (p.endsWith("ns")) {
            return p.substring(0, n - 2) + "m";
        }
        if (n >= 5 && (p.endsWith("res") || p.endsWith("zes") || p.endsWith("ses"))) {
            return p.substring(0, n - 2);
        }
        if (p.endsWith("s") && !p.endsWith("ss")) {
            return p.substring(0, n - 1);
        }
        return p;
    }

    /**
     * O documento de busca de um produto (§2.1): as partes juntas e normalizadas, sem o hex de cor, e com as
     * duas grafias de cada medida no fim ({@code "50 g"} leva {@code "50 g 50g"}). Partes nulas ou vazias
     * são ignoradas.
     */
    public static String documento(List<String> partes) {
        List<String> uteis = new ArrayList<>();
        for (String parte : partes) {
            if (parte != null && !parte.isBlank()) {
                uteis.add(parte);
            }
        }
        String base = normalizar(HEX_COR.matcher(normalizar(String.join(" ", uteis))).replaceAll(" "));
        StringBuilder doc = new StringBuilder(base);
        Matcher m = MEDIDA.matcher(base);
        while (m.find()) {
            doc.append(' ').append(m.group(1)).append(' ').append(m.group(2))
                    .append(' ').append(m.group(1)).append(m.group(2));
        }
        return doc.toString();
    }
}
