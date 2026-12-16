package com.cernecommerce.core.domain.model.estoque.busca;

import com.cernecommerce.core.domain.exception.estoque.SinonimoInvalidoException;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Sinônimo de busca, global da loja (PROMPT_BACKEND_BUSCA_PRODUTOS §5, fatia D). {@code termo} guarda a forma
 * digitada, para exibir; {@code termoNorm} e as expansões, a forma normalizada, a que a busca usa.
 *
 * <p>Regras: {@code termo} é uma palavra só, de 1 a 60 caracteres; de 1 a 10 expansões, cada uma de 1 a 60; expansões
 * repetidas (normalizadas) viram uma; nenhuma igual ao próprio termo.</p>
 */
public record SinonimoBusca(Long id, String termo, String termoNorm, List<String> expandePara, String criadoPor,
        Instant criadoEm, Instant atualizadoEm) {

    public static final int MAX_CARACTERES = 60;
    public static final int MAX_EXPANSOES = 10;

    public SinonimoBusca {
        expandePara = expandePara == null ? List.of() : List.copyOf(expandePara);
    }

    /**
     * Valida e normaliza o que veio do front.
     *
     * @throws SinonimoInvalidoException termo ou expansão vazios ou longos demais, termo com mais de uma palavra,
     *         nenhuma ou mais de 10 expansões, ou expansão igual ao termo
     */
    public static SinonimoBusca novo(String termo, List<String> expandePara, String criadoPor, Instant agora) {
        String digitado = termo == null ? "" : termo.strip();
        String norm = BuscaTexto.normalizar(digitado);
        if (norm.isEmpty()) {
            throw new SinonimoInvalidoException("termo está vazio");
        }
        if (digitado.length() > MAX_CARACTERES) {
            throw new SinonimoInvalidoException("termo passa de " + MAX_CARACTERES + " caracteres");
        }
        if (norm.contains(" ")) {
            throw new SinonimoInvalidoException("termo é uma palavra só (a busca expande palavra por palavra)");
        }
        if (expandePara == null || expandePara.isEmpty()) {
            throw new SinonimoInvalidoException("expandePara precisa de pelo menos uma expansão");
        }
        Set<String> expansoes = new LinkedHashSet<>();
        for (int i = 0; i < expandePara.size(); i++) {
            String bruta = expandePara.get(i) == null ? "" : expandePara.get(i).strip();
            String e = BuscaTexto.normalizar(bruta);
            if (e.isEmpty()) {
                throw new SinonimoInvalidoException("expandePara[" + i + "] está vazia");
            }
            if (bruta.length() > MAX_CARACTERES) {
                throw new SinonimoInvalidoException("expandePara[" + i + "] passa de " + MAX_CARACTERES
                        + " caracteres");
            }
            if (e.equals(norm)) {
                throw new SinonimoInvalidoException("expandePara[" + i + "] é igual ao próprio termo");
            }
            expansoes.add(e);
        }
        if (expansoes.size() > MAX_EXPANSOES) {
            throw new SinonimoInvalidoException("até " + MAX_EXPANSOES + " expansões; vieram " + expansoes.size());
        }
        return new SinonimoBusca(null, digitado, norm, List.copyOf(expansoes), criadoPor, agora, agora);
    }

    /** A edição: mesmas regras do cadastro; o id, quem criou e quando ficam. */
    public SinonimoBusca editado(String termo, List<String> expandePara, Instant agora) {
        SinonimoBusca n = novo(termo, expandePara, criadoPor, agora);
        return new SinonimoBusca(id, n.termo(), n.termoNorm(), n.expandePara(), criadoPor, criadoEm, agora);
    }
}
