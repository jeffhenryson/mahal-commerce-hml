package com.cernecommerce.core.domain.model.estoque.contagem;

import com.cernecommerce.core.domain.exception.estoque.CategoryTakenException;
import com.cernecommerce.core.domain.exception.estoque.StockCountNotOpenException;
import com.cernecommerce.core.domain.model.estoque.StockCountStatus;

import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Cabeçalho de uma contagem (o balanço de EST-F006 com as colunas da V225). Os itens ficam em
 * {@link ItemContagem}; aqui só o que vale para a contagem inteira.
 *
 * @param displayNumber o "#12" da loja, sequencial
 * @param blind         {@code true} = contagem cega (front novo); {@code false} = balanço antigo, que fecha com
 *                      {@code /close}
 * @param startedBy     quem iniciou ({@code stock_count.username})
 * @param snapshotAt    instante da foto do estoque (V226), tirada no {@code POST}
 * @param submittedAt   primeiro envio para revisão; continua preenchido quando uma RECONTAGEM reabre a contagem
 * @param approvedBy    quem encerrou a revisão (APROVADA ou PARCIAL)
 */
public record ContagemCega(Long id, Integer displayNumber, Long warehouseId, StockCountStatus status, boolean blind,
        String startedBy, Instant createdAt, Instant snapshotAt, EscopoContagem scope, boolean split,
        List<AtribuicaoContagem> assignments, Instant pausedAt, Instant submittedAt, String approvedBy,
        Instant approvedAt) {

    public ContagemCega {
        if (status == null) {
            throw new IllegalArgumentException("status é obrigatório");
        }
        scope = scope == null ? EscopoContagem.TUDO : scope;
        assignments = assignments == null ? List.of() : List.copyOf(assignments);
    }

    /** Sem aprovação (fatia B). */
    public ContagemCega(Long id, Integer displayNumber, Long warehouseId, StockCountStatus status, boolean blind,
            String startedBy, Instant createdAt, Instant snapshotAt, EscopoContagem scope, boolean split,
            List<AtribuicaoContagem> assignments, Instant pausedAt, Instant submittedAt) {
        this(id, displayNumber, warehouseId, status, blind, startedBy, createdAt, snapshotAt, scope, split,
                assignments, pausedAt, submittedAt, null, null);
    }

    public boolean aberta() {
        return status == StockCountStatus.ABERTA;
    }

    public void exigirAberta() {
        if (!aberta()) {
            throw new StockCountNotOpenException(id, status);
        }
    }

    public ContagemCega pausar(Instant at) {
        exigirAberta();
        return with(status, at, submittedAt, assignments);
    }

    public ContagemCega retomar() {
        exigirAberta();
        return with(status, null, submittedAt, assignments);
    }

    /**
     * ABERTA → EM_REVISAO. Itens pendentes vão para a revisão como não contados. Reenviar depois de uma RECONTAGEM
     * mantém a data do primeiro envio.
     */
    public ContagemCega enviar(Instant at) {
        exigirAberta();
        return with(StockCountStatus.EM_REVISAO, null, submittedAt == null ? at : submittedAt, assignments);
    }

    /** Em revisão, ou reaberta por uma RECONTAGEM (já foi enviada): o gerente pode decidir e encerrar. */
    public boolean emRevisao() {
        return status == StockCountStatus.EM_REVISAO || (status == StockCountStatus.ABERTA && submittedAt != null);
    }

    public void exigirEmRevisao() {
        if (!emRevisao()) {
            throw new StockCountNotOpenException(id, status);
        }
    }

    /** RECONTAGEM pedida na revisão: volta a ABERTA enquanto houver item a recontar. */
    public ContagemCega reabrirParaRecontagem() {
        exigirEmRevisao();
        return with(StockCountStatus.ABERTA, null, submittedAt, assignments);
    }

    /** O último item pedido para recontagem foi contado: volta sozinha para a revisão. */
    public ContagemCega voltarParaRevisao() {
        if (status != StockCountStatus.ABERTA || submittedAt == null) {
            return this;
        }
        return with(StockCountStatus.EM_REVISAO, null, submittedAt, assignments);
    }

    /** Encerra a revisão: {@code APROVADA} ou {@code PARCIAL}. */
    public ContagemCega encerrar(boolean parcial, String by, Instant at) {
        exigirEmRevisao();
        return new ContagemCega(id, displayNumber, warehouseId,
                parcial ? StockCountStatus.PARCIAL : StockCountStatus.APROVADA, blind, startedBy, createdAt,
                snapshotAt, scope, split, assignments, null, submittedAt, by, at);
    }

    /** Cancela aberta ou em revisão: nada foi ajustado ainda. */
    public ContagemCega cancelar(Instant at) {
        if (status != StockCountStatus.ABERTA && status != StockCountStatus.EM_REVISAO) {
            throw new StockCountNotOpenException(id, status);
        }
        return with(StockCountStatus.CANCELADA, null, submittedAt, assignments);
    }

    /** Quem iniciou cancela a própria; o gerente ({@code ESTOQUE_STOCK_MANAGE}) cancela qualquer uma. */
    public boolean podeCancelar(String username, boolean gerente) {
        return gerente || (startedBy != null && startedBy.equals(username));
    }

    /**
     * A pessoa assume categorias (somadas às que já tinha). Categoria de outra pessoa → 409 {@code CATEGORY_TAKEN}
     * com as que conflitaram.
     */
    public ContagemCega atribuir(String username, List<Long> categories) {
        exigirAberta();
        Set<Long> dosOutros = categoriasDosOutros(username);
        List<Long> tomadas = categories.stream().filter(dosOutros::contains).distinct().toList();
        if (!tomadas.isEmpty()) {
            throw new CategoryTakenException(tomadas);
        }
        Set<Long> minhas = new LinkedHashSet<>(categoriasDe(username));
        minhas.addAll(categories);
        List<AtribuicaoContagem> novas = new ArrayList<>();
        assignments.stream().filter(a -> !a.username().equals(username)).forEach(novas::add);
        novas.add(new AtribuicaoContagem(username, List.copyOf(minhas)));
        return with(status, pausedAt, submittedAt, novas);
    }

    public Set<Long> categoriasDe(String username) {
        Set<Long> out = new LinkedHashSet<>();
        assignments.stream().filter(a -> a.username().equals(username)).forEach(a -> out.addAll(a.categories()));
        return out;
    }

    public Set<Long> categoriasDosOutros(String username) {
        Set<Long> out = new LinkedHashSet<>();
        assignments.stream().filter(a -> !a.username().equals(username)).forEach(a -> out.addAll(a.categories()));
        return out;
    }

    private ContagemCega with(StockCountStatus s, Instant paused, Instant submitted, List<AtribuicaoContagem> a) {
        return new ContagemCega(id, displayNumber, warehouseId, s, blind, startedBy, createdAt, snapshotAt, scope,
                split, a, paused, submitted, approvedBy, approvedAt);
    }
}
