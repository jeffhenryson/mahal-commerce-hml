package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.estoque.InvalidCatalogFilterException;
import com.cernecommerce.core.domain.model.estoque.busca.EventoBusca;
import com.cernecommerce.core.domain.model.estoque.busca.TelaBusca;
import com.cernecommerce.core.domain.model.estoque.busca.TermoSemResultado;
import com.cernecommerce.core.domain.model.estoque.busca.TipoEventoBusca;
import com.cernecommerce.core.ports.out.estoque.BuscaAchaQuery;
import com.cernecommerce.core.ports.out.estoque.EventoBuscaRepository;
import com.cernecommerce.core.ports.out.estoque.SinonimoBuscaRepository;
import com.cernecommerce.core.ports.out.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Registro de buscas e relatório de termos sem resultado (PROMPT_BACKEND_BUSCA_PRODUTOS §6, fatia E). */
class BuscaEventosServiceTest {

    private EventoBuscaRepository eventos;
    private SinonimoBuscaRepository sinonimos;
    private BuscaAchaQuery acha;
    private UserRepository users;
    private BuscaEventosService service;

    @BeforeEach
    void setup() {
        eventos = mock(EventoBuscaRepository.class);
        sinonimos = mock(SinonimoBuscaRepository.class);
        acha = mock(BuscaAchaQuery.class);
        users = mock(UserRepository.class);
        when(users.findByUsername(any())).thenReturn(Optional.empty());
        // 15/12/2026 15:00 UTC = 12:00 em São Paulo.
        service = new BuscaEventosService(eventos, sinonimos, acha, users,
                Clock.fixed(Instant.parse("2026-12-15T15:00:00Z"), ZoneOffset.UTC));
    }

    @Test
    void registra_eDescartaSemErro() {
        assertThat(service.registrar("narga", TelaBusca.PDV, TipoEventoBusca.SEM_RESULTADO, 0, null, "ana")).isTrue();
        assertThat(service.registrar("11987654321", TelaBusca.PDV, TipoEventoBusca.SEM_RESULTADO, 0, null, "ana"))
                .isFalse();
        ArgumentCaptor<EventoBusca> salvo = ArgumentCaptor.forClass(EventoBusca.class);
        verify(eventos, times(1)).save(salvo.capture());
        assertThat(salvo.getValue().termoNorm()).isEqualTo("narga");
        assertThat(salvo.getValue().tela()).isEqualTo(TelaBusca.PDV);
    }

    @Test
    void ate60PorMinutoPorUsuario_oTermoDescartadoNaoGastaACota() {
        for (int i = 0; i < 10; i++) {
            service.registrar("1", TelaBusca.PDV, TipoEventoBusca.SEM_RESULTADO, 0, null, "ana");
        }
        for (int i = 0; i < 60; i++) {
            assertThat(service.registrar("termo " + i, TelaBusca.PDV, TipoEventoBusca.SEM_RESULTADO, 0, null, "ana"))
                    .isTrue();
        }
        assertThat(service.registrar("mais um", TelaBusca.PDV, TipoEventoBusca.SEM_RESULTADO, 0, null, "ana"))
                .isFalse();
        // Outro usuário tem a cota dele.
        assertThat(service.registrar("mais um", TelaBusca.PDV, TipoEventoBusca.SEM_RESULTADO, 0, null, "bia"))
                .isTrue();
        verify(eventos, times(61)).save(any());
    }

    @Test
    void cotaVoltaNoMinutoSeguinte() {
        assertThat(service.dentroDoLimite("ana", Instant.parse("2026-12-15T15:00:00Z"))).isTrue();
        for (int i = 0; i < 59; i++) {
            service.dentroDoLimite("ana", Instant.parse("2026-12-15T15:00:30Z"));
        }
        assertThat(service.dentroDoLimite("ana", Instant.parse("2026-12-15T15:00:59Z"))).isFalse();
        assertThat(service.dentroDoLimite("ana", Instant.parse("2026-12-15T15:01:00Z"))).isTrue();
    }

    @Test
    void semResultado_padraoSao30DiasNoFusoDaLoja_ePreencheSinonimoEAchaHoje() {
        TermoSemResultado narga = new TermoSemResultado("Narga", "narga", 3, Instant.parse("2026-12-14T00:00:00Z"),
                List.of(TelaBusca.PDV), 0, List.of(), false, false);
        TermoSemResultado uva = new TermoSemResultado("uva", "uva", 1, Instant.parse("2026-12-14T00:00:00Z"),
                List.of(TelaBusca.CATALOGO), 0, List.of(), false, false);
        when(eventos.agrupar(any(), any(), any(), anyInt())).thenReturn(List.of(narga, uva));
        when(sinonimos.expansoes(any())).thenReturn(Map.of("narga", List.of("narguile")));
        when(acha.acha(eq("narga"), any())).thenReturn(true);
        when(acha.acha(eq("uva"), any())).thenReturn(false);

        List<TermoSemResultado> r = service.semResultado(null, null, null, 100);

        // 16/11 00:00 a 16/12 00:00 em São Paulo (UTC-3).
        verify(eventos).agrupar(Instant.parse("2026-11-16T03:00:00Z"), Instant.parse("2026-12-16T03:00:00Z"), null,
                100);
        assertThat(r).extracting(TermoSemResultado::temSinonimo).containsExactly(true, false);
        assertThat(r).extracting(TermoSemResultado::achaHoje).containsExactly(true, false);
    }

    @Test
    void semResultado_ateAntesDeDe_400_eVazioNaoConsultaMais() {
        assertThatThrownBy(() -> service.semResultado(LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 9), null,
                100)).isInstanceOf(InvalidCatalogFilterException.class);
        when(eventos.agrupar(any(), any(), any(), anyInt())).thenReturn(List.of());
        assertThat(service.semResultado(null, null, TelaBusca.PDV, 10)).isEmpty();
        verify(sinonimos, never()).expansoes(any());
    }
}
