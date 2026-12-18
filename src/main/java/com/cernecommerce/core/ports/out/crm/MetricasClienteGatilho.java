package com.cernecommerce.core.ports.out.crm;

/**
 * Avisa que algo que muda as métricas do cliente ou o retorno dos contatos dele foi gravado. O recálculo sai depois do commit, fora da requisição, e
 * uma falha nele não chega a quem chamou.
 */
public interface MetricasClienteGatilho {

    /** @param customerId nulo é ignorado (venda sem cliente) */
    void mudou(Long customerId);
}
