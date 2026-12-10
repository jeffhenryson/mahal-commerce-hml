package com.cernecommerce.adapter.in.dtos.response;

import com.cernecommerce.core.domain.model.estoque.teste.AcaoReprovado;
import com.cernecommerce.core.domain.model.estoque.teste.EstoqueConfig;
import com.cernecommerce.core.domain.model.estoque.teste.ProdutoTeste;
import com.cernecommerce.core.domain.model.estoque.teste.RegrasTeste;
import com.cernecommerce.core.domain.model.estoque.teste.TesteMetricas;
import com.cernecommerce.core.domain.model.estoque.teste.TesteSerieDia;
import com.cernecommerce.core.domain.model.estoque.teste.TesteStatus;
import com.cernecommerce.core.domain.model.estoque.teste.TesteVeredito;
import com.cernecommerce.core.domain.model.estoque.teste.TesteVisoes;
import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Respostas dos produtos em teste (PROMPT_BACKEND_PRODUTOS_EM_TESTE §5). Nomes e formatos iguais aos tipos do front
 * ({@code produtos-em-teste.models.ts}). Números sem arredondar, datas em ISO.
 */
public final class ProdutoTesteResponses {

    private ProdutoTesteResponses() {
    }

    @Schema(name = "TesteComparacaoCategoria", description = "Mediana dos testes da mesma categoria (informativa)")
    public record Categoria(String categoria, BigDecimal tempoMedioDias, BigDecimal percent30d, int amostra) {
    }

    @Schema(name = "TesteMetricas", description = "Números do teste (§2 do prompt). Nulo onde não se aplica")
    public record Metricas(BigDecimal loteQtd, BigDecimal vendidos, BigDecimal restantes, BigDecimal foraDeVenda,
            BigDecimal devolvidos, BigDecimal percentVendido, BigDecimal percent30d, Instant primeiraVendaEm,
            BigDecimal horasAte1aVenda, BigDecimal tempoMedioDias, BigDecimal tempoMedianoDias,
            BigDecimal maisLentaDias, Instant metadeEm, Instant esgotouEm, BigDecimal diasAteEsgotar,
            BigDecimal ritmoSemanal, BigDecimal projecaoEsgotarDias, BigDecimal receita, BigDecimal custo,
            BigDecimal lucro, BigDecimal margemPercent, BigDecimal ticketMedio, Categoria categoria) {

        static Metricas from(TesteMetricas m) {
            if (m == null) {
                return null;
            }
            TesteMetricas.ComparacaoCategoria c = m.categoria();
            return new Metricas(m.loteQtd(), m.vendidos(), m.restantes(), m.foraDeVenda(), m.devolvidos(),
                    m.percentVendido(), m.percent30d(), m.primeiraVendaEm(), m.horasAte1aVenda(), m.tempoMedioDias(),
                    m.tempoMedianoDias(), m.maisLentaDias(), m.metadeEm(), m.esgotouEm(), m.diasAteEsgotar(),
                    m.ritmoSemanal(), m.projecaoEsgotarDias(), m.receita(), m.custo(), m.lucro(), m.margemPercent(),
                    m.ticketMedio(), c == null ? null
                            : new Categoria(c.categoria(), c.tempoMedioDias(), c.percent30d(), c.amostra()));
        }
    }

    /**
     * @param prazoDias     prazo total, já com a extensão do Observar ({@code estendidoDias})
     * @param diaAtual      a partir de 1; parado no último dia quando congelado
     */
    @Schema(name = "TesteResumo")
    public record Resumo(Long id, String sku, String nome, String marca, String categoria, String imagemUrl,
            TesteStatus status, Instant inicioEm, int prazoDias, int estendidoDias, LocalDate fimPrevistoEm,
            int diaAtual, BigDecimal estoqueAtual, TesteVeredito vereditoSugerido, TesteVeredito veredito,
            Metricas metricas) {

        public static Resumo from(TesteVisoes.Resumo r) {
            ProdutoTeste t = r.teste();
            return new Resumo(t.id(), t.sku(), r.nome(), r.marca(), r.categoria(), r.imagemUrl(), t.status(),
                    t.inicioEm(), t.prazoTotal(), t.estendidoDias(), t.fimPrevistoEm(), r.diaAtual(), r.estoqueAtual(),
                    r.vereditoSugerido(), t.veredito(), Metricas.from(r.metricas()));
        }
    }

    @Schema(name = "TesteVariante")
    public record Variante(String sku, String nome, Metricas metricas) {
    }

