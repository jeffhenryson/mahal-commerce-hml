package com.cernecommerce.core.domain.model.crm;

import com.cernecommerce.core.domain.exception.crm.InvalidCustomerFilterException;

import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Filtros da base de clientes guardados com nome (PROMPT_BACKEND_CRM_FICHAS, fatia E). É dinâmico: guarda os
 * critérios, não os clientes. Não é o {@code segmento} do cliente (Novo, Recorrente, VIP...).
 *
 * @param criterios os parâmetros de {@code GET /crm/customers}, cada um com os seus valores, já sem os vazios
 */
public record SegmentoSalvo(Long id, String nome, String descricao, Map<String, List<String>> criterios,
        String criadoPor, Instant criadoEm, Instant atualizadoEm) {

    public static final int NOME_MAX = 100;
    public static final int DESCRICAO_MAX = 300;

    /** Os filtros que a lista já tinha, fora de A4. */
    private static final Set<String> DE_SEMPRE = Set.of("search", "estagio", "segmento", "origem", "tagId", "atencao");

    /** Os de A4; {@code SegmentoSalvoTest} confere com {@code ClienteListaParams}. */
    static final Set<String> DE_A4 = Set.of("periodo", "semComprarDias", "comprouNosDias", "ultimaCompraDe",
            "ultimaCompraAte", "pedidosMin", "pedidosMax", "gastoMin", "gastoMax", "ticketMin", "ticketMax",
            "fiadoAberto", "fiadoVencido", "limiteEstourado", "cashbackMin", "cashbackExpiraDias", "produtoSku",
            "categoriaId", "marcaId", "canal", "compradoDe", "compradoAte", "compradoNosDias", "frequentaSalao",
            "salaoDe", "salaoAte", "essenciaPropria", "aniversarioMes", "aniversarioDias", "cadastradoDe",
            "cadastradoAte", "cidade", "semTagId", "vip", "deOlho", "semTelefone", "semEmail", "semCpf", "semAniversario",
            "possiveisDuplicados", "nivel", "segmentoRfm", "rfmR", "rfmF");

    /** Sozinhos não tiram ninguém: só dizem em que período os outros olham. */
    private static final Set<String> SO_JANELA = Set.of("periodo", "compradoDe", "compradoAte", "compradoNosDias",
            "salaoDe", "salaoAte");

    public SegmentoSalvo {
        nome = nome == null ? "" : nome.trim();
        if (nome.isEmpty() || nome.length() > NOME_MAX) {
            throw new IllegalArgumentException("nome é obrigatório, com até " + NOME_MAX + " caracteres");
        }
        descricao = descricao == null || descricao.isBlank() ? null : descricao.trim();
        if (descricao != null && descricao.length() > DESCRICAO_MAX) {
            throw new IllegalArgumentException("descricao com até " + DESCRICAO_MAX + " caracteres");
        }
        criterios = criterios == null ? Map.of() : java.util.Collections.unmodifiableMap(new TreeMap<>(criterios));
    }

    /** Se o parâmetro é lista na API: volta como lista mesmo com um valor só. */
    public static boolean lista(String param) {
        return FiltroClienteParser.LISTAS.contains(param)
                || (DE_SEMPRE.contains(param) && !param.equals("search"));
    }

    /**
     * Lê os critérios de um JSON (texto, número, booleano ou lista deles) e valida com a regra da lista.
     *
     * @throws InvalidCustomerFilterException nome desconhecido, valor inválido ou nenhum filtro: um segmento vazio
     *         seria a base inteira, e uma automação a dispararia para todo mundo
     */
    public static Map<String, List<String>> lerCriterios(Map<String, ?> json) {
        Map<String, List<String>> out = new LinkedHashMap<>();
        if (json != null) {
            json.forEach((param, valor) -> {
                if (!DE_SEMPRE.contains(param) && !DE_A4.contains(param)) {
                    throw new InvalidCustomerFilterException(param, "não é um filtro de segmento");
                }
                Collection<?> valores = valor instanceof Collection<?> c ? c
                        : valor == null ? List.of() : List.of(valor);
                List<String> textos = FiltroClienteParser.textos(valores.stream().map(v -> {
                    if (v == null || v instanceof String || v instanceof Number || v instanceof Boolean) {
                        return v == null ? null : v.toString();
                    }
                    throw new InvalidCustomerFilterException(param, "use texto, número, true/false ou uma lista deles");
                }).toList());
                if (!textos.isEmpty()) {
                    out.put(param, textos);
                }
            });
        }
        filtro(out);
        Map<String, List<String>> queFiltram = new LinkedHashMap<>(out);
        queFiltram.keySet().removeAll(SO_JANELA);
        if (filtro(queFiltram).equals(CustomerFilter.searchOnly(null))) {
            throw new InvalidCustomerFilterException("criterios", "escolha ao menos um filtro");
        }
        return out;
    }

    /** O filtro da lista, na ordem padrão. */
    public CustomerFilter filtro() {
        return filtro(criterios);
    }

    private static CustomerFilter filtro(Map<String, List<String>> c) {
        List<String> busca = c.getOrDefault("search", List.of());
        if (busca.size() > 1) {
            throw new InvalidCustomerFilterException("search", "aceita um valor só");
        }
        return new CustomerFilter(busca.isEmpty() ? null : busca.get(0),
                opcoes("estagio", CustomerStage.class, c), c.get("segmento"), c.get("origem"),
                FiltroClienteParser.ids("tagId", c.get("tagId")), null, null,
                opcoes("atencao", NivelAtencao.class, c), FiltroClienteParser.parse(c), null);
    }

    private static <E extends Enum<E>> List<E> opcoes(String param, Class<E> tipo, Map<String, List<String>> c) {
        return c.getOrDefault(param, List.of()).stream().map(v -> {
            try {
                return Enum.valueOf(tipo, v.toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new InvalidCustomerFilterException(param,
                        "'" + v + "' não é um destes: " + Arrays.toString(tipo.getEnumConstants()));
            }
        }).toList();
    }
}
