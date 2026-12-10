package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.model.dashboard.Atencao;
import com.cernecommerce.core.domain.model.dashboard.Atividade;
import com.cernecommerce.core.domain.model.estoque.ReorderAlertCounts;
import com.cernecommerce.core.domain.model.estoque.teste.TesteVeredito;
import com.cernecommerce.core.domain.model.estoque.teste.TesteVisoes;
import com.cernecommerce.core.ports.in.DashboardUseCase;
import com.cernecommerce.core.ports.out.dashboard.DashboardRepository;
import com.cernecommerce.core.ports.out.estoque.ReorderPointRepository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public class DashboardService implements DashboardUseCase {

    static final ZoneId STORE_ZONE = ZoneId.of("America/Sao_Paulo");
    /** O feed olha as últimas 48h: o dashboard é "o que está acontecendo", não histórico. */
    static final Duration JANELA_FEED = Duration.ofHours(48);
    static final int MAX_LIMITE = 50;
    /** Caixa aberto há mais que isto provavelmente foi esquecido (a loja vira a madrugada: 12h dava falso alarme). */
    static final Duration CAIXA_ESQUECIDO = Duration.ofHours(16);
    /** Mesa aberta há mais que isto merece um olhar (sessão esquecida, conta não fechada). */
    static final Duration MESA_ESQUECIDA = Duration.ofHours(4);
    /** Carrinho do app mexido dentro disto ainda é "pedido no carrinho"; mais velho é abandono (CRM). */
    static final Duration CARRINHO_RECENTE = Duration.ofHours(24);
    /** Pedido do app sem ninguém aceitar há mais que isto está parado. */
    static final Duration APP_PARADO = Duration.ofMinutes(10);

    private final DashboardRepository repository;
    private final ReorderPointRepository reorderPointRepository;
    /** V222 — testes de produto esperando decisão; nulo desliga o item. */
    private final com.cernecommerce.core.ports.in.ProdutoTesteUseCase produtoTesteUseCase;
    /** Contagens aguardando aprovação; nulo desliga o item. */
    private final com.cernecommerce.core.ports.in.ContagemCegaUseCase contagemCegaUseCase;
    /** V231 — clientes "de olho" para revisar; nulo desliga o item. */
    private final com.cernecommerce.core.ports.in.ClienteAtencaoUseCase clienteAtencaoUseCase;
    private final Clock clock;

    public DashboardService(DashboardRepository repository, ReorderPointRepository reorderPointRepository) {
        this(repository, reorderPointRepository, null, null, null, Clock.systemUTC());
    }

    DashboardService(DashboardRepository repository, ReorderPointRepository reorderPointRepository, Clock clock) {
        this(repository, reorderPointRepository, null, null, null, clock);
    }

    public DashboardService(DashboardRepository repository, ReorderPointRepository reorderPointRepository,
            com.cernecommerce.core.ports.in.ProdutoTesteUseCase produtoTesteUseCase,
            com.cernecommerce.core.ports.in.ContagemCegaUseCase contagemCegaUseCase,
            com.cernecommerce.core.ports.in.ClienteAtencaoUseCase clienteAtencaoUseCase, Clock clock) {
        this.clienteAtencaoUseCase = clienteAtencaoUseCase;
        this.repository = repository;
        this.reorderPointRepository = reorderPointRepository;
        this.produtoTesteUseCase = produtoTesteUseCase;
        this.contagemCegaUseCase = contagemCegaUseCase;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Atividade.Item> atividade(int limite) {
        int n = Math.max(1, Math.min(MAX_LIMITE, limite));
        Instant desde = Instant.now(clock).minus(JANELA_FEED);
        // Busca mais que o limite: o agrupamento junta vários em um.
        int busca = n * 4;
        return Atividade.montar(repository.vendasRecentes(desde, busca),
                repository.eventosRecentes(Atividade.ACOES_DO_FEED, desde, busca), n);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Atencao.Item> atencao(boolean gerenteDeEstoque, boolean gerenciaAtencao) {
        Instant agora = Instant.now(clock);
        List<Atencao.Item> itens = new ArrayList<>();

        ReorderAlertCounts estoque = reorderPointRepository.countAlerts();
        long abaixo = estoque.criticos() + estoque.atencao();
        if (abaixo > 0) {
            itens.add(new Atencao.Item(Atencao.Tipo.ESTOQUE_BAIXO,
                    estoque.criticos() > 0 ? Atencao.Nivel.PERIGO : Atencao.Nivel.ALERTA, "inventory_2",
                    abaixo == 1 ? "1 produto abaixo do mínimo" : abaixo + " produtos abaixo do mínimo",
                    estoque.criticos() > 0 ? estoque.criticos() + " em nível crítico" : null, abaixo, null,
                    "/app/estoque/alertas", "Ver estoque"));
        }

        Atencao.MarcadosVencidos marcados = repository.marcadosVencidos(LocalDate.now(clock.withZone(STORE_ZONE)));
        if (marcados.quantidade() > 0) {
            itens.add(new Atencao.Item(Atencao.Tipo.MARCADOS_VENCIDOS, Atencao.Nivel.ALERTA, "event_busy",
                    marcados.quantidade() == 1 ? "1 marcado vencido" : marcados.quantidade() + " marcados vencidos",
                    "Total de " + Atividade.brl(marcados.total()), marcados.quantidade(), marcados.total(),
                    "/app/vendas/marcados", "Cobrar"));
        }

        List<Atencao.CaixaAberto> caixas = repository.caixasAbertosAntesDe(agora.minus(CAIXA_ESQUECIDO));
        if (!caixas.isEmpty()) {
            Atencao.CaixaAberto maisAntigo = caixas.stream().min(Comparator.comparing(Atencao.CaixaAberto::abertoEm))
                    .orElseThrow();
            String ha = Atencao.duracao(Duration.between(maisAntigo.abertoEm(), agora));
            List<String> detalhe = new ArrayList<>();
            if (maisAntigo.vendido() != null) {
                detalhe.add(Atividade.brl(maisAntigo.vendido()) + " vendidos");
            }
            if (maisAntigo.operador() != null) {
                detalhe.add("aberto por " + maisAntigo.operador());
            }
            itens.add(new Atencao.Item(Atencao.Tipo.CAIXA_ABERTO, Atencao.Nivel.PERIGO, "point_of_sale",
                    caixas.size() == 1 ? "Caixa #" + maisAntigo.id() + " aberto há " + ha
                            : caixas.size() + " caixas abertos · o mais antigo há " + ha,
                    detalhe.isEmpty() ? null : capitalizar(String.join(" · ", detalhe)),
                    caixas.size(), maisAntigo.vendido(),
                    "/app/vendas/caixas",
                    "Ver caixa"));
        }

        Atencao.MesasAbertas mesas = repository.mesasAbertasAntesDe(agora.minus(MESA_ESQUECIDA));
        if (mesas.quantidade() > 0) {
            String ha = Atencao.duracao(Duration.between(mesas.abertaEm(), agora));
            String mesa = mesas.maisAntiga() == null || mesas.maisAntiga().isBlank() ? "Mesa" : mesas.maisAntiga();
            itens.add(new Atencao.Item(Atencao.Tipo.MESAS_ABERTAS, Atencao.Nivel.ALERTA, "table_restaurant",
                    mesas.quantidade() == 1 ? mesa + " aberta há " + ha
                            : mesas.quantidade() + " mesas abertas há mais de " + MESA_ESQUECIDA.toHours() + "h",
                    mesas.quantidade() == 1 ? null : "A mais antiga: " + mesa + ", há " + ha,
                    mesas.quantidade(), null, "/app/salao/mesas", "Ver mesas"));
        }

        Atencao.Carrinhos carrinhos = repository.carrinhosComItensDesde(agora.minus(CARRINHO_RECENTE));
        if (carrinhos.quantidade() > 0) {
            String ha = carrinhos.maisAntigo() == null ? null
                    : Atencao.idade(Duration.between(carrinhos.maisAntigo(), agora));
            itens.add(new Atencao.Item(Atencao.Tipo.CARRINHOS, Atencao.Nivel.ALERTA, "shopping_cart",
                    carrinhos.quantidade() == 1 ? "1 pedido no carrinho do app"
                            : carrinhos.quantidade() + " pedidos no carrinho do app",
                    ha == null ? null : (carrinhos.quantidade() == 1 ? "Parado há " : "O mais antigo parado há ") + ha,
                    carrinhos.quantidade(), null, "/app/central-pedidos/app", "Abrir"));
        }

        Atencao.PedidosParados parados = repository.pedidosAppPendentesAntesDe(agora.minus(APP_PARADO));
        if (parados.quantidade() > 0) {
            long minutos = parados.maisAntigo() == null ? APP_PARADO.toMinutes()
                    : Duration.between(parados.maisAntigo(), agora).toMinutes();
            itens.add(new Atencao.Item(Atencao.Tipo.PEDIDOS_APP_PARADOS, Atencao.Nivel.PERIGO, "shopping_bag",
                    parados.quantidade() == 1 ? "1 pedido do app esperando" : parados.quantidade() + " pedidos do app esperando",
                    "O mais antigo há " + minutos + " min", parados.quantidade(), null, "/app/central-pedidos/app",
                    "Atender"));
        }

        // V222 — um item por teste de produto esperando decisão; some depois da decisão.
        if (produtoTesteUseCase != null) {
            for (TesteVisoes.Aviso aviso : produtoTesteUseCase.avisosParaDecidir()) {
                String link = "/app/estoque/em-teste/" + aviso.sku();
                itens.add(new Atencao.Item(Atencao.Tipo.PRODUTO_TESTE, Atencao.Nivel.ALERTA, "science", aviso.titulo(),
                        aviso.detalhe(), null, null, link, "Ver teste", List.of(
                                new Atencao.Acao(rotulo(aviso.sugerido()), link + "?decidir=" + aviso.sugerido().name()),
                                new Atencao.Acao("Ver teste", link))));
            }
        }

        // Uma por contagem enviada; a diferença aparece no detalhe, então só para quem pode ver a revisão.
        if (gerenteDeEstoque && contagemCegaUseCase != null) {
            contagemCegaUseCase.aguardandoAprovacao().forEach(c -> itens.add(contagem(c)));
        }

        // Consulta na hora, sem job: o item some assim que alguém revisa (nova data) ou remove a marcação.
        if (gerenciaAtencao && clienteAtencaoUseCase != null) {
            long paraRevisar = clienteAtencaoUseCase.paraRevisar();
            if (paraRevisar > 0) {
                itens.add(new Atencao.Item(Atencao.Tipo.ATENCAO_REVISAR, Atencao.Nivel.ALERTA, "visibility",
                        paraRevisar == 1 ? "1 cliente de olho para revisar"
                                : paraRevisar + " clientes de olho para revisar",
                        null, paraRevisar, null, "/app/crm/clientes", "Revisar"));
            }
        }
        return Atencao.ordenar(itens);
    }

    private static Atencao.Item contagem(com.cernecommerce.core.ports.in.ContagemCegaUseCase.AguardandoAprovacao c) {
        int diferencas = c.totals().withDiff();
        String detalhe = diferencas == 0 ? "Sem diferenças"
                : (diferencas == 1 ? "1 diferença" : diferencas + " diferenças") + " · "
                        + comSinal(c.totals().diffCost()) + " (custo)";
        return new Atencao.Item(Atencao.Tipo.CONTAGEM_REVISAO,
                c.totals().closedBoxesMissing() > 0 ? Atencao.Nivel.PERIGO : Atencao.Nivel.ALERTA, "fact_check",
                "Contagem #" + (c.displayNumber() == null ? c.id() : c.displayNumber()) + " aguardando aprovação",
                detalhe, diferencas, c.totals().diffCost(), "/app/estoque/contagem?id=" + c.id(), "Revisar");
    }

    /** "−R$ 184,30", "+R$ 10,00": o sinal na frente da moeda. */
    private static String comSinal(BigDecimal valor) {
        String sinal = valor.signum() < 0 ? "−" : valor.signum() > 0 ? "+" : "";
        return sinal + Atividade.brl(valor.abs());
    }

    private static String rotulo(TesteVeredito veredito) {
        return switch (veredito) {
            case APROVADO -> "Aprovar";
            case OBSERVAR -> "Observar";
            case REPROVADO -> "Reprovar";
        };
    }

    private static String capitalizar(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
