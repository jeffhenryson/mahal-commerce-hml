package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.estoque.WarehouseNotFoundException;
import com.cernecommerce.core.domain.model.estoque.Warehouse;
import com.cernecommerce.core.domain.model.estoque.WarehouseType;
import com.cernecommerce.core.domain.model.estoque.contagem.CigarroDoItem;
import com.cernecommerce.core.domain.model.estoque.contagem.DecisaoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.DecisaoDoItem;
import com.cernecommerce.core.domain.model.estoque.contagem.EsperadoNoMomento;
import com.cernecommerce.core.domain.model.estoque.contagem.ItemContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.MotivoDiferenca;
import com.cernecommerce.core.domain.model.estoque.contagem.NivelCigarro;
import com.cernecommerce.core.domain.model.estoque.contagem.Perdas;
import com.cernecommerce.core.domain.model.estoque.contagem.TipoItemContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.ValoresContados;
import com.cernecommerce.core.ports.out.estoque.ContagemCegaRepository;
import com.cernecommerce.core.ports.out.estoque.ContagemCegaRepository.ProdutoDoItem;
import com.cernecommerce.core.ports.out.estoque.PerdasRepository;
import com.cernecommerce.core.ports.out.estoque.PerdasRepository.ContagemDoSku;
import com.cernecommerce.core.ports.out.estoque.PerdasRepository.ItemAprovado;
import com.cernecommerce.core.ports.out.estoque.PerdasRepository.PrecoNaContagem;
import com.cernecommerce.core.ports.out.estoque.WarehouseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PerdasServiceTest {

    private static final Instant T = Instant.parse("2026-12-09T15:00:00Z");

    private PerdasRepository repo;
    private ContagemCegaRepository contagens;
    private WarehouseRepository warehouses;
    private PerdasService service;

    @BeforeEach
    void setUp() {
        repo = mock(PerdasRepository.class);
        contagens = mock(ContagemCegaRepository.class);
        warehouses = mock(WarehouseRepository.class);
        service = new PerdasService(repo, contagens, warehouses);
        when(contagens.nomesDasCategorias(anyCollection())).thenReturn(Map.of(1L, "Sedas"));
    }

    private static ItemContagem aprovado(ItemContagem contado) {
        return contado.decidir(DecisaoDoItem.pedida(DecisaoContagem.APROVADO, MotivoDiferenca.SUMICO, null, null,
                "gerente", T.plusSeconds(60)));
    }

    private static ItemContagem unidades(String sku, String contado, String esperado) {
        return aprovado(ItemContagem.pendente(sku, TipoItemContagem.UNIDADES, 1L, "k")
                .registrar(ValoresContados.unidades(new BigDecimal(contado)),
                        EsperadoNoMomento.unidades(new BigDecimal(esperado)), false, "ana", T).item());
    }

    private void itens(ItemContagem... itens) {
        when(repo.aprovadosComFalta(any(), any(), any())).thenReturn(
                java.util.Arrays.stream(itens).map(i -> new ItemAprovado(7L, 1L, i)).toList());
    }

    @Test
    void falta_valeCustoEPrecoDaFoto_comNomeDaVariacao() {
        itens(unidades("A", "7", "10"));
        when(repo.precos(anyCollection())).thenReturn(List.of(
                new PrecoNaContagem(7L, "A", new BigDecimal("2.50"), new BigDecimal("6"))));
        when(contagens.produtos(anyCollection())).thenReturn(Map.of("A",
                new ProdutoDoItem("A", "Seda", "Menta", null, "Sedas", null, null)));

        Perdas p = service.perdas(null, T, null);

        assertThat(p.totalCost()).isEqualByComparingTo("7.50");
        assertThat(p.totalSale()).isEqualByComparingTo("18");
        assertThat(p.productsWithoutCost()).isZero();
        assertThat(p.topProducts()).singleElement().satisfies(i -> {
            assertThat(i.productName()).isEqualTo("Seda · Menta");
            assertThat(i.units()).isEqualByComparingTo("3");
        });
        assertThat(p.byCategory().getFirst().name()).isEqualTo("Sedas");
        // Primeira contagem: nem procura sessão de caixa.
        verify(repo, never()).sessoes(any(), any());
    }

    @Test
    void sobra_naoEPerda() {
        itens(unidades("A", "12", "10"));
        assertThat(service.perdas(null, null, null).topProducts()).isEmpty();
    }

    @Test
    void semCustoNaFoto_perdaZerada_eProdutoContadoComoSemCusto() {
        itens(unidades("A", "7", "10"), unidades("B", "9", "10"));
        when(repo.precos(anyCollection())).thenReturn(List.of(
                new PrecoNaContagem(7L, "A", null, new BigDecimal("6")),
                new PrecoNaContagem(7L, "B", new BigDecimal("4"), new BigDecimal("6"))));

        Perdas p = service.perdas(null, null, null);

        assertThat(p.totalCost()).isEqualByComparingTo("4");
        assertThat(p.productsWithoutCost()).isEqualTo(1);
    }

    /** Falta 1 maço e sobram 10 unidades soltas. */
    private static ItemContagem cigarroComMacoFaltando() {
        CigarroDoItem niveis = CigarroDoItem.niveis(Map.of(NivelCigarro.MACO, "M", NivelCigarro.UNIDADE, "U"),
                Map.of(NivelCigarro.MACO, 20, NivelCigarro.UNIDADE, 1));
        return aprovado(ItemContagem.pendenteCigarro("U", niveis, 1L, "k").registrar(
                ValoresContados.cigarro(Map.of("MACO", 2, "UNIDADE", 15)),
                EsperadoNoMomento.cigarro(niveis, Map.of(NivelCigarro.MACO, new BigDecimal("3"),
                        NivelCigarro.UNIDADE, new BigDecimal("5"))), false, "ana", T).item());
    }

    @Test
    void cigarro_soONivelEmFaltaContaComoSemCusto() {
        itens(cigarroComMacoFaltando());
        when(repo.precos(anyCollection())).thenReturn(List.of(
                new PrecoNaContagem(7L, "M", null, null),
                new PrecoNaContagem(7L, "U", new BigDecimal("0.50"), null)));
        assertThat(service.perdas(null, null, null).productsWithoutCost()).isEqualTo(1);

        when(repo.precos(anyCollection())).thenReturn(List.of(
                new PrecoNaContagem(7L, "M", new BigDecimal("8"), null),
                new PrecoNaContagem(7L, "U", null, null)));
        assertThat(service.perdas(null, null, null).productsWithoutCost()).isZero();
    }

    @Test
    void cigarro_somaNivelANivel() {
        itens(cigarroComMacoFaltando());
        when(repo.precos(anyCollection())).thenReturn(List.of(
                new PrecoNaContagem(7L, "M", new BigDecimal("8"), new BigDecimal("12")),
                new PrecoNaContagem(7L, "U", new BigDecimal("0.50"), new BigDecimal("2"))));

        Perdas p = service.perdas(null, null, null);

        // Custo: −8 do maço + 5 das unidades = −3. Venda: −12 + 20 = +8, que não é perda.
        assertThat(p.totalCost()).isEqualByComparingTo("3");
        assertThat(p.totalSale()).isEqualByComparingTo("0");
        assertThat(p.topProducts().getFirst().units()).isEqualByComparingTo("10");
    }

    @Test
    void intervalo_comecaNaContagemAnteriorDoMesmoDeposito() {
        Instant anterior = T.minusSeconds(86_400);
        itens(unidades("A", "9", "10"));
        when(repo.precos(anyCollection())).thenReturn(List.of(
                new PrecoNaContagem(7L, "A", BigDecimal.TEN, BigDecimal.TEN)));
        when(repo.contagensDe(anyCollection())).thenReturn(List.of(
                new ContagemDoSku(3L, 1L, "A", anterior.minusSeconds(86_400)),
                new ContagemDoSku(5L, 1L, "A", anterior),
                new ContagemDoSku(6L, 2L, "A", T.minusSeconds(60)),
                new ContagemDoSku(7L, 1L, "A", T),
                new ContagemDoSku(8L, 1L, "A", T.plusSeconds(60))));
        when(repo.sessoes(anterior, T)).thenReturn(List.of(
                new Perdas.Sessao(1L, "caixa1", T.minusSeconds(7200), T.minusSeconds(3600))));

        Perdas p = service.perdas(null, null, null);

        verify(repo).sessoes(anterior, T);
        assertThat(p.byOperator()).singleElement().satisfies(o -> {
            assertThat(o.username()).isEqualTo("caixa1");
            assertThat(o.cost()).isEqualByComparingTo("10");
        });
    }

    @Test
    void deposito_filtra_eInexistenteE404() {
        when(warehouses.findByCode("LOJA")).thenReturn(Optional.of(
                new Warehouse(1L, "LOJA", "Loja", WarehouseType.LOJA_FISICA, true)));
        when(warehouses.findByCode("X")).thenReturn(Optional.empty());

        service.perdas(null, T, "LOJA");

        verify(repo).aprovadosComFalta(null, T, 1L);
        verify(repo).caixasPerdidas(null, T, 1L);
        assertThatThrownBy(() -> service.perdas(null, null, "X")).isInstanceOf(WarehouseNotFoundException.class);
    }
}
