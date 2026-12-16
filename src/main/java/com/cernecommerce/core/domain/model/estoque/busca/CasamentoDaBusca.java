package com.cernecommerce.core.domain.model.estoque.busca;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Regras da busca de produtos que olham um produto já achado (PROMPT_BACKEND_BUSCA_PRODUTOS §3.3 e §3.4): a
 * escala de nota, os termos que casaram e a variação que justificou o resultado. A nota em si é calculada no SQL,
 * porque a ordem por relevância precisa dela.
 */
public final class CasamentoDaBusca {

    /** Termo inteiro igual ao SKU ou ao EAN do produto ou de uma variação. */
    public static final int NOTA_CODIGO = 6;
    /** O nome começa com o termo inteiro. */
    public static final int NOTA_INICIO_DO_NOME = 5;
    /** O nome contém o termo inteiro como frase. */
    public static final int NOTA_FRASE_NO_NOME = 4;
    /** Todas as palavras (ou a raiz) estão no nome, em qualquer ordem. */
    public static final int NOTA_PALAVRAS_NO_NOME = 3;
    /** Casou, mas alguma palavra só está fora do nome (marca, categoria, atributo, SKU/EAN, variação). */
    public static final int NOTA_FORA_DO_NOME = 2;
    /** Só casou pelo fallback aproximado. */
    public static final int NOTA_APROXIMADA = 1;

    /** {@code word_similarity} mínima do fallback aproximado (§3.2, passo 4). */
    public static final double LIMIAR_APROXIMADA = 0.4;
    /** Só palavras com pelo menos estas letras são comparadas de forma aproximada; as menores, só exatas. */
    public static final int LETRAS_MIN_APROXIMADA = 4;

    private static final Pattern HEX_COR = Pattern.compile("\\s*#[0-9a-fA-F]{3,8}\\b");

    private CasamentoDaBusca() {
    }

    /** Uma variação do produto achado, com os campos em que a busca olha. */
    public record Variacao(String sku, String barcode, boolean ativa, BigDecimal estoque, List<String> valores) {

        public Variacao {
            estoque = estoque == null ? BigDecimal.ZERO : estoque;
            valores = valores == null ? List.of() : List.copyOf(valores);
        }
    }

    /** O fallback aproximado tem palavra para comparar? Sem palavra de 4 letras ou mais, não adianta repetir. */
    public static boolean temPalavraParaAproximar(String termo) {
        return BuscaTexto.palavras(termo).stream().anyMatch(p -> p.length() >= LETRAS_MIN_APROXIMADA);
    }

    /**
     * Os termos que casaram no documento do produto: a palavra e/ou a raiz que aparecem nele. Palavra que não
     * aparece (só casou pelo fallback aproximado) entra como a palavra do documento mais parecida com ela, para o
     * front pôr em negrito o que de fato está escrito.
     */
    public static List<String> termosCasados(String termo, String documento) {
        return termosCasados(termo, documento, Sinonimos.NENHUM);
    }

    /**
     * Com sinônimos (fatia D): entram também as expansões que aparecem no documento e, nesse caso, a palavra
     * digitada, mesmo que ela não apareça ({@code narga → narguile} dá {@code ["narga", "narguile"]}).
     */
    public static List<String> termosCasados(String termo, String documento, Sinonimos sinonimos) {
        String doc = documento == null ? "" : documento;
        Sinonimos s = sinonimos == null ? Sinonimos.NENHUM : sinonimos;
        Set<String> out = new LinkedHashSet<>();
        for (String palavra : BuscaTexto.palavras(termo)) {
            List<String> achadas = s.alternativas(palavra).stream().filter(doc::contains).toList();
            boolean achou = !achadas.isEmpty();
            if (achou && s.expansoes(palavra).stream().anyMatch(e -> achadas.contains(e)
                    || achadas.contains(BuscaTexto.raiz(e)))) {
                out.add(palavra);
            }
            out.addAll(achadas);
            if (!achou && palavra.length() >= LETRAS_MIN_APROXIMADA) {
                String parecida = maisParecida(palavra, doc);
                if (parecida != null) {
                    out.add(parecida);
                }
            }
        }
        return List.copyOf(out);
    }

    private static String maisParecida(String palavra, String documento) {
        String melhor = null;
        double nota = LIMIAR_APROXIMADA;
        for (String candidata : Trigramas.palavras(documento)) {
            double s = Trigramas.wordSimilarity(palavra, candidata);
            if (s >= nota && (melhor == null || s > nota)) {
                melhor = candidata;
                nota = s;
            }
        }
        return melhor;
    }

    /**
     * A variação que justificou o resultado (§3.4):
     * <ul>
     *   <li>termo inteiro igual ao SKU ou ao EAN de uma variação: essa;</li>
     *   <li>nome com todas as palavras (nota 3 a 5) ou código do próprio produto (nota 6): nenhuma;</li>
     *   <li>senão, a que casa mais palavras nos próprios campos (SKU, EAN e valores de atributo); no empate, a
     *       ativa, depois a de mais estoque. Nenhuma palavra nos campos de nenhuma: nenhuma.</li>
     * </ul>
     */
    public static BuscaDoItem.VariacaoCasada variacaoCasada(String termo, int nota, List<Variacao> variacoes) {
        return variacaoCasada(termo, nota, variacoes, Sinonimos.NENHUM);
    }

    /** Com sinônimos (fatia D): a palavra casa no campo da variação também por uma expansão. */
    public static BuscaDoItem.VariacaoCasada variacaoCasada(String termo, int nota, List<Variacao> variacoes,
            Sinonimos sinonimos) {
        Sinonimos s = sinonimos == null ? Sinonimos.NENHUM : sinonimos;
        String codigo = termo == null ? "" : termo.trim();
        for (Variacao v : variacoes) {
            if (codigo.equalsIgnoreCase(v.sku()) || codigo.equals(v.barcode())) {
                return casada(v);
            }
        }
        if (nota >= NOTA_PALAVRAS_NO_NOME) {
            return null;
        }
        List<String> palavras = BuscaTexto.palavras(termo);
        Comparator<Variacao> desempate = Comparator.comparing(Variacao::ativa)
                .thenComparing(Variacao::estoque)
                .thenComparing(Variacao::sku, Comparator.reverseOrder());
        Variacao melhor = null;
        int melhorCasadas = 0;
        for (Variacao v : variacoes) {
            List<String> partes = new ArrayList<>();
            partes.add(v.sku());
            partes.add(v.barcode());
            partes.addAll(v.valores());
            String doc = BuscaTexto.documento(partes);
            int casadas = (int) palavras.stream()
                    .filter(p -> s.alternativas(p).stream().anyMatch(doc::contains))
                    .count();
            if (casadas > melhorCasadas
                    || (casadas == melhorCasadas && casadas > 0 && desempate.compare(v, melhor) > 0)) {
                melhor = v;
                melhorCasadas = casadas;
            }
        }
        return melhor == null ? null : casada(melhor);
    }

    private static BuscaDoItem.VariacaoCasada casada(Variacao v) {
        return new BuscaDoItem.VariacaoCasada(v.sku(), rotulo(v.valores()), v.estoque());
    }

    /** Valores dos atributos da variação, sem o hex da cor, juntos por " · ": "Laranja · 50 g". */
    public static String rotulo(List<String> valores) {
        return valores.stream()
                .map(valor -> HEX_COR.matcher(valor).replaceAll("").trim())
                .filter(valor -> !valor.isEmpty())
                .collect(Collectors.joining(" · "));
    }
}
