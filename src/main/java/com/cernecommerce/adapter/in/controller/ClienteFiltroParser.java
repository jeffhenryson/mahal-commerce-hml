package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.in.dtos.request.ClienteListaParams;
import com.cernecommerce.core.domain.exception.crm.InvalidCustomerFilterException;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Cadastro;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Cashback;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Compra;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Faixa;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Fiado;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Recencia;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Valores;
import com.cernecommerce.core.domain.model.pedido.SalesChannel;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

/**
 * Converte os parâmetros de texto da base de clientes em {@link CriteriosCliente}. Valor que não dá para
 * entender vira 400 {@code INVALID_FILTER} com o nome do parâmetro.
 */
final class ClienteFiltroParser {

    /** Teto dos filtros "há N dias": dez anos. */
    private static final int DIAS_MAX = 3650;
    private static final int ANIVERSARIO_DIAS_MAX = 365;
    private static final int IDS_MAX = 1000;

    private ClienteFiltroParser() {
    }

    static CriteriosCliente parse(ClienteListaParams p) {
        if (p == null) {
            return CriteriosCliente.NENHUM;
        }
        return new CriteriosCliente(
                doze(p.periodo()),
                new Recencia(
                        inteiro("semComprarDias", p.semComprarDias(), 1, DIAS_MAX),
                        inteiro("comprouNosDias", p.comprouNosDias(), 0, DIAS_MAX),
                        intervaloDe("ultimaCompraDe", "ultimaCompraAte", p.ultimaCompraDe(), p.ultimaCompraAte()),
                        data("ultimaCompraAte", p.ultimaCompraAte())),
                new Valores(
                        faixa("pedidos", p.pedidosMin(), p.pedidosMax()),
                        faixa("gasto", p.gastoMin(), p.gastoMax()),
                        faixa("ticket", p.ticketMin(), p.ticketMax())),
                new Fiado(
                        flag("fiadoAberto", p.fiadoAberto()),
                        flag("fiadoVencido", p.fiadoVencido()),
                        flag("limiteEstourado", p.limiteEstourado())),
                new Cashback(
                        numero("cashbackMin", p.cashbackMin()),
                        inteiro("cashbackExpiraDias", p.cashbackExpiraDias(), 0, DIAS_MAX)),
                compra(p),
                new Cadastro(
                        inteiro("aniversarioMes", p.aniversarioMes(), 1, 12),
                        inteiro("aniversarioDias", p.aniversarioDias(), 0, ANIVERSARIO_DIAS_MAX),
                        intervaloDe("cadastradoDe", "cadastradoAte", p.cadastradoDe(), p.cadastradoAte()),
                        data("cadastradoAte", p.cadastradoAte()),
                        textos(p.cidade()),
                        ids("semTagId", p.semTagId()),
                        flag("vip", p.vip()),
                        flag("deOlho", p.deOlho()),
                        flag("semTelefone", p.semTelefone()),
                        flag("semEmail", p.semEmail()),
                        flag("semCpf", p.semCpf())),
                flag("possiveisDuplicados", p.possiveisDuplicados()),
                null);
    }

    /** O {@code ids} do export: nulo sem o parâmetro. */
    static List<Long> idsDoExport(List<String> valores) {
        List<Long> ids = ids("ids", valores);
        if (ids.size() > IDS_MAX) {
            throw new InvalidCustomerFilterException("ids", "no máximo " + IDS_MAX);
        }
        return ids.isEmpty() ? null : ids;
    }

    private static Compra compra(ClienteListaParams p) {
        Integer nosDias = inteiro("compradoNosDias", p.compradoNosDias(), 0, DIAS_MAX);
        LocalDate de = intervaloDe("compradoDe", "compradoAte", p.compradoDe(), p.compradoAte());
        LocalDate ate = data("compradoAte", p.compradoAte());
        if (nosDias != null && (de != null || ate != null)) {
            throw new InvalidCustomerFilterException("compradoNosDias", "não combina com compradoDe e compradoAte");
        }
        return new Compra(
                textos(p.produtoSku()),
                ids("categoriaId", p.categoriaId()),
                ids("marcaId", p.marcaId()),
                textos(p.canal()).stream().map(ClienteFiltroParser::canal).toList(),
                nosDias, de, ate,
                flag("frequentaSalao", p.frequentaSalao()),
                intervaloDe("salaoDe", "salaoAte", p.salaoDe(), p.salaoAte()),
                data("salaoAte", p.salaoAte()),
                flag("essenciaPropria", p.essenciaPropria()));
    }

