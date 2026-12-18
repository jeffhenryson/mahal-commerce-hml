package com.cernecommerce.core.domain.model.crm;

import com.cernecommerce.core.domain.exception.crm.InvalidCustomerFilterException;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Cadastro;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Cashback;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Compra;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Faixa;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Fiado;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Recencia;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Rfm;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente.Valores;
import com.cernecommerce.core.domain.model.pedido.SalesChannel;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Converte os parâmetros de texto da base de clientes em {@link CriteriosCliente}. Valor que não dá para
 * entender vira 400 {@code INVALID_FILTER} com o nome do parâmetro. Fica no núcleo porque o segmento salvo guarda
 * os mesmos parâmetros, e a automação os aplica sem passar por HTTP.
 */
public final class FiltroClienteParser {

    /** Teto dos filtros "há N dias": dez anos. */
    private static final int DIAS_MAX = 3650;
    private static final int ANIVERSARIO_DIAS_MAX = 365;
    private static final int IDS_MAX = 1000;

    private FiltroClienteParser() {
    }

    /** Os parâmetros de A4 que aceitam vários valores. */
    static final Set<String> LISTAS = Set.of("produtoSku", "categoriaId", "marcaId", "canal", "cidade", "semTagId",
            "segmentoRfm");

    /** @param p cada parâmetro com os seus valores; os que não vieram podem faltar */
    public static CriteriosCliente parse(Map<String, List<String>> p) {
        if (p == null) {
            return CriteriosCliente.NENHUM;
        }
        return new CriteriosCliente(
                doze(um(p, "periodo")),
                new Recencia(
                        inteiro("semComprarDias", um(p, "semComprarDias"), 1, DIAS_MAX),
                        inteiro("comprouNosDias", um(p, "comprouNosDias"), 0, DIAS_MAX),
                        intervaloDe("ultimaCompraDe", "ultimaCompraAte", um(p, "ultimaCompraDe"), um(p, "ultimaCompraAte")),
                        data("ultimaCompraAte", um(p, "ultimaCompraAte"))),
                new Valores(
                        faixa("pedidos", um(p, "pedidosMin"), um(p, "pedidosMax")),
                        faixa("gasto", um(p, "gastoMin"), um(p, "gastoMax")),
                        faixa("ticket", um(p, "ticketMin"), um(p, "ticketMax"))),
                new Fiado(
                        flag("fiadoAberto", um(p, "fiadoAberto")),
                        flag("fiadoVencido", um(p, "fiadoVencido")),
                        flag("limiteEstourado", um(p, "limiteEstourado"))),
                new Cashback(
                        numero("cashbackMin", um(p, "cashbackMin")),
                        inteiro("cashbackExpiraDias", um(p, "cashbackExpiraDias"), 0, DIAS_MAX)),
                compra(p),
                new Cadastro(
                        inteiro("aniversarioMes", um(p, "aniversarioMes"), 1, 12),
                        inteiro("aniversarioDias", um(p, "aniversarioDias"), 0, ANIVERSARIO_DIAS_MAX),
                        intervaloDe("cadastradoDe", "cadastradoAte", um(p, "cadastradoDe"), um(p, "cadastradoAte")),
                        data("cadastradoAte", um(p, "cadastradoAte")),
                        textos(p.getOrDefault("cidade", List.of())),
                        ids("semTagId", p.getOrDefault("semTagId", List.of())),
                        flag("vip", um(p, "vip")),
                        flag("deOlho", um(p, "deOlho")),
                        flag("semTelefone", um(p, "semTelefone")),
                        flag("semEmail", um(p, "semEmail")),
                        flag("semCpf", um(p, "semCpf")),
                        flag("semAniversario", um(p, "semAniversario"))),
                flag("possiveisDuplicados", um(p, "possiveisDuplicados")),
                null,
                new Rfm(
                        opcao("nivel", NivelCliente.class, um(p, "nivel")),
                        textos(p.getOrDefault("segmentoRfm", List.of())).stream()
                                .map(v -> opcao("segmentoRfm", SegmentoRfm.class, v)).toList(),
                        inteiro("rfmR", um(p, "rfmR"), 1, 5),
                        inteiro("rfmF", um(p, "rfmF"), 1, 5)));
    }

    /** O {@code ids} do export: nulo sem o parâmetro. */
    public static List<Long> idsDoExport(List<String> valores) {
        List<Long> ids = ids("ids", valores);
        if (ids.size() > IDS_MAX) {
            throw new InvalidCustomerFilterException("ids", "no máximo " + IDS_MAX);
        }
        return ids.isEmpty() ? null : ids;
    }

    /** O valor de um parâmetro que não é lista. */
    private static String um(Map<String, List<String>> p, String param) {
        List<String> valores = p.get(param);
        if (valores == null || valores.isEmpty()) {
            return null;
        }
        if (valores.size() > 1) {
            throw new InvalidCustomerFilterException(param, "aceita um valor só");
        }
        return valores.get(0);
    }

    private static Compra compra(Map<String, List<String>> p) {
        Integer nosDias = inteiro("compradoNosDias", um(p, "compradoNosDias"), 0, DIAS_MAX);
        LocalDate de = intervaloDe("compradoDe", "compradoAte", um(p, "compradoDe"), um(p, "compradoAte"));
        LocalDate ate = data("compradoAte", um(p, "compradoAte"));
        if (nosDias != null && (de != null || ate != null)) {
            throw new InvalidCustomerFilterException("compradoNosDias", "não combina com compradoDe e compradoAte");
        }
        return new Compra(
                textos(p.getOrDefault("produtoSku", List.of())),
                ids("categoriaId", p.getOrDefault("categoriaId", List.of())),
                ids("marcaId", p.getOrDefault("marcaId", List.of())),
                textos(p.getOrDefault("canal", List.of())).stream().map(FiltroClienteParser::canal).toList(),
                nosDias, de, ate,
                flag("frequentaSalao", um(p, "frequentaSalao")),
                intervaloDe("salaoDe", "salaoAte", um(p, "salaoDe"), um(p, "salaoAte")),
                data("salaoAte", um(p, "salaoAte")),
                flag("essenciaPropria", um(p, "essenciaPropria")));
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

    private static <E extends Enum<E>> E opcao(String param, Class<E> tipo, String v) {
        String t = texto(v);
        if (t == null) {
            return null;
        }
        try {
            return Enum.valueOf(tipo, t.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidCustomerFilterException(param,
                    "'" + t + "' não é um destes: " + Arrays.toString(tipo.getEnumConstants()));
        }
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

    static List<String> textos(List<String> valores) {
        return valores == null ? List.of()
                : valores.stream().map(FiltroClienteParser::texto).filter(Objects::nonNull).distinct().toList();
    }

    static List<Long> ids(String param, List<String> valores) {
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
