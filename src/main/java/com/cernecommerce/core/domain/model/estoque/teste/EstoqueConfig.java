package com.cernecommerce.core.domain.model.estoque.teste;

import com.cernecommerce.core.domain.exception.estoque.InvalidProdutoTesteException;

/**
 * Configuração do estoque da loja inteira ({@code estoque_config}, uma linha, V222). Por enquanto só as chaves
 * dos produtos em teste.
 *
 * @param testePrazoDias       prazo padrão de um teste novo
 * @param testeAprovarPercent  % do lote vendido no prazo a partir do qual sugere Aprovar
 * @param testeReprovarPercent abaixo deste %, sugere Reprovar
 * @param reposicaoSemanas     prazo de reposição do fornecedor (estoque mínimo sugerido = ritmo × semanas)
 * @param recompraSemanas      cobertura da recompra sugerida, em semanas
 * @param caixaParadaDias      caixa aberta sem venda do SKU há mais disto vira alerta (V224, {@code boxIdleDays})
 * @param recontagemAutomatica contagem cega: item que diverge do esperado é pedido de novo uma vez (V225,
 *                             {@code countAutoRecount})
 */
public record EstoqueConfig(int testePrazoDias, int testeAprovarPercent, int testeReprovarPercent,
        int reposicaoSemanas, int recompraSemanas, int caixaParadaDias, boolean recontagemAutomatica) {

    /** Sem a recontagem automática (antes da V225): fica ligada, o padrão. */
    public EstoqueConfig(int testePrazoDias, int testeAprovarPercent, int testeReprovarPercent, int reposicaoSemanas,
            int recompraSemanas, int caixaParadaDias) {
        this(testePrazoDias, testeAprovarPercent, testeReprovarPercent, reposicaoSemanas, recompraSemanas,
                caixaParadaDias, true);
    }

    /** Padrão de {@code caixaParadaDias} (V224). */
    public static final int CAIXA_PARADA_DIAS_PADRAO = 7;

    public static final EstoqueConfig PADRAO = new EstoqueConfig(30, 60, 20, 2, 4);

    /** Só as chaves dos produtos em teste (V222); a caixa parada fica no padrão. */
    public EstoqueConfig(int testePrazoDias, int testeAprovarPercent, int testeReprovarPercent, int reposicaoSemanas,
            int recompraSemanas) {
        this(testePrazoDias, testeAprovarPercent, testeReprovarPercent, reposicaoSemanas, recompraSemanas,
                CAIXA_PARADA_DIAS_PADRAO);
    }

    /** Recusa a combinação inválida (400): {@code reprovar < aprovar}, percentuais 0–100, prazo e semanas ≥ 1. */
    public EstoqueConfig validar() {
        if (testePrazoDias < 1) {
            throw new InvalidProdutoTesteException("testePrazoDias", "deve ser pelo menos 1");
        }
        if (testeAprovarPercent < 0 || testeAprovarPercent > 100) {
            throw new InvalidProdutoTesteException("testeAprovarPercent", "deve estar entre 0 e 100");
        }
        if (testeReprovarPercent < 0 || testeReprovarPercent > 100) {
            throw new InvalidProdutoTesteException("testeReprovarPercent", "deve estar entre 0 e 100");
        }
        if (testeReprovarPercent >= testeAprovarPercent) {
            throw new InvalidProdutoTesteException("testeReprovarPercent", "deve ser menor que testeAprovarPercent");
        }
        if (reposicaoSemanas < 1) {
            throw new InvalidProdutoTesteException("reposicaoSemanas", "deve ser pelo menos 1");
        }
        if (recompraSemanas < 1) {
            throw new InvalidProdutoTesteException("recompraSemanas", "deve ser pelo menos 1");
        }
        if (caixaParadaDias < 1) {
            throw new InvalidProdutoTesteException("boxIdleDays", "deve ser pelo menos 1");
        }
        return this;
    }
}