    private static boolean doze(String v) {
        String t = texto(v);
        if (t == null || t.equalsIgnoreCase("SEMPRE")) {
            return false;
        }
        if (t.equalsIgnoreCase("12M")) {
            return true;
        }
        throw new InvalidCustomerFilterException("periodo", "use SEMPRE ou 12M");
    }

    private static String canal(String v) {
        try {
            return SalesChannel.valueOf(v.toUpperCase(Locale.ROOT)).name();
        } catch (IllegalArgumentException e) {
            throw new InvalidCustomerFilterException("canal",
                    "'" + v + "' não é um destes: " + Arrays.toString(SalesChannel.values()));
        }
    }

    // ------------------------------------------------------------------------------------------------

    private static String texto(String v) {
        if (v == null) {
            return null;
        }
        String t = v.trim();
        return t.isEmpty() ? null : t;
    }

    private static List<String> textos(List<String> valores) {
        return valores == null ? List.of()
                : valores.stream().map(ClienteFiltroParser::texto).filter(Objects::nonNull).distinct().toList();
    }

    private static List<Long> ids(String param, List<String> valores) {
        return textos(valores).stream().map(t -> {
            try {
                long n = Long.parseLong(t);
                if (n > 0) {
                    return n;
                }
            } catch (NumberFormatException e) {
                // cai no erro abaixo
            }
            throw new InvalidCustomerFilterException(param, "'" + t + "' não é um id");
        }).distinct().toList();
    }

    private static boolean flag(String param, String v) {
        String t = texto(v);
        if (t == null || t.equalsIgnoreCase("false")) {
            return false;
        }
        if (t.equalsIgnoreCase("true")) {
            return true;
        }
        throw new InvalidCustomerFilterException(param, "use true ou false");
    }

    private static Integer inteiro(String param, String v, int min, int max) {
        String t = texto(v);
        if (t == null) {
            return null;
        }
        try {
            int n = Integer.parseInt(t);
            if (n >= min && n <= max) {
                return n;
            }
        } catch (NumberFormatException e) {
            // cai no erro abaixo
        }
        throw new InvalidCustomerFilterException(param, "use um inteiro de " + min + " a " + max);
    }

    private static BigDecimal numero(String param, String v) {
        String t = texto(v);
        if (t == null) {
            return null;
        }
        try {
            return new BigDecimal(t);
        } catch (NumberFormatException e) {
            throw new InvalidCustomerFilterException(param, "'" + t + "' não é um número");
        }
    }

    private static Faixa faixa(String nome, String min, String max) {
        BigDecimal a = numero(nome + "Min", min);
        BigDecimal b = numero(nome + "Max", max);
        if (a != null && b != null && a.compareTo(b) > 0) {
            throw new InvalidCustomerFilterException(nome + "Max", "menor que " + nome + "Min");
        }
        return new Faixa(a, b);
    }

    private static LocalDate data(String param, String v) {
        String t = texto(v);
        if (t == null) {
            return null;
        }
        try {
            return LocalDate.parse(t);
        } catch (DateTimeParseException e) {
            throw new InvalidCustomerFilterException(param, "'" + t + "' não é uma data yyyy-MM-dd");
        }
    }

    /** Lê o início do intervalo e confere que ele não vem depois do fim. */
    private static LocalDate intervaloDe(String paramDe, String paramAte, String de, String ate) {
        LocalDate a = data(paramDe, de);
        LocalDate b = data(paramAte, ate);
        if (a != null && b != null && b.isBefore(a)) {
            throw new InvalidCustomerFilterException(paramAte, "vem antes de " + paramDe);
        }
        return a;
    }
}
