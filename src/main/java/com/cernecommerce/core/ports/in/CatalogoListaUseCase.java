package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.SortDirection;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta;
import com.cernecommerce.core.domain.model.estoque.CatalogoItem;
import com.cernecommerce.core.domain.model.estoque.ProductSortField;

/**
 * Lista do catálogo com ordenação, filtros, saldo e vendas resolvidos no servidor
 * (PROMPT_BACKEND_CATALOGO_LISTA). Só leitura.
 */
public interface CatalogoListaUseCase {

    /**
     * @throws com.cernecommerce.core.domain.exception.estoque.InvalidCatalogFilterException armazém ou
     *         fornecedor inexistente, ou janela de vendas invertida
     */
    PageResult<CatalogoItem> listar(CatalogoConsulta consulta, int page, int size, ProductSortField sort,
            SortDirection direction);
}
