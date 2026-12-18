package com.cernecommerce.core.domain.model.crm;

import com.cernecommerce.core.domain.exception.crm.InvalidCustomerFilterException;

import java.util.List;
import java.util.Set;

/**
 * Filtro e ordem da lista de clientes (pendência 7 do admin). Dentro do mesmo campo os valores são
 * OU ({@code estagio=NOVO_LEAD&estagio=QUALIFICADO}); entre campos, E. Lista vazia não filtra.
 *
 * @param sort um de {@link #SORTABLE}; nulo vale {@code cadastradoEm}
 * @param ascending nulo vale {@code false} (mais recente primeiro, como sempre foi)
 * @param atencao só clientes com marcação ativa nestes níveis (V231)
 * @param oportunidade nulo não filtra
 * @param criterios os filtros de compra, dinheiro em aberto e cadastro; nulo não filtra
 */
public record CustomerFilter(String search, List<CustomerStage> estagios, List<String> segmentos,
        List<String> origens, List<Long> tagIds, String sort, Boolean ascending, List<NivelAtencao> atencao,
        CriteriosCliente criterios, FiltroOportunidade oportunidade) {

    public static final Set<String> SORTABLE = Set.of("nome", "email", "cadastradoEm", "estagio",
            "ultimaCompraEm", "pedidosCount", "ltv", "ticketMedio", "openBalance", "overdueBalance", "cashback",
            "cashbackExpiraEm", "frequenciaDias", "cidade", "aniversario",
            "proximaCompraEsperada");
    /** Ordens por dado do fiado e do cashback: ignoradas para quem não pode vê-los. */
    public static final Set<String> SORT_FIADO = Set.of("openBalance", "overdueBalance");
    public static final Set<String> SORT_CASHBACK = Set.of("cashback", "cashbackExpiraEm");
    public static final String DEFAULT_SORT = "cadastradoEm";

    public CustomerFilter {
        search = search == null || search.isBlank() ? null : search.trim();
        estagios = estagios == null ? List.of() : List.copyOf(estagios);
        segmentos = segmentos == null ? List.of() : segmentos.stream().filter(s -> s != null && !s.isBlank())
                .map(String::trim).toList();
        origens = origens == null ? List.of() : origens.stream().filter(s -> s != null && !s.isBlank())
                .map(String::trim).toList();
        tagIds = tagIds == null ? List.of() : List.copyOf(tagIds);
        atencao = atencao == null ? List.of() : List.copyOf(atencao);
        criterios = criterios == null ? CriteriosCliente.NENHUM : criterios;
        if (sort != null && !sort.isBlank() && !SORTABLE.contains(sort)) {
            throw new InvalidCustomerFilterException("sort", "'" + sort + "' não é um destes: "
                    + new java.util.TreeSet<>(SORTABLE));
        }
        sort = sort == null || sort.isBlank() ? DEFAULT_SORT : sort;
        ascending = ascending != null && ascending;
        for (String segmento : segmentos) {
            if (!Customer.SEGMENTOS.contains(segmento)) {
                throw new InvalidCustomerFilterException("segmento", "'" + segmento + "' não é um destes: "
                        + Customer.SEGMENTOS);
            }
        }
    }

    /** Sem o filtro de atenção nem os critérios novos. */
    public CustomerFilter(String search, List<CustomerStage> estagios, List<String> segmentos, List<String> origens,
            List<Long> tagIds, String sort, Boolean ascending) {
        this(search, estagios, segmentos, origens, tagIds, sort, ascending, null, null, null);
    }

    public CustomerFilter comAtencao(List<NivelAtencao> niveis) {
        return new CustomerFilter(search, estagios, segmentos, origens, tagIds, sort, ascending, niveis, criterios,
                oportunidade);
    }

    public CustomerFilter comCriterios(CriteriosCliente novos) {
        return new CustomerFilter(search, estagios, segmentos, origens, tagIds, sort, ascending, atencao, novos,
                oportunidade);
    }

    public CustomerFilter comOportunidade(FiltroOportunidade nova) {
        return new CustomerFilter(search, estagios, segmentos, origens, tagIds, sort, ascending, atencao, criterios,
                nova);
    }

    /** A ordem padrão, para quem pediu uma ordem por dado que não pode ver. */
    public CustomerFilter comOrdemPadrao() {
        return new CustomerFilter(search, estagios, segmentos, origens, tagIds, null, null, atencao, criterios,
                oportunidade == null ? null : oportunidade.comOrdemDela());
    }

    /** Só a busca livre, na ordem padrão: o comportamento anterior à pendência 7. */
    public static CustomerFilter searchOnly(String search) {
        return new CustomerFilter(search, null, null, null, null, null, null);
    }
}
