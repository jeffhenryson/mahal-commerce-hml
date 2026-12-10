package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.estoque.caixa.BoxComposition;
import com.cernecommerce.core.domain.model.estoque.caixa.BoxSummary;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBox;
import com.cernecommerce.core.domain.model.estoque.caixa.StockBoxStatus;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Caixas (PROMPT_BACKEND_CAIXAS_CONTAGEM §1, V223/V224): o interruptor por SKU, a leitura, abrir à mão, o resumo
 * das listas e os alertas. A entrada com composição e o consumo na saída moram no {@code EstoqueUseCase}, na mesma
 * transação da movimentação.
 */
public interface CaixaUseCase {

    /** Liga ou desliga; desligar esvazia as caixas ativas ({@code CONTROLE_DESLIGADO}). Saldo não muda. */
    void setBoxControlled(String sku, boolean enabled, String username);

    /** @param warehouseCode nulo = todos os depósitos; {@code statuses} vazio = todos */
    List<CaixaVisao> listar(String sku, String warehouseCode, Set<StockBoxStatus> statuses);

    CaixaVisao abrir(String sku, Long boxId, String warehouseCode, String username);

    CaixaVisao abrirMaisAntiga(String sku, String warehouseCode, String username);

    Optional<BoxComposition> ultimaComposicao(String sku);

    /** Dos SKUs, os controlados por caixas. */
    Set<String> controladosPorCaixa(Collection<String> skus);

    /**
     * Resumo por SKU, só dos controlados por caixas. {@code warehouseCode} nulo: o depósito padrão; sem padrão
     * configurado, soma todos.
     */
    Map<String, BoxSummary> resumos(Collection<String> skus, String warehouseCode);

    /** @param warehouseCode nulo = todos os depósitos */
    List<Alerta> alertas(String warehouseCode);

    List<CaixaDoPedido> abertasPeloPedido(Long orderId);

    List<CaixaDoRecebimento> criadasNoRecebimento(Long goodsReceiptId);

    /** A caixa com o que a tela mostra junto: o código do depósito e o número do pedido que a abriu. */
    record CaixaVisao(StockBox caixa, String warehouseCode, String openOrderNumber) {
    }

    /** {@code dias} só em {@code CAIXA_ABERTA_PARADA}. */
    record Alerta(TipoAlerta tipo, String sku, String productName, String warehouseCode, List<String> boxCodes,
            Long dias) {
    }

    enum TipoAlerta {
        /** Caixa aberta sem venda do SKU há mais de {@code boxIdleDays} dias. */
        CAIXA_ABERTA_PARADA,
        /** Mais de uma caixa aberta do mesmo SKU no mesmo depósito. */
        CAIXAS_ABERTAS_MULTIPLAS
    }

    record CaixaDoPedido(String sku, String productName, String code, int units) {
    }

    record CaixaDoRecebimento(Long id, String code, int units, String sku, String productName) {
    }
}
