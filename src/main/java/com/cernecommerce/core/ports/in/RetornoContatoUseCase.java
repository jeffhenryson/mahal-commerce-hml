package com.cernecommerce.core.ports.in;

/** O resultado dos contatos. Separado de {@link ContatoUseCase} porque os repositórios de pedido dependem dele. */
public interface RetornoContatoUseCase {

    /** Refaz do zero os retornos do cliente, a partir dos pedidos e pagamentos. Pode repetir sem efeito. */
    void recalcular(Long customerId);

    /** Corrige o que um recálculo perdido deixou para trás. */
    int recalcularRecentes();

    /** Uma automação de marketing chegou ao cliente. */
    void registrarAutomacao(Long customerId);
}
