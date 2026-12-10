package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.event.AuditEvent;
import com.cernecommerce.core.domain.exception.estoque.CountItemNotInScopeException;
import com.cernecommerce.core.domain.exception.estoque.EmptyCountScopeException;
import com.cernecommerce.core.domain.exception.estoque.StockCountCancelForbiddenException;
import com.cernecommerce.core.domain.exception.estoque.StockCountNotOpenException;
import com.cernecommerce.core.domain.exception.estoque.StockCountScopeOverlapException;
import com.cernecommerce.core.domain.exception.estoque.CountItemAlreadyApprovedException;
import com.cernecommerce.core.domain.exception.estoque.InvalidCountDecisionException;
import com.cernecommerce.core.domain.model.estoque.MovementType;
import com.cernecommerce.core.domain.model.estoque.SkuPackaging;
import com.cernecommerce.core.domain.model.estoque.StockBalance;
import com.cernecommerce.core.domain.model.estoque.StockMovementOrigin;
import com.cernecommerce.core.domain.model.estoque.StockMovementOriginContext;
import com.cernecommerce.core.domain.model.estoque.StockMovementOriginType;
import com.cernecommerce.core.domain.model.estoque.StockCount;
import com.cernecommerce.core.domain.model.estoque.StockCountStatus;
import com.cernecommerce.core.domain.model.estoque.Warehouse;
import com.cernecommerce.core.domain.model.estoque.WarehouseType;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBox;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBoxStatus;
import com.cernecommerce.core.domain.model.estoque.contagem.CigarroDoItem;
import com.cernecommerce.core.domain.model.estoque.contagem.ContagemCega;
import com.cernecommerce.core.domain.model.estoque.contagem.DecisaoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.DecisaoDoItem;
import com.cernecommerce.core.domain.model.estoque.contagem.EsperadoNoMomento;
import com.cernecommerce.core.domain.model.estoque.contagem.FlagRevisao;
import com.cernecommerce.core.domain.model.estoque.contagem.MotivoDiferenca;
import com.cernecommerce.core.domain.model.estoque.contagem.NivelCigarro;
import com.cernecommerce.core.domain.model.estoque.contagem.EscopoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.ItemContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.ResultadoContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.TipoItemContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.ValoresContados;
import com.cernecommerce.core.domain.model.estoque.teste.EstoqueConfig;
import com.cernecommerce.core.ports.in.ContagemCegaUseCase;
import com.cernecommerce.core.ports.in.ContagemCegaUseCase.PedidoDecisao;
import com.cernecommerce.core.ports.in.EstoqueUseCase;
import com.cernecommerce.core.ports.out.estoque.ContagemCegaRepository;
import com.cernecommerce.core.ports.out.estoque.ContagemCegaRepository.LinhaFoto;
import com.cernecommerce.core.ports.out.estoque.ContagemCegaRepository.SkuContavel;
import com.cernecommerce.core.ports.out.estoque.EstoqueConfigRepository;
import com.cernecommerce.core.ports.out.estoque.SkuPackagingRepository;
import com.cernecommerce.core.ports.out.estoque.StockBalanceRepository;
import com.cernecommerce.core.ports.out.estoque.StockBoxRepository;
import com.cernecommerce.core.ports.out.estoque.StockCountRepository;
import com.cernecommerce.core.ports.out.estoque.WarehouseRepository;
import com.cernecommerce.core.ports.out.event.AuditEventPublisherPort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ContagemCegaServiceTest {

    private static final Instant AGORA = Instant.parse("2026-12-09T15:00:00Z");
    private static final Warehouse LOJA = new Warehouse(1L, "LOJA", "Loja", WarehouseType.LOJA_FISICA, true);

    private ContagemCegaRepository repo;
    private StockCountRepository counts;
    private WarehouseRepository warehouses;
    private StockBalanceRepository balances;
    private StockBoxRepository boxes;
    private EstoqueConfigRepository config;
    private AuditEventPublisherPort audit;
    private EstoqueUseCase estoque;
    private SkuPackagingRepository packaging;
    private ContagemCegaService service;

    @BeforeEach
    void setUp() {
        repo = mock(ContagemCegaRepository.class);
        counts = mock(StockCountRepository.class);
        warehouses = mock(WarehouseRepository.class);
        balances = mock(StockBalanceRepository.class);
        boxes = mock(StockBoxRepository.class);
        config = mock(EstoqueConfigRepository.class);
        audit = mock(AuditEventPublisherPort.class);
        estoque = mock(EstoqueUseCase.class);
        packaging = mock(SkuPackagingRepository.class);
        service = new ContagemCegaService(repo, counts, warehouses, balances, boxes, config, audit,
                Clock.fixed(AGORA, ZoneOffset.UTC), estoque, packaging);
        when(warehouses.findByCode("LOJA")).thenReturn(Optional.of(LOJA));
        when(warehouses.findById(1L)).thenReturn(Optional.of(LOJA));
        when(config.get()).thenReturn(EstoqueConfig.PADRAO);
    }

    private static SkuContavel sku(String s, boolean caixas, Long cat) {
        return new SkuContavel(s, caixas, cat, null, "k|" + s, new BigDecimal("10"), new BigDecimal("2"),
                new BigDecimal("5"));
    }

    private static ContagemCega cega(StockCountStatus status, boolean split) {
        return new ContagemCega(7L, 12, 1L, status, true, "ana", AGORA, AGORA, EscopoContagem.TUDO, split,
                List.of(), null, null);
    }

    @Test
    void iniciar_criaCabecalhoFotoEItens_naMesmaChamada() {
        when(repo.contaveis(1L, EscopoContagem.TUDO)).thenReturn(List.of(sku("A", false, 1L), sku("B", true, 2L)));
        when(repo.sobreposicao(eq(1L), anyCollection())).thenReturn(Optional.empty());
        when(counts.save(any(StockCount.class))).thenAnswer(inv -> {
            StockCount c = inv.getArgument(0);
            return StockCount.of(7L, c.warehouseId(), c.status(), c.username(), c.createdAt(), null, List.of());
        });
        StockBox caixa = StockBox.fechada("B", 1L, 6, null, null, AGORA).withId(1L).withCode("CX-0001");
        when(boxes.findActiveBySkus(anyCollection(), eq(1L))).thenReturn(List.of(caixa));
        when(repo.buscar(7L)).thenReturn(Optional.of(cega(StockCountStatus.ABERTA, false)));

        ContagemCega c = service.iniciar("LOJA", EscopoContagem.TUDO, false, "ana");

        assertThat(c.id()).isEqualTo(7L);
        verify(repo).marcarCega(7L, EscopoContagem.TUDO, false, AGORA);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<LinhaFoto>> foto = ArgumentCaptor.forClass(List.class);
        verify(repo).gravarFoto(eq(7L), foto.capture());
        assertThat(foto.getValue()).hasSize(2);
        LinhaFoto b = foto.getValue().stream().filter(l -> l.sku().equals("B")).findFirst().orElseThrow();
        assertThat(b.closedBoxes()).isEqualTo(1);
        assertThat(b.closedUnits()).isEqualTo(6);
        assertThat(b.looseUnits()).isEqualByComparingTo("4");
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ItemContagem>> itens = ArgumentCaptor.forClass(List.class);
        verify(repo).criarItens(eq(7L), itens.capture());
        assertThat(itens.getValue()).extracting(ItemContagem::kind)
                .containsExactlyInAnyOrder(TipoItemContagem.UNIDADES, TipoItemContagem.CAIXAS);
        ArgumentCaptor<AuditEvent> ev = ArgumentCaptor.forClass(AuditEvent.class);
        verify(audit).publish(ev.capture());
        assertThat(ev.getValue().type()).isEqualTo(AuditEvent.EventType.STOCK_COUNT_OPENED);
    }

    @Test
    void iniciar_soUltimaDiferenca_filtra() {
        EscopoContagem escopo = new EscopoContagem(List.of(), List.of(), true);
        when(repo.contaveis(1L, escopo)).thenReturn(List.of(sku("A", false, 1L), sku("B", false, 1L)));
        when(repo.comDiferencaNaUltima(1L)).thenReturn(Set.of());
        assertThatThrownBy(() -> service.iniciar("LOJA", escopo, false, "ana"))
                .isInstanceOf(EmptyCountScopeException.class);
        verify(counts, never()).save(any());
    }

    @Test
    void iniciar_sobreposto_409() {
        when(repo.contaveis(1L, EscopoContagem.TUDO)).thenReturn(List.of(sku("A", false, 1L)));
        when(repo.sobreposicao(eq(1L), anyCollection()))
                .thenReturn(Optional.of(new ContagemCegaRepository.Sobreposicao(5L, 3)));
        assertThatThrownBy(() -> service.iniciar("LOJA", EscopoContagem.TUDO, false, "ana"))
                .isInstanceOf(StockCountScopeOverlapException.class)
                .satisfies(ex -> assertThat(((StockCountScopeOverlapException) ex).getDisplayNumber()).isEqualTo(3));
    }

    @Test
    void contar_comparaComOSaldoDeAgora_eAudita() {
        when(repo.buscar(7L)).thenReturn(Optional.of(cega(StockCountStatus.ABERTA, false)));
        when(repo.item(7L, "A")).thenReturn(Optional.of(ItemContagem.pendente("A", TipoItemContagem.UNIDADES, 1L,
                "k")));
        when(balances.findBySkuAndWarehouseId("A", 1L)).thenReturn(Optional.of(saldo("A", "8")));

        ResultadoContagem r = service.contar(7L, "A", ValoresContados.unidades(new BigDecimal("10")), "ana");

        assertThat(r).isEqualTo(ResultadoContagem.RECOUNT_REQUESTED);
        ArgumentCaptor<ItemContagem> salvo = ArgumentCaptor.forClass(ItemContagem.class);
        verify(repo).salvarItem(eq(7L), salvo.capture());
        assertThat(salvo.getValue().expectedAtCount()).isEqualByComparingTo("8");
        assertThat(salvo.getValue().firstAttempt()).isEqualByComparingTo("10");
        ArgumentCaptor<AuditEvent> ev = ArgumentCaptor.forClass(AuditEvent.class);
        verify(audit).publish(ev.capture());
        assertThat(ev.getValue().type()).isEqualTo(AuditEvent.EventType.STOCK_COUNT_ITEM_COUNTED);
        assertThat(ev.getValue().details()).containsEntry("recountRequested", true);
    }

    @Test
    void contar_caixas_usaAsFechadasDeAgora() {
        when(repo.buscar(7L)).thenReturn(Optional.of(cega(StockCountStatus.ABERTA, false)));
        when(repo.item(7L, "B")).thenReturn(Optional.of(ItemContagem.pendente("B", TipoItemContagem.CAIXAS, 1L,
                "k")));
        when(balances.findBySkuAndWarehouseId("B", 1L)).thenReturn(Optional.of(saldo("B", "31")));
        StockBox antiga = StockBox.fechada("B", 1L, 12, null, null, AGORA.minusSeconds(100)).withId(1L);
        StockBox nova = StockBox.fechada("B", 1L, 8, null, null, AGORA).withId(2L);
        when(boxes.find("B", 1L, Set.of(StockBoxStatus.FECHADA))).thenReturn(List.of(nova, antiga));

        ResultadoContagem r = service.contar(7L, "B", ValoresContados.caixas(2, new BigDecimal("11"), List.of()),
                "ana");

        assertThat(r).isEqualTo(ResultadoContagem.ACCEPTED);
    }

    @Test
    void contar_foraDoEscopo_404_eFechada_409() {
        when(repo.buscar(7L)).thenReturn(Optional.of(cega(StockCountStatus.ABERTA, false)));
        when(repo.item(7L, "X")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.contar(7L, "X", ValoresContados.unidades(BigDecimal.ONE), "ana"))
                .isInstanceOf(CountItemNotInScopeException.class);

        when(repo.buscar(8L)).thenReturn(Optional.of(new ContagemCega(8L, 13, 1L, StockCountStatus.EM_REVISAO, true,
                "ana", AGORA, AGORA, EscopoContagem.TUDO, false, List.of(), null, AGORA)));
        assertThatThrownBy(() -> service.contar(8L, "A", ValoresContados.unidades(BigDecimal.ONE), "ana"))
                .isInstanceOf(StockCountNotOpenException.class);
    }

    @Test
    void proximo_eItem_semEsperado_comPosicao() {
        when(repo.buscar(7L)).thenReturn(Optional.of(cega(StockCountStatus.ABERTA, false)));
        ItemContagem a = ItemContagem.pendente("A", TipoItemContagem.UNIDADES, 1L, "1")
                .registrar(ValoresContados.unidades(BigDecimal.ONE),
                        com.cernecommerce.core.domain.model.estoque.contagem.EsperadoNoMomento.unidades(
                                BigDecimal.ONE), true, "ana", AGORA).item();
        ItemContagem b = ItemContagem.pendente("B", TipoItemContagem.UNIDADES, 1L, "2");
        when(repo.itens(7L)).thenReturn(List.of(b, a));
        when(repo.produtos(anyCollection())).thenReturn(Map.of("B", new ContagemCegaRepository.ProdutoDoItem("B",
                "Seda", "Menta", "Marca", "Cat", "789", null)));

        Optional<ContagemCegaUseCase.ItemCego> prox = service.proximo(7L, null, "ana");

        assertThat(prox).hasValueSatisfying(i -> {
            assertThat(i.sku()).isEqualTo("B");
            assertThat(i.position()).isEqualTo(2);
            assertThat(i.total()).isEqualTo(2);
            assertThat(i.productName()).isEqualTo("Seda");
            assertThat(i.counted()).isNull();
        });
    }

    @Test
    void enviar_resumeEAudita() {
        when(repo.buscar(7L)).thenReturn(Optional.of(cega(StockCountStatus.ABERTA, false)));
        ItemContagem contado = ItemContagem.pendente("A", TipoItemContagem.UNIDADES, 1L, "1")
                .registrar(ValoresContados.naoEncontrado(),
                        com.cernecommerce.core.domain.model.estoque.contagem.EsperadoNoMomento.unidades(
                                BigDecimal.ZERO), true, "ana", AGORA).item();
        when(repo.itens(7L)).thenReturn(List.of(contado, ItemContagem.pendente("B", TipoItemContagem.UNIDADES, 1L,
                "2").pular(), ItemContagem.pendente("C", TipoItemContagem.UNIDADES, 1L, "3")));

        ContagemCegaUseCase.ResumoEnvio r = service.enviar(7L, "ana");

        assertThat(r).isEqualTo(new ContagemCegaUseCase.ResumoEnvio(1, 2, 1));
        ArgumentCaptor<ContagemCega> salvo = ArgumentCaptor.forClass(ContagemCega.class);
        verify(repo).salvar(salvo.capture(), eq(AGORA));
        assertThat(salvo.getValue().status()).isEqualTo(StockCountStatus.EM_REVISAO);
        verify(audit, atLeastOnce()).publish(any());
    }

    @Test
    void cancelar_deOutraPessoaSemSerGerente_403() {
        when(repo.buscar(7L)).thenReturn(Optional.of(cega(StockCountStatus.ABERTA, false)));
        assertThatThrownBy(() -> service.cancelar(7L, "joao", false))
                .isInstanceOf(StockCountCancelForbiddenException.class);
        assertThat(service.cancelar(7L, "joao", true).status()).isEqualTo(StockCountStatus.CANCELADA);
    }

    @Test
    void progresso_porCategoria() {
        when(repo.buscar(7L)).thenReturn(Optional.of(cega(StockCountStatus.ABERTA, false)));
        ItemContagem contado = ItemContagem.pendente("A", TipoItemContagem.UNIDADES, 1L, "1")
                .registrar(ValoresContados.unidades(BigDecimal.ONE),
                        com.cernecommerce.core.domain.model.estoque.contagem.EsperadoNoMomento.unidades(
                                BigDecimal.ONE), true, "ana", AGORA).item();
        when(repo.itens(7L)).thenReturn(List.of(contado, ItemContagem.pendente("B", TipoItemContagem.UNIDADES, 1L,
                "2"), ItemContagem.pendente("C", TipoItemContagem.UNIDADES, null, "3")));
        when(repo.nomesDasCategorias(anyCollection())).thenReturn(Map.of(1L, "Sedas"));

        ContagemCegaUseCase.Progresso p = service.progresso(7L);

        assertThat(p.total()).isEqualTo(3);
        assertThat(p.counted()).isEqualTo(1);
        assertThat(p.byCategory()).contains(new ContagemCegaUseCase.PorCategoria(1L, "Sedas", 2, 1));
        assertThat(p.byCategory()).anySatisfy(c -> assertThat(c.categoryId()).isNull());
    }

    private static StockBalance saldo(String sku, String q) {
        return new StockBalance(1L, sku, 1L, new BigDecimal(q), BigDecimal.ZERO, null, 0L);
    }

    // ── Fatia C: cigarro por modelo ───────────────────────────────────────────────────────────

    private static CigarroDoItem niveisCigarro() {
        return CigarroDoItem.niveis(Map.of(NivelCigarro.CARTEIRA, "CART", NivelCigarro.MACO, "MACO",
                NivelCigarro.UNIDADE, "UN"), Map.of(NivelCigarro.CARTEIRA, 200, NivelCigarro.MACO, 20,
                NivelCigarro.UNIDADE, 1));
    }

    @Test
    void iniciar_cigarro_umItemPorModelo_comOsNiveisEFatores() {
        when(repo.contaveis(1L, EscopoContagem.TUDO)).thenReturn(List.of(sku("A", false, 1L), sku("CART", false, 9L),
                sku("MACO", false, 9L), sku("UN", false, 9L)));
        when(packaging.findAll()).thenReturn(List.of(new SkuPackaging("MACO", "CART", 10),
                new SkuPackaging("UN", "MACO", 20)));
        when(repo.sobreposicao(eq(1L), anyCollection())).thenReturn(Optional.empty());
        when(counts.save(any(StockCount.class))).thenAnswer(inv -> {
            StockCount c = inv.getArgument(0);
            return StockCount.of(7L, c.warehouseId(), c.status(), c.username(), c.createdAt(), null, List.of());
        });
        when(repo.buscar(7L)).thenReturn(Optional.of(cega(StockCountStatus.ABERTA, false)));

        service.iniciar("LOJA", EscopoContagem.TUDO, false, "ana");

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<ItemContagem>> itens = ArgumentCaptor.forClass(List.class);
        verify(repo).criarItens(eq(7L), itens.capture());
        assertThat(itens.getValue()).extracting(ItemContagem::sku).containsExactly("A", "UN");
        ItemContagem cigarro = itens.getValue().get(1);
        assertThat(cigarro.kind()).isEqualTo(TipoItemContagem.CIGARRO);
        assertThat(cigarro.cigarro().skus()).containsEntry(NivelCigarro.CARTEIRA, "CART")
                .containsEntry(NivelCigarro.MACO, "MACO");
        assertThat(cigarro.cigarro().fatores()).containsEntry(NivelCigarro.CARTEIRA, 200)
                .containsEntry(NivelCigarro.MACO, 20).containsEntry(NivelCigarro.UNIDADE, 1);
        // A foto continua com uma linha por SKU de nível (a sobreposição olha a foto).
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<LinhaFoto>> foto = ArgumentCaptor.forClass(List.class);
        verify(repo).gravarFoto(eq(7L), foto.capture());
        assertThat(foto.getValue()).hasSize(4);
    }

    @Test
    void contar_cigarro_esperadoDeCadaNivelPeloSaldoDeAgora() {
        when(repo.buscar(7L)).thenReturn(Optional.of(cega(StockCountStatus.ABERTA, false)));
        when(repo.item(7L, "UN")).thenReturn(Optional.of(ItemContagem.pendenteCigarro("UN", niveisCigarro(), 9L,
                "k")));
        when(balances.findBySkuAndWarehouseId("CART", 1L)).thenReturn(Optional.of(saldo("CART", "1")));
        when(balances.findBySkuAndWarehouseId("MACO", 1L)).thenReturn(Optional.of(saldo("MACO", "3")));
        when(balances.findBySkuAndWarehouseId("UN", 1L)).thenReturn(Optional.of(saldo("UN", "4")));

        ResultadoContagem r = service.contar(7L, "UN",
                ValoresContados.cigarro(Map.of("CARTEIRA", 1, "MACO", 3, "UNIDADE", 4)), "ana");

        assertThat(r).isEqualTo(ResultadoContagem.ACCEPTED);
        ArgumentCaptor<ItemContagem> salvo = ArgumentCaptor.forClass(ItemContagem.class);
        verify(repo).salvarItem(eq(7L), salvo.capture());
        assertThat(salvo.getValue().expectedAtCount()).isEqualByComparingTo("264");
        assertThat(salvo.getValue().cigarro().esperado().get(NivelCigarro.MACO)).isEqualByComparingTo("3");
    }

    // ── Fatia C: revisão e aprovação ──────────────────────────────────────────────────────────

    private static ContagemCega emRevisao() {
        return new ContagemCega(7L, 12, 1L, StockCountStatus.EM_REVISAO, true, "ana", AGORA.minusSeconds(3600),
                AGORA.minusSeconds(3600), EscopoContagem.TUDO, false, List.of(), null, AGORA.minusSeconds(60));
    }

    private static ItemContagem unidadesContado(String sku, String contado, String esperado) {
        return ItemContagem.pendente(sku, TipoItemContagem.UNIDADES, 1L, "k")
                .registrar(ValoresContados.unidades(new BigDecimal(contado)),
                        EsperadoNoMomento.unidades(new BigDecimal(esperado)), false, "ana",
                        AGORA.minusSeconds(600)).item();
    }

    private static PedidoDecisao aprovar(String sku, MotivoDiferenca motivo) {
        return new PedidoDecisao(sku, DecisaoContagem.APROVADO, motivo, null, null, null);
    }

    private List<ContagemCega> cabecalhosSalvos() {
        ArgumentCaptor<ContagemCega> c = ArgumentCaptor.forClass(ContagemCega.class);
        verify(repo, atLeastOnce()).salvar(c.capture(), any());
        return c.getAllValues();
    }

    @Test
    void aprovar_unidades_lancaSaidaDoDelta_comOrigemDaContagem() {
        when(repo.buscar(7L)).thenReturn(Optional.of(emRevisao()));
        when(repo.itens(7L)).thenReturn(List.of(unidadesContado("A", "7", "10")));
        when(balances.findBySkuAndWarehouseId("A", 1L)).thenReturn(Optional.of(saldo("A", "9")));
        List<StockMovementOrigin> origens = new ArrayList<>();
        when(estoque.adjustStock(eq("A"), eq("LOJA"), eq(MovementType.SAIDA), any(), any(), eq("gerente")))
                .thenAnswer(inv -> {
                    origens.add(StockMovementOriginContext.current());
                    return saldo("A", "6");
                });

        service.aprovar(7L, List.of(aprovar("A", MotivoDiferenca.SUMICO)), false, "gerente");

        verify(repo).travar(7L);
        ArgumentCaptor<BigDecimal> q = ArgumentCaptor.forClass(BigDecimal.class);
        ArgumentCaptor<String> motivo = ArgumentCaptor.forClass(String.class);
        verify(estoque).adjustStock(eq("A"), eq("LOJA"), eq(MovementType.SAIDA), q.capture(), motivo.capture(),
                eq("gerente"));
        assertThat(q.getValue()).isEqualByComparingTo("3");
        assertThat(motivo.getValue()).isEqualTo("Contagem #12 · SUMICO");
        assertThat(origens).containsExactly(new StockMovementOrigin(StockMovementOriginType.STOCK_COUNT, 7L));
        verify(repo).gravarDiferenca(eq(7L), eq("A"), any(), eq(new BigDecimal("-3")));
        ArgumentCaptor<ItemContagem> salvo = ArgumentCaptor.forClass(ItemContagem.class);
        verify(repo).salvarItem(eq(7L), salvo.capture());
        assertThat(salvo.getValue().decisao().decision()).isEqualTo(DecisaoContagem.APROVADO);
        verify(repo, never()).salvar(any(), any());
    }

    @Test
    void aprovar_saidaNuncaPassaDoSaldoDeAgora_eSobraViraEntrada() {
        when(repo.buscar(7L)).thenReturn(Optional.of(emRevisao()));
        when(repo.itens(7L)).thenReturn(List.of(unidadesContado("A", "0", "10"), unidadesContado("B", "5", "2")));
        when(balances.findBySkuAndWarehouseId("A", 1L)).thenReturn(Optional.of(saldo("A", "4")));

        service.aprovar(7L, List.of(aprovar("A", MotivoDiferenca.QUEBRA), aprovar("B", MotivoDiferenca.ERRO_ENTRADA)),
                false, "gerente");

        verify(estoque).adjustStock("A", "LOJA", MovementType.SAIDA, new BigDecimal("4"), "Contagem #12 · QUEBRA",
                "gerente");
        verify(estoque).adjustStock("B", "LOJA", MovementType.ENTRADA, new BigDecimal("3"),
                "Contagem #12 · ERRO_ENTRADA", "gerente");
    }

    @Test
    void aprovar_caixaFechadaFaltando_marcaAMaisRecentePerdida_antesDaSaida() {
        // QA 4: fechadas 12 (antiga) e 8 (recente), 8 soltas; contou 1 fechada e 8 soltas.
        ItemContagem item = ItemContagem.pendente("B", TipoItemContagem.CAIXAS, 1L, "k")
                .registrar(ValoresContados.caixas(1, new BigDecimal("8"), List.of()),
                        EsperadoNoMomento.comCaixas(new BigDecimal("28"), List.of(12, 8)), false, "ana", AGORA)
                .item();
        when(repo.buscar(7L)).thenReturn(Optional.of(emRevisao()));
        when(repo.itens(7L)).thenReturn(List.of(item));
        StockBox antiga = StockBox.fechada("B", 1L, 12, null, null, AGORA.minusSeconds(100)).withId(1L)
                .withCode("CX-0001");
        StockBox recente = StockBox.fechada("B", 1L, 8, null, null, AGORA.minusSeconds(50)).withId(2L)
                .withCode("CX-0002");
        when(boxes.find("B", 1L, Set.of(StockBoxStatus.FECHADA))).thenReturn(List.of(antiga, recente));
        when(boxes.save(any(StockBox.class))).thenAnswer(inv -> inv.getArgument(0));
        when(balances.findBySkuAndWarehouseId("B", 1L)).thenReturn(Optional.of(saldo("B", "28")));

        service.aprovar(7L, List.of(aprovar("B", MotivoDiferenca.SUMICO)), false, "gerente");

        var ordem = org.mockito.Mockito.inOrder(boxes, estoque);
        ArgumentCaptor<StockBox> perdida = ArgumentCaptor.forClass(StockBox.class);
        ordem.verify(boxes).save(perdida.capture());
        ordem.verify(estoque).adjustStock("B", "LOJA", MovementType.SAIDA, new BigDecimal("8"),
                "Contagem #12 · SUMICO", "gerente");
        assertThat(perdida.getValue().code()).isEqualTo("CX-0002");
        assertThat(perdida.getValue().status()).isEqualTo(StockBoxStatus.PERDIDA);
        assertThat(perdida.getValue().lostCountId()).isEqualTo(7L);
        ArgumentCaptor<AuditEvent> ev = ArgumentCaptor.forClass(AuditEvent.class);
        verify(audit, atLeastOnce()).publish(ev.capture());
        assertThat(ev.getAllValues()).extracting(AuditEvent::type)
                .contains(AuditEvent.EventType.STOCK_BOX_LOST, AuditEvent.EventType.STOCK_COUNT_ITEM_DECIDED);
    }

    @Test
    void aprovar_caixasAMais_entradaEDepoisCaixasNovasDaContagem() {
        ItemContagem item = ItemContagem.pendente("B", TipoItemContagem.CAIXAS, 1L, "k")
                .registrar(ValoresContados.caixas(2, new BigDecimal("3"), List.of()),
                        EsperadoNoMomento.comCaixas(new BigDecimal("3"), List.of()), false, "ana", AGORA).item();
        when(repo.buscar(7L)).thenReturn(Optional.of(emRevisao()));
        when(repo.itens(7L)).thenReturn(List.of(item));
        when(boxes.save(any(StockBox.class))).thenAnswer(inv -> inv.getArgument(0));

        service.aprovar(7L, List.of(new PedidoDecisao("B", DecisaoContagem.APROVADO, MotivoDiferenca.ERRO_ENTRADA,
                null, null, 12)), false, "gerente");

        var ordem = org.mockito.Mockito.inOrder(estoque, boxes);
        ordem.verify(estoque).adjustStock("B", "LOJA", MovementType.ENTRADA, new BigDecimal("24"),
                "Contagem #12 · ERRO_ENTRADA", "gerente");
        ArgumentCaptor<StockBox> novas = ArgumentCaptor.forClass(StockBox.class);
        ordem.verify(boxes, org.mockito.Mockito.times(2)).save(novas.capture());
        assertThat(novas.getAllValues()).allSatisfy(b -> {
            assertThat(b.initialUnits()).isEqualTo(12);
            assertThat(b.stockCountId()).isEqualTo(7L);
            assertThat(b.status()).isEqualTo(StockBoxStatus.FECHADA);
        });
    }

    @Test
    void aprovar_cigarro_umMovimentoPorNivel() {
        ItemContagem item = ItemContagem.pendenteCigarro("UN", niveisCigarro(), 9L, "k")
                .registrar(ValoresContados.cigarro(Map.of("CARTEIRA", 0, "MACO", 5, "UNIDADE", 4)),
                        EsperadoNoMomento.cigarro(niveisCigarro(), Map.of(NivelCigarro.CARTEIRA, BigDecimal.ONE,
                                NivelCigarro.MACO, new BigDecimal("3"), NivelCigarro.UNIDADE, new BigDecimal("4"))),
                        false, "ana", AGORA).item();
        when(repo.buscar(7L)).thenReturn(Optional.of(emRevisao()));
        when(repo.itens(7L)).thenReturn(List.of(item));
        when(balances.findBySkuAndWarehouseId("CART", 1L)).thenReturn(Optional.of(saldo("CART", "1")));

        service.aprovar(7L, List.of(aprovar("UN", MotivoDiferenca.SUMICO)), false, "gerente");

        verify(estoque).adjustStock("CART", "LOJA", MovementType.SAIDA, BigDecimal.ONE, "Contagem #12 · SUMICO",
                "gerente");
        verify(estoque).adjustStock("MACO", "LOJA", MovementType.ENTRADA, new BigDecimal("2"),
                "Contagem #12 · SUMICO", "gerente");
        verify(estoque, never()).adjustStock(eq("UN"), any(), any(), any(), any(), any());
    }

    @Test
    void aprovar_validacoes() {
        ItemContagem aprovado = unidadesContado("A", "7", "10")
                .decidir(DecisaoDoItem.pedida(DecisaoContagem.APROVADO, MotivoDiferenca.SUMICO, null, null, "g",
                        AGORA));
        when(repo.buscar(7L)).thenReturn(Optional.of(emRevisao()));
        when(repo.itens(7L)).thenReturn(List.of(aprovado, unidadesContado("B", "1", "2"),
                ItemContagem.pendente("C", TipoItemContagem.UNIDADES, 1L, "k")));

        assertThatThrownBy(() -> service.aprovar(7L, List.of(aprovar("B", null)), false, "g"))
                .isInstanceOf(InvalidCountDecisionException.class);
        assertThatThrownBy(() -> service.aprovar(7L, List.of(aprovar("C", MotivoDiferenca.SUMICO)), false, "g"))
                .isInstanceOf(InvalidCountDecisionException.class);
        assertThatThrownBy(() -> service.aprovar(7L, List.of(new PedidoDecisao("A", DecisaoContagem.IGNORADO, null,
                null, null, null)), false, "g")).isInstanceOf(CountItemAlreadyApprovedException.class);
        assertThatThrownBy(() -> service.aprovar(7L, List.of(aprovar("Z", MotivoDiferenca.SUMICO)), false, "g"))
                .isInstanceOf(CountItemNotInScopeException.class);
        verify(estoque, never()).adjustStock(any(), any(), any(), any(), any(), any());

        when(repo.buscar(8L)).thenReturn(Optional.of(cega(StockCountStatus.ABERTA, false)));
        assertThatThrownBy(() -> service.aprovar(8L, List.of(), true, "g"))
                .isInstanceOf(StockCountNotOpenException.class);
    }

    @Test
    void aprovar_recontagem_devolveAFila_eReabreAContagem() {
        when(repo.buscar(7L)).thenReturn(Optional.of(emRevisao()));
        when(repo.itens(7L)).thenReturn(List.of(unidadesContado("A", "7", "10")));

        service.aprovar(7L, List.of(new PedidoDecisao("A", DecisaoContagem.RECONTAGEM, null, null, "joao", null)),
                false, "gerente");

        ArgumentCaptor<ItemContagem> salvo = ArgumentCaptor.forClass(ItemContagem.class);
        verify(repo).salvarItem(eq(7L), salvo.capture());
        assertThat(salvo.getValue().aguardandoRecontagem()).isTrue();
        assertThat(salvo.getValue().assignedTo()).isEqualTo("joao");
        assertThat(cabecalhosSalvos()).extracting(ContagemCega::status).containsExactly(StockCountStatus.ABERTA);
        verify(estoque, never()).adjustStock(any(), any(), any(), any(), any(), any());
    }

    @Test
    void finish_semDiferencaAprova_comDiferencaSemDecisaoIgnora_eFicaParcial() {
        when(repo.buscar(7L)).thenReturn(Optional.of(emRevisao()));
        when(repo.itens(7L)).thenReturn(List.of(unidadesContado("A", "10", "10"), unidadesContado("B", "1", "2"),
                ItemContagem.pendente("C", TipoItemContagem.UNIDADES, 1L, "k")));

        service.aprovar(7L, List.of(), true, "gerente");

        ArgumentCaptor<ItemContagem> salvos = ArgumentCaptor.forClass(ItemContagem.class);
        verify(repo, org.mockito.Mockito.times(2)).salvarItem(eq(7L), salvos.capture());
        assertThat(salvos.getAllValues()).extracting(i -> i.sku() + ":" + i.decisao().decision())
                .containsExactlyInAnyOrder("A:APROVADO", "B:IGNORADO");
        ContagemCega fim = cabecalhosSalvos().get(0);
        assertThat(fim.status()).isEqualTo(StockCountStatus.PARCIAL);
        assertThat(fim.approvedBy()).isEqualTo("gerente");
        verify(estoque, never()).adjustStock(any(), any(), any(), any(), any(), any());
    }

    @Test
    void finish_tudoAprovado_ficaAprovada() {
        ItemContagem a = unidadesContado("A", "7", "10").decidir(DecisaoDoItem.pedida(DecisaoContagem.APROVADO,
                MotivoDiferenca.SUMICO, null, null, "g", AGORA));
        when(repo.buscar(7L)).thenReturn(Optional.of(emRevisao()));
        when(repo.itens(7L)).thenReturn(List.of(a, unidadesContado("B", "2", "2")));

        service.aprovar(7L, List.of(), true, "gerente");

        assertThat(cabecalhosSalvos()).extracting(ContagemCega::status).containsExactly(StockCountStatus.APROVADA);
    }

    @Test
    void contar_ultimoItemDaRecontagem_voltaParaRevisao() {
        ContagemCega reaberta = emRevisao().reabrirParaRecontagem();
        ItemContagem pedido = unidadesContado("A", "7", "10").pedirRecontagem(DecisaoDoItem.pedida(
                DecisaoContagem.RECONTAGEM, null, null, null, "g", AGORA));
        when(repo.buscar(7L)).thenReturn(Optional.of(reaberta));
        when(repo.item(7L, "A")).thenReturn(Optional.of(pedido));
        when(repo.itens(7L)).thenReturn(List.of(unidadesContado("A", "8", "8")));
        when(balances.findBySkuAndWarehouseId("A", 1L)).thenReturn(Optional.of(saldo("A", "8")));

        service.contar(7L, "A", ValoresContados.unidades(new BigDecimal("8")), "ana");

        assertThat(cabecalhosSalvos()).extracting(ContagemCega::status).containsExactly(StockCountStatus.EM_REVISAO);
    }

    @Test
    void revisao_diferencaEmReais_vendasDuranteEFlags() {
        Instant foto = AGORA.minusSeconds(3600);
        when(repo.buscar(7L)).thenReturn(Optional.of(emRevisao()));
        ItemContagem a = unidadesContado("A", "7", "10");
        when(repo.itens(7L)).thenReturn(List.of(a, ItemContagem.pendente("C", TipoItemContagem.UNIDADES, 1L, "k")
                .pular()));
        when(repo.foto(7L)).thenReturn(Map.of(
                "A", new ContagemCegaRepository.PrecoDaFoto(new BigDecimal("12"), new BigDecimal("2.50"),
                        new BigDecimal("6")),
                "C", new ContagemCegaRepository.PrecoDaFoto(new BigDecimal("4"), null, null)));
        when(repo.vendasDesde(eq(1L), anyCollection(), eq(foto))).thenReturn(List.of(
                new ContagemCegaRepository.SaidaDeVenda("A", foto.plusSeconds(10), new BigDecimal("2")),
                // Depois da contagem do item: não entra.
                new ContagemCegaRepository.SaidaDeVenda("A", AGORA, new BigDecimal("5"))));

        ContagemCegaUseCase.Revisao r = service.revisao(7L);

        assertThat(r.totals().items()).isEqualTo(2);
        assertThat(r.totals().withDiff()).isEqualTo(1);
        assertThat(r.totals().diffCost()).isEqualByComparingTo("-7.50");
        assertThat(r.totals().diffSale()).isEqualByComparingTo("-18.00");
        ContagemCegaUseCase.ItemRevisao ia = r.items().get(0);
        assertThat(ia.expected().total()).isEqualByComparingTo("10");
        assertThat(ia.counted().total()).isEqualByComparingTo("7");
        assertThat(ia.salesDuring()).isEqualByComparingTo("2");
        ContagemCegaUseCase.ItemRevisao ic = r.items().get(1);
        assertThat(ic.counted()).isNull();
        assertThat(ic.expected().total()).isEqualByComparingTo("4");
        assertThat(ic.skipped()).isTrue();
        assertThat(ic.flags()).doesNotContain(FlagRevisao.SOBRA);
    }

    // ── Fatia D: dashboard e última por categoria ─────────────────────────────────────────────

    @Test
    void aguardandoAprovacao_trazOsTotais_semBuscarVendasNemProdutos() {
        when(repo.emRevisao()).thenReturn(List.of(emRevisao()));
        when(repo.itens(7L)).thenReturn(List.of(unidadesContado("A", "7", "10"), unidadesContado("B", "5", "5")));
        when(repo.foto(7L)).thenReturn(Map.of("A", new ContagemCegaRepository.PrecoDaFoto(BigDecimal.TEN,
                new BigDecimal("2.50"), new BigDecimal("6"))));

        List<ContagemCegaUseCase.AguardandoAprovacao> r = service.aguardandoAprovacao();

        assertThat(r).hasSize(1);
        assertThat(r.get(0).displayNumber()).isEqualTo(12);
        assertThat(r.get(0).totals().withDiff()).isEqualTo(1);
        assertThat(r.get(0).totals().diffCost()).isEqualByComparingTo("-7.50");
        verify(repo, never()).vendasDesde(any(), any(), any());
        verify(repo, never()).produtos(any());
    }

    @Test
    void ultimaPorCategoria_nuncaContadaPrimeiro_eDiasNoFusoDaLoja() {
        when(repo.categoriasContaveis()).thenReturn(List.of(
                new ContagemCegaRepository.CategoriaContavel(1L, "Sedas"),
                new ContagemCegaRepository.CategoriaContavel(2L, "Piteiras"),
                new ContagemCegaRepository.CategoriaContavel(null, null)));
        // 02:00Z do dia 9 ainda é dia 8 na loja.
        Instant ontem = Instant.parse("2026-12-09T02:00:00Z");
        when(repo.ultimaPorCategoria(1L)).thenReturn(List.of(
                new ContagemCegaRepository.UltimaDaCategoria(1L, ontem),
                new ContagemCegaRepository.UltimaDaCategoria(null, AGORA)));

        List<ContagemCegaUseCase.UltimaContagem> r = service.ultimaPorCategoria("LOJA");

        assertThat(r).extracting(ContagemCegaUseCase.UltimaContagem::name)
                .containsExactly("Piteiras", "Sedas", "Sem categoria");
        assertThat(r).extracting(ContagemCegaUseCase.UltimaContagem::days).containsExactly(null, 1L, 0L);
    }
}
