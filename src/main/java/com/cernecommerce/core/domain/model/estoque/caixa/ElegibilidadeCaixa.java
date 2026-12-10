package com.cernecommerce.core.domain.model.estoque.caixa;

import com.cernecommerce.core.domain.model.estoque.Product;

import java.util.Optional;

/** Quem pode ligar "Controlar por caixas" (PROMPT_BACKEND_CAIXAS_CONTAGEM §1.1). */
public final class ElegibilidadeCaixa {

    private ElegibilidadeCaixa() {
    }

    /** O primeiro bloqueio, na ordem do enum; vazio quando o SKU pode ser controlado por caixas. */
    public static Optional<BoxControlBlock> bloqueio(boolean cigarro, boolean kit, boolean soEstrutura,
            boolean sessao, boolean lote) {
        if (cigarro) {
            return Optional.of(BoxControlBlock.CIGARRO);
        }
        if (kit) {
            return Optional.of(BoxControlBlock.KIT);
        }
        if (soEstrutura) {
            return Optional.of(BoxControlBlock.SO_ESTRUTURA);
        }
        if (sessao) {
            return Optional.of(BoxControlBlock.SESSAO);
        }
        return lote ? Optional.of(BoxControlBlock.LOTE) : Optional.empty();
    }

    /**
     * @param sku       o SKU do interruptor: o da base ou o de uma variação de {@code produto}
     * @param cigarro   o SKU está numa embalagem ({@code SkuPackaging}) ou o produto é da categoria cigarro
     */
    public static Optional<BoxControlBlock> bloqueio(Product produto, String sku, boolean cigarro) {
        return bloqueio(cigarro, produto.isKit(), !produto.isSellable(sku), produto.sessionProduct(),
                produto.lotTracked());
    }
}
