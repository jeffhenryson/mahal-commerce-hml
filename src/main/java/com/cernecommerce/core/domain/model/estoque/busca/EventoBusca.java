package com.cernecommerce.core.domain.model.estoque.busca;

import java.time.Instant;
import java.util.Optional;

/**
 * Uma busca registrada (PROMPT_BACKEND_BUSCA_PRODUTOS §6.1, fatia E): termo, tela, tipo, quantos resultados, o SKU
 * clicado e quem. Sem dado de cliente: termo com cara de telefone ou CPF não é registrado.
 */
public record EventoBusca(String termo, String termoNorm, TelaBusca tela, TipoEventoBusca tipo, int resultados,
        String skuClicado, Long usuarioId, Instant criadoEm) {

    public static final int MAX_TERMO = 100;
    public static final int MAX_SKU = 50;
    /** Termo normalizado com menos letras que isto não é registrado. */
    public static final int MIN_TERMO = 2;

    /**
     * O evento a gravar, ou vazio quando o termo não vale registro: curto demais (menos de 2 caracteres depois de
     * normalizar) ou com cara de telefone/CPF (só dígitos, com 10 ou 11, ignorando espaço, ponto, traço, barra e
     * parênteses). Termo e SKU longos demais são cortados, não recusados: o registro nunca atrapalha a tela.
     */
    public static Optional<EventoBusca> registravel(String termo, TelaBusca tela, TipoEventoBusca tipo,
            Integer resultados, String sku, Long usuarioId, Instant agora) {
        String digitado = termo == null ? "" : termo.strip();
        if (digitado.length() > MAX_TERMO) {
            digitado = digitado.substring(0, MAX_TERMO).strip();
        }
        String norm = BuscaTexto.normalizar(digitado);
        if (norm.length() < MIN_TERMO || pareceTelefoneOuCpf(digitado)) {
            return Optional.empty();
        }
        if (norm.length() > MAX_TERMO) {
            norm = norm.substring(0, MAX_TERMO).strip();
        }
        String skuLimpo = sku == null || sku.isBlank() ? null : sku.strip();
        if (skuLimpo != null && skuLimpo.length() > MAX_SKU) {
            skuLimpo = skuLimpo.substring(0, MAX_SKU);
        }
        int n = resultados == null ? 0 : Math.max(0, resultados);
        return Optional.of(new EventoBusca(digitado, norm, tela, tipo, n, skuLimpo, usuarioId, agora));
    }

    static boolean pareceTelefoneOuCpf(String termo) {
        String semSeparador = termo.replaceAll("[\\s.\\-/()]", "");
        return (semSeparador.length() == 10 || semSeparador.length() == 11) && semSeparador.chars().allMatch(
                Character::isDigit);
    }
}
