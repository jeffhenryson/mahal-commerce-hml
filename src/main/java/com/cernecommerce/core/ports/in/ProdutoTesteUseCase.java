package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.estoque.teste.EstoqueConfig;
import com.cernecommerce.core.domain.model.estoque.teste.TesteOrdem;
import com.cernecommerce.core.domain.model.estoque.teste.TesteStatus;
import com.cernecommerce.core.domain.model.estoque.teste.TesteVisoes;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Produtos em teste (PROMPT_BACKEND_PRODUTOS_EM_TESTE): produto comprado em pouca quantidade para ver se vende. O
 * teste mede o tempo até vender o lote (FIFO) e sugere Aprovar, Observar ou Reprovar.
 */
public interface ProdutoTesteUseCase {

    /**
     * Marca ou desmarca o produto (SKU pai) como em teste. Marcar abre o teste; desmarcar sem decisão descarta o
     * teste aberto (não vai para o histórico).
     *
     * @return o valor anterior da marcação
     * @throws com.cernecommerce.core.domain.exception.estoque.ProductNotFoundException SKU pai inexistente
     */
    boolean marcar(String sku, boolean testProduct, String username);

    /** {@code GET /estoque/testes}: os testes do status, na ordem pedida, e quantos há em cada status. */
    TesteVisoes.Lista listar(TesteStatus status, TesteOrdem ordem);

    /** {@code GET /estoque/products/{sku}/teste}. Produto que nunca foi testado: {@code atual} nulo e histórico vazio. */
    TesteVisoes.DoProduto doProduto(String sku);

    /** {@code POST /estoque/products/{sku}/teste/decisao}. */
    TesteVisoes.DoProduto decidir(String sku, TesteVisoes.Decisao decisao, String username);

    /** {@code PATCH /estoque/products/{sku}/teste}: novo início e/ou prazo, com o lote recalculado. */
    TesteVisoes.Detalhe reprogramar(String sku, Instant inicioEm, Integer prazoDias, String username);

    EstoqueConfig config();

    EstoqueConfig salvarConfig(EstoqueConfig config, String username);

    /** A coluna do teste na lista do catálogo, por SKU pai, para os produtos informados que estão em teste. */
    Map<String, TesteVisoes.Catalogo> resumoCatalogo(Collection<String> skusPai);

    /** Testes esperando decisão ({@code PARA_DECIDIR}), para o "Precisa de você". */
    List<TesteVisoes.Aviso> avisosParaDecidir();

    /**
     * Depois de uma movimentação dos SKUs (pai) informados: o lote que esgotou vai para {@code PARA_DECIDIR} na
     * hora, e o produto reprovado com "desativar ao zerar" é inativado quando o saldo zera.
     */
    void aposMovimentacao(Set<String> skusPai);

    /** Job diário: passa para {@code PARA_DECIDIR} os testes com o prazo vencido. */
    int fecharVencidos();
}
