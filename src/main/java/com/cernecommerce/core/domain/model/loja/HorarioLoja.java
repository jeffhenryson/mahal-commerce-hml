package com.cernecommerce.core.domain.model.loja;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Horário de funcionamento da loja física: a semana padrão e os dias fechados avulsos (feriados).
 *
 * <p>Serve para não confundir "loja fechada" com "dia ruim": dia fechado não vira alerta de venda zerada
 * nem entra nas médias (projeção do mês, média por hora). Sem nada configurado, todo dia conta como
 * aberto — o comportamento de antes do cadastro.</p>
 */
public record HorarioLoja(List<DiaSemana> semana, List<DiaFechado> diasFechados, LocalTime viradaDoDia) {

    public HorarioLoja {
        semana = semana == null ? List.of()
                : semana.stream().sorted(Comparator.comparingInt(DiaSemana::diaSemana)).toList();
        diasFechados = diasFechados == null ? List.of()
                : diasFechados.stream().sorted(Comparator.comparing(DiaFechado::dia)).toList();
        viradaDoDia = new DiaComercial(viradaDoDia).virada();
    }

    /** Sem virada informada: o dia vira à meia-noite (antes da V218). */
    public HorarioLoja(List<DiaSemana> semana, List<DiaFechado> diasFechados) {
        this(semana, diasFechados, LocalTime.MIDNIGHT);
    }

    /** O dia comercial da loja (V218): a venda antes da virada conta no dia anterior. */
    public DiaComercial diaComercial() {
        return new DiaComercial(viradaDoDia);
    }

    /** Sem cadastro nenhum: tudo aberto. */
    public static HorarioLoja semCadastro() {
        return new HorarioLoja(List.of(), List.of());
    }

    /** Há semana cadastrada? Sem ela, a tela de Configurações mostra o convite para cadastrar. */
    public boolean configurado() {
        return !semana.isEmpty();
    }

    /** A loja abriu (ou abre) neste dia? */
    public boolean abertaEm(LocalDate dia) {
        return motivoFechado(dia).isEmpty();
    }

    /**
     * Por que a loja não abre no dia: o motivo do dia fechado ("Natal"), "Fechado às segundas" pela semana
     * padrão, ou vazio quando abre.
     */
    public Optional<String> motivoFechado(LocalDate dia) {
        for (DiaFechado f : diasFechados) {
            if (f.dia().equals(dia)) {
                return Optional.of(f.motivo() == null || f.motivo().isBlank() ? "Loja fechada" : f.motivo());
            }
        }
        DiaSemana padrao = porDia().get(dia.getDayOfWeek().getValue());
        if (padrao != null && !padrao.aberto()) {
            return Optional.of("Fechado " + nomePlural(dia.getDayOfWeek()));
        }
        return Optional.empty();
    }

    private Map<Integer, DiaSemana> porDia() {
        return semana.stream().collect(Collectors.toMap(DiaSemana::diaSemana, Function.identity(), (a, b) -> a));
    }

    private static String nomePlural(DayOfWeek d) {
        return switch (d) {
            case MONDAY -> "às segundas";
            case TUESDAY -> "às terças";
            case WEDNESDAY -> "às quartas";
            case THURSDAY -> "às quintas";
            case FRIDAY -> "às sextas";
            case SATURDAY -> "aos sábados";
            case SUNDAY -> "aos domingos";
        };
    }

    /**
     * Um dia da semana padrão. {@code diaSemana} ISO (1 = segunda … 7 = domingo). Aberto exige os dois
     * horários; {@code fecha} antes de {@code abre} quer dizer que fecha depois da meia-noite.
     */
    public record DiaSemana(int diaSemana, boolean aberto, LocalTime abre, LocalTime fecha) {
        public DiaSemana {
            if (diaSemana < 1 || diaSemana > 7) {
                throw new IllegalArgumentException("diaSemana deve estar entre 1 (segunda) e 7 (domingo)");
            }
            if (aberto && (abre == null || fecha == null)) {
                throw new IllegalArgumentException("dia aberto precisa de horário de abertura e fechamento");
            }
            if (aberto && abre.equals(fecha)) {
                throw new IllegalArgumentException("abertura e fechamento não podem ser iguais");
            }
            if (!aberto) {
                abre = null;
                fecha = null;
            }
        }
    }

    public record DiaFechado(LocalDate dia, String motivo, String criadoPor, Instant criadoEm) {
        public static final int MOTIVO_MAX = 120;

        public DiaFechado {
            if (dia == null) {
                throw new IllegalArgumentException("dia é obrigatório");
            }
            motivo = motivo == null || motivo.isBlank() ? null : motivo.trim();
            if (motivo != null && motivo.length() > MOTIVO_MAX) {
                throw new IllegalArgumentException("motivo excede " + MOTIVO_MAX + " caracteres");
            }
        }
    }
}
