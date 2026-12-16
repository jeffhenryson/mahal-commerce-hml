package com.cernecommerce.core.domain.model.estoque.busca;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * As expansões de sinônimo que valem para uma busca (PROMPT_BACKEND_BUSCA_PRODUTOS §3.2, passo 2; fatia D): termo
 * normalizado → expansões normalizadas. Num sentido só: {@code narga → narguile} faz "narga" achar narguilé, não o
 * contrário.
 *
 * <p>Cada palavra da busca casa com ela mesma, com a raiz (plural = singular) e, se a palavra ou a raiz tiver
 * sinônimo, com as expansões e as raízes delas. {@code nargas} → raiz {@code narga} → {@code narguile}.</p>
 */
public record Sinonimos(Map<String, List<String>> porTermo) {

    public static final Sinonimos NENHUM = new Sinonimos(Map.of());

    /** Um sinônimo que a busca usou, para o envelope ({@code sinonimosAplicados}). */
    public record Aplicado(String termo, List<String> expandiuPara) {

        public Aplicado {
            expandiuPara = List.copyOf(expandiuPara);
        }
    }

    public Sinonimos {
        porTermo = porTermo == null ? Map.of() : Map.copyOf(porTermo);
    }

    /** As chaves que a busca pode usar: cada palavra e a raiz dela. É o que se pergunta ao cadastro. */
    public static List<String> chavesDe(String termo) {
        Set<String> chaves = new LinkedHashSet<>();
        for (String palavra : BuscaTexto.palavras(termo)) {
            chaves.add(palavra);
            chaves.add(BuscaTexto.raiz(palavra));
        }
        return List.copyOf(chaves);
    }

    /** As expansões da palavra: as da própria palavra e, depois, as da raiz. Vazia sem sinônimo. */
    public List<String> expansoes(String palavra) {
        Set<String> out = new LinkedHashSet<>();
        for (String chave : chaves(palavra)) {
            out.addAll(porTermo.getOrDefault(chave, List.of()));
        }
        return List.copyOf(out);
    }

    /** Tudo com que a palavra casa: ela, a raiz, cada expansão e a raiz de cada expansão de uma palavra só. */
    public List<String> alternativas(String palavra) {
        Set<String> out = new LinkedHashSet<>();
        out.add(palavra);
        out.add(BuscaTexto.raiz(palavra));
        for (String e : expansoes(palavra)) {
            out.add(e);
            if (!e.contains(" ")) {
                out.add(BuscaTexto.raiz(e));
            }
        }
        return List.copyOf(out);
    }

    /** Os sinônimos que a busca usou, uma vez cada, na ordem das palavras. A chave é o termo cadastrado. */
    public List<Aplicado> aplicados(String termo) {
        Map<String, Aplicado> out = new LinkedHashMap<>();
        for (String palavra : BuscaTexto.palavras(termo)) {
            for (String chave : chaves(palavra)) {
                List<String> e = porTermo.get(chave);
                if (e != null && !e.isEmpty()) {
                    out.putIfAbsent(chave, new Aplicado(chave, e));
                }
            }
        }
        return new ArrayList<>(out.values());
    }

    public boolean vazio() {
        return porTermo.isEmpty();
    }

    private static Set<String> chaves(String palavra) {
        Set<String> chaves = new LinkedHashSet<>();
        chaves.add(palavra);
        chaves.add(BuscaTexto.raiz(palavra));
        return chaves;
    }
}
