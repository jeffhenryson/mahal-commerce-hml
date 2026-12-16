package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.in.converter.BrandDTOConverter;
import com.cernecommerce.adapter.in.converter.CategoryDTOConverter;
import com.cernecommerce.adapter.in.converter.ProductDTOConverter;
import com.cernecommerce.adapter.in.converter.ReplenishmentListDTOConverter;
import com.cernecommerce.adapter.in.converter.StockCountDTOConverter;
import com.cernecommerce.adapter.in.converter.StockMovementDTOConverter;
import com.cernecommerce.adapter.in.converter.StockReservationDTOConverter;
import com.cernecommerce.adapter.in.converter.WarehouseDTOConverter;
import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.SortDirection;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta;
import com.cernecommerce.core.domain.model.estoque.CatalogoItem;
import com.cernecommerce.core.domain.model.estoque.CatalogoMetricas;
import com.cernecommerce.core.domain.model.estoque.Product;
import com.cernecommerce.core.domain.model.estoque.ProductSortField;
import com.cernecommerce.core.ports.in.CatalogoListaUseCase;
import com.cernecommerce.core.ports.in.ComprasUseCase;
import com.cernecommerce.core.ports.in.EstoqueUseCase;
import com.cernecommerce.core.ports.in.ProductImageUseCase;
import com.cernecommerce.infra.handler.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@code GET /estoque/products} com a lista do catálogo no servidor (PROMPT_BACKEND_CATALOGO_LISTA): quando
 * vai para a consulta nova, como os parâmetros chegam a ela e o 400 {@code INVALID_FILTER}.
 */
class CatalogoListaControllerTest {

    private MockMvc mockMvc;
    private EstoqueUseCase estoqueUseCase;
    private CatalogoListaUseCase catalogo;

