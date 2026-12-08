package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.model.loja.HorarioLoja;
import com.cernecommerce.core.ports.out.loja.HorarioLojaRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Virada do dia comercial (V218). */
@ExtendWith(MockitoExtension.class)
class HorarioLojaServiceTest {

    @Mock HorarioLojaRepository repository;
    @InjectMocks HorarioLojaService service;

    @Test
    void salvaViradaSemSegundosEDevolveOHorarioRecarregado() {
        when(repository.carregar()).thenReturn(new HorarioLoja(List.of(), List.of(), LocalTime.of(5, 30)));

        HorarioLoja salvo = service.salvarViradaDoDia(LocalTime.of(5, 30, 45), "dono");

        verify(repository).salvarViradaDoDia(LocalTime.of(5, 30), "dono");
        assertThat(salvo.viradaDoDia()).isEqualTo(LocalTime.of(5, 30));
    }

    @Test
    void rejeitaViradaAusenteOuDepoisDasOnzeECinquentaENove() {
        assertThatThrownBy(() -> service.salvarViradaDoDia(null, "dono")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.salvarViradaDoDia(LocalTime.NOON, "dono"))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repository, never()).salvarViradaDoDia(any(), anyString());
    }
}
