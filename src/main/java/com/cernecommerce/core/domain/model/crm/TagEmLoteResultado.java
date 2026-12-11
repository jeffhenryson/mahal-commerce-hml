package com.cernecommerce.core.domain.model.crm;

/**
 * @param alterados clientes que ganharam ou perderam a tag
 * @param ignorados os que já estavam como pedido, não existem ou foram anonimizados
 */
public record TagEmLoteResultado(int alterados, int ignorados) {
}
