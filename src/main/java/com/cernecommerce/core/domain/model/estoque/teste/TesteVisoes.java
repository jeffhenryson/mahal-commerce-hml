package com.cernecommerce.core.domain.model.estoque.teste;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/** O que as telas dos produtos em teste leem (PROMPT_BACKEND_PRODUTOS_EM_TESTE §5). */
public final class TesteVisoes {

    private TesteVisoes() {
    }

    /**
     * Um teste na lista. {@code metricas} são as atuais no teste em andamento e o snapshot quando congelado.
     *
     * @param diaAtual     dia do teste, a partir de 1; parado no último dia quando congelado
     * @param estoqueAtual saldo físico da loja (pai + variações)
     */
    public record Resumo(ProdutoTeste teste, String nome, String marca, String categoria, String imagemUrl,
            int diaAtual, BigDecimal estoqueAtual, TesteVeredito vereditoSugerido, TesteMetricas metricas) {
    }

    public record Variante(String sku, String nome, TesteMetricas metricas) {
    }

    /** O teste aberto com variantes, série do gráfico e as sugestões do diálogo de decisão. */
    public record Detalhe(Resumo resumo, List<Variante> variantes, List<TesteSerieDia> serie,
            RegrasTeste.Sugestoes sugestoes) {
    }

    public record Lista(List<Resumo> items, Map<TesteStatus, Long> contadores) {
    }

    /** {@code atual}: o teste aberto ({@code EM_TESTE}/{@code PARA_DECIDIR}), nulo sem; {@code historico}: decididos. */
    public record DoProduto(Detalhe atual, List<ProdutoTeste> historico) {
    }

    /** Coluna "Teste: dia 12/30 · 60%" da lista do catálogo. */
    public record Catalogo(int diaAtual, int prazoDias, BigDecimal percentVendido) {
    }

    /**
     * Um teste esperando decisão, para o "Precisa de você" e o sino. {@code sugerido}: o botão rápido do item
     * (esgotou é sempre Aprovar).
     */
    public record Aviso(String sku, String titulo, String detalhe, boolean esgotou, TesteVeredito sugerido) {
    }

    /** Corpo da decisão ({@code POST …/teste/decisao}). */
    public record Decisao(TesteVeredito veredito, String observacao, BigDecimal estoqueMinimo, BigDecimal recompraQtd,
            Integer estenderDias, AcaoReprovado acaoReprovado) {
    }
}
