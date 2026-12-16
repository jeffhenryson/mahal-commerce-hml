package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.SortDirection;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta;
import com.cernecommerce.core.domain.model.estoque.CatalogoMetricas;
import com.cernecommerce.core.domain.model.estoque.CatalogoPagina;
import com.cernecommerce.core.domain.model.estoque.Product;
import com.cernecommerce.core.domain.model.estoque.ProductFilter;
import com.cernecommerce.core.domain.model.estoque.ProductSortField;
import com.cernecommerce.core.ports.out.SystemConfigPort;
import com.cernecommerce.core.ports.out.compras.SupplierRepository;
import com.cernecommerce.core.ports.out.estoque.CatalogoListaQuery;
import com.cernecommerce.core.ports.out.estoque.ProductRepository;
import com.cernecommerce.core.ports.out.estoque.WarehouseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** O fallback aproximado da busca de produtos (PROMPT_BACKEND_BUSCA_PRODUTOS §3.2, passo 4) no serviço. */
class CatalogoListaServiceBuscaTest {

    private CatalogoListaQuery query;
    private CatalogoListaService service;

    @BeforeEach
    void setup() {
        query = mock(CatalogoListaQuery.class);
        ProductRepository products = mock(ProductRepository.class);
        when(products.findAllByIdsOrdered(anyList()))
                .thenReturn(List.of(Product.of(7L, "PIT-01", "Piteira Murano", "Piteiras", true, List.of())));
        service = new CatalogoListaService(query, products, mock(WarehouseRepository.class),
                mock(SupplierRepository.class), mock(SystemConfigPort.class), null,
                Clock.fixed(Instant.parse("2026-12-14T15:00:00Z"), ZoneOffset.UTC));
    }

    private static PageResult<CatalogoMetricas> vazia() {
        return new PageResult<>(List.of(), 0, 20, 0L, 0);
    }

    private static PageResult<CatalogoMetricas> umProduto() {
        return new PageResult<>(List.of(new CatalogoMetricas(7L, null, null, null, null, null, null, null, null,
                null, null, false)), 0, 20, 1L, 1);
    }

    private static CatalogoConsulta consulta(String termo, boolean aproximada) {
        return new CatalogoConsulta(new ProductFilter(termo, null, null, null), null, null, null, null, null, false,
                false, false, false, false, false, false, false, false, false, false, null, false, false, false,
                false, null, null, null, null, null, null, null, null, null, null, null, null, null, null, null,
                false, aproximada);
    }

    private CatalogoPagina listar(CatalogoConsulta c) {
        return service.listar(c, 0, 20, ProductSortField.RELEVANCIA, SortDirection.ASC);
    }

    @Test
    void semResultadoExato_repeteAproximada_eMarcaAPagina() {
        when(query.listar(argThat(p -> p != null && !p.aproximada()))).thenReturn(vazia());
        when(query.listar(argThat(p -> p != null && p.aproximada()))).thenReturn(umProduto());

        CatalogoPagina r = listar(consulta("piteira gorrila", true));

        assertThat(r.aproximada()).isTrue();
        assertThat(r.pagina().content()).hasSize(1);
        ArgumentCaptor<CatalogoListaQuery.Pedido> pedidos = ArgumentCaptor.forClass(CatalogoListaQuery.Pedido.class);
        verify(query, times(2)).listar(pedidos.capture());
        assertThat(pedidos.getAllValues()).extracting(CatalogoListaQuery.Pedido::aproximada).containsExactly(false,
                true);
    }

    @Test
    void comResultadoExato_naoRepete() {
        when(query.listar(any())).thenReturn(umProduto());

        CatalogoPagina r = listar(consulta("piteira", true));

        assertThat(r.aproximada()).isFalse();
        verify(query, times(1)).listar(any());
    }

