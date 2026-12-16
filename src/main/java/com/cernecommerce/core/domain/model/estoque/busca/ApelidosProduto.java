package com.cernecommerce.core.domain.model.estoque.busca;

import com.cernecommerce.core.domain.exception.estoque.AliasInvalidoException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Apelidos do produto, o "Também conhecido como" (PROMPT_BACKEND_BUSCA_PRODUTOS §4, fatia C). Entram no documento
 * de busca e contam como nome na nota de relevância.
 *
 * <p>Regras: de 1 a 60 caracteres depois de tirar os espaços das pontas; até 20 por produto; repetidos
 * (comparados normalizados) viram um só, valendo a primeira grafia; o apelido igual ao nome normalizado do
 * próprio produto é descartado. O mesmo apelido em dois produtos é permitido.</p>
 */
public final class ApelidosProduto {

    public static final int MAX_POR_PRODUTO = 20;
    public static final int MAX_CARACTERES = 60;

    /** O apelido como foi digitado (sem os espaços das pontas) e a forma normalizada, a da busca. */
    public record Apelido(String alias, String norm) {
    }

    private ApelidosProduto() {
    }

    /**
     * Valida e limpa a lista. {@code nomeDoProduto} nulo pula só o descarte do apelido igual ao nome (a
     * conferência prévia, antes de o produto existir ou de o nome novo ser gravado).
     *
     * @throws AliasInvalidoException apelido nulo, vazio, longo demais, ou mais de 20 depois de limpar
     */
    public static List<Apelido> validar(List<String> brutos, String nomeDoProduto) {
        if (brutos == null) {
            return List.of();
        }
        String nome = nomeDoProduto == null ? null : BuscaTexto.normalizar(nomeDoProduto);
        Map<String, Apelido> porNorm = new LinkedHashMap<>();
        for (int i = 0; i < brutos.size(); i++) {
            String bruto = brutos.get(i);
            String alias = bruto == null ? "" : bruto.strip();
            if (alias.isEmpty()) {
                throw new AliasInvalidoException("aliases[" + i + "] está vazio");
            }
            if (alias.length() > MAX_CARACTERES) {
                throw new AliasInvalidoException("aliases[" + i + "] (\"" + alias + "\") passa de "
                        + MAX_CARACTERES + " caracteres");
            }
            String norm = BuscaTexto.normalizar(alias);
            if (norm.isEmpty()) {
                throw new AliasInvalidoException("aliases[" + i + "] não tem letra nem número");
            }
            if (norm.equals(nome)) {
                continue;
            }
            porNorm.putIfAbsent(norm, new Apelido(alias, norm));
        }
        if (porNorm.size() > MAX_POR_PRODUTO) {
            throw new AliasInvalidoException("até " + MAX_POR_PRODUTO + " apelidos por produto; vieram "
                    + porNorm.size() + " diferentes");
        }
        return new ArrayList<>(porNorm.values());
    }
}
