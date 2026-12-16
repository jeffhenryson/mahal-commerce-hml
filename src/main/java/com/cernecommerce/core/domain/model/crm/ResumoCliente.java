package com.cernecommerce.core.domain.model.crm;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Resumo da ficha do cliente ({@code GET /crm/customers/{id}/resumo}, fatia B do PROMPT_BACKEND_CRM_FICHAS).
 * LTV, pedidos, ticket, última compra, frequência, fiado e cashback vêm da mesma consulta da lista
 * ({@link ClienteMetricas}), para os números baterem.
 *
 * @param fiado        nulo sem {@code RECEIVABLE_READ}
 * @param cashback     nulo sem {@code CASHBACK_READ}
 * @param diaSemana    nulo com menos de {@link PadraoDeCompra#MINIMO_PEDIDOS_PADRAO} pedidos
 * @param faixaHoraria nulo com menos de {@link PadraoDeCompra#MINIMO_PEDIDOS_PADRAO} pedidos
 */
public record ResumoCliente(BigDecimal ltv, long pedidos, BigDecimal ticketMedio, Instant ultimaCompraEm,
        Integer frequenciaDias, Fiado fiado, Cashback cashback, List<Mes> comprasPorMes,
        List<TopProduto> topProdutos, List<TopGrupo> topCategorias, List<TopGrupo> topMarcas, List<Canal> canais,
        DiaSemana diaSemana, FaixaHoraria faixaHoraria, Contadores contadores) {

    public ResumoCliente {
        comprasPorMes = List.copyOf(comprasPorMes);
        topProdutos = List.copyOf(topProdutos);
        topCategorias = List.copyOf(topCategorias);
        topMarcas = List.copyOf(topMarcas);
        canais = List.copyOf(canais);
    }

    /** Sem {@code RECEIVABLE_READ}: fiado e marcados em aberto saem nulos. */
    public ResumoCliente semFiado() {
        return new ResumoCliente(ltv, pedidos, ticketMedio, ultimaCompraEm, frequenciaDias, null, cashback,
                comprasPorMes, topProdutos, topCategorias, topMarcas, canais, diaSemana, faixaHoraria,
                new Contadores(contadores.pedidos(), null, contadores.notas()));
    }

    /** Sem {@code CASHBACK_READ}: o bloco de cashback sai nulo. */
    public ResumoCliente semCashback() {
        return new ResumoCliente(ltv, pedidos, ticketMedio, ultimaCompraEm, frequenciaDias, fiado, null,
                comprasPorMes, topProdutos, topCategorias, topMarcas, canais, diaSemana, faixaHoraria, contadores);
    }

    /** @param vencidoDesde vencimento mais antigo entre os marcados vencidos em aberto */
    public record Fiado(BigDecimal aberto, BigDecimal vencido, LocalDate vencidoDesde) {
    }

    /** @param pendente ganho ainda na carência */
    public record Cashback(BigDecimal disponivel, BigDecimal pendente, BigDecimal expiraValor, LocalDate expiraEm) {
    }

    /** @param mes {@code yyyy-MM} */
    public record Mes(String mes, BigDecimal total, long pedidos) {
    }

    /** @param tipo {@code PRODUTO} ou {@code SESSAO} */
    public record TopProduto(String sku, String nome, String imageUrl, String tipo, BigDecimal quantidade,
            BigDecimal total, Instant ultimaCompraEm) {
    }

    public record TopGrupo(Long id, String nome, BigDecimal quantidade, BigDecimal total) {
    }

    public record Canal(String canal, long pedidos, BigDecimal total) {
    }

    /** @param dia 1 = segunda … 7 = domingo */
    public record DiaSemana(int dia, long pedidos) {
    }

    /** @param fim hora em que a janela termina, exclusiva: 19 a 22 são os pedidos das 19:00 às 21:59 */
    public record FaixaHoraria(int inicio, int fim, long pedidos) {
    }

    /** @param marcadosAbertos nulo sem {@code RECEIVABLE_READ} */
    public record Contadores(long pedidos, Long marcadosAbertos, long notas) {
    }
}