    @Test
    void aproximadaDesligada_ouSoPalavraCurta_ouSemBusca_naoRepete() {
        when(query.listar(any())).thenReturn(vazia());

        assertThat(listar(consulta("piteira gorrila", false)).aproximada()).isFalse();
        assertThat(listar(consulta("uva 50g", true)).aproximada()).isFalse();
        assertThat(listar(consulta(null, true)).aproximada()).isFalse();
        verify(query, times(3)).listar(any());
    }

    @Test
    void aproximadaTambemVazia_paginaNaoVemMarcada() {
        when(query.listar(any())).thenReturn(vazia());

        CatalogoPagina r = listar(consulta("piteira gorrila", true));

        assertThat(r.aproximada()).isFalse();
        assertThat(r.pagina().content()).isEmpty();
        verify(query, times(2)).listar(any());
    }

    // Fatia D: sinônimos.

    @Test
    void sinonimos_vaoNoPedido_eVoltamComoAplicados() {
        com.cernecommerce.core.ports.out.estoque.SinonimoBuscaRepository sinonimos =
                mock(com.cernecommerce.core.ports.out.estoque.SinonimoBuscaRepository.class);
        when(sinonimos.expansoes(any())).thenReturn(java.util.Map.of("narga", List.of("narguile")));
        ProductRepository products = mock(ProductRepository.class);
        when(products.findAllByIdsOrdered(anyList()))
                .thenReturn(List.of(Product.of(7L, "NARG-01", "Narguilé Aladin", "Narguilés", true, List.of())));
        CatalogoListaService comSinonimos = new CatalogoListaService(query, products,
                mock(WarehouseRepository.class), mock(SupplierRepository.class), mock(SystemConfigPort.class), null,
                Clock.fixed(Instant.parse("2026-12-14T15:00:00Z"), ZoneOffset.UTC), sinonimos);
        when(query.listar(any())).thenReturn(umProduto());

        CatalogoPagina r = comSinonimos.listar(consulta("Nargas", true), 0, 20, ProductSortField.RELEVANCIA,
                SortDirection.ASC);

        // "nargas" pergunta pela palavra e pela raiz; o sinônimo é da raiz.
        verify(sinonimos).expansoes(List.of("nargas", "narga"));
        ArgumentCaptor<CatalogoListaQuery.Pedido> pedido = ArgumentCaptor.forClass(CatalogoListaQuery.Pedido.class);
        verify(query).listar(pedido.capture());
        assertThat(pedido.getValue().sinonimos().alternativas("nargas")).contains("narguile");
        assertThat(r.sinonimosAplicados()).singleElement().satisfies(a -> {
            assertThat(a.termo()).isEqualTo("narga");
            assertThat(a.expandiuPara()).containsExactly("narguile");
        });
    }

    @Test
    void semSinonimoOuSemBusca_naoAplicaNada() {
        com.cernecommerce.core.ports.out.estoque.SinonimoBuscaRepository sinonimos =
                mock(com.cernecommerce.core.ports.out.estoque.SinonimoBuscaRepository.class);
        when(sinonimos.expansoes(any())).thenReturn(java.util.Map.of());
        CatalogoListaService comSinonimos = new CatalogoListaService(query, mock(ProductRepository.class),
                mock(WarehouseRepository.class), mock(SupplierRepository.class), mock(SystemConfigPort.class), null,
                Clock.fixed(Instant.parse("2026-12-14T15:00:00Z"), ZoneOffset.UTC), sinonimos);
        when(query.listar(any())).thenReturn(vazia());

        assertThat(comSinonimos.listar(consulta("uva", false), 0, 20, ProductSortField.RELEVANCIA,
                SortDirection.ASC).sinonimosAplicados()).isEmpty();
        assertThat(comSinonimos.listar(consulta(null, false), 0, 20, ProductSortField.RELEVANCIA,
                SortDirection.ASC).sinonimosAplicados()).isEmpty();
        verify(sinonimos, times(1)).expansoes(any());
    }
}
