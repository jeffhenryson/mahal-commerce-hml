package com.cernecommerce.core.domain.model.estoque;

/**
 * Tipo de um {@link Product} (EST-F015, Fatia 6).
 *
 * <p>{@link #KIT} é virtual, de um nível só (§2.10 do plano): explode em componentes na venda e
 * no estorno, nunca tem saldo próprio em {@code stock_balance}, e seu custo é sempre derivado da
 * soma dos custos dos componentes — nunca digitado. Componente de kit é obrigatoriamente
 * {@link #SIMPLES}; kit dentro de kit é proibido por construção, não detectado por travessia.</p>
 *
 * <p>{@link #USO_SALAO} (EST-F055) é item de uso interno do salão — pinça, prato, filtro, carvão de
 * consumo da casa. Tem saldo, movimentação, ponto de reposição e alerta como um {@link #SIMPLES},
 * mas <b>não é vendido</b>: fica fora do PDV, do marketplace, das mesas e dos kits (os flags de
 * canal são forçados a {@code false} em {@link Product}), a venda recusa o SKU com
 * {@code PRODUCT_NOT_FOR_SALE}, e ele não entra no ranking nem nos produtos parados da análise
 * de vendas. Preço é opcional, como já era para qualquer produto.</p>
 */
public enum ProductType {
    SIMPLES,
    KIT,
    USO_SALAO
}
