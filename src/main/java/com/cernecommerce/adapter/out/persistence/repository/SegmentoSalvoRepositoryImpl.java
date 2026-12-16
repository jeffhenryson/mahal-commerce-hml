package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.SegmentoSalvoEntity;
import com.cernecommerce.core.domain.model.crm.SegmentoSalvo;
import com.cernecommerce.core.ports.out.crm.SegmentoSalvoRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@Transactional
public class SegmentoSalvoRepositoryImpl implements SegmentoSalvoRepository {

    // Estático, como em CampaignAutomationRepositoryImpl.
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final SegmentoSalvoJpaRepository jpa;

    public SegmentoSalvoRepositoryImpl(SegmentoSalvoJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SegmentoSalvo> findAll() {
        return jpa.findAll().stream().map(SegmentoSalvoRepositoryImpl::toDomain)
                .sorted(Comparator.comparing(SegmentoSalvo::nome, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SegmentoSalvo> findById(Long id) {
        return jpa.findById(id).map(SegmentoSalvoRepositoryImpl::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SegmentoSalvo> findByNome(String nome) {
        return jpa.findFirstByNomeIgnoreCase(nome).map(SegmentoSalvoRepositoryImpl::toDomain);
    }

    @Override
    public SegmentoSalvo save(SegmentoSalvo s) {
        SegmentoSalvoEntity e = new SegmentoSalvoEntity();
        e.setId(s.id());
        e.setNome(s.nome());
        e.setDescricao(s.descricao());
        e.setCreatedBy(s.criadoPor());
        e.setCreatedAt(s.criadoEm());
        e.setUpdatedAt(s.atualizadoEm());
        try {
            e.setCriterios(MAPPER.writeValueAsString(s.criterios()));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("criterios do segmento", ex);
        }
        return toDomain(jpa.save(e));
    }

    @Override
    public void deleteById(Long id) {
        jpa.deleteById(id);
    }

    private static SegmentoSalvo toDomain(SegmentoSalvoEntity e) {
        try {
            return new SegmentoSalvo(e.getId(), e.getNome(), e.getDescricao(),
                    MAPPER.readValue(e.getCriterios(), new TypeReference<Map<String, List<String>>>() { }),
                    e.getCreatedBy(), e.getCreatedAt(), e.getUpdatedAt());
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("criterios do segmento " + e.getId(), ex);
        }
    }
}
