package com.cernecommerce.core.domain.model.estoque.teste;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/**
 * Um teste de produto ({@code produto_teste}, V222): por produto (SKU pai), loja inteira. Imutável; cada transição
 * devolve uma cópia.
 *
 * @param fimPrevistoEm           {@code inicio::date + prazo + estendido}: o teste vence no começo deste dia
 * @param loteFechadoEm           fim (exclusivo) da janela do lote: a primeira vez que foi para
 *                                {@code PARA_DECIDIR} (ou foi observado). Entradas depois disso (recompra) não
 *                                entram no lote, nem depois de Observar
 * @param congeladoEm             quando os números congelaram ({@code PARA_DECIDIR} ou encerramento); nulo em
 *                                andamento
 * @param metricasSnapshot        números congelados em {@code PARA_DECIDIR} e no encerramento
 * @param desativarAoZerarPendente reprovado com {@code DESATIVAR_AO_ZERAR} e o produto ainda não foi inativado
 */
public record ProdutoTeste(
        Long id,
        Long productId,
        String sku,
        Instant inicioEm,
        int prazoDias,
        int estendidoDias,
        LocalDate fimPrevistoEm,
        Instant loteFechadoEm,
        Instant congeladoEm,
        BigDecimal quantidadeLote,
        TesteStatus status,
        TesteVeredito vereditoSugerido,
        TesteVeredito veredito,
        AcaoReprovado acaoReprovado,
        String decididoPor,
        Instant decididoEm,
        String observacao,
        TesteMetricas metricasSnapshot,
        boolean desativarAoZerarPendente,
        Instant createdAt) {

    public static ProdutoTeste abrir(Long productId, String sku, Instant inicio, int prazoDias, ZoneId zona,
            Instant agora) {
        return new ProdutoTeste(null, productId, sku, inicio, prazoDias, 0, fimPrevisto(inicio, prazoDias, zona),
                null, null, null, TesteStatus.EM_TESTE, null, null, null, null, null, null, null, false, agora);
    }

    public static LocalDate fimPrevisto(Instant inicio, int prazoTotal, ZoneId zona) {
        return inicio.atZone(zona).toLocalDate().plusDays(prazoTotal);
    }

    public int prazoTotal() {
        return prazoDias + estendidoDias;
    }

    public boolean aberto() {
        return status != TesteStatus.ENCERRADO;
    }

    /** O prazo venceu: hoje já é o dia {@link #fimPrevistoEm} ou depois. */
    public boolean prazoVencido(LocalDate hoje) {
        return !hoje.isBefore(fimPrevistoEm);
    }

    /** Instante em que o prazo vence (início do dia {@link #fimPrevistoEm}). */
    public Instant venceEm(ZoneId zona) {
        return fimPrevistoEm.atStartOfDay(zona).toInstant();
    }

    /** Dia do teste, a partir de 1; parado no último dia quando não está mais em andamento, e nunca além do prazo. */
    public int diaAtual(LocalDate hoje, ZoneId zona) {
        LocalDate inicio = inicioEm.atZone(zona).toLocalDate();
        LocalDate ref = hoje;
        if (status != TesteStatus.EM_TESTE) {
            Instant fim = congeladoEm != null ? congeladoEm : decididoEm;
            if (fim != null) {
                ref = fim.atZone(zona).toLocalDate();
            }
        }
        long dia = ChronoUnit.DAYS.between(inicio, ref) + 1;
        return (int) Math.max(1, Math.min(dia, prazoTotal()));
    }

    /** Prazo venceu ou lote esgotou: congela os números e espera a decisão. */
    public ProdutoTeste paraDecidir(Instant agora, TesteMetricas metricas, TesteVeredito sugerido) {
        Instant fechado = loteFechadoEm != null ? loteFechadoEm : agora;
        return new ProdutoTeste(id, productId, sku, inicioEm, prazoDias, estendidoDias, fimPrevistoEm, fechado, agora,
                metricas.loteQtd(), TesteStatus.PARA_DECIDIR, sugerido, null, null, null, null, null, metricas, false,
                createdAt);
    }

    /**
     * Observar: soma {@code dias} ao prazo e volta para {@code EM_TESTE}. O lote continua o original (fecha agora,
     * se ainda estava aberto): entradas do período estendido não entram.
     */
    public ProdutoTeste observar(int dias, Instant agora, ZoneId zona) {
        int estendido = estendidoDias + dias;
        Instant fechado = loteFechadoEm != null ? loteFechadoEm : agora;
        return new ProdutoTeste(id, productId, sku, inicioEm, prazoDias, estendido,
                fimPrevisto(inicioEm, prazoDias + estendido, zona), fechado, null, quantidadeLote,
                TesteStatus.EM_TESTE, null, null, null, null, null, null, null, false, createdAt);
    }

    /** Aprovar ou Reprovar: encerra com o snapshot dos números. */
    public ProdutoTeste encerrar(TesteVeredito decisao, AcaoReprovado acao, String por, Instant agora,
            String obs, TesteMetricas metricas, TesteVeredito sugerido) {
        Instant fechado = loteFechadoEm != null ? loteFechadoEm : agora;
        Instant congelado = congeladoEm != null ? congeladoEm : agora;
        return new ProdutoTeste(id, productId, sku, inicioEm, prazoDias, estendidoDias, fimPrevistoEm, fechado,
                congelado, metricas.loteQtd(), TesteStatus.ENCERRADO, sugerido, decisao, acao, por, agora, obs,
                metricas, acao == AcaoReprovado.DESATIVAR_AO_ZERAR, createdAt);
    }

    /** PATCH: novo início e/ou prazo. Volta para {@code EM_TESTE}, sem snapshot (o lote é recalculado). */
    public ProdutoTeste reprogramar(Instant novoInicio, Integer novoPrazo, ZoneId zona) {
        Instant inicio = novoInicio != null ? novoInicio : inicioEm;
        int prazo = novoPrazo != null ? novoPrazo : prazoDias;
        // Sem Observar, o lote nunca tinha fechado de verdade: reabre a janela. Depois de Observar, fica.
        Instant fechado = estendidoDias > 0 ? loteFechadoEm : null;
        return new ProdutoTeste(id, productId, sku, inicio, prazo, estendidoDias,
                fimPrevisto(inicio, prazo + estendidoDias, zona), fechado, null, null, TesteStatus.EM_TESTE, null,
                null, null, null, null, null, null, false, createdAt);
    }

    public ProdutoTeste comSugerido(TesteVeredito sugerido) {
        return new ProdutoTeste(id, productId, sku, inicioEm, prazoDias, estendidoDias, fimPrevistoEm, loteFechadoEm,
                congeladoEm, quantidadeLote, status, sugerido, veredito, acaoReprovado, decididoPor, decididoEm, observacao,
                metricasSnapshot, desativarAoZerarPendente, createdAt);
    }

    /** O produto reprovado já foi inativado ao zerar. */
    public ProdutoTeste desativado() {
        return new ProdutoTeste(id, productId, sku, inicioEm, prazoDias, estendidoDias, fimPrevistoEm, loteFechadoEm,
                congeladoEm, quantidadeLote, status, vereditoSugerido, veredito, acaoReprovado, decididoPor, decididoEm,
                observacao, metricasSnapshot, false, createdAt);
    }
}
