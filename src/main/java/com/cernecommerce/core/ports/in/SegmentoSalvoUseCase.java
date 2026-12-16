package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.crm.CustomerFilter;
import com.cernecommerce.core.domain.model.crm.SegmentoSalvo;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;

/**
 * Segmentos salvos da base de clientes (PROMPT_BACKEND_CRM_FICHAS, fatia E). O {@code visivel} tira do filtro o que
 * quem pede não pode ver, como na lista; a automação usa o segmento inteiro.
 */
public interface SegmentoSalvoUseCase {

    /** Por nome, com quantos clientes cada um tem agora. */
    List<SegmentoContado> listar(UnaryOperator<CustomerFilter> visivel);

    /**
     * @param criterios os parâmetros de {@code GET /crm/customers}, menos página e ordem
     * @throws com.cernecommerce.core.domain.exception.crm.InvalidCustomerFilterException critério inválido
     * @throws com.cernecommerce.core.domain.exception.crm.SegmentoSalvoException nome repetido
     */
    SegmentoSalvo criar(String nome, String descricao, Map<String, ?> criterios, String usuario);

    /** Troca tudo; mesmas validações de {@link #criar}. */
    SegmentoSalvo atualizar(Long id, String nome, String descricao, Map<String, ?> criterios);

    /** @throws com.cernecommerce.core.domain.exception.crm.SegmentoSalvoException não existe ou está em uso */
    SegmentoSalvo apagar(Long id);

    SegmentoContado contar(SegmentoSalvo segmento, UnaryOperator<CustomerFilter> visivel);

    /** Os clientes do segmento agora; vazio (o {@code Optional}) se ele não existe. */
    Optional<List<Long>> clientes(Long id, UnaryOperator<CustomerFilter> visivel);

    /** Se o cliente está no segmento agora; {@code false} se o segmento não existe. */
    boolean contem(Long id, Long customerId);

    boolean existe(Long id);

    /** @param totalClientes nulo se um critério gravado deixou de valer */
    record SegmentoContado(SegmentoSalvo segmento, Integer totalClientes) {
    }
}