    @BeforeEach
    void setup() {
        estoqueUseCase = mock(EstoqueUseCase.class);
        catalogo = mock(CatalogoListaUseCase.class);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new EstoqueController(estoqueUseCase, new ProductDTOConverter(),
                        new WarehouseDTOConverter(), new StockMovementDTOConverter(),
                        new StockCountDTOConverter(), new StockReservationDTOConverter(),
                        new CategoryDTOConverter(), new BrandDTOConverter(),
                        mock(ProductImageUseCase.class), mock(ApplicationEventPublisher.class),
                        mock(ComprasUseCase.class), new ReplenishmentListDTOConverter(), catalogo))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        when(estoqueUseCase.listProducts(anyInt(), anyInt(), any(), any(), any()))
                .thenReturn(new PageResult<>(List.of(), 0, 20, 0L, 0));
        when(catalogo.listar(any(), anyInt(), anyInt(), any(), any()))
                .thenReturn(new com.cernecommerce.core.domain.model.estoque.CatalogoPagina(
                        new PageResult<>(List.of(), 0, 20, 0L, 0), false));
    }

    @Test
    void semParametroNovo_continuaNaListaDeSempre() throws Exception {
        mockMvc.perform(get("/estoque/products").param("category", "Essências").param("sort", "NAME"))
                .andExpect(status().isOk());

        verify(estoqueUseCase).listProducts(anyInt(), anyInt(), any(), eq(ProductSortField.NAME), any());
        verifyNoInteractions(catalogo);
    }

    @Test
    void comJanela_vaiParaAConsultaNova_eDevolveOsCamposCalculados() throws Exception {
        Product produto = Product.of(7L, "ESS-01", "Essência Uva", "Essências", true, List.of());
        CatalogoMetricas m = new CatalogoMetricas(7L, new BigDecimal("12"), new BigDecimal("6"),
                new BigDecimal("2"), new BigDecimal("180.00"), Instant.parse("2026-12-07T21:00:00Z"),
                new BigDecimal("60.0"), new BigDecimal("15.00"), new BigDecimal("180.00"),
                Instant.parse("2026-01-10T12:00:00Z"), Instant.parse("2026-12-01T12:00:00Z"), false);
        when(catalogo.listar(any(), anyInt(), anyInt(), any(), any()))
                .thenReturn(new com.cernecommerce.core.domain.model.estoque.CatalogoPagina(
                        new PageResult<>(List.of(new CatalogoItem(produto, m)), 0, 25, 1L, 1), false));

        mockMvc.perform(get("/estoque/products")
                        .param("size", "25")
                        .param("vendasDe", "2026-11-09")
                        .param("vendasAte", "2026-12-08")
                        .param("sort", "VENDIDOS_PERIODO")
                        .param("direction", "DESC")
                        .param("category", "Essências,Carvão")
                        .param("situacao", "ATIVO,sem_estoque")
                        .param("semVendaDias", "60")
                        .param("atributo", "Sabor:Uva")
                        .param("depositoId", "LOJA")
                        .param("warehouseCode", "OUTRO"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].sku").value("ESS-01"))
                .andExpect(jsonPath("$.content[0].estoqueAtual").value(12))
                .andExpect(jsonPath("$.content[0].vendidosPeriodo").value(6))
                .andExpect(jsonPath("$.content[0].coberturaDias").value(60.0))
                .andExpect(jsonPath("$.content[0].testProduct").value(false))
                .andExpect(jsonPath("$.totalElements").value(1));

        ArgumentCaptor<CatalogoConsulta> c = ArgumentCaptor.forClass(CatalogoConsulta.class);
        verify(catalogo).listar(c.capture(), eq(0), eq(25), eq(ProductSortField.VENDIDOS_PERIODO),
                eq(SortDirection.DESC));
        verify(estoqueUseCase, never()).listProducts(anyInt(), anyInt(), any(), any(), any());
        CatalogoConsulta q = c.getValue();
        assertThat(q.vendasDe()).isEqualTo(LocalDate.of(2026, 11, 9));
        assertThat(q.vendasAte()).isEqualTo(LocalDate.of(2026, 12, 8));
        assertThat(q.categorias()).containsExactly("essências", "carvão");
        assertThat(q.situacao()).containsExactlyInAnyOrder(CatalogoConsulta.Situacao.ATIVO,
                CatalogoConsulta.Situacao.SEM_ESTOQUE);
        assertThat(q.semVendaDias()).isEqualTo(60);
        assertThat(q.atributo()).isEqualTo(new CatalogoConsulta.Atributo("Sabor", "Uva"));
        assertThat(q.warehouseCode()).isEqualTo("LOJA");
    }

    @Test
    void ordenacaoNova_sozinha_jaVaiParaAConsultaNova() throws Exception {
        mockMvc.perform(get("/estoque/products").param("sort", "PRECO_CUSTO")).andExpect(status().isOk());

        verify(catalogo).listar(any(), eq(0), eq(20), eq(ProductSortField.PRECO_CUSTO), eq(SortDirection.ASC));
    }

    @Test
    void filtroInvalido_400ComONomeDoParametro() throws Exception {
        String[][] casos = {
                {"situacao", "FOO"},
                {"vendasDe", "2026-13-01"},
                {"atributo", "Sabor"},
                {"semVendaDias", "abc"},
                {"precoMin", "dez"},
                {"semFoto", "talvez"},
                {"emAlta", "true"},
                {"fornecedorId", "-1"},
        };
        for (String[] caso : casos) {
            mockMvc.perform(get("/estoque/products").param(caso[0], caso[1]))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.errorCode").value("INVALID_FILTER"))
                    .andExpect(jsonPath("$.message").value(containsString("'" + caso[0] + "'")));
        }
    }

    @Test
    void faixaInvertida_eJanelaPelaMetade_sao400() throws Exception {
        mockMvc.perform(get("/estoque/products").param("precoMin", "10").param("precoMax", "5"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("'precoMax'")));
        mockMvc.perform(get("/estoque/products").param("vendasDe", "2026-11-09"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("'vendasAte'")));
    }

    // Busca de produtos (PROMPT_BACKEND_BUSCA_PRODUTOS, fatia A).

    @Test
    void busca_sozinha_vaiParaOMotorDoCatalogo() throws Exception {
        mockMvc.perform(get("/estoque/products").param("search", "Melancia Tangiers")).andExpect(status().isOk());

        ArgumentCaptor<CatalogoConsulta> c = ArgumentCaptor.forClass(CatalogoConsulta.class);
        verify(catalogo).listar(c.capture(), eq(0), eq(20), eq(ProductSortField.ID), eq(SortDirection.ASC));
        verify(estoqueUseCase, never()).listProducts(anyInt(), anyInt(), any(), any(), any());
        assertThat(c.getValue().base().search()).isEqualTo("melancia tangiers");
        assertThat(c.getValue().incluirInativos()).isFalse();
    }

    @Test
    void busca_incluirInativos_chegaNaConsulta_eValorInvalidoE400() throws Exception {
        mockMvc.perform(get("/estoque/products").param("search", "kiwi").param("incluirInativos", "true"))
                .andExpect(status().isOk());

        ArgumentCaptor<CatalogoConsulta> c = ArgumentCaptor.forClass(CatalogoConsulta.class);
        verify(catalogo).listar(c.capture(), anyInt(), anyInt(), any(), any());
        assertThat(c.getValue().incluirInativos()).isTrue();

        mockMvc.perform(get("/estoque/products").param("incluirInativos", "talvez"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_FILTER"))
                .andExpect(jsonPath("$.message").value(containsString("'incluirInativos'")));
    }

    @Test
    void busca_acimaDe100Caracteres_e400InvalidFilter() throws Exception {
        mockMvc.perform(get("/estoque/products").param("search", "a".repeat(100))).andExpect(status().isOk());
        mockMvc.perform(get("/estoque/products").param("search", "a".repeat(101)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_FILTER"))
                .andExpect(jsonPath("$.message").value(containsString("'search'")));
    }

    // Busca de produtos, fatia B.

    @Test
    void busca_envelopeComAproximada_eItemComBusca() throws Exception {
        Product produto = Product.of(7L, "LUKY", "Luky Essência", "Essências", true, List.of());
        com.cernecommerce.core.domain.model.estoque.busca.BuscaDoItem busca =
                new com.cernecommerce.core.domain.model.estoque.busca.BuscaDoItem(2,
                        new com.cernecommerce.core.domain.model.estoque.busca.BuscaDoItem.VariacaoCasada(
                                "LUKY-LAR", "Laranja · 50 g", new BigDecimal("9")),
                        List.of("laranja"));
        CatalogoMetricas m = new CatalogoMetricas(7L, BigDecimal.ONE, null, null, null, null, null, null,
                BigDecimal.ZERO, null, null, false, busca);
        when(catalogo.listar(any(), anyInt(), anyInt(), any(), any()))
                .thenReturn(new com.cernecommerce.core.domain.model.estoque.CatalogoPagina(
                        new PageResult<>(List.of(new CatalogoItem(produto, m)), 0, 20, 1L, 1), true));

        mockMvc.perform(get("/estoque/products").param("search", "laranja").param("sort", "RELEVANCIA"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aproximada").value(true))
                .andExpect(jsonPath("$.sinonimosAplicados").isEmpty())
                .andExpect(jsonPath("$.totalElements").value(1))
                .andExpect(jsonPath("$.content[0].busca.nota").value(2))
                .andExpect(jsonPath("$.content[0].busca.variacaoCasada.sku").value("LUKY-LAR"))
                .andExpect(jsonPath("$.content[0].busca.variacaoCasada.estoque").value(9))
                .andExpect(jsonPath("$.content[0].busca.termosCasados[0]").value("laranja"));

        verify(catalogo).listar(any(), eq(0), eq(20), eq(ProductSortField.RELEVANCIA), eq(SortDirection.ASC));
    }

    @Test
    void busca_semSearch_envelopeComAproximadaFalse_eSemBusca() throws Exception {
        mockMvc.perform(get("/estoque/products").param("category", "Essências"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.aproximada").value(false))
                .andExpect(jsonPath("$.sinonimosAplicados").isEmpty());
    }

    @Test
    void busca_parametroAproximada_padraoLigado_falseDesliga_invalidoE400() throws Exception {
        mockMvc.perform(get("/estoque/products").param("search", "gorrila")).andExpect(status().isOk());
        mockMvc.perform(get("/estoque/products").param("search", "gorrila").param("aproximada", "false"))
                .andExpect(status().isOk());

        ArgumentCaptor<CatalogoConsulta> c = ArgumentCaptor.forClass(CatalogoConsulta.class);
        verify(catalogo, org.mockito.Mockito.times(2)).listar(c.capture(), anyInt(), anyInt(), any(), any());
        assertThat(c.getAllValues()).extracting(CatalogoConsulta::aproximada).containsExactly(true, false);

        mockMvc.perform(get("/estoque/products").param("search", "gorrila").param("aproximada", "talvez"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errorCode").value("INVALID_FILTER"))
                .andExpect(jsonPath("$.message").value(containsString("'aproximada'")));
    }
}
