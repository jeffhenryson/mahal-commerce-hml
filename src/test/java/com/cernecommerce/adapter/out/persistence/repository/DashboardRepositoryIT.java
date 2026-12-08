package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.dashboard.Atividade;
import com.cernecommerce.core.domain.model.loja.HorarioLoja;
import com.cernecommerce.core.ports.out.dashboard.DashboardRepository;
import com.cernecommerce.core.ports.out.loja.HorarioLojaRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** Roda cada consulta do dashboard e do horário da loja contra o schema real (JPQL montado em runtime). */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class DashboardRepositoryIT {

    @Autowired DashboardRepository dashboardRepository;
    @Autowired HorarioLojaRepository horarioLojaRepository;

    @Test
    void consultasDoDashboardRodamComBancoVazio() {
        Instant desde = Instant.now().minusSeconds(3600);
        assertThat(dashboardRepository.vendasRecentes(desde, 10)).isEmpty();
        assertThat(dashboardRepository.eventosRecentes(Atividade.ACOES_DO_FEED, desde, 10)).isEmpty();
        assertThat(dashboardRepository.marcadosVencidos(LocalDate.now()).quantidade()).isZero();
        assertThat(dashboardRepository.caixasAbertosAntesDe(Instant.now())).isEmpty();
        assertThat(dashboardRepository.pedidosAppPendentesAntesDe(Instant.now()).quantidade()).isZero();
    }

    @Test
    void horarioDaLoja_trocaASemanaEGuardaDiasFechados() {
        horarioLojaRepository.salvarSemana(List.of(new HorarioLoja.DiaSemana(1, false, null, null),
                new HorarioLoja.DiaSemana(2, true, LocalTime.of(14, 0), LocalTime.of(2, 0))), "dono");
        horarioLojaRepository.salvarSemana(List.of(new HorarioLoja.DiaSemana(1, false, null, null)), "dono");
        horarioLojaRepository.salvarDiaFechado(new HorarioLoja.DiaFechado(LocalDate.parse("2026-12-25"), "Natal",
                "dono", Instant.now()));

        HorarioLoja h = horarioLojaRepository.carregar();

        assertThat(h.semana()).extracting(HorarioLoja.DiaSemana::diaSemana).containsExactly(1);
        assertThat(h.motivoFechado(LocalDate.parse("2026-12-25"))).contains("Natal");
        assertThat(horarioLojaRepository.removerDiaFechado(LocalDate.parse("2026-12-25"))).isTrue();
        assertThat(horarioLojaRepository.removerDiaFechado(LocalDate.parse("2026-12-25"))).isFalse();
    }
}
