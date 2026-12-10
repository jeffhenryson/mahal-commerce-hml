package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.crm.AtencaoDetalhe;
import com.cernecommerce.core.domain.model.crm.AtencaoResumo;
import com.cernecommerce.core.domain.model.crm.MotivoAtencao;
import com.cernecommerce.core.domain.model.crm.NivelAtencao;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Map;
import java.util.Set;

/** Clientes "de olho": marcação interna de atenção. Nada daqui pode chegar a uma rota do cliente. */
public interface ClienteAtencaoUseCase {

    /** @param revisarEm nulo: hoje + 90 dias ao criar; mantém a data atual ao editar */
    record Marcacao(NivelAtencao nivel, MotivoAtencao motivo, String descricao, String orientacao,
            LocalDate revisarEm) {
    }

    /** @param novoNivel só sobe o nível; igual ou menor que o atual é ignorado */
    record NovaOcorrencia(LocalDateTime ocorridoEm, String descricao, String produtos, BigDecimal valorEstimado,
            Long orderId, NivelAtencao novoNivel) {
    }

    /** O detalhe depois da mudança, com o nível de antes e o de depois para a auditoria (nulo = sem marcação). */
    record Alteracao(AtencaoDetalhe detalhe, NivelAtencao nivelAntes, NivelAtencao nivelDepois) {
    }

    AtencaoDetalhe detalhe(Long customerId);

    /** Cria a marcação ou altera a ativa. */
    Alteracao marcar(Long customerId, Marcacao marcacao, String username);

    /** Registra o fato. Sem marcação ativa, cria uma. */
    Alteracao registrarOcorrencia(Long customerId, NovaOcorrencia ocorrencia, String username);

    /** Encerra a marcação ativa; as ocorrências ficam. */
    Alteracao remover(Long customerId, String motivo, String username);

    /** Resumo dos clientes marcados entre os ids dados; quem não está marcado não aparece. Aceita ids nulos. */
    Map<Long, AtencaoResumo> resumos(Collection<Long> customerIds);

    /** O "Marcar" está bloqueado para este cliente? (CONFIRMADO e {@code crm.atencao.bloquear-fiado-confirmado}) */
    boolean bloqueiaFiado(Long customerId);

    /** Clientes fora de campanhas e automações de marketing; vazio com {@code crm.atencao.excluir-de-campanhas} desligado. */
    Set<Long> foraDeCampanhas();

    /** Marcações ativas com a revisão vencida. */
    long paraRevisar();

    /** Apaga marcações e ocorrências do cliente: parte da exclusão do perfil (LGPD). */
    void apagarDoCliente(Long customerId);
}
