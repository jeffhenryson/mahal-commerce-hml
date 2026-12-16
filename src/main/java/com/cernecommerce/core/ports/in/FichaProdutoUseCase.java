package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.estoque.ficha.CategoriaMovimento;
import com.cernecommerce.core.domain.model.estoque.ficha.MovimentosProduto;
import com.cernecommerce.core.domain.model.estoque.ficha.ResumoProduto;
import com.cernecommerce.core.domain.model.estoque.ficha.VendasProduto;

import java.time.LocalDate;
import java.util.Set;

/** Ficha rápida do produto (fatia D do PROMPT_BACKEND_CRM_FICHAS). */
public interface FichaProdutoUseCase {

    /**
     * @param sku           produto, variação ou sessão ({@code SESS-*}, {@code ADIC-*})
     * @param warehouseCode nulo: o depósito padrão; sem padrão configurado, soma todos
     * @throws com.cernecommerce.core.domain.exception.estoque.ProductNotFoundException SKU inexistente
     * @throws com.cernecommerce.core.domain.exception.estoque.InvalidCatalogFilterException depósito inexistente
     */
    ResumoProduto resumo(String sku, String warehouseCode);

    /** Maior janela de {@link #vendas}, em dias. */
    int JANELA_MAX_DIAS = 366;

    /**
     * @param de        nulo: 29 dias antes de {@code ate}
     * @param ate       inclusivo; nulo: hoje
     * @param clienteId preenche só o bloco {@code cliente}; não filtra o resto
     * @throws com.cernecommerce.core.domain.exception.estoque.ProductNotFoundException SKU inexistente
     * @throws com.cernecommerce.core.domain.exception.estoque.InvalidCatalogFilterException {@code ate} antes de
     *         {@code de}, ou janela maior que {@link #JANELA_MAX_DIAS}
     */
    VendasProduto vendas(String sku, LocalDate de, LocalDate ate, Long clienteId);

    /**
     * @throws com.cernecommerce.core.domain.exception.estoque.ProductNotFoundException SKU inexistente
     * @throws com.cernecommerce.core.domain.exception.estoque.InvalidCatalogFilterException {@code ate} antes de
     *         {@code de}, ou depósito inexistente
     */
    MovimentosProduto movimentos(String sku, ConsultaMovimentos consulta);

    /**
     * @param de               nulo: desde sempre; como {@code ate}, inclusivo e pelo dia comercial
     * @param tipos            vazio: todos
     * @param clienteId        só movimentações de pedidos do cliente
     * @param destacarPedidoId devolve a página do primeiro movimento do pedido, no lugar de {@code page}
     * @param warehouseCode    nulo: todos os depósitos
     */
    record ConsultaMovimentos(LocalDate de, LocalDate ate, Set<CategoriaMovimento> tipos, Long clienteId,
            Long destacarPedidoId, String warehouseCode, int page, int size) {
    }
}
