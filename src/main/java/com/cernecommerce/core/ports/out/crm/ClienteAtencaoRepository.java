package com.cernecommerce.core.ports.out.crm;

import com.cernecommerce.core.domain.model.crm.AtencaoResumo;
import com.cernecommerce.core.domain.model.crm.ClienteAtencao;
import com.cernecommerce.core.domain.model.crm.ClienteOcorrencia;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface ClienteAtencaoRepository {

    Optional<ClienteAtencao> findAtiva(Long customerId);

    /** Marcações já removidas, da mais nova para a mais antiga. */
    List<ClienteAtencao> findRemovidas(Long customerId);

    ClienteAtencao save(ClienteAtencao atencao);

    /** Da mais nova para a mais antiga. */
    List<ClienteOcorrencia> findOcorrencias(Long customerId);

    ClienteOcorrencia save(ClienteOcorrencia ocorrencia);

    /** Resumo por cliente, só dos que têm marcação ativa. Em lote: no máximo duas consultas. */
    Map<Long, AtencaoResumo> findResumos(Collection<Long> customerIds);

    /** Todos os clientes com marcação ativa. */
    Set<Long> findMarcados();

    /** Marcações ativas com revisão em {@code hoje} ou antes. */
    long countParaRevisar(LocalDate hoje);

    /** Apaga marcações e ocorrências (exclusão do perfil, LGPD). */
    void deleteAllByCustomerId(Long customerId);
}
