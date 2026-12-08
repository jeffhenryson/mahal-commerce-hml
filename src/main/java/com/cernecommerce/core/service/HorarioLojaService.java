package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.model.loja.DiaComercial;
import com.cernecommerce.core.domain.model.loja.HorarioLoja;
import com.cernecommerce.core.ports.in.HorarioLojaUseCase;
import com.cernecommerce.core.ports.out.loja.HorarioLojaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class HorarioLojaService implements HorarioLojaUseCase {

    private final HorarioLojaRepository repository;
    private final Clock clock;

    public HorarioLojaService(HorarioLojaRepository repository) {
        this(repository, Clock.systemUTC());
    }

    HorarioLojaService(HorarioLojaRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public HorarioLoja carregar() {
        return repository.carregar();
    }

    @Override
    @Transactional
    public HorarioLoja salvarSemana(List<HorarioLoja.DiaSemana> semana, String username) {
        List<HorarioLoja.DiaSemana> dias = semana == null ? List.of() : semana;
        Set<Integer> vistos = new HashSet<>();
        for (HorarioLoja.DiaSemana d : dias) {
            if (!vistos.add(d.diaSemana())) {
                throw new IllegalArgumentException("dia da semana repetido: " + d.diaSemana());
            }
        }
        repository.salvarSemana(dias, username);
        return repository.carregar();
    }

    @Override
    @Transactional
    public HorarioLoja.DiaFechado fecharDia(LocalDate dia, String motivo, String username) {
        return repository.salvarDiaFechado(new HorarioLoja.DiaFechado(dia, motivo, username, Instant.now(clock)));
    }

    @Override
    @Transactional
    public boolean reabrirDia(LocalDate dia) {
        return repository.removerDiaFechado(dia);
    }

    @Override
    @Transactional
    public HorarioLoja salvarViradaDoDia(LocalTime virada, String username) {
        if (virada == null) {
            throw new IllegalArgumentException("virada é obrigatória");
        }
        // Valida (00:00–11:59) e zera segundos antes de gravar.
        repository.salvarViradaDoDia(new DiaComercial(virada).virada(), username);
        return repository.carregar();
    }
}
