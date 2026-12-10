package com.cernecommerce.core.domain.model.dashboard;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * "Precisa de atenção" do dashboard: o que o dono deve resolver agora, cada um com o link de onde se
 * resolve. Lista vazia = tudo em ordem.
 */
public final class Atencao {

    private Atencao() {
    }

    public enum Tipo { ESTOQUE_BAIXO, MARCADOS_VENCIDOS, CAIXA_ABERTO, PEDIDOS_APP_PARADOS, MESAS_ABERTAS,
        CARRINHOS, PRODUTO_TESTE, CONTAGEM_REVISAO, ATENCAO_REVISAR }

    /** {@code perigo}: resolver já (estoque crítico, caixa esquecido). {@code alerta}: olhar hoje. */
    public enum Nivel { ALERTA, PERIGO }

    /**
     * @param quantidade quantos (produtos, marcados, caixas, pedidos); nulo quando não se conta (teste de produto)
     * @param total      valor somado, quando faz sentido (marcados vencidos); senão nulo
     * @param acao       texto do link ("Ver estoque")
     * @param acoes      botões extras ({@code PRODUTO_TESTE}: "Aprovar", "Ver teste"); vazio nos outros tipos, e o
     *                   front usa {@code link}/{@code acao}
     */
    public record Item(Tipo tipo, Nivel nivel, String icone, String titulo, String detalhe, Long quantidade,
            BigDecimal total, String link, String acao, List<Acao> acoes) {

        public Item {
            acoes = acoes == null ? List.of() : List.copyOf(acoes);
        }

        public Item(Tipo tipo, Nivel nivel, String icone, String titulo, String detalhe, long quantidade,
                BigDecimal total, String link, String acao) {
            this(tipo, nivel, icone, titulo, detalhe, Long.valueOf(quantidade), total, link, acao, List.of());
        }
    }

    /** Um botão do item: rótulo e para onde leva. */
    public record Acao(String rotulo, String link) {
    }

    public record MarcadosVencidos(long quantidade, BigDecimal total) {
    }

    /** {@code vendido}: líquido das vendas concluídas no caixa até agora. */
    public record CaixaAberto(Long id, String operador, Instant abertoEm, BigDecimal vendido) {
        public CaixaAberto(Long id, String operador, Instant abertoEm) {
            this(id, operador, abertoEm, null);
        }
    }

    /** Comandas abertas há muito tempo; {@code maisAntiga} é o rótulo da mesa (ou do cliente) mais antiga. */
    public record MesasAbertas(long quantidade, String maisAntiga, Instant abertaEm) {
    }

    /** Carrinhos do app com itens e sem checkout, mexidos na janela recente. */
    public record Carrinhos(long quantidade, Instant maisAntigo) {
    }

    public record PedidosParados(long quantidade, Instant maisAntigo) {
    }

    /** "13h", "1 dia", "3 dias": quanto tempo algo está aberto, para o título. */
    public static String duracao(java.time.Duration d) {
        long horas = Math.max(0, d.toHours());
        if (horas < 24) {
            return horas + "h";
        }
        long dias = horas / 24;
        return dias == 1 ? "1 dia" : dias + " dias";
    }

    /** "25 min" ou "2h" — idade de um pedido/carrinho. */
    public static String idade(java.time.Duration d) {
        long minutos = Math.max(1, d.toMinutes());
        return minutos < 60 ? minutos + " min" : duracao(d);
    }

    /** Ordem de exibição: o mais grave primeiro. */
    public static List<Item> ordenar(List<Item> itens) {
        return itens.stream()
                .sorted((a, b) -> b.nivel().compareTo(a.nivel()))
                .toList();
    }
}
