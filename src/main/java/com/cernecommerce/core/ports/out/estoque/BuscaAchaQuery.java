package com.cernecommerce.core.ports.out.estoque;

import com.cernecommerce.core.domain.model.estoque.busca.Sinonimos;

/** A busca exata do catálogo (§3.2, sem o fallback) acha algum produto não arquivado? Para o {@code achaHoje}. */
public interface BuscaAchaQuery {

    boolean acha(String termo, Sinonimos sinonimos);
}
