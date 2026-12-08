package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.loja.HorarioLoja;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Horário de funcionamento da loja física (Configurações > Horário da loja). */
public interface HorarioLojaUseCase {

    HorarioLoja carregar();

    /** Troca a semana padrão. Um item por dia, sem repetir; dia ausente conta como aberto. */
    HorarioLoja salvarSemana(List<HorarioLoja.DiaSemana> semana, String username);

    /** Marca um dia como fechado (idempotente: refazer só troca o motivo). */
    HorarioLoja.DiaFechado fecharDia(LocalDate dia, String motivo, String username);

    /** Tira o dia da lista de fechados. @return {@code false} se ele não estava lá */
    boolean reabrirDia(LocalDate dia);

    /**
     * Troca a virada do dia comercial (00:00–11:59). Venda antes dela conta no dia anterior em todos os
     * Indicadores de vendas.
     */
    HorarioLoja salvarViradaDoDia(LocalTime virada, String username);
}
