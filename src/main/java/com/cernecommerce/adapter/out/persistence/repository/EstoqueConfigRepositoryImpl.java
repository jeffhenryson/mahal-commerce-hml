package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.EstoqueConfigEntity;
import com.cernecommerce.core.domain.model.estoque.teste.EstoqueConfig;
import com.cernecommerce.core.ports.out.estoque.EstoqueConfigRepository;
import org.springframework.stereotype.Repository;

import java.time.Instant;

@Repository
public class EstoqueConfigRepositoryImpl implements EstoqueConfigRepository {

    private final EstoqueConfigJpaRepository jpa;

    public EstoqueConfigRepositoryImpl(EstoqueConfigJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public EstoqueConfig get() {
        return jpa.findById(EstoqueConfigEntity.SINGLETON_ID)
                .map(e -> new EstoqueConfig(e.getTestePrazoDias(), e.getTesteAprovarPercent(),
                        e.getTesteReprovarPercent(), e.getReposicaoSemanas(), e.getRecompraSemanas(),
                        e.getCaixaParadaDias(), e.isRecontagemAutomatica()))
                .orElse(EstoqueConfig.PADRAO);
    }

    @Override
    public EstoqueConfig save(EstoqueConfig config) {
        EstoqueConfigEntity e = jpa.findById(EstoqueConfigEntity.SINGLETON_ID).orElseGet(() -> {
            EstoqueConfigEntity nova = new EstoqueConfigEntity();
            nova.setId(EstoqueConfigEntity.SINGLETON_ID);
            return nova;
        });
        e.setTestePrazoDias(config.testePrazoDias());
        e.setTesteAprovarPercent(config.testeAprovarPercent());
        e.setTesteReprovarPercent(config.testeReprovarPercent());
        e.setReposicaoSemanas(config.reposicaoSemanas());
        e.setRecompraSemanas(config.recompraSemanas());
        e.setCaixaParadaDias(config.caixaParadaDias());
        e.setRecontagemAutomatica(config.recontagemAutomatica());
        e.setUpdatedAt(Instant.now());
        jpa.save(e);
        return get();
    }
}