    @Schema(name = "TesteSerieDia", description = "Fim do dia: unidades do lote que restam e vendidas (acumulado)")
    public record SerieDia(LocalDate dia, BigDecimal restantes, BigDecimal vendidos) {
    }

    @Schema(name = "TesteSugestoes")
    public record Sugestoes(BigDecimal estoqueMinimo, BigDecimal recompraQtd, BigDecimal precoLiquidacao) {
    }

    @Schema(name = "TesteDetalhe", description = "TesteResumo mais variantes, série do gráfico e sugestões")
    public record Detalhe(Long id, String sku, String nome, String marca, String categoria, String imagemUrl,
            TesteStatus status, Instant inicioEm, int prazoDias, int estendidoDias, LocalDate fimPrevistoEm,
            int diaAtual, BigDecimal estoqueAtual, TesteVeredito vereditoSugerido, TesteVeredito veredito,
            Metricas metricas, List<Variante> variantes, List<SerieDia> serie, Sugestoes sugestoes) {

        public static Detalhe from(TesteVisoes.Detalhe d) {
            if (d == null) {
                return null;
            }
            Resumo r = Resumo.from(d.resumo());
            RegrasTeste.Sugestoes s = d.sugestoes();
            return new Detalhe(r.id(), r.sku(), r.nome(), r.marca(), r.categoria(), r.imagemUrl(), r.status(),
                    r.inicioEm(), r.prazoDias(), r.estendidoDias(), r.fimPrevistoEm(), r.diaAtual(), r.estoqueAtual(),
                    r.vereditoSugerido(), r.veredito(), r.metricas(),
                    d.variantes().stream().map(v -> new Variante(v.sku(), v.nome(), Metricas.from(v.metricas())))
                            .toList(),
                    d.serie().stream().map(ProdutoTesteResponses::serie).toList(),
                    new Sugestoes(s.estoqueMinimo(), s.recompraQtd(), s.precoLiquidacao()));
        }
    }

    private static SerieDia serie(TesteSerieDia d) {
        return new SerieDia(d.dia(), d.restantes(), d.vendidos());
    }

    /** @param encerradoEm quando os números congelaram (prazo, esgotou ou a própria decisão) */
    @Schema(name = "TesteHistorico", description = "Teste decidido, com as métricas do snapshot")
    public record Historico(Long id, Instant inicioEm, Instant encerradoEm, int prazoDias, int estendidoDias,
            TesteVeredito vereditoSugerido, TesteVeredito veredito, AcaoReprovado acaoReprovado, String decididoPor,
            Instant decididoEm, String observacao, Metricas metricas) {

        public static Historico from(ProdutoTeste t) {
            return new Historico(t.id(), t.inicioEm(), t.congeladoEm() != null ? t.congeladoEm() : t.decididoEm(),
                    t.prazoDias(), t.estendidoDias(), t.vereditoSugerido(), t.veredito(), t.acaoReprovado(),
                    t.decididoPor(), t.decididoEm(), t.observacao(), Metricas.from(t.metricasSnapshot()));
        }
    }

    @Schema(name = "TesteDoProduto", description = "atual nulo quando o produto não está em teste")
    public record DoProduto(Detalhe atual, List<Historico> historico) {

        public static DoProduto from(TesteVisoes.DoProduto d) {
            return new DoProduto(Detalhe.from(d.atual()), d.historico().stream().map(Historico::from).toList());
        }
    }

    @Schema(name = "TestesLista")
    public record Lista(List<Resumo> items, Map<TesteStatus, Long> contadores) {

        public static Lista from(TesteVisoes.Lista l) {
            return new Lista(l.items().stream().map(Resumo::from).toList(), l.contadores());
        }
    }

    @Schema(name = "EstoqueConfig", description = "Configuração do estoque da loja inteira")
    public record Config(int testePrazoDias, int testeAprovarPercent, int testeReprovarPercent, int reposicaoSemanas,
            int recompraSemanas,
            @Schema(description = "V224 — caixa aberta sem venda do SKU há mais destes dias vira alerta (padrão 7)")
            int boxIdleDays,
            @Schema(description = "V225 — contagem cega: item que diverge do esperado é pedido de novo uma vez "
                    + "(padrão true)")
            boolean countAutoRecount) {

        public static Config from(EstoqueConfig c) {
            return new Config(c.testePrazoDias(), c.testeAprovarPercent(), c.testeReprovarPercent(),
                    c.reposicaoSemanas(), c.recompraSemanas(), c.caixaParadaDias(), c.recontagemAutomatica());
        }
    }
}
