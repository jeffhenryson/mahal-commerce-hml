package com.cernecommerce.core.ports.out.crm;

import com.cernecommerce.core.domain.model.crm.QuantidadesCliente;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** O que a mescla de clientes precisa do banco. Tudo roda na transação de quem chama. */
public interface MesclaClientesRepository {

    /** Trava as duas linhas até o fim da transação, sempre na mesma ordem (id), para não dar deadlock. */
    void travar(Long um, Long outro);

    /** Há usuário (do app ou operador) ligado a este cliente. */
    boolean temConta(Long customerId);

    QuantidadesCliente contar(Long customerId);

    /**
     * Passa para o destino tudo o que aponta para a origem. Tag que o destino já tem, limite de crédito e carrinho da
     * origem são apagados. A atenção ativa precisa chegar resolvida: no máximo uma ativa entre os dois.
     *
     * @return tabela → ids tocados; tabela sem nada não aparece
     */
    Map<String, List<Long>> mover(Long origemId, Long destinoId);

    /** Grava o ponteiro na origem já anonimizada, reaponta quem apontava para ela e registra a mescla. */
    void registrar(Long origemId, Long destinoId, String motivo, Map<String, List<Long>> movidos, String username,
            Instant agora);
}
