package com.cernecommerce.core.domain.model.crm;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

/** Regras do RFM e do ritmo de compra (PROMPT_BACKEND_CRM_OPORTUNIDADES, A2), sem banco. */
public final class CalculadoraRfm {

    public static final ZoneId ZONA_LOJA = ZoneId.of("America/Sao_Paulo");
    /** A janela "de 12 meses" e o limite de PERDIDOS são o mesmo número: quem não está perdido sempre tem notas. */
    public static final int DIAS_JANELA = 365;
    public static final int DIAS_NOVO = 30;
    public static final int DIAS_GASTO_RECENTE = 90;
    private static final int DIAS_MINIMOS_PARA_RITMO = 3;
    private static final int[] PERCENTIS = {20, 40, 60, 80};

    private CalculadoraRfm() {
    }

    /** Um pedido pago, com o valor líquido. */
    public record Compra(Long customerId, Instant em, BigDecimal liquido) {
        LocalDate dia() {
            return LocalDate.ofInstant(em, ZONA_LOJA);
        }
    }

    /** Números de um cliente, antes das notas. */
    private record Base(List<Compra> compras, long diasSemComprar, long pedidos12m, BigDecimal gasto12m) {

        static Base de(Collection<Compra> doCliente, LocalDate hoje) {
            List<Compra> ordem = doCliente.stream().sorted(Comparator.comparing(Compra::em)).toList();
            if (ordem.isEmpty()) {
                return new Base(ordem, Long.MAX_VALUE, 0, BigDecimal.ZERO);
            }
            List<Compra> naJanela = ordem.stream().filter(c -> diasAte(c, hoje) <= DIAS_JANELA).toList();
            return new Base(ordem, diasAte(ordem.get(ordem.size() - 1), hoje), naJanela.size(), soma(naJanela));
        }

        boolean ativa() {
            return pedidos12m > 0;
        }
    }

    /** Os cortes da base ativa: quem comprou na janela. */
    public static CortesRfm cortes(Collection<? extends Collection<Compra>> porCliente, Instant agora) {
        LocalDate hoje = LocalDate.ofInstant(agora, ZONA_LOJA);
        List<Base> ativos = porCliente.stream().map(c -> Base.de(c, hoje)).filter(Base::ativa).toList();
        long pedidos = ativos.stream().mapToLong(Base::pedidos12m).sum();
        BigDecimal gasto = ativos.stream().map(Base::gasto12m).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CortesRfm(percentis(ativos, b -> BigDecimal.valueOf(b.diasSemComprar())),
                percentis(ativos, b -> BigDecimal.valueOf(b.pedidos12m())), percentis(ativos, Base::gasto12m),
                media(gasto, pedidos), agora);
    }

    public static MetricasCliente calcular(Long customerId, Collection<Compra> compras, CortesRfm cortes,
            Instant agora) {
        LocalDate hoje = LocalDate.ofInstant(agora, ZONA_LOJA);
        Base base = Base.de(compras, hoje);
        if (base.compras().isEmpty()) {
            return new MetricasCliente(customerId, null, null, null, 0, zero(), zero(), zero(), null, null, null, null,
                    null, SegmentoRfm.SEM_COMPRAS);
        }
        Compra primeira = base.compras().get(0);
        Compra ultima = base.compras().get(base.compras().size() - 1);
        List<LocalDate> dias = base.compras().stream().map(Compra::dia).distinct().toList();
        Integer intervalo = intervaloMediano(dias);
        Integer r = base.ativa() ? cortes.notaR(base.diasSemComprar()) : null;
        Integer f = base.ativa() ? cortes.notaF(base.pedidos12m()) : null;
        Integer m = base.ativa() ? cortes.notaM(base.gasto12m()) : null;
        return new MetricasCliente(customerId, primeira.em(), dinheiro(primeira.liquido()), ultima.em(),
                (int) base.pedidos12m(), dinheiro(base.gasto12m()),
                dinheiro(soma(base.compras().stream().filter(c -> diasAte(c, hoje) <= DIAS_GASTO_RECENTE).toList())),
                media(soma(base.compras()), base.compras().size()), intervalo,
                intervalo == null ? null : ultima.dia().plusDays(intervalo), r, f, m,
                segmento(base, diasAte(primeira, hoje), r, f));
    }

    private static SegmentoRfm segmento(Base base, long diasDaPrimeira, Integer r, Integer f) {
        if (!base.ativa()) {
            return SegmentoRfm.PERDIDOS;
        }
        return diasDaPrimeira <= DIAS_NOVO ? SegmentoRfm.NOVOS : SegmentoRfm.dasNotas(r, f);
    }

    /** @param dias distintos e em ordem */
    static Integer intervaloMediano(List<LocalDate> dias) {
        if (dias.size() < DIAS_MINIMOS_PARA_RITMO) {
            return null;
        }
        List<Long> intervalos = new ArrayList<>();
        for (int i = 1; i < dias.size(); i++) {
            intervalos.add(ChronoUnit.DAYS.between(dias.get(i - 1), dias.get(i)));
        }
        intervalos.sort(Comparator.naturalOrder());
        int meio = intervalos.size() / 2;
        return intervalos.size() % 2 == 1 ? Math.toIntExact(intervalos.get(meio))
                : (int) Math.round((intervalos.get(meio - 1) + intervalos.get(meio)) / 2.0);
    }

    /** Percentil pela posição (sem interpolar): o corte é sempre um valor que existe na base. */
    private static List<BigDecimal> percentis(List<Base> ativos, Function<Base, BigDecimal> valor) {
        if (ativos.isEmpty()) {
            return List.of();
        }
        List<BigDecimal> ordem = ativos.stream().map(valor).sorted().toList();
        List<BigDecimal> cortes = new ArrayList<>();
        for (int p : PERCENTIS) {
            cortes.add(ordem.get((p * ordem.size() + 99) / 100 - 1));
        }
        return cortes;
    }

    /** Venda com a hora do caixa adiantada conta como de hoje. */
    private static long diasAte(Compra compra, LocalDate hoje) {
        return Math.max(0, ChronoUnit.DAYS.between(compra.dia(), hoje));
    }

    private static BigDecimal soma(List<Compra> compras) {
        return compras.stream().map(Compra::liquido).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal media(BigDecimal total, long quantos) {
        return quantos == 0 ? zero() : total.divide(BigDecimal.valueOf(quantos), 2, RoundingMode.HALF_UP);
    }

    private static BigDecimal dinheiro(BigDecimal valor) {
        return valor.setScale(2, RoundingMode.HALF_UP);
    }

    private static BigDecimal zero() {
        return BigDecimal.ZERO.setScale(2);
    }
}
