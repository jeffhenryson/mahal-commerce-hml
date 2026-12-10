package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.ClienteAtencaoEntity;
import com.cernecommerce.adapter.out.persistence.entity.ClienteOcorrenciaEntity;
import com.cernecommerce.core.domain.model.crm.AtencaoResumo;
import com.cernecommerce.core.domain.model.crm.ClienteAtencao;
import com.cernecommerce.core.domain.model.crm.ClienteOcorrencia;
import com.cernecommerce.core.ports.out.crm.ClienteAtencaoRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Repository
@Transactional
public class ClienteAtencaoRepositoryImpl implements ClienteAtencaoRepository {

    private final ClienteAtencaoJpaRepository atencoes;
    private final ClienteOcorrenciaJpaRepository ocorrencias;

    public ClienteAtencaoRepositoryImpl(ClienteAtencaoJpaRepository atencoes,
            ClienteOcorrenciaJpaRepository ocorrencias) {
        this.atencoes = atencoes;
        this.ocorrencias = ocorrencias;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ClienteAtencao> findAtiva(Long customerId) {
        return atencoes.findFirstByCustomerIdAndRemovidoEmIsNullOrderByIdDesc(customerId)
                .map(ClienteAtencaoRepositoryImpl::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClienteAtencao> findRemovidas(Long customerId) {
        return atencoes.findByCustomerIdAndRemovidoEmIsNotNullOrderByRemovidoEmDescIdDesc(customerId).stream()
                .map(ClienteAtencaoRepositoryImpl::toDomain).toList();
    }

    @Override
    public ClienteAtencao save(ClienteAtencao a) {
        ClienteAtencaoEntity e = new ClienteAtencaoEntity();
        e.setId(a.id());
        e.setCustomerId(a.customerId());
        e.setNivel(a.nivel());
        e.setMotivo(a.motivo());
        e.setDescricao(a.descricao());
        e.setOrientacao(a.orientacao());
        e.setRevisarEm(a.revisarEm());
        e.setMarcadoPor(a.marcadoPor());
        e.setMarcadoEm(a.marcadoEm());
        e.setRemovidoEm(a.removidoEm());
        e.setRemovidoPor(a.removidoPor());
        e.setMotivoRemocao(a.motivoRemocao());
        return toDomain(atencoes.save(e));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ClienteOcorrencia> findOcorrencias(Long customerId) {
        return ocorrencias.findByCustomerIdOrderByOcorridoEmDescIdDesc(customerId).stream()
                .map(ClienteAtencaoRepositoryImpl::toDomain).toList();
    }

    @Override
    public ClienteOcorrencia save(ClienteOcorrencia o) {
        ClienteOcorrenciaEntity e = new ClienteOcorrenciaEntity();
        e.setId(o.id());
        e.setCustomerId(o.customerId());
        e.setAtencaoId(o.atencaoId());
        e.setOcorridoEm(o.ocorridoEm());
        e.setDescricao(o.descricao());
        e.setProdutos(o.produtos());
        e.setValorEstimado(o.valorEstimado());
        e.setOrderId(o.orderId());
        e.setRegistradoPor(o.registradoPor());
        e.setRegistradoEm(o.registradoEm());
        return toDomain(ocorrencias.save(e));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, AtencaoResumo> findResumos(Collection<Long> customerIds) {
        List<ClienteAtencaoEntity> ativas = atencoes.findByCustomerIdInAndRemovidoEmIsNull(customerIds);
        // O caso comum é ninguém marcado: aí não há segunda consulta.
        if (ativas.isEmpty()) {
            return Map.of();
        }
        Map<Long, LocalDateTime> ultimas = new HashMap<>();
        ocorrencias.findUltimas(ativas.stream().map(ClienteAtencaoEntity::getCustomerId).toList())
                .forEach(r -> ultimas.put((Long) r[0], (LocalDateTime) r[1]));
        Map<Long, AtencaoResumo> resumos = new HashMap<>();
        ativas.forEach(a -> resumos.put(a.getCustomerId(),
                new AtencaoResumo(a.getNivel(), a.getOrientacao(), ultimas.get(a.getCustomerId()))));
        return resumos;
    }

    @Override
    @Transactional(readOnly = true)
    public Set<Long> findMarcados() {
        return atencoes.findMarcados();
    }

    @Override
    @Transactional(readOnly = true)
    public long countParaRevisar(LocalDate hoje) {
        return atencoes.countParaRevisar(hoje);
    }

    @Override
    public void deleteAllByCustomerId(Long customerId) {
        // As ocorrências apontam para a marcação: saem primeiro.
        ocorrencias.deleteAllByCustomerId(customerId);
        atencoes.deleteAllByCustomerId(customerId);
    }

    private static ClienteAtencao toDomain(ClienteAtencaoEntity e) {
        return new ClienteAtencao(e.getId(), e.getCustomerId(), e.getNivel(), e.getMotivo(), e.getDescricao(),
                e.getOrientacao(), e.getRevisarEm(), e.getMarcadoPor(), e.getMarcadoEm(), e.getRemovidoEm(),
                e.getRemovidoPor(), e.getMotivoRemocao());
    }

    private static ClienteOcorrencia toDomain(ClienteOcorrenciaEntity e) {
        return new ClienteOcorrencia(e.getId(), e.getCustomerId(), e.getAtencaoId(), e.getOcorridoEm(),
                e.getDescricao(), e.getProdutos(), e.getValorEstimado(), e.getOrderId(), e.getRegistradoPor(),
                e.getRegistradoEm());
    }
}
