package com.cernecommerce.core.domain.model.crm;

import java.util.List;

/** Valores em uso no cadastro, para as listas de escolha dos filtros. */
public record ClienteFiltros(List<String> origens, List<String> cidades) {
}
