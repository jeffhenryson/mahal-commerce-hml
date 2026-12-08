package com.cernecommerce.core.ports.out.dashboard;

import com.cernecommerce.core.domain.model.dashboard.Atencao;
import com.cernecommerce.core.domain.model.dashboard.Atividade;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/** Leituras do dashboard geral (atividade recente e "precisa de atenção"). */
public interface DashboardRepository {

    /** Vendas pagas desde {@code desde}, mais novas primeiro, com o nome do cliente quando houver. */
    List<Atividade.Venda> vendasRecentes(Instant desde, int limite);

    /**
     * Eventos de auditoria das {@code acoes} desde {@code desde}, mais novos primeiro, já com valor, nome
     * do cliente e nome do produto resolvidos a partir dos detalhes.
     */
    List<Atividade.Evento> eventosRecentes(Set<String> acoes, Instant desde, int limite);

    Atencao.MarcadosVencidos marcadosVencidos(LocalDate hoje);

    /** Caixas ainda abertos que abriram antes de {@code antesDe}, com o líquido vendido em cada um. */
    List<Atencao.CaixaAberto> caixasAbertosAntesDe(Instant antesDe);

    /** Comandas (mesas) ainda abertas que abriram antes de {@code antesDe}. */
    Atencao.MesasAbertas mesasAbertasAntesDe(Instant antesDe);

    /** Carrinhos do app com itens, mexidos desde {@code desde} (o mais antigo é o menos mexido). */
    Atencao.Carrinhos carrinhosComItensDesde(Instant desde);

    /** Pedidos do app ainda pendentes (ninguém aceitou) criados antes de {@code antesDe}. */
    Atencao.PedidosParados pedidosAppPendentesAntesDe(Instant antesDe);
}
