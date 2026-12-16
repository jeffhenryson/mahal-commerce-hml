package com.cernecommerce.core.domain.model.estoque.ficha;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Resumo da ficha rápida do produto ({@code GET /estoque/products/{sku}/resumo}, fatia D1 do
 * PROMPT_BACKEND_CRM_FICHAS). O SKU pode ser o do produto (soma as variações), o de uma variação (só ela) ou o
 * sintético de uma sessão ({@code SESS-*}, {@code ADIC-*}), que não tem estoque nem custo.
 *
 * @param sku           o SKU pedido
 * @param produtoSku    o SKU do produto pai; igual a {@code sku} fora de variação, nulo na sessão
 * @param rotulo        na variação, os valores dos atributos dela ("Laranja · 50 g"); nulo no resto
 * @param custo         nulo sem {@code ESTOQUE_COST_READ} ou sem custo cadastrado
 * @param margemPercent margem sobre a venda; nula como o custo
 * @param estoque       nulo na sessão
 * @param teste         nulo fora de teste
 */
public record ResumoProduto(Tipo tipo, String sku, String produtoSku, String barcode, String nome, String rotulo,
        String marca, String categoria, String imageUrl, List<String> images, String description, BigDecimal preco,
        BigDecimal precoOriginal, BigDecimal custo, BigDecimal margemPercent, SituacaoProduto status,
        VisibilidadeProduto visibilidade, EstoqueProduto estoque, List<VarianteProduto> variantes,
        List<AtributoProduto> atributos, GiroProduto giro, TesteProduto teste, Instant ultimaEntradaEm,
        Instant ultimaVendaEm) {

    public ResumoProduto {
        images = images == null ? List.of() : List.copyOf(images);
        variantes = variantes == null ? List.of() : List.copyOf(variantes);
        atributos = atributos == null ? List.of() : List.copyOf(atributos);
    }

    /** Sem {@code ESTOQUE_COST_READ}: custo e margem saem nulos. */
    public ResumoProduto semCusto() {
        return new ResumoProduto(tipo, sku, produtoSku, barcode, nome, rotulo, marca, categoria, imageUrl, images,
                description, preco, precoOriginal, null, null, status, visibilidade, estoque, variantes, atributos,
                giro, teste, ultimaEntradaEm, ultimaVendaEm);
    }

    public enum Tipo { PRODUTO, KIT, SESSAO }

    public record SituacaoProduto(boolean ativo, boolean arquivado, boolean emTeste, boolean promocao,
            boolean superPromo) {
    }

    public record VisibilidadeProduto(boolean pdv, boolean salao, boolean marketplace) {
    }

    /**
     * @param saldo      físico; no kit de receita, quantos dá para montar
     * @param disponivel físico menos o reservado
     * @param caixas     nulo quando nenhum SKU da ficha é controlado por caixas
     */
    public record EstoqueProduto(BigDecimal saldo, BigDecimal disponivel, String unidade, CaixasProduto caixas) {
    }

    public record CaixasProduto(int fechadas, List<CaixaAbertaProduto> abertas, BigDecimal avulsas) {
    }

    public record CaixaAbertaProduto(String code, int restantes, int inicial) {
    }

    public record VarianteProduto(String sku, String rotulo, BigDecimal preco, BigDecimal saldo, boolean ativo) {
    }

    public record AtributoProduto(String tipo, String valor) {
    }

    /**
     * Com base nos últimos 30 dias.
     *
     * @param coberturaDias  saldo ÷ venda média diária; nulo sem venda; 0 com saldo &le; 0
     * @param ritmoSemanal   unidades por semana
     * @param pontoReposicao soma dos mínimos configurados; nulo sem nenhum
     * @param sugestaoCompra soma do que falta para cada SKU chegar ao mínimo dele; nulo sem mínimo
     */
    public record GiroProduto(BigDecimal coberturaDias, BigDecimal ritmoSemanal, BigDecimal pontoReposicao,
            BigDecimal sugestaoCompra) {

        static final int DIAS = 30;

        /** @param saldo nulo na sessão, que não tem cobertura */
        public static GiroProduto de(BigDecimal saldo, BigDecimal vendidas30d, BigDecimal pontoReposicao,
                BigDecimal sugestaoCompra) {
            BigDecimal vendidas = vendidas30d == null ? BigDecimal.ZERO : vendidas30d;
            BigDecimal cobertura = null;
            if (saldo != null && saldo.signum() <= 0) {
                cobertura = BigDecimal.ZERO;
            } else if (saldo != null && vendidas.signum() > 0) {
                cobertura = saldo.multiply(BigDecimal.valueOf(DIAS))
                        .divide(vendidas, 1, java.math.RoundingMode.HALF_UP);
            }
            BigDecimal ritmo = vendidas.multiply(BigDecimal.valueOf(7))
                    .divide(BigDecimal.valueOf(DIAS), 1, java.math.RoundingMode.HALF_UP);
            return new GiroProduto(cobertura, ritmo, pontoReposicao, sugestaoCompra);
        }
    }

    public record TesteProduto(int diaAtual, int prazoDias, BigDecimal percentVendido) {
    }
}
