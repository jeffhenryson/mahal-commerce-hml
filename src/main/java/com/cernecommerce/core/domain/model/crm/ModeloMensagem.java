package com.cernecommerce.core.domain.model.crm;

import com.cernecommerce.core.domain.exception.crm.ConfigOportunidadesInvalidaException;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * O texto que a loja escreveu para uma oportunidade.
 *
 * @param oportunidade   o código da API ({@code primeira-compra})
 * @param templateMeta   nome do template aprovado, com uma variável no corpo, que recebe o texto; nulo não envia pela API
 * @param templateIdioma idioma do template
 */
public record ModeloMensagem(String oportunidade, String texto, String templateMeta, String templateIdioma) {

    private static final int TEXTO_MAX = 1000;
    private static final String IDIOMA_PADRAO = "pt_BR";
    private static final Pattern CHAVES = Pattern.compile("\\{([^{}]*)}");
    private static final Pattern TEMPLATE = Pattern.compile("[a-z0-9_]{1,512}");
    private static final Pattern IDIOMA = Pattern.compile("[a-z]{2,3}(_[A-Z]{2})?");
    private static final Pattern PARTE_DO_NOME = Pattern.compile("(^|[-'’])(\\p{L})");

    /** O que entra quando o cliente não tem o dado. As mesmas palavras da tela de envio do admin. */
    private static final Map<String, String> ALTERNATIVAS = Map.of("nome", "tudo bem", "favorito", "o seu favorito",
            "saldo_cashback", "um saldo", "dias", "alguns");

    /** Sem espaços sobrando e com o idioma padrão. @throws ConfigOportunidadesInvalidaException se algo não serve */
    ModeloMensagem validado() {
        Oportunidade o = Oportunidade.de(oportunidade);
        if (o == null) {
            throw new ConfigOportunidadesInvalidaException("modelos: oportunidade é obrigatória");
        }
        String limpo = texto == null ? "" : texto.strip();
        if (limpo.isEmpty() || limpo.length() > TEXTO_MAX) {
            throw new ConfigOportunidadesInvalidaException(
                    "Mensagem de " + o.codigo() + ": use de 1 a " + TEXTO_MAX + " caracteres");
        }
        Matcher m = CHAVES.matcher(limpo);
        while (m.find()) {
            if (!ALTERNATIVAS.containsKey(m.group(1))) {
                throw new ConfigOportunidadesInvalidaException("Mensagem de " + o.codigo() + ": não existe " + m.group()
                        + ". Use {nome}, {favorito}, {saldo_cashback} ou {dias}");
            }
        }
        String template = templateMeta == null || templateMeta.isBlank() ? null : templateMeta.strip();
        if (template != null && !TEMPLATE.matcher(template).matches()) {
            throw new ConfigOportunidadesInvalidaException("Template de " + o.codigo()
                    + ": use só letras minúsculas, números e _");
        }
        String idioma = templateIdioma == null || templateIdioma.isBlank() ? IDIOMA_PADRAO : templateIdioma.strip();
        if (!IDIOMA.matcher(idioma).matches()) {
            throw new ConfigOportunidadesInvalidaException("Idioma do template de " + o.codigo() + ": use como pt_BR");
        }
        return new ModeloMensagem(o.codigo(), limpo, template, idioma);
    }

    /**
     * A mensagem de um cliente. Em uma linha só: a Meta recusa variável de template com quebra de linha.
     *
     * @param saldo zero ou nulo conta como sem saldo
     */
    public String montar(String nome, String favorito, BigDecimal saldo, Long dias) {
        return CHAVES.matcher(texto).replaceAll(m -> {
            String valor = switch (m.group(1)) {
                case "nome" -> primeiroNome(nome);
                case "favorito" -> favorito;
                case "saldo_cashback" -> saldo == null || saldo.signum() <= 0 ? null : "R$ " + dinheiro(saldo);
                case "dias" -> dias == null ? null : dias.toString();
                default -> m.group();
            };
            return Matcher.quoteReplacement(valor == null || valor.isBlank() ? ALTERNATIVAS.get(m.group(1)) : valor);
        }).replaceAll("\\s+", " ").strip();
    }

    /** "ANA-CLARA souza" → "Ana-Clara". Quem já mistura caixas ("DJay") fica como foi digitado. */
    private static String primeiroNome(String nome) {
        String p = nome == null ? "" : nome.strip().split("\\s+")[0];
        String minusculo = p.toLowerCase(Locale.ROOT);
        return p.equals(minusculo) || p.equals(p.toUpperCase(Locale.ROOT))
                ? PARTE_DO_NOME.matcher(minusculo).replaceAll(m -> Matcher.quoteReplacement(
                        m.group(1) + m.group(2).toUpperCase(Locale.ROOT))) : p;
    }

    private static String dinheiro(BigDecimal valor) {
        NumberFormat f = NumberFormat.getNumberInstance(Locale.of("pt", "BR"));
        f.setMinimumFractionDigits(2);
        f.setMaximumFractionDigits(2);
        return f.format(valor);
    }
}
