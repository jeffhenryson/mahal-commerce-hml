package com.cernecommerce.core.domain.model.estoque.contagem;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * A fila de quem conta (§2.2), montada sobre os itens. Ordem: as categorias da pessoa (contagem dividida), depois
 * as sem dono, depois as dos outros; dentro de cada grupo, a chave categoria → marca → nome. Pulados vão para o
 * fim. "Próximo" é o primeiro item não contado. Item que o gerente mandou recontar por uma pessoa
 * ({@code assignedTo}) vem antes de tudo na fila dela e entra com "os dos outros" na dos demais.
 */
public final class FilaContagem {

    private final List<ItemContagem> ordem;

    private FilaContagem(List<ItemContagem> ordem) {
        this.ordem = ordem;
    }

    public static FilaContagem de(List<ItemContagem> itens, Set<Long> minhas, Set<Long> dosOutros) {
        return de(itens, minhas, dosOutros, null);
    }

    public static FilaContagem de(List<ItemContagem> itens, Set<Long> minhas, Set<Long> dosOutros, String username) {
        Comparator<ItemContagem> c = Comparator
                .comparingInt((ItemContagem i) -> i.skipped() && !i.contado() ? 1 : 0)
                .thenComparingInt(i -> grupo(i, minhas, dosOutros, username))
                .thenComparing(i -> i.sortKey() == null ? "" : i.sortKey())
                .thenComparing(ItemContagem::sku);
        return new FilaContagem(itens.stream().sorted(c).toList());
    }

    private static int grupo(ItemContagem i, Set<Long> minhas, Set<Long> dosOutros, String username) {
        if (i.assignedTo() != null) {
            if (i.assignedTo().equals(username)) {
                return 0;
            }
            return 3;
        }
        if (i.categoryId() != null && minhas.contains(i.categoryId())) {
            return 1;
        }
        return i.categoryId() != null && dosOutros.contains(i.categoryId()) ? 3 : 2;
    }

    public List<ItemContagem> ordem() {
        return ordem;
    }

    public int total() {
        return ordem.size();
    }

    /** Posição (1..total) do SKU na fila; 0 se não está nela. */
    public int posicao(String sku) {
        for (int i = 0; i < ordem.size(); i++) {
            if (ordem.get(i).sku().equals(sku)) {
                return i + 1;
            }
        }
        return 0;
    }

    /**
     * O próximo pendente depois de {@code depoisDe} ("Voltar"/"Pular"); sem pendente depois dele, volta ao começo,
     * e só devolve o próprio {@code depoisDe} quando ele é o único que falta. Vazio quando tudo foi contado.
     */
    public Optional<ItemContagem> proximo(String depoisDe) {
        int inicio = depoisDe == null ? 0 : posicao(depoisDe);
        for (int k = 0; k < ordem.size(); k++) {
            ItemContagem i = ordem.get((inicio + k) % ordem.size());
            if (!i.contado() && !i.sku().equals(depoisDe)) {
                return Optional.of(i);
            }
        }
        return ordem.stream().filter(i -> !i.contado()).findFirst();
    }
}
