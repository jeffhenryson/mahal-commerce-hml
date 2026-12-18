package com.cernecommerce.core.ports.out.crm;

import com.cernecommerce.core.domain.model.crm.CalculadoraRetorno.Entrada;
import com.cernecommerce.core.domain.model.crm.CalculadoraRetorno.Retorno;
import com.cernecommerce.core.domain.model.crm.ContatoCliente;
import com.cernecommerce.core.domain.model.crm.ResultadoContatos;
import com.cernecommerce.core.domain.model.crm.UltimoContato;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface ContatoRepository {

    /**
     * Reserva a chave. Se outra transação a está gravando, espera por ela.
     *
     * @return false se a chave já foi usada
     */
    boolean abrirEnvio(String chave, String username, Instant agora);

    void fecharEnvio(String chave, ResultadoContatos resposta);

    Optional<ResultadoContatos> resposta(String chave);

    /** @return o id */
    Long inserir(ContatoCliente contato);

    Optional<ContatoCliente> buscar(Long id);

    void desfazer(Long id, Instant agora);

    /** A mensagem não saiu. */
    void remover(Long id);

    /** Até o fim da transação, na mesma trava do cashback: dois presentes simultâneos não passam juntos. */
    void travarCliente(Long customerId);

    boolean recebeuPresente(Long customerId, int ano);

    void registrarPresente(Long customerId, int ano, Long entryId, Instant agora);

    /** O presente foi estornado: o cliente pode receber outro no mesmo ano. */
    void liberarPresente(Long entryId);

    /** Os que valem, travados até o fim da transação. */
    List<ContatoCliente> travarDoCliente(Long customerId);

    List<Long> clientesContatadosDesde(Instant desde);

    /** Pedidos pagos, com o líquido. */
    List<Entrada> compras(Long customerId, Instant desde);

    /** Pagamentos de marcado que não foram estornados. */
    List<Entrada> pagamentosDeMarcado(Long customerId, Instant desde);

    /** Quem não está em {@code retornos} fica sem retorno. */
    void gravarRetornos(Collection<ContatoCliente> contatos, Map<Long, Retorno> retornos);

    /** Por cliente; quem nunca foi contatado fica de fora. */
    Map<Long, UltimoContato> ultimos(Collection<Long> customerIds);

    /** Exclusão do perfil. */
    void apagar(Long customerId);
}
