package com.cernecommerce.adapter.in.dtos.response;

import com.cernecommerce.core.domain.model.crm.AtencaoDetalhe;
import com.cernecommerce.core.domain.model.crm.ClienteAtencao;
import com.cernecommerce.core.domain.model.crm.ClienteOcorrencia;
import com.cernecommerce.core.domain.model.crm.MotivoAtencao;
import com.cernecommerce.core.domain.model.crm.NivelAtencao;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Detalhe do cliente "de olho" (V231). Todas as datas saem na hora local da loja, sem fuso: a tela mostra o dia
 * direto do texto, e em UTC tudo o que passasse das 21h cairia no dia seguinte.
 */
public record AtencaoDetalheResponseDTO(
        @Schema(description = "Nulo quando o cliente não está marcado agora.", nullable = true) Atual atual,
        @Schema(description = "Da mais nova para a mais antiga.") List<Ocorrencia> ocorrencias,
        List<Remocao> remocoes) {

    private static final ZoneId ZONA_LOJA = ZoneId.of("America/Sao_Paulo");

    @Schema(name = "AtencaoAtualResponseDTO")
    public record Atual(NivelAtencao nivel, MotivoAtencao motivo,
            @Schema(description = "Vazia para quem só tem CRM_CUSTOMER_ATENCAO_READ.") String descricao,
            String orientacao, LocalDate revisarEm, String marcadoPor, LocalDateTime marcadoEm) {
    }

    @Schema(name = "AtencaoOcorrenciaResponseDTO")
    public record Ocorrencia(Long id, LocalDateTime ocorridoEm,
            @Schema(description = "Vazia para quem só tem CRM_CUSTOMER_ATENCAO_READ.") String descricao,
            String produtos, BigDecimal valorEstimado, Long orderId, String registradoPor,
            LocalDateTime registradoEm) {
    }

    @Schema(name = "AtencaoRemocaoResponseDTO")
    public record Remocao(NivelAtencao nivel, String motivoRemocao, String removidoPor, LocalDateTime removidoEm) {
    }

    /** @param comDescricao só para quem gerencia; sem ela, as descrições saem vazias */
    public static AtencaoDetalheResponseDTO from(AtencaoDetalhe d, boolean comDescricao) {
        return new AtencaoDetalheResponseDTO(d.atual() == null ? null : atual(d.atual(), comDescricao),
                d.ocorrencias().stream().map(o -> ocorrencia(o, comDescricao)).toList(),
                d.remocoes().stream().map(r -> new Remocao(r.nivel(), r.motivoRemocao(), r.removidoPor(),
                        local(r.removidoEm()))).toList());
    }

    private static Atual atual(ClienteAtencao a, boolean comDescricao) {
        return new Atual(a.nivel(), a.motivo(), comDescricao ? a.descricao() : "", a.orientacao(), a.revisarEm(),
                a.marcadoPor(), local(a.marcadoEm()));
    }

    private static Ocorrencia ocorrencia(ClienteOcorrencia o, boolean comDescricao) {
        return new Ocorrencia(o.id(), o.ocorridoEm(), comDescricao ? o.descricao() : "", o.produtos(),
                o.valorEstimado(), o.orderId(), o.registradoPor(), local(o.registradoEm()));
    }

    private static LocalDateTime local(Instant instant) {
        return instant == null ? null
                : LocalDateTime.ofInstant(instant, ZONA_LOJA).truncatedTo(ChronoUnit.SECONDS);
    }
}
