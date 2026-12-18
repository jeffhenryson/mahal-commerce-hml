package com.cernecommerce.core.domain.model.crm;

import java.math.BigDecimal;
import java.util.List;

/**
 * Os cartões da página de oportunidades (PROMPT_BACKEND_CRM_OPORTUNIDADES, B2).
 *
 * @param contadorMenu aniversariantes de hoje, {@code resgatar} e {@code primeira-compra}, cada pessoa uma vez e sem
 *                     quem foi contatado há pouco
 */
public record PainelOportunidades(long contadorMenu, List<CartaoOportunidade> cartoes, CadastroIncompleto cadastro) {

    /**
     * @param quantidade o {@code totalElements} da lista com a mesma oportunidade
     * @param valor      nulo em {@code aniversariantes} e {@code nunca-compraram}
     * @param clientes   os 3 primeiros da lista
     * @param retorno    dos contatos feitos no mês corrente, contando contatos e não pessoas
     */
    public record CartaoOportunidade(String oportunidade, long quantidade, BigDecimal valor,
            List<ClienteDoCartao> clientes, RetornoDoCartao retorno) {
    }

    public record ClienteDoCartao(Long id, String nome, String avatarUrl) {
    }

    public record RetornoDoCartao(long contatados, long voltaram, BigDecimal valor) {
    }

    public record CadastroIncompleto(long semAniversario, long nuncaCompraram, long duplicados, long semTelefone) {
    }

    /** Sem o cartão desta oportunidade. */
    public PainelOportunidades sem(Oportunidade oportunidade) {
        return new PainelOportunidades(contadorMenu, cartoes.stream()
                .filter(c -> !c.oportunidade().equals(oportunidade.codigo())).toList(), cadastro);
    }
}
