package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.in.converter.ContagemCsvConverter;
import com.cernecommerce.adapter.in.converter.ContagemPdfConverter;
import com.cernecommerce.adapter.in.converter.StockCountDTOConverter;
import com.cernecommerce.core.domain.exception.estoque.CategoryTakenException;
import com.cernecommerce.core.domain.exception.estoque.CountItemNotInScopeException;
import com.cernecommerce.core.domain.exception.estoque.CountItemAlreadyApprovedException;
import com.cernecommerce.core.domain.exception.estoque.InvalidCountDecisionException;
import com.cernecommerce.core.domain.exception.estoque.InvalidCountItemException;
import com.cernecommerce.core.domain.model.estoque.StockCountStatus;
import com.cernecommerce.core.domain.model.estoque.Warehouse;
import com.cernecommerce.core.domain.model.estoque.WarehouseType;
import com.cernecommerce.core.domain.model.estoque.contagem.AtribuicaoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.ContagemCega;
import com.cernecommerce.core.domain.model.estoque.contagem.DecisaoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.EscopoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.FlagRevisao;
import com.cernecommerce.core.domain.model.estoque.contagem.MotivoDiferenca;
import com.cernecommerce.core.domain.model.estoque.contagem.NivelCigarro;
import com.cernecommerce.core.domain.model.estoque.contagem.ResultadoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.TipoItemContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.ValoresContados;
import com.cernecommerce.core.ports.in.ContagemCegaUseCase;
import com.cernecommerce.core.ports.in.EstoqueUseCase;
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
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Contagem cega (PROMPT_BACKEND_CAIXAS_CONTAGEM §2.3): contratos HTTP de {@link ContagemCegaController}. */
class ContagemCegaControllerTest {

    private static final Instant T = Instant.parse("2026-12-09T15:00:00Z");
    private static final UsernamePasswordAuthenticationToken ANA =
            new UsernamePasswordAuthenticationToken("ana", null, List.of());

    private MockMvc mockMvc;
    private ContagemCegaUseCase useCase;

