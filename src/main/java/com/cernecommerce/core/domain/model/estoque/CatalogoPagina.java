package com.cernecommerce.core.domain.model.estoque;

import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.estoque.busca.Sinonimos;

import java.util.List;

/**
 * Uma página da lista do catálogo e o que a busca diz dela (PROMPT_BACKEND_BUSCA_PRODUTOS §3.4).
 *
 * @param aproximada a página veio do fallback tolerante a erro de digitação, porque a busca exata não achou nada
 * @param sinonimosAplicados os sinônimos que expandiram alguma palavra da busca (fatia D)
 */
public record CatalogoPagina(PageResult<CatalogoItem> pagina, boolean aproximada,
        List<Sinonimos.Aplicado> sinonimosAplicados) {

    public CatalogoPagina {
        sinonimosAplicados = sinonimosAplicados == null ? List.of() : List.copyOf(sinonimosAplicados);
    }

    public CatalogoPagina(PageResult<CatalogoItem> pagina, boolean aproximada) {
        this(pagina, aproximada, List.of());
    }
}
