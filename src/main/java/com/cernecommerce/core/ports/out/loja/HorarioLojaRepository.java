package com.cernecommerce.core.ports.out.loja;

import com.cernecommerce.core.domain.model.loja.HorarioLoja;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Horário de funcionamento da loja física (V215). */
public interface HorarioLojaRepository {

    HorarioLoja carregar();

    /** Troca a semana padrão inteira pelos dias informados. */
    void salvarSemana(List<HorarioLoja.DiaSemana> semana, String username);

    HorarioLoja.DiaFechado salvarDiaFechado(HorarioLoja.DiaFechado dia);

    /** @return {@code false} se o dia não estava fechado */
    boolean removerDiaFechado(LocalDate dia);

    /** Grava a virada do dia comercial (V218). */
    void salvarViradaDoDia(LocalTime virada, String username);
}
