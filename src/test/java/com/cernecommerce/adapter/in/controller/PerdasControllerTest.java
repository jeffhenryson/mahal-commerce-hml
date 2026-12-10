package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.core.domain.exception.estoque.WarehouseNotFoundException;
import com.cernecommerce.core.domain.model.estoque.contagem.Perdas;
import com.cernecommerce.core.domain.model.estoque.contagem.Turno;
import com.cernecommerce.core.ports.in.PerdasUseCase;
import com.cernecommerce.infra.handler.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Contrato de {@code GET /estoque/losses} (§2.7), conferido contra {@code perdas.models.ts} do front. */
class PerdasControllerTest {

    private MockMvc mockMvc;
    private PerdasUseCase useCase;

    @BeforeEach
    void setup() {
        useCase = mock(PerdasUseCase.class);
        mockMvc = MockMvcBuilders.standaloneSetup(new PerdasController(useCase))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
    }

    @Test
    void perdas_200_noFormatoDoFront() throws Exception {
        Instant to = Instant.parse("2026-12-10T02:59:59.999Z");
        BigDecimal dez = new BigDecimal("10.00");
        when(useCase.perdas(null, to, "LOJA")).thenReturn(new Perdas(dez, dez,
                List.of(new Perdas.PorDia(LocalDate.of(2026, 12, 1), dez, dez)),
                List.of(new Perdas.PorProduto("A", "Seda", BigDecimal.ONE, dez, dez, 2)),
                List.of(new Perdas.PorCategoria(null, "Sem categoria", BigDecimal.ONE, dez)),
                List.of(new Perdas.PorTurno(Turno.NOITE, dez)),
                List.of(new Perdas.PorOperador("ana", dez, BigDecimal.ONE)),
                List.of(new Perdas.CaixaPerdida("CX-0001", "A", "Seda", 12, to, 7L)), 3));

        mockMvc.perform(get("/estoque/losses").param("to", "2026-12-10T02:59:59.999Z").param("warehouseCode", "LOJA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCost").value(10.00))
                .andExpect(jsonPath("$.byPeriod[0].date").value("2026-12-01"))
                .andExpect(jsonPath("$.topProducts[0].times").value(2))
                .andExpect(jsonPath("$.byCategory[0].name").value("Sem categoria"))
                .andExpect(jsonPath("$.byShift[0].shift").value("NOITE"))
                .andExpect(jsonPath("$.byOperator[0].username").value("ana"))
                .andExpect(jsonPath("$.lostBoxes[0].countId").value(7))
                .andExpect(jsonPath("$.productsWithoutCost").value(3));
    }

    @Test
    void depositoInexistente_404_eDataInvalida_400() throws Exception {
        when(useCase.perdas(null, null, "X")).thenThrow(new WarehouseNotFoundException("X"));
        mockMvc.perform(get("/estoque/losses").param("warehouseCode", "X"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("WAREHOUSE_NOT_FOUND"));
        mockMvc.perform(get("/estoque/losses").param("to", "ontem")).andExpect(status().isBadRequest());
    }
}
