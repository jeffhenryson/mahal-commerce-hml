package com.cernecommerce.core.domain.model.crm;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Possíveis duplicados da base (PROMPT_BACKEND_CRM_FICHAS, A5): mesmo telefone, ou nome igual ou quase
 * (distância de edição até {@value #DISTANCIA_MAX}), só com nome e sobrenome. CPF e e-mail já são únicos.
 *
 * <p>Roda em Java, sem {@code pg_trgm}, pelo motivo da V208. Para não comparar todos com todos, o nome é
 * cortado em {@code DISTANCIA_MAX + 1} pedaços: com no máximo {@value #DISTANCIA_MAX} edições, pelo menos um
 * pedaço fica intacto no outro nome, deslocado no máximo {@value #DISTANCIA_MAX} posições.</p>
 *
 * <p>O grupo é transitivo: se A parece B e B parece C, os três ficam juntos.</p>
 */
public final class DetectorDuplicados {

    static final int DISTANCIA_MAX = 2;
    private static final int PEDACOS = DISTANCIA_MAX + 1;
    private static final int TELEFONE_MIN = 8;
    private static final Pattern ACENTOS = Pattern.compile("\\p{M}+");
    private static final Pattern ESPACOS = Pattern.compile("\\s+");

    private DetectorDuplicados() {
    }

    public enum Motivo { TELEFONE, NOME }

    /** @param telefone só dígitos, sem DDI ({@code phone_normalized}); nulo sem telefone */
    public record Identidade(Long id, String nome, String telefone) {
    }

    /** @param grupo menor id do grupo; @param motivos o que liga este cliente aos outros do grupo */
    public record Duplicado(Long grupo, List<Motivo> motivos) {
    }

    /** Só quem tem par, por id do cliente. */
    public static Map<Long, Duplicado> detectar(List<Identidade> clientes) {
        int n = clientes.size();
        int[] pai = new int[n];
        List<EnumSet<Motivo>> motivos = new ArrayList<>(n);
        for (int i = 0; i < n; i++) {
            pai[i] = i;
            motivos.add(EnumSet.noneOf(Motivo.class));
        }
        porTelefone(clientes, pai, motivos);
        porNome(clientes, pai, motivos);

        Map<Integer, Long> menorId = new HashMap<>();
        for (int i = 0; i < n; i++) {
            menorId.merge(raiz(pai, i), clientes.get(i).id(), Math::min);
        }
        Map<Long, Duplicado> out = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            if (!motivos.get(i).isEmpty()) {
                out.put(clientes.get(i).id(), new Duplicado(menorId.get(raiz(pai, i)), List.copyOf(motivos.get(i))));
            }
        }
        return out;
    }

    private static void porTelefone(List<Identidade> clientes, int[] pai, List<EnumSet<Motivo>> motivos) {
        Map<String, List<Integer>> grupos = new HashMap<>();
        for (int i = 0; i < clientes.size(); i++) {
            String tel = clientes.get(i).telefone();
            // "00000000000" é campo preenchido para passar, não um telefone em comum.
            if (tel != null && tel.length() >= TELEFONE_MIN && tel.chars().distinct().count() > 1) {
                grupos.computeIfAbsent(tel, k -> new ArrayList<>()).add(i);
            }
        }
        grupos.values().forEach(g -> juntar(g, Motivo.TELEFONE, pai, motivos));
    }

    private static void porNome(List<Identidade> clientes, int[] pai, List<EnumSet<Motivo>> motivos) {
        Map<String, List<Integer>> porNome = new HashMap<>();
        for (int i = 0; i < clientes.size(); i++) {
            String nome = normalizar(clientes.get(i).nome());
            if (nome.indexOf(' ') > 0) {
                porNome.computeIfAbsent(nome, k -> new ArrayList<>()).add(i);
            }
        }
        porNome.values().forEach(g -> juntar(g, Motivo.NOME, pai, motivos));

        // Do mais curto para o mais longo: cada nome só procura os já indexados, até 2 letras menores.
        List<String> nomes = new ArrayList<>(porNome.keySet());
        nomes.sort(Comparator.comparingInt(String::length).thenComparing(Comparator.naturalOrder()));
        Map<String, List<String>> indice = new HashMap<>();
        for (String nome : nomes) {
            Set<String> candidatos = new HashSet<>();
            for (int tam = Math.max(PEDACOS, nome.length() - DISTANCIA_MAX); tam <= nome.length(); tam++) {
                for (int p = 0; p < PEDACOS; p++) {
                    int inicio = inicioDoPedaco(tam, p);
                    int comprimento = inicioDoPedaco(tam, p + 1) - inicio;
                    int ultimo = Math.min(nome.length() - comprimento, inicio + DISTANCIA_MAX);
                    for (int s = Math.max(0, inicio - DISTANCIA_MAX); s <= ultimo; s++) {
                        candidatos.addAll(indice.getOrDefault(
                                chave(tam, p, nome.substring(s, s + comprimento)), List.of()));
                    }
                }
            }
            for (String outro : candidatos) {
                if (distancia(nome, outro) <= DISTANCIA_MAX) {
                    juntar(List.of(porNome.get(nome).get(0), porNome.get(outro).get(0)), Motivo.NOME, pai, motivos);
                    // Quem tem exatamente o mesmo nome entra junto: já estava na mesma raiz.
                    porNome.get(nome).forEach(i -> motivos.get(i).add(Motivo.NOME));
                    porNome.get(outro).forEach(i -> motivos.get(i).add(Motivo.NOME));
                }
            }
            for (int p = 0; p < PEDACOS; p++) {
                indice.computeIfAbsent(chave(nome.length(), p, nome.substring(inicioDoPedaco(nome.length(), p),
                        inicioDoPedaco(nome.length(), p + 1))), k -> new ArrayList<>()).add(nome);
            }
        }
    }

    private static int inicioDoPedaco(int tamanho, int pedaco) {
        return tamanho * pedaco / PEDACOS;
    }

    private static String chave(int tamanho, int pedaco, String texto) {
        return tamanho + "|" + pedaco + "|" + texto;
    }

    private static void juntar(List<Integer> grupo, Motivo motivo, int[] pai, List<EnumSet<Motivo>> motivos) {
        if (grupo.size() < 2) {
            return;
        }
        for (int i : grupo) {
            pai[raiz(pai, i)] = raiz(pai, grupo.get(0));
            motivos.get(i).add(motivo);
        }
    }

    private static int raiz(int[] pai, int i) {
        int r = i;
        while (pai[r] != r) {
            pai[r] = pai[pai[r]];
            r = pai[r];
        }
        return r;
    }

    /** Sem acento, caixa e espaços extras. */
    static String normalizar(String nome) {
        if (nome == null) {
            return "";
        }
        String semAcento = ACENTOS.matcher(Normalizer.normalize(nome, Normalizer.Form.NFD)).replaceAll("");
        return ESPACOS.matcher(semAcento.trim()).replaceAll(" ").toLowerCase(Locale.ROOT);
    }

    /** Levenshtein. */
    static int distancia(String a, String b) {
        int[] anterior = new int[b.length() + 1];
        int[] atual = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            anterior[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            atual[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int troca = anterior[j - 1] + (a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1);
                atual[j] = Math.min(troca, Math.min(anterior[j], atual[j - 1]) + 1);
            }
            int[] t = anterior;
            anterior = atual;
            atual = t;
        }
        return anterior[b.length()];
    }
}
