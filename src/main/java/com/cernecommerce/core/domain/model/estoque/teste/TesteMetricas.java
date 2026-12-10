package com.cernecommerce.core.domain.model.estoque.teste;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Números de um teste (PROMPT_BACKEND_PRODUTOS_EM_TESTE §2), por variante ou somados no produto. Quantidades,
 * dinheiro, dias e percentuais sem arredondar: o front formata. Nulo onde o prompt diz.
 *
 * @param loteQtd             soma das entradas do lote (do início até o fechamento do lote)
 * @param vendidos            vendas − devoluções
 * @param restantes           {@code loteQtd − vendidos − foraDeVenda}, piso 0
 * @param foraDeVenda         saídas que não são venda (perda, consumo, ajuste de saída)
 * @param devolvidos          unidades devolvidas que voltaram ao lote
 * @param percentVendido      {@code vendidos / loteQtd × 100}
 * @param percent30d          % do lote vendido até {@code início + 30 dias}; nulo se o teste não fez 30 dias e não
 *                            esgotou
 * @param tempoMedioDias      média dos tempos FIFO (venda − entrada da unidade casada), em dias com fração
 * @param ritmoSemanal        {@code vendidos / max(1, dias do teste) × 7}
 * @param projecaoEsgotarDias {@code restantes / (ritmoSemanal / 7)}; nulo sem venda ou já esgotado
 * @param custoUnitarioMedio  custo médio das unidades do lote (base do preço de liquidação); nulo sem custo
 * @param ticketMedio         média do total dos pedidos em que o produto entrou
 */
public record TesteMetricas(
        BigDecimal loteQtd,
        BigDecimal vendidos,
        BigDecimal restantes,
        BigDecimal foraDeVenda,
        BigDecimal devolvidos,
        BigDecimal percentVendido,
        BigDecimal percent30d,
        Instant primeiraVendaEm,
        BigDecimal horasAte1aVenda,
        BigDecimal tempoMedioDias,
        BigDecimal tempoMedianoDias,
        BigDecimal maisLentaDias,
        Instant metadeEm,
        Instant esgotouEm,
        BigDecimal diasAteEsgotar,
        BigDecimal ritmoSemanal,
        BigDecimal projecaoEsgotarDias,
        BigDecimal receita,
        BigDecimal custo,
        BigDecimal lucro,
        BigDecimal margemPercent,
        BigDecimal ticketMedio,
        BigDecimal custoUnitarioMedio,
        ComparacaoCategoria categoria) {

    /**
     * Mediana dos testes da mesma categoria (abertos e encerrados), só informativa. Nula com menos de 2.
     *
     * @param amostra quantos testes entraram na mediana
     */
    public record ComparacaoCategoria(String categoria, BigDecimal tempoMedioDias, BigDecimal percent30d,
            int amostra) {
    }

    /** O lote esgotou (todas as unidades saíram e nada voltou). */
    public boolean esgotou() {
        return esgotouEm != null;
    }

    public TesteMetricas comCategoria(ComparacaoCategoria comparacao) {
        return new TesteMetricas(loteQtd, vendidos, restantes, foraDeVenda, devolvidos, percentVendido, percent30d,
                primeiraVendaEm, horasAte1aVenda, tempoMedioDias, tempoMedianoDias, maisLentaDias, metadeEm,
                esgotouEm, diasAteEsgotar, ritmoSemanal, projecaoEsgotarDias, receita, custo, lucro, margemPercent,
                ticketMedio, custoUnitarioMedio, comparacao);
    }
}
