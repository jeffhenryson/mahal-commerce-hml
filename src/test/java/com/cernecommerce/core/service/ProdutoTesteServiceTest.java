package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.event.AuditEvent;
import com.cernecommerce.core.domain.exception.estoque.InvalidProdutoTesteException;
import com.cernecommerce.core.domain.exception.estoque.ProdutoTesteJaDecididoException;
import com.cernecommerce.core.domain.exception.estoque.ProdutoTesteNotFoundException;
import com.cernecommerce.core.domain.model.estoque.Warehouse;
import com.cernecommerce.core.domain.model.estoque.WarehouseType;
import com.cernecommerce.core.domain.model.estoque.teste.AcaoReprovado;
import com.cernecommerce.core.domain.model.estoque.teste.EstoqueConfig;
import com.cernecommerce.core.domain.model.estoque.teste.MovimentoTeste;
import com.cernecommerce.core.domain.model.estoque.teste.ProdutoTeste;
import com.cernecommerce.core.domain.model.estoque.teste.TesteStatus;
import com.cernecommerce.core.domain.model.estoque.teste.TesteVeredito;
import com.cernecommerce.core.domain.model.estoque.teste.TesteVisoes;
import com.cernecommerce.core.domain.model.notification.NotificationType;
import com.cernecommerce.core.ports.in.EstoqueUseCase;
import com.cernecommerce.core.ports.in.NotificationUseCase;
import com.cernecommerce.core.ports.out.SystemConfigPort;
import com.cernecommerce.core.ports.out.estoque.EstoqueConfigRepository;
import com.cernecommerce.core.ports.out.estoque.ProductRepository;
import com.cernecommerce.core.ports.out.estoque.ProdutoTesteDadosQuery;
import com.cernecommerce.core.ports.out.estoque.ProdutoTesteDadosQuery.ProdutoInfo;
import com.cernecommerce.core.ports.out.estoque.ProdutoTesteRepository;
import com.cernecommerce.core.ports.out.event.AuditEventPublisherPort;
import com.cernecommerce.core.ports.out.user.UserRepository;
import com.cernecommerce.infra.transaction.TransactionAfterCommitExecutor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ProdutoTesteServiceTest {

    private static final ZoneId SP = ZoneId.of("America/Sao_Paulo");
    private static final Instant INICIO = LocalDateTime.of(2026, 11, 26, 14, 0).atZone(SP).toInstant();
    private static final Instant AGORA = LocalDateTime.of(2026, 12, 8, 14, 0).atZone(SP).toInstant();
    private static final String SKU = "ESS-MENTA";
    private static final ProdutoInfo PRODUTO = new ProdutoInfo(7L, SKU, "Essência Menta", "Zomo", "Essências",
            "/img/menta.webp", new BigDecimal("4.00"), true, true, INICIO, List.of());

    private final ProdutoTesteRepository repository = mock(ProdutoTesteRepository.class);
    private final EstoqueConfigRepository configRepository = mock(EstoqueConfigRepository.class);
    private final ProdutoTesteDadosQuery dados = mock(ProdutoTesteDadosQuery.class);
    private final ProductRepository productRepository = mock(ProductRepository.class);
    private final EstoqueUseCase estoque = mock(EstoqueUseCase.class);
    private final NotificationUseCase notifications = mock(NotificationUseCase.class);
    private final UserRepository users = mock(UserRepository.class);
    private final AuditEventPublisherPort audit = mock(AuditEventPublisherPort.class);
    private final SystemConfigPort systemConfig = mock(SystemConfigPort.class);
    private final List<ProdutoTeste> salvos = new ArrayList<>();

    private ProdutoTesteService service;

    @BeforeEach
    void setUp() {
        service = new ProdutoTesteService(repository, configRepository, dados, productRepository, () -> estoque,
                notifications, users, audit, new TransactionAfterCommitExecutor(), systemConfig,
                Clock.fixed(AGORA, ZoneOffset.UTC));
        when(configRepository.get()).thenReturn(EstoqueConfig.PADRAO);
        when(dados.produto(SKU)).thenReturn(Optional.of(PRODUTO));
        when(dados.produtos(any())).thenReturn(Map.of(7L, PRODUTO));
        when(systemConfig.getDecimal(anyString(), any())).thenReturn(new BigDecimal("20"));
        when(users.findUsernamesByPermission("ESTOQUE_PRODUCT_MANAGE")).thenReturn(Set.of("dono"));
        when(estoque.getDefaultWarehouse()).thenReturn(Warehouse.of(1L, "LOJA", "Loja", WarehouseType.LOJA_FISICA,
                true));
        when(repository.save(any())).thenAnswer(inv -> {
            ProdutoTeste t = inv.getArgument(0);
            salvos.add(t);
            return t;
        });
    }

    private static Instant dia(int mes, int dia) {
        return LocalDateTime.of(2026, mes, dia, 14, 0).atZone(SP).toInstant();
    }

    private static ProdutoTeste aberto() {
        ProdutoTeste t = ProdutoTeste.abrir(7L, SKU, INICIO, 30, SP, INICIO);
        return new ProdutoTeste(11L, t.productId(), t.sku(), t.inicioEm(), t.prazoDias(), t.estendidoDias(),
                t.fimPrevistoEm(), null, null, null, TesteStatus.EM_TESTE, null, null, null, null, null, null, null,
                false, INICIO);
    }

    /** O caso do prompt: 10 un. em 26/11 e 6 vendidas até 04/12. */
    private void casoDoPrompt(String saldo) {
        when(dados.movimentos(eq(PRODUTO), any())).thenReturn(List.of(
                MovimentoTeste.lote(SKU, dia(11, 26), BigDecimal.TEN, new BigDecimal("4.00")),
                MovimentoTeste.venda(SKU, dia(11, 28), BigDecimal.ONE, "ORDER:1", BigDecimal.TEN, 1L, BigDecimal.TEN),
                MovimentoTeste.venda(SKU, dia(12, 1), new BigDecimal("3"), "ORDER:2", BigDecimal.TEN, 2L,
                        BigDecimal.TEN),
                MovimentoTeste.venda(SKU, dia(12, 4), new BigDecimal("2"), "ORDER:3", BigDecimal.TEN, 3L,
                        BigDecimal.TEN)));
        when(dados.saldo(PRODUTO)).thenReturn(Map.of(SKU, new BigDecimal(saldo)));
    }

    @Test
    void marcar_abreOTesteNaPrimeiraEntrada() {
        when(productRepository.findTestProduct(SKU)).thenReturn(Optional.of(false));
        when(repository.findAbertoByProductId(7L)).thenReturn(Optional.empty());
        when(repository.findHistorico(7L)).thenReturn(List.of());
        when(dados.primeiraEntrada(PRODUTO, null)).thenReturn(Optional.of(dia(11, 26)));

        boolean anterior = service.marcar(SKU, true, "dono");

        assertThat(anterior).isFalse();
        verify(productRepository).updateTestProduct(SKU, true);
        assertThat(salvos).singleElement().satisfies(t -> {
            assertThat(t.inicioEm()).isEqualTo(dia(11, 26));
            assertThat(t.prazoDias()).isEqualTo(30);
            assertThat(t.status()).isEqualTo(TesteStatus.EM_TESTE);
        });
    }

    @Test
    void desmarcarSemDecisao_descartaOTesteAberto() {
        when(productRepository.findTestProduct(SKU)).thenReturn(Optional.of(true));
        when(repository.findAbertoByProductId(7L)).thenReturn(Optional.of(aberto()));

        service.marcar(SKU, false, "dono");

        verify(productRepository).updateTestProduct(SKU, false);
        verify(repository).delete(11L);
    }

    @Test
    void doProduto_casoDoPrompt_sugereAprovar_eTrazSugestoes() {
        casoDoPrompt("4");
        when(repository.findAbertoByProductId(7L)).thenReturn(Optional.of(aberto()));
        when(repository.findAbertos()).thenReturn(List.of(aberto()));
        when(repository.findHistorico(7L)).thenReturn(List.of());

        TesteVisoes.DoProduto r = service.doProduto(SKU);

        assertThat(r.atual()).isNotNull();
        assertThat(r.atual().resumo().vereditoSugerido()).isEqualTo(TesteVeredito.APROVADO);
        assertThat(r.atual().resumo().diaAtual()).isEqualTo(13);
        assertThat(r.atual().resumo().metricas().tempoMedioDias()).isEqualByComparingTo("5.5");
        assertThat(r.atual().resumo().estoqueAtual()).isEqualByComparingTo("4");
        // 6 vendidos em 12 dias = 3,5/semana: mínimo 7, recompra 3,5 × 4 − 4 = 10, liquidação 4 / 0,8 = 5.
        assertThat(r.atual().sugestoes().estoqueMinimo()).isEqualByComparingTo("7");
        assertThat(r.atual().sugestoes().recompraQtd()).isEqualByComparingTo("10");
        assertThat(r.atual().sugestoes().precoLiquidacao()).isEqualByComparingTo("5.00");
        assertThat(salvos).as("em andamento e sem vencer: nada muda").isEmpty();
    }

    @Test
    void produtoNuncaTestado_atualNulo_historicoVazio() {
        when(repository.findAbertoByProductId(7L)).thenReturn(Optional.empty());
        when(repository.findHistorico(7L)).thenReturn(List.of());

        TesteVisoes.DoProduto r = service.doProduto(SKU);

        assertThat(r.atual()).isNull();
        assertThat(r.historico()).isEmpty();
    }

    @Test
    void aprovar_desmarca_gravaMinimo_eRecompraNaLista() {
        casoDoPrompt("4");
        when(repository.findAbertoByProductId(7L)).thenReturn(Optional.of(aberto()), Optional.empty());
        when(repository.findHistorico(7L)).thenReturn(List.of());

        service.decidir(SKU, new TesteVisoes.Decisao(TesteVeredito.APROVADO, "vendeu bem", new BigDecimal("7"),
                new BigDecimal("10"), null, null), "dono");

        verify(productRepository).updateTestProduct(SKU, false);
        verify(estoque).setReorderPoint(SKU, "LOJA", new BigDecimal("7"));
        verify(estoque).upsertReplenishmentItem(SKU, "LOJA", new BigDecimal("10"), "Recompra após teste", "dono");
        assertThat(salvos).singleElement().satisfies(t -> {
            assertThat(t.status()).isEqualTo(TesteStatus.ENCERRADO);
            assertThat(t.veredito()).isEqualTo(TesteVeredito.APROVADO);
            assertThat(t.vereditoSugerido()).isEqualTo(TesteVeredito.APROVADO);
            assertThat(t.decididoPor()).isEqualTo("dono");
            assertThat(t.observacao()).isEqualTo("vendeu bem");
            assertThat(t.metricasSnapshot().percentVendido()).isEqualByComparingTo("60");
        });
        ArgumentCaptor<AuditEvent> evento = ArgumentCaptor.forClass(AuditEvent.class);
        verify(audit).publish(evento.capture());
        assertThat(evento.getValue().type()).isEqualTo(AuditEvent.EventType.PRODUTO_TESTE_DECIDIDO);
    }

    @Test
    void aprovarSemEstoqueMinimo_400() {
        casoDoPrompt("4");
        when(repository.findAbertoByProductId(7L)).thenReturn(Optional.of(aberto()));

        assertThatThrownBy(() -> service.decidir(SKU, new TesteVisoes.Decisao(TesteVeredito.APROVADO, null, null,
                null, null, null), "dono"))
                .isInstanceOf(InvalidProdutoTesteException.class).hasMessageContaining("estoqueMinimo");
        verify(productRepository, never()).updateTestProduct(anyString(), eq(false));
    }

    @Test
    void observarSoAceita15ou30() {
        casoDoPrompt("4");
        when(repository.findAbertoByProductId(7L)).thenReturn(Optional.of(aberto()));

        assertThatThrownBy(() -> service.decidir(SKU, new TesteVisoes.Decisao(TesteVeredito.OBSERVAR, null, null,
                null, 20, null), "dono"))
                .isInstanceOf(InvalidProdutoTesteException.class).hasMessageContaining("estenderDias");
    }

    @Test
    void decidirSemTesteAberto_404_eJaDecidido_409() {
        when(repository.findAbertoByProductId(7L)).thenReturn(Optional.empty());
        when(repository.findHistorico(7L)).thenReturn(List.of());
        TesteVisoes.Decisao decisao = new TesteVisoes.Decisao(TesteVeredito.REPROVADO, null, null, null, null,
                AcaoReprovado.MANTER);

        assertThatThrownBy(() -> service.decidir(SKU, decisao, "dono"))
                .isInstanceOf(ProdutoTesteNotFoundException.class);

        when(repository.findHistorico(7L)).thenReturn(List.of(aberto()));
        assertThatThrownBy(() -> service.decidir(SKU, decisao, "dono"))
                .isInstanceOf(ProdutoTesteJaDecididoException.class);
    }

    @Test
    void reprovarComDesativarAoZerar_eSaldoZero_inativaNaHora() {
        when(dados.movimentos(eq(PRODUTO), any())).thenReturn(List.of());
        when(dados.saldo(PRODUTO)).thenReturn(Map.of(SKU, BigDecimal.ZERO));
        when(repository.findAbertoByProductId(7L)).thenReturn(Optional.of(aberto()), Optional.empty());
        when(repository.findHistorico(7L)).thenReturn(List.of());

        service.decidir(SKU, new TesteVisoes.Decisao(TesteVeredito.REPROVADO, null, null, null, null,
                AcaoReprovado.DESATIVAR_AO_ZERAR), "dono");

        verify(estoque).setProductActive(SKU, false);
        assertThat(salvos).singleElement().satisfies(t -> {
            assertThat(t.acaoReprovado()).isEqualTo(AcaoReprovado.DESATIVAR_AO_ZERAR);
            assertThat(t.desativarAoZerarPendente()).as("já desativado").isFalse();
        });
    }

    @Test
    void vendaQueEsgotaOLote_vaiParaDecidirNaHora_eAvisa() {
        when(repository.skusMonitorados()).thenReturn(Set.of(SKU));
        when(repository.findAbertoByProductId(7L)).thenReturn(Optional.of(aberto()));
        when(repository.findDesativarPendentes(any())).thenReturn(List.of());
        when(dados.movimentos(eq(PRODUTO), any())).thenReturn(List.of(
                MovimentoTeste.lote(SKU, dia(11, 26), new BigDecimal("3"), new BigDecimal("4.00")),
                MovimentoTeste.venda(SKU, dia(11, 30), BigDecimal.ONE, "ORDER:1", BigDecimal.TEN, 1L, BigDecimal.TEN),
                MovimentoTeste.venda(SKU, dia(12, 5), new BigDecimal("2"), "ORDER:2", BigDecimal.TEN, 2L,
                        BigDecimal.TEN)));
        when(dados.saldo(PRODUTO)).thenReturn(Map.of(SKU, BigDecimal.ZERO));

        service.aposMovimentacao(Set.of(SKU, "OUTRO"));

        assertThat(salvos).singleElement().satisfies(t -> {
            assertThat(t.status()).isEqualTo(TesteStatus.PARA_DECIDIR);
            assertThat(t.vereditoSugerido()).isEqualTo(TesteVeredito.APROVADO);
            assertThat(t.metricasSnapshot().esgotouEm()).isEqualTo(dia(12, 5));
        });
        verify(notifications).notify("dono", NotificationType.ESTOQUE, "Essência Menta esgotou em 9 dias",
                "aprovar e recomprar?", "/app/estoque/em-teste/ESS-MENTA");
    }

    @Test
    void movimentacaoDeProdutoForaDeTeste_naoLeNada() {
        when(repository.skusMonitorados()).thenReturn(Set.of());

        service.aposMovimentacao(Set.of(SKU));

        verify(dados, never()).produto(anyString());
    }

    @Test
    void jobDiario_fechaOVencido_congelandoNoVencimento() {
        // Agora é 30/12; o teste de 26/11 venceu em 26/12. A venda de 28/12 não entra.
        Instant depois = LocalDateTime.of(2026, 12, 30, 0, 10).atZone(SP).toInstant();
        service = new ProdutoTesteService(repository, configRepository, dados, productRepository, () -> estoque,
                notifications, users, audit, new TransactionAfterCommitExecutor(), systemConfig,
                Clock.fixed(depois, ZoneOffset.UTC));
        when(repository.findAbertos()).thenReturn(List.of(aberto()));
        when(dados.movimentos(eq(PRODUTO), any())).thenReturn(List.of(
                MovimentoTeste.lote(SKU, dia(11, 26), BigDecimal.TEN, new BigDecimal("4.00")),
                MovimentoTeste.venda(SKU, dia(12, 1), new BigDecimal("6"), "ORDER:1", BigDecimal.TEN, 1L,
                        BigDecimal.TEN),
                MovimentoTeste.venda(SKU, dia(12, 28), new BigDecimal("4"), "ORDER:2", BigDecimal.TEN, 2L,
                        BigDecimal.TEN)));
        when(dados.saldo(PRODUTO)).thenReturn(Map.of(SKU, BigDecimal.ZERO));

        int fechados = service.fecharVencidos();

        assertThat(fechados).isEqualTo(1);
        assertThat(salvos).singleElement().satisfies(t -> {
            assertThat(t.status()).isEqualTo(TesteStatus.PARA_DECIDIR);
            assertThat(t.congeladoEm()).isEqualTo(LocalDateTime.of(2026, 12, 26, 0, 0).atZone(SP).toInstant());
            assertThat(t.metricasSnapshot().percentVendido()).isEqualByComparingTo("60");
        });
        verify(notifications).notify("dono", NotificationType.ESTOQUE, "Teste de Essência Menta terminou",
                "vendeu 60% em 30 dias · Aprovar?", "/app/estoque/em-teste/ESS-MENTA");
    }
}
