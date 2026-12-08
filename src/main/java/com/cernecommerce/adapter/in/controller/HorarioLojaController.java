package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.core.domain.event.AuditEvent;
import com.cernecommerce.core.domain.event.AuditEvent.EventType;
import com.cernecommerce.core.domain.model.loja.HorarioLoja;
import com.cernecommerce.core.ports.in.HorarioLojaUseCase;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Horário de funcionamento da loja física (V215). Os Indicadores leem para não tratar dia fechado como dia
 * sem venda; Configurações > Horário da loja escreve.
 */
@RestController
@RequestMapping("/loja/horario")
@Tag(name = "Horário da loja", description = "Semana padrão e dias fechados da loja física")
@SecurityRequirement(name = "bearerAuth")
public class HorarioLojaController {

    private final HorarioLojaUseCase useCase;
    private final ApplicationEventPublisher publisher;

    public HorarioLojaController(HorarioLojaUseCase useCase, ApplicationEventPublisher publisher) {
        this.useCase = useCase;
        this.publisher = publisher;
    }

    @Operation(summary = "Semana padrão e dias fechados",
            description = "Semana vazia (configurado = false) quer dizer: tudo aberto, ainda não cadastrado.")
    @ApiResponse(responseCode = "200", description = "OK")
    @GetMapping
    @PreAuthorize("hasAuthority('ORDER_READ')")
    public HorarioResponse carregar() {
        return HorarioResponse.of(useCase.carregar());
    }

    @Operation(summary = "Troca a semana padrão",
            description = "Um item por dia (1 = segunda … 7 = domingo), sem repetir. Dia aberto exige abre e "
                    + "fecha (HH:mm); fecha antes de abre = fecha depois da meia-noite. Exige STORE_HOURS_MANAGE.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "400", description = "Dia repetido, fora de 1–7 ou aberto sem horário",
            content = @Content)
    @PutMapping("/semana")
    @PreAuthorize("hasAuthority('STORE_HOURS_MANAGE')")
    public HorarioResponse salvarSemana(@RequestBody List<DiaSemanaDto> semana,
            Authentication authentication) {
        HorarioLoja salvo = useCase.salvarSemana(semana.stream().map(DiaSemanaDto::toDomain).toList(),
                authentication.getName());
        publisher.publishEvent(AuditEvent.of(EventType.STORE_HOURS_UPDATED, authentication.getName(),
                Map.of("diasAbertos", salvo.semana().stream().filter(HorarioLoja.DiaSemana::aberto).count())));
        return HorarioResponse.of(salvo);
    }

    @Operation(summary = "Marca um dia como fechado (feriado, reforma, folga)",
            description = "Idempotente: refazer troca o motivo. Exige STORE_HOURS_MANAGE.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "400", description = "Data ausente ou motivo com mais de 120 caracteres",
            content = @Content)
    @PostMapping("/dias-fechados")
    @PreAuthorize("hasAuthority('STORE_HOURS_MANAGE')")
    public DiaFechadoDto fecharDia(@Valid @RequestBody DiaFechadoRequest request, Authentication authentication) {
        HorarioLoja.DiaFechado dia = useCase.fecharDia(request.dia(), request.motivo(), authentication.getName());
        Map<String, Object> detalhes = new HashMap<>();
        detalhes.put("dia", dia.dia().toString());
        if (dia.motivo() != null) {
            detalhes.put("motivo", dia.motivo());
        }
        publisher.publishEvent(AuditEvent.of(EventType.STORE_CLOSED_DAY_ADDED, authentication.getName(), detalhes));
        return DiaFechadoDto.of(dia);
    }

    @Operation(summary = "Troca a virada do dia comercial",
            description = "Hora (00:00–11:59) em que o dia de venda começa. A loja fecha depois da meia-noite: com "
                    + "a virada às 06:00, a venda das 01:30 de quarta conta na terça em todos os Indicadores de "
                    + "vendas (série diária, mapa de calor, hoje por hora, progresso da meta). Exige STORE_HOURS_MANAGE.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "400", description = "Virada ausente ou depois das 11:59", content = @Content)
    @PutMapping("/virada")
    @PreAuthorize("hasAuthority('STORE_HOURS_MANAGE')")
    public HorarioResponse salvarVirada(@Valid @RequestBody ViradaRequest request, Authentication authentication) {
        HorarioLoja salvo = useCase.salvarViradaDoDia(request.virada(), authentication.getName());
        publisher.publishEvent(AuditEvent.of(EventType.STORE_HOURS_UPDATED, authentication.getName(),
                Map.of("viradaDoDia", salvo.viradaDoDia().toString())));
        return HorarioResponse.of(salvo);
    }

    @Operation(summary = "Reabre um dia marcado como fechado", description = "Exige STORE_HOURS_MANAGE.")
    @ApiResponse(responseCode = "204", description = "Reaberto (ou já não estava fechado)")
    @DeleteMapping("/dias-fechados/{dia}")
    @PreAuthorize("hasAuthority('STORE_HOURS_MANAGE')")
    public ResponseEntity<Void> reabrirDia(@PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dia,
            Authentication authentication) {
        if (useCase.reabrirDia(dia)) {
            publisher.publishEvent(AuditEvent.of(EventType.STORE_CLOSED_DAY_REMOVED, authentication.getName(),
                    Map.of("dia", dia.toString())));
        }
        return ResponseEntity.noContent().build();
    }

    public record DiaSemanaDto(
            @NotNull @Schema(example = "1", description = "1 = segunda … 7 = domingo") Integer diaSemana,
            @NotNull Boolean aberto,
            @Schema(example = "14:00", type = "string") LocalTime abre,
            @Schema(example = "02:00", type = "string") LocalTime fecha) {
        /** Corpo é uma lista: a validação de cada item fica aqui (vira 400 pelo handler). */
        HorarioLoja.DiaSemana toDomain() {
            if (diaSemana == null || aberto == null) {
                throw new IllegalArgumentException("diaSemana e aberto são obrigatórios");
            }
            return new HorarioLoja.DiaSemana(diaSemana, aberto, abre, fecha);
        }

        static DiaSemanaDto of(HorarioLoja.DiaSemana d) {
            return new DiaSemanaDto(d.diaSemana(), d.aberto(), d.abre(), d.fecha());
        }
    }

    public record DiaFechadoRequest(@NotNull @Schema(example = "2026-12-25") LocalDate dia,
            @Schema(example = "Natal") String motivo) {
    }

    public record DiaFechadoDto(LocalDate dia, String motivo, String criadoPor, Instant criadoEm) {
        static DiaFechadoDto of(HorarioLoja.DiaFechado d) {
            return new DiaFechadoDto(d.dia(), d.motivo(), d.criadoPor(), d.criadoEm());
        }
    }

    public record ViradaRequest(@NotNull @Schema(example = "06:00", type = "string") LocalTime virada) {
    }

    /**
     * {@code viradaDoDia}: hora em que o dia comercial começa (V218). Venda antes dela é do dia anterior;
     * o admin usa para montar os intervalos ({@code from}/{@code to}) dos Indicadores.
     */
    public record HorarioResponse(boolean configurado, List<DiaSemanaDto> semana, List<DiaFechadoDto> diasFechados,
            @Schema(example = "06:00", type = "string") LocalTime viradaDoDia) {
        static HorarioResponse of(HorarioLoja h) {
            return new HorarioResponse(h.configurado(), h.semana().stream().map(DiaSemanaDto::of).toList(),
                    h.diasFechados().stream().map(DiaFechadoDto::of).toList(), h.viradaDoDia());
        }
    }
}
