package com.cernecommerce.core.ports.out.estoque;

import com.cernecommerce.core.domain.model.estoque.contagem.ItemContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.Perdas;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.List;

/** Leituras das perdas (fatia D). Nada é gravado: tudo sai da contagem, da foto, das caixas e das sessões do caixa. */
public interface PerdasRepository {

    /**
     * Itens APROVADO com diferença para menos e motivo diferente de {@code ERRO_CONTAGEM}, decididos no período.
     * {@code from}, {@code to} e {@code warehouseId} nulos não filtram.
     */
    List<ItemAprovado> aprovadosComFalta(Instant from, Instant to, Long warehouseId);

    /** Custo e preço da foto dos SKUs destas contagens (no cigarro, um por nível). */
    List<PrecoNaContagem> precos(Collection<Long> countIds);

    /** Todas as vezes em que estes SKUs foram contados e aceitos, em qualquer depósito (balanço antigo incluído). */
    List<ContagemDoSku> contagensDe(Collection<String> skus);

    /** Sessões do caixa que cruzam o intervalo. */
    List<Perdas.Sessao> sessoes(Instant de, Instant ate);

    /** Caixas PERDIDA no período; {@code productName} vem como o SKU e é preenchido pelo service. */
    List<Perdas.CaixaPerdida> caixasPerdidas(Instant from, Instant to, Long warehouseId);

    record ItemAprovado(Long countId, Long warehouseId, ItemContagem item) {
    }

    record PrecoNaContagem(Long countId, String sku, BigDecimal unitCost, BigDecimal salePrice) {
    }

    record ContagemDoSku(Long countId, Long warehouseId, String sku, Instant at) {
    }
}
