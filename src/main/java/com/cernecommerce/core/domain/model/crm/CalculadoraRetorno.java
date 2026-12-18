package com.cernecommerce.core.domain.model.crm;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Quais contatos de <b>um</b> cliente deram resultado. Cada compra vai para um contato só, o mais recente antes dela
 * que ainda esteja no prazo; o retorno do contato é a primeira compra que ele recebeu. No contato sobre fiado vencido
 * valem os pagamentos do marcado, somados, e as compras seguem para o contato anterior.
 */
public final class CalculadoraRetorno {

    /** Uma compra paga ou um pagamento de marcado. {@code orderId} nulo no pagamento. */
    public record Entrada(Long orderId, Instant em, BigDecimal valor) {
    }

    public record Retorno(Instant em, Long orderId, BigDecimal valor) {
    }

    private CalculadoraRetorno() {
    }

    /** @return por id do contato; quem não teve retorno fica de fora */
    public static Map<Long, Retorno> calcular(Collection<ContatoCliente> contatos, Collection<Entrada> compras,
            Collection<Entrada> pagamentos) {
        Map<Long, Retorno> retornos = new LinkedHashMap<>();
        for (Entrada e : emOrdem(compras)) {
            dono(contatos, e, false).ifPresent(c -> retornos.putIfAbsent(c.id(),
                    new Retorno(e.em(), e.orderId(), e.valor())));
        }
        for (Entrada e : emOrdem(pagamentos)) {
            dono(contatos, e, true).ifPresent(c -> retornos.merge(c.id(), new Retorno(e.em(), null, e.valor()),
                    (primeiro, outro) -> new Retorno(primeiro.em(), null, primeiro.valor().add(outro.valor()))));
        }
        return retornos;
    }

    private static List<Entrada> emOrdem(Collection<Entrada> entradas) {
        return entradas.stream().sorted(Comparator.comparing(Entrada::em)
                .thenComparing(Entrada::orderId, Comparator.nullsFirst(Comparator.naturalOrder()))).toList();
    }

    private static Optional<ContatoCliente> dono(Collection<ContatoCliente> contatos, Entrada e, boolean cobranca) {
        return contatos.stream().filter(c -> c.desfeitoEm() == null && c.cobranca() == cobranca)
                .filter(c -> !c.enviadoEm().isAfter(e.em()) && !c.retornoAte().isBefore(e.em()))
                .max(Comparator.comparing(ContatoCliente::enviadoEm).thenComparing(ContatoCliente::id));
    }
}
