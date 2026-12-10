package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.core.domain.exception.estoque.BoxControlNotAllowedException;
import com.cernecommerce.core.domain.exception.estoque.BoxNotClosedException;
import com.cernecommerce.core.domain.exception.estoque.NoClosedBoxException;
import com.cernecommerce.core.domain.exception.estoque.StockBoxNotFoundException;
import com.cernecommerce.core.domain.model.estoque.caixa.BoxComposition;
import com.cernecommerce.core.domain.model.estoque.caixa.BoxControlBlock;
import com.cernecommerce.core.domain.model.estoque.caixa.BoxOpenReason;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBox;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBoxStatus;
import com.cernecommerce.core.ports.in.CaixaUseCase;
import com.cernecommerce.infra.handler.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Caixas (PROMPT_BACKEND_CAIXAS_CONTAGEM §1): contratos HTTP de {@link CaixaController}. */
class CaixaControllerTest {

    private static final Instant T = Instant.parse("2026-12-01T12:00:00Z");
    private static final UsernamePasswordAuthenticationToken ANA =
            new UsernamePasswordAuthenticationToken("ana", null, List.of());

    private MockMvc mockMvc;
    private CaixaUseCase useCase;

    @BeforeEach
    void setup() {
        useCase = mock(CaixaUseCase.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new CaixaController(useCase))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private static CaixaUseCase.CaixaVisao visao(StockBox b) {
        return new CaixaUseCase.CaixaVisao(b, "LOJA", "P-123");
    }

    @Test
    void interruptor_204() throws Exception {
        mockMvc.perform(put("/estoque/products/SEDA/box-controlled").principal(ANA)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\": true}"))
                .andExpect(status().isNoContent());
        verify(useCase).setBoxControlled("SEDA", true, "ana");
    }

    @Test
    void interruptorSemEnabled_400() throws Exception {
        mockMvc.perform(put("/estoque/products/SEDA/box-controlled").principal(ANA)
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void interruptorEmCigarro_422ComMotivo() throws Exception {
        doThrow(new BoxControlNotAllowedException("MACO", BoxControlBlock.CIGARRO))
                .when(useCase).setBoxControlled("MACO", true, "ana");
        mockMvc.perform(put("/estoque/products/MACO/box-controlled").principal(ANA)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"enabled\": true}"))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.errorCode").value("BOX_CONTROL_NOT_ALLOWED"))
                .andExpect(jsonPath("$.reason").value("CIGARRO"));
    }

    @Test
    void lista_comFiltroDeStatus() throws Exception {
        StockBox b = StockBox.fechada("SEDA", 1L, 12, null, null, T).withId(1L).withCode("CX-0001")
                .abrir(BoxOpenReason.VENDA, "ana", 9L, null, T).consumir(7, T);
        when(useCase.listar("SEDA", "LOJA", Set.of(StockBoxStatus.FECHADA, StockBoxStatus.ABERTA)))
                .thenReturn(List.of(visao(b)));

        mockMvc.perform(get("/estoque/products/SEDA/boxes")
                        .param("warehouseCode", "LOJA").param("status", "FECHADA,ABERTA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].code").value("CX-0001"))
                .andExpect(jsonPath("$[0].status").value("ABERTA"))
                .andExpect(jsonPath("$[0].initialUnits").value(12))
                .andExpect(jsonPath("$[0].remainingUnits").value(5))
                .andExpect(jsonPath("$[0].openReason").value("VENDA"))
                .andExpect(jsonPath("$[0].openOrderNumber").value("P-123"));
    }

    @Test
    void abrir_200_ou409() throws Exception {
        StockBox aberta = StockBox.fechada("SEDA", 1L, 12, null, null, T).withId(2L).withCode("CX-0002")
                .abrir(BoxOpenReason.MANUAL, "ana", null, null, T);
        when(useCase.abrir("SEDA", 2L, "LOJA", "ana")).thenReturn(visao(aberta));
        mockMvc.perform(post("/estoque/products/SEDA/boxes/2/open").param("warehouseCode", "LOJA").principal(ANA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ABERTA"))
                .andExpect(jsonPath("$.openedBy").value("ana"));

        when(useCase.abrir("SEDA", 3L, "LOJA", "ana"))
                .thenThrow(new BoxNotClosedException("CX-0003", StockBoxStatus.ABERTA));
        mockMvc.perform(post("/estoque/products/SEDA/boxes/3/open").param("warehouseCode", "LOJA").principal(ANA))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("BOX_NOT_CLOSED"));

        when(useCase.abrir("SEDA", 4L, "LOJA", "ana")).thenThrow(new StockBoxNotFoundException("SEDA", 4L));
        mockMvc.perform(post("/estoque/products/SEDA/boxes/4/open").param("warehouseCode", "LOJA").principal(ANA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("STOCK_BOX_NOT_FOUND"));
    }

    @Test
    void abrirMaisAntigaSemFechada_409() throws Exception {
        when(useCase.abrirMaisAntiga("SEDA", "LOJA", "ana")).thenThrow(new NoClosedBoxException("SEDA", "LOJA"));
        mockMvc.perform(post("/estoque/products/SEDA/boxes/open-oldest").param("warehouseCode", "LOJA")
                        .principal(ANA))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("NO_CLOSED_BOX"));
    }

    @Test
    void abrirSemDeposito_400() throws Exception {
        mockMvc.perform(post("/estoque/products/SEDA/boxes/open-oldest").principal(ANA))
                .andExpect(status().isBadRequest());
    }

    @Test
    void ultimaComposicao_200_ou204() throws Exception {
        when(useCase.ultimaComposicao("SEDA"))
                .thenReturn(Optional.of(new BoxComposition(List.of(12, 12, 8), BigDecimal.ZERO)));
        mockMvc.perform(get("/estoque/products/SEDA/boxes/last-composition"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.boxes[2]").value(8))
                .andExpect(jsonPath("$.loose").value(0));

        when(useCase.ultimaComposicao("NOVO")).thenReturn(Optional.empty());
        mockMvc.perform(get("/estoque/products/NOVO/boxes/last-composition"))
                .andExpect(status().isNoContent());
    }

    @Test
    void alertas() throws Exception {
        when(useCase.alertas(eq(null))).thenReturn(List.of(new CaixaUseCase.Alerta(
                CaixaUseCase.TipoAlerta.CAIXA_ABERTA_PARADA, "SEDA", "Seda", "LOJA", List.of("CX-0001"), 9L)));
        mockMvc.perform(get("/estoque/boxes/alerts"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tipo").value("CAIXA_ABERTA_PARADA"))
                .andExpect(jsonPath("$[0].boxCodes[0]").value("CX-0001"))
                .andExpect(jsonPath("$[0].dias").value(9));
        verify(useCase).alertas(any());
    }
}
