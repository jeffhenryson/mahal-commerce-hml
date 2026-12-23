package com.cernecommerce.adapter.in.assistente;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Decide se uma pergunta é "simples": curta, só de consulta e sem pedido de análise. Pergunta simples pode ir a um
 * modelo mais leve e barato ({@code assistente.anthropic.modelo-leve}).
 *
 * <p>Na dúvida, não é simples: errar para o modelo principal só custa mais; errar para o leve pode custar uma
 * resposta pior. Por isso as listas são de palavras que tiram a pergunta do leve, e não de palavras que a põem
 * lá.</p>
 */
final class RoteamentoModelo {

    static final int TAMANHO_MAX = 160;

    /** Pedidos de escrita: viram cartão de confirmação, e o modelo precisa montar os parâmetros certos. */
    private static final Pattern ESCRITA = Pattern.compile(
            "\\b(cri[ae]\\w*|cadastr\\w*|alter\\w*|edit\\w*|mud[ae]\\w*|adicion\\w*|inclu\\w*|remov\\w*|tir[ae]\\w*"
                    + "|registr\\w*|anot\\w*|propo\\w*|exclu\\w*|apag\\w*|renome\\w*|troc[ae]\\w*|troqu\\w*)\\b");

    /** Pedidos de raciocínio: comparação, causa, previsão e recomendação. */
    private static final Pattern ANALISE = Pattern.compile(
            "\\b(compar\\w*|analis\\w*|analise|por ?que|motivo\\w*|expli[cq]\\w*|tendenc\\w*|prev\\w*|projet\\w*"
                    + "|sugest\\w*|sugir\\w*|suger\\w*|recomend\\w*|estrateg\\w*|melhor\\w*|pior\\w*|devo|deveria"
                    + "|vale a pena|como (?:aumento|melhoro|faco|posso)|plano|resum\\w* (?:da|do) (?:semana|mes|ano))\\b");

    private RoteamentoModelo() { }

    /** {@code texto}: só o que o usuário escreveu, sem o bloco de contexto da tela. */
    static boolean simples(String texto) {
        if (texto == null) {
            return false;
        }
        String t = texto.strip();
        if (t.isEmpty() || t.length() > TAMANHO_MAX) {
            return false;
        }
        String normal = semAcento(t.toLowerCase(Locale.ROOT));
        return !ESCRITA.matcher(normal).find() && !ANALISE.matcher(normal).find();
    }

    private static String semAcento(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }
}
