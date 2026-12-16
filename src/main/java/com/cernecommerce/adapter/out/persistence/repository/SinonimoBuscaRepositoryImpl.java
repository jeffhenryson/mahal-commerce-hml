package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.SearchSynonymEntity;
import com.cernecommerce.core.domain.model.estoque.busca.SinonimoBusca;
import com.cernecommerce.core.ports.out.estoque.SinonimoBuscaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
@Transactional
public class SinonimoBuscaRepositoryImpl implements SinonimoBuscaRepository {

    private final SearchSynonymJpaRepository jpaRepository;

    public SinonimoBuscaRepositoryImpl(SearchSynonymJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SinonimoBusca> findAll() {
        return jpaRepository.findAllByOrderByTermoNormAsc().stream().map(SinonimoBuscaRepositoryImpl::toDomain)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SinonimoBusca> findById(Long id) {
        return jpaRepository.findById(id).map(SinonimoBuscaRepositoryImpl::toDomain);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<SinonimoBusca> findByTermoNorm(String termoNorm) {
        return jpaRepository.findByTermoNorm(termoNorm).map(SinonimoBuscaRepositoryImpl::toDomain);
    }

    @Override
    public SinonimoBusca save(SinonimoBusca s) {
        SearchSynonymEntity e = s.id() == null ? new SearchSynonymEntity()
                : jpaRepository.findById(s.id()).orElseGet(SearchSynonymEntity::new);
        e.setTermo(s.termo());
        e.setTermoNorm(s.termoNorm());
        e.getExpandePara().clear();
        e.getExpandePara().addAll(s.expandePara());
        e.setCreatedBy(s.criadoPor());
        e.setCreatedAt(s.criadoEm());
        e.setUpdatedAt(s.atualizadoEm());
        return toDomain(jpaRepository.saveAndFlush(e));
    }

    @Override
    public void deleteById(Long id) {
        jpaRepository.deleteById(id);
        jpaRepository.flush();
    }

    @Override
    @Transactional(readOnly = true)
    public Map<String, List<String>> expansoes(Collection<String> termosNorm) {
        Map<String, List<String>> out = new LinkedHashMap<>();
        if (termosNorm == null || termosNorm.isEmpty()) {
            return out;
        }
        for (Object[] par : jpaRepository.expansoes(termosNorm)) {
            out.computeIfAbsent((String) par[0], k -> new ArrayList<>()).add((String) par[1]);
        }
        return out;
    }

    private static SinonimoBusca toDomain(SearchSynonymEntity e) {
        return new SinonimoBusca(e.getId(), e.getTermo(), e.getTermoNorm(), List.copyOf(e.getExpandePara()),
                e.getCreatedBy(), e.getCreatedAt(), e.getUpdatedAt());
    }
}