    @BeforeEach
    void setup() {
        useCase = mock(ContagemCegaUseCase.class);
        EstoqueUseCase estoque = mock(EstoqueUseCase.class);
        when(estoque.getWarehouse(1L)).thenReturn(new Warehouse(1L, "LOJA", "Loja", WarehouseType.LOJA_FISICA, true));
        mockMvc = MockMvcBuilders.standaloneSetup(new ContagemCegaController(useCase, estoque,
                        new StockCountDTOConverter(), new ContagemCsvConverter(), new ContagemPdfConverter()))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    private static ContagemCega cega(StockCountStatus s, Instant pausa) {
        return new ContagemCega(7L, 12, 1L, s, true, "ana", T, T, EscopoContagem.TUDO, true,
                List.of(new AtribuicaoContagem("ana", List.of(3L))), pausa, null);
    }

    private static ContagemCegaUseCase.ItemCego item(ContagemCegaUseCase.Contado contado) {
        return new ContagemCegaUseCase.ItemCego("SEDA", "Seda", "Menta", "Marca", "Sedas", "789", null,
                TipoItemContagem.CAIXAS, 42, 203, contado, false);
    }

    @Test
    void proximo_200_semEsperado_e204NoFim() throws Exception {
        when(useCase.proximo(7L, "ABC", "ana")).thenReturn(Optional.of(item(null)));
        mockMvc.perform(get("/estoque/stock-counts/7/next").param("after", "ABC").principal(ANA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sku").value("SEDA"))
                .andExpect(jsonPath("$.kind").value("CAIXAS"))
                .andExpect(jsonPath("$.position").value(42))
                .andExpect(jsonPath("$.total").value(203))
                .andExpect(content().string(not(containsString("expected"))))
                .andExpect(content().string(not(containsString("difference"))));

        when(useCase.proximo(7L, null, "ana")).thenReturn(Optional.empty());
        mockMvc.perform(get("/estoque/stock-counts/7/next").principal(ANA))
                .andExpect(status().isNoContent());
    }

    @Test
    void item_eBip_404ForaDoEscopo() throws Exception {
        when(useCase.item(7L, "SEDA", "ana")).thenReturn(item(new ContagemCegaUseCase.Contado(null, 1,
                new BigDecimal("2"), List.of(), false)));
        mockMvc.perform(get("/estoque/stock-counts/7/items/SEDA").principal(ANA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.counted.closedBoxes").value(1))
                .andExpect(jsonPath("$.counted.loose").value(2));

        when(useCase.porCodigo(7L, "000", "ana")).thenThrow(new CountItemNotInScopeException(7L, "000"));
        mockMvc.perform(get("/estoque/stock-counts/7/items/by-barcode/000").principal(ANA))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.errorCode").value("NOT_IN_SCOPE"));
    }

    @Test
    void put_devolveSoOStatus_e400ComValorInvalido() throws Exception {
        when(useCase.contar(eq(7L), eq("SEDA"), any(ValoresContados.class), eq("ana")))
                .thenReturn(ResultadoContagem.RECOUNT_REQUESTED);
        mockMvc.perform(put("/estoque/stock-counts/7/items/SEDA").principal(ANA)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"closedBoxes\": 2, \"loose\": 7}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("RECOUNT_REQUESTED"))
                .andExpect(jsonPath("$.length()").value(1));

        when(useCase.contar(eq(7L), eq("X"), any(ValoresContados.class), eq("ana")))
                .thenThrow(new InvalidCountItemException("item de unidades: informe units"));
        mockMvc.perform(put("/estoque/stock-counts/7/items/X").principal(ANA)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"closedBoxes\": 2, \"loose\": 7}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_COUNT_ITEM"));

        mockMvc.perform(put("/estoque/stock-counts/7/items/X").principal(ANA)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"units\": -1}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void pular_204() throws Exception {
        mockMvc.perform(post("/estoque/stock-counts/7/items/SEDA/skip").principal(ANA))
                .andExpect(status().isNoContent());
        verify(useCase).pular(7L, "SEDA", "ana");
    }

    @Test
    void pausarRetomar_devolvemOCabecalho() throws Exception {
        when(useCase.pausar(7L, "ana")).thenReturn(cega(StockCountStatus.ABERTA, T));
        mockMvc.perform(post("/estoque/stock-counts/7/pause").principal(ANA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayNumber").value(12))
                .andExpect(jsonPath("$.warehouseCode").value("LOJA"))
                .andExpect(jsonPath("$.pausedAt").exists())
                .andExpect(jsonPath("$.items").doesNotExist());
    }

    @Test
    void atribuir_409QuandoCategoriaEDeOutro() throws Exception {
        when(useCase.atribuir(7L, List.of(3L), "ana")).thenReturn(cega(StockCountStatus.ABERTA, null));
        mockMvc.perform(post("/estoque/stock-counts/7/assignments").principal(ANA)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"categories\": [3]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignments[0].username").value("ana"))
                .andExpect(jsonPath("$.assignments[0].categories[0]").value(3));

        when(useCase.atribuir(7L, List.of(4L), "ana")).thenThrow(new CategoryTakenException(List.of(4L)));
        mockMvc.perform(post("/estoque/stock-counts/7/assignments").principal(ANA)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"categories\": [4]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("CATEGORY_TAKEN"))
                .andExpect(jsonPath("$.categories[0]").value(4));
    }

    @Test
    void progresso_eEnvio() throws Exception {
        when(useCase.progresso(7L)).thenReturn(new ContagemCegaUseCase.Progresso(3, 1, 1, 0,
                List.of(new ContagemCegaUseCase.PorCategoria(3L, "Sedas", 3, 1))));
        mockMvc.perform(get("/estoque/stock-counts/7/progress").principal(ANA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.byCategory[0].categoryId").value(3))
                .andExpect(jsonPath("$.byCategory[0].counted").value(1));

        when(useCase.enviar(7L, "ana")).thenReturn(new ContagemCegaUseCase.ResumoEnvio(2, 1, 0));
        mockMvc.perform(post("/estoque/stock-counts/7/submit").principal(ANA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.counted").value(2))
                .andExpect(jsonPath("$.skipped").value(1));
    }

    // ── Fatia C ────────────────────────────────────────────────────────────────────────────────

    @Test
    void itemCigarro_trazOsSkusDosNiveis_eOContadoPorNivel() throws Exception {
        when(useCase.item(7L, "UN", "ana")).thenReturn(new ContagemCegaUseCase.ItemCego("UN", "Marlboro", null,
                "Marlboro", "Cigarros", "789", null, TipoItemContagem.CIGARRO,
                Map.of(NivelCigarro.MACO, "MACO", NivelCigarro.UNIDADE, "UN"), 1, 1,
                new ContagemCegaUseCase.Contado(null, null, null, List.of(), Map.of(NivelCigarro.MACO, 3), false),
                false));
        mockMvc.perform(get("/estoque/stock-counts/7/items/UN").principal(ANA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.kind").value("CIGARRO"))
                .andExpect(jsonPath("$.cigarro.skus.MACO").value("MACO"))
                .andExpect(jsonPath("$.counted.packaging.MACO").value(3))
                .andExpect(content().string(not(containsString("expected"))));
    }

    private static ContagemCegaUseCase.Revisao revisao() {
        ContagemCegaUseCase.ItemRevisao item = new ContagemCegaUseCase.ItemRevisao("PAPEL", "Papel", null, "Sedas",
                TipoItemContagem.CAIXAS,
                new ContagemCegaUseCase.Quantidades(new BigDecimal("28"), 2, new BigDecimal("8"), null),
                new ContagemCegaUseCase.Quantidades(new BigDecimal("20"), 1, new BigDecimal("8"), null),
                new BigDecimal("-8"), new BigDecimal("-40.00"), new BigDecimal("-80.00"), new BigDecimal("2"), "ana", T,
                true, new BigDecimal("19"), false, false, List.of(FlagRevisao.CAIXA_FECHADA_FALTANDO), null, null, null,
                null, null);
        return new ContagemCegaUseCase.Revisao(7L, 12, StockCountStatus.EM_REVISAO, "ana", T, T, null, null,
                new ContagemCegaUseCase.Totais(1, 1, new BigDecimal("-40.00"), new BigDecimal("-80.00"), 1),
                List.of(item));
    }

    @Test
    void revisao_trazEsperadoDiferencaEFlags() throws Exception {
        when(useCase.revisao(7L)).thenReturn(revisao());
        mockMvc.perform(get("/estoque/stock-counts/7/review").principal(ANA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totals.closedBoxesMissing").value(1))
                .andExpect(jsonPath("$.totals.diffCost").value(-40.00))
                .andExpect(jsonPath("$.items[0].expected.closedBoxes").value(2))
                .andExpect(jsonPath("$.items[0].counted.total").value(20))
                .andExpect(jsonPath("$.items[0].salesDuring").value(2))
                .andExpect(jsonPath("$.items[0].flags[0]").value("CAIXA_FECHADA_FALTANDO"));
    }

    @Test
    void aprovar_repassaAsDecisoes_eOsErros() throws Exception {
        when(useCase.aprovar(eq(7L), any(), eq(true), eq("ana"))).thenReturn(revisao());
        mockMvc.perform(post("/estoque/stock-counts/7/approve").principal(ANA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\": [{\"sku\": \"PAPEL\", \"decision\": \"APROVADO\", "
                                + "\"reason\": \"SUMICO\"}], \"finish\": true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.displayNumber").value(12));
        @SuppressWarnings("unchecked")
        org.mockito.ArgumentCaptor<List<ContagemCegaUseCase.PedidoDecisao>> pedidos =
                org.mockito.ArgumentCaptor.forClass(List.class);
        verify(useCase).aprovar(eq(7L), pedidos.capture(), eq(true), eq("ana"));
        assertThat(pedidos.getValue()).containsExactly(new ContagemCegaUseCase.PedidoDecisao("PAPEL",
                DecisaoContagem.APROVADO, MotivoDiferenca.SUMICO, null, null, null));

        when(useCase.aprovar(eq(8L), any(), eq(false), eq("ana")))
                .thenThrow(new InvalidCountDecisionException("aprovar exige o motivo da diferença"));
        mockMvc.perform(post("/estoque/stock-counts/8/approve").principal(ANA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\": [{\"sku\": \"PAPEL\", \"decision\": \"APROVADO\"}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_COUNT_DECISION"));

        when(useCase.aprovar(eq(9L), any(), eq(false), eq("ana")))
                .thenThrow(new CountItemAlreadyApprovedException(9L, "PAPEL"));
        mockMvc.perform(post("/estoque/stock-counts/9/approve").principal(ANA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\": [{\"sku\": \"PAPEL\", \"decision\": \"IGNORADO\"}]}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.errorCode").value("COUNT_ITEM_ALREADY_APPROVED"));

        mockMvc.perform(post("/estoque/stock-counts/7/approve").principal(ANA)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"items\": [{\"sku\": \"PAPEL\"}]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void movimentos_doItem() throws Exception {
        when(useCase.movimentos(7L, "PAPEL")).thenReturn(List.of(new ContagemCegaUseCase.MovimentoDoItem(
                "box-open-3", "PAPEL", "ABERTURA_CAIXA", new BigDecimal("12"), "VENDA", "caixa", T, "PDV-0042",
                "CX-0003")));
        mockMvc.perform(get("/estoque/stock-counts/7/items/PAPEL/movements").principal(ANA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].type").value("ABERTURA_CAIXA"))
                .andExpect(jsonPath("$[0].boxCode").value("CX-0003"))
                .andExpect(jsonPath("$[0].orderNumber").value("PDV-0042"));
    }

    @Test
    void exportar_csvEPdfComNumeroNoNome_eOutroFormato400() throws Exception {
        when(useCase.revisao(7L)).thenReturn(revisao());
        mockMvc.perform(get("/estoque/stock-counts/7/export").param("format", "csv").principal(ANA))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/csv"))
                .andExpect(header().string("Content-Disposition", containsString("contagem-12.csv")));

        byte[] pdf = mockMvc.perform(get("/estoque/stock-counts/7/export").param("format", "pdf").principal(ANA))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_PDF))
                .andReturn().getResponse().getContentAsByteArray();
        assertThat(new String(pdf, 0, 5, java.nio.charset.StandardCharsets.US_ASCII)).isEqualTo("%PDF-");

        mockMvc.perform(get("/estoque/stock-counts/7/export").param("format", "xls").principal(ANA))
                .andExpect(status().isBadRequest());
    }

    @Test
    void ultimaPorCategoria_200() throws Exception {
        when(useCase.ultimaPorCategoria("LOJA")).thenReturn(List.of(
                new ContagemCegaUseCase.UltimaContagem(1L, "Sedas", T, 3L)));
        mockMvc.perform(get("/estoque/stock-counts/last-by-category").param("warehouseCode", "LOJA").principal(ANA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].categoryId").value(1))
                .andExpect(jsonPath("$[0].days").value(3));
    }
}
