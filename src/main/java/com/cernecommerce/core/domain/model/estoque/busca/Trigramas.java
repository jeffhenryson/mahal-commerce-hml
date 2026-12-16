package com.cernecommerce.core.domain.model.estoque.busca;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * {@code word_similarity} do {@code pg_trgm}, em Java: a maior fração dos trigramas de {@code a} que aparece num
 * trecho contínuo de palavras de {@code b}. Serve ao fallback aproximado da busca (PROMPT_BACKEND_BUSCA_PRODUTOS
 * §3.2, passo 4) no H2 do perfil {@code dev}, onde não há {@code pg_trgm}, e para achar a palavra do documento que
 * a busca aproximada casou ({@code termosCasados}).
 *
 * <p>Como no {@code pg_trgm}: cada palavra (só letras e dígitos) leva dois espaços antes e um depois, e os
 * trigramas são conjuntos. O valor pode diferir um pouco do Postgres em trechos de várias palavras, mas para uma
 * palavra contra outra é o mesmo.</p>
 */
public final class Trigramas {

    private static final Pattern SEPARADOR = Pattern.compile("[^\\p{L}\\p{N}]+");

    private Trigramas() {
    }

    public static double wordSimilarity(String a, String b) {
        List<String> palavrasA = palavras(a);
        Set<String> alvo = trigramas(palavrasA);
        if (alvo.isEmpty()) {
            return 0;
        }
        List<String> palavrasB = palavras(b);
        int largura = Math.max(1, palavrasA.size());
        double melhor = 0;
        for (int i = 0; i < palavrasB.size(); i++) {
            Set<String> trecho = new HashSet<>();
            for (int j = i; j < Math.min(palavrasB.size(), i + largura); j++) {
                trecho.addAll(trigramas(List.of(palavrasB.get(j))));
                long comuns = alvo.stream().filter(trecho::contains).count();
                melhor = Math.max(melhor, (double) comuns / alvo.size());
            }
        }
        return melhor;
    }

    static List<String> palavras(String texto) {
        List<String> out = new ArrayList<>();
        if (texto == null) {
            return out;
        }
        for (String p : SEPARADOR.split(texto.toLowerCase(Locale.ROOT))) {
            if (!p.isEmpty()) {
                out.add(p);
            }
        }
        return out;
    }

    static Set<String> trigramas(List<String> palavras) {
        Set<String> out = new HashSet<>();
        for (String palavra : palavras) {
            String p = "  " + palavra + " ";
            for (int i = 0; i + 3 <= p.length(); i++) {
                out.add(p.substring(i, i + 3));
            }
        }
        return out;
    }
}
