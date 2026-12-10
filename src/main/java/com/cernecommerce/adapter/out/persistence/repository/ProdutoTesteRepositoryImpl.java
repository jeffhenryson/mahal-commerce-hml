package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.ProdutoTesteEntity;
import com.cernecommerce.core.domain.model.estoque.teste.AcaoReprovado;
import com.cernecommerce.core.domain.model.estoque.teste.ProdutoTeste;
import com.cernecommerce.core.domain.model.estoque.teste.TesteMetricas;
import com.cernecommerce.core.domain.model.estoque.teste.TesteStatus;
import com.cernecommerce.core.domain.model.estoque.teste.TesteVeredito;
import com.cernecommerce.core.ports.out.estoque.ProdutoTesteRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public class ProdutoTesteRepositoryImpl implements ProdutoTesteRepository {

    private static final Logger log = LoggerFactory.getLogger(ProdutoTesteRepositoryImpl.class);

    /** Snapshot das métricas em JSON: datas em ISO, para continuar legível no banco. */
    static final ObjectMapper JSON = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    private final ProdutoTesteJpaRepository jpa;

    public ProdutoTesteRepositoryImpl(ProdutoTesteJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public ProdutoTeste save(ProdutoTeste teste) {
        ProdutoTesteEntity e = teste.id() == null ? new ProdutoTesteEntity()
                : jpa.findById(teste.id()).orElseGet(ProdutoTesteEntity::new);
        e.setProductId(teste.productId());
        e.setSku(teste.sku());
        e.setInicioEm(teste.inicioEm());
        e.setPrazoDias(teste.prazoDias());
        e.setEstendidoDias(teste.estendidoDias());
        e.setFimPrevistoEm(teste.fimPrevistoEm());
        e.setLoteFechadoEm(teste.loteFechadoEm());
        e.setCongeladoEm(teste.congeladoEm());
        e.setQuantidadeLote(teste.quantidadeLote());
        e.setStatus(teste.status().name());
        e.setVereditoSugerido(teste.vereditoSugerido() == null ? null : teste.vereditoSugerido().name());
        e.setVeredito(teste.veredito() == null ? null : teste.veredito().name());
        e.setAcaoReprovado(teste.acaoReprovado() == null ? null : teste.acaoReprovado().name());
        e.setDecididoPor(teste.decididoPor());
        e.setDecididoEm(teste.decididoEm());
        e.setObservacao(teste.observacao());
        e.setMetricasSnapshot(paraJson(teste.metricasSnapshot()));
        e.setDesativarAoZerarPendente(teste.desativarAoZerarPendente());
        e.setCreatedAt(teste.createdAt() != null ? teste.createdAt() : java.time.Instant.now());
        return toDomain(jpa.saveAndFlush(e));
    }

    @Override
    public Optional<ProdutoTeste> findAbertoByProductId(Long productId) {
        return jpa.findAberto(productId).map(this::toDomain);
    }

    @Override
    public List<ProdutoTeste> findAbertos() {
        return jpa.findAbertos().stream().map(this::toDomain).toList();
    }

    @Override
    public List<ProdutoTeste> findEncerrados(int limite) {
        return jpa.findEncerrados(PageRequest.of(0, Math.max(1, limite))).stream().map(this::toDomain).toList();
    }

    @Override
    public long countEncerrados() {
        return jpa.countEncerrados();
    }

    @Override
    public List<ProdutoTeste> findHistorico(Long productId) {
        return jpa.findHistorico(productId).stream().map(this::toDomain).toList();
    }

    @Override
    public List<ProdutoTeste> findDesativarPendentes(Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return List.of();
        }
        return jpa.findDesativarPendentes(productIds).stream().map(this::toDomain).toList();
    }

    @Override
    public java.util.Set<String> skusMonitorados() {
        return new java.util.HashSet<>(jpa.findSkusMonitorados());
    }

    @Override
    public void delete(Long id) {
        jpa.deleteById(id);
        jpa.flush();
    }

    private ProdutoTeste toDomain(ProdutoTesteEntity e) {
        return new ProdutoTeste(e.getId(), e.getProductId(), e.getSku(), e.getInicioEm(), e.getPrazoDias(),
                e.getEstendidoDias(), e.getFimPrevistoEm(), e.getLoteFechadoEm(), e.getCongeladoEm(),
                e.getQuantidadeLote(), TesteStatus.valueOf(e.getStatus()),
                e.getVereditoSugerido() == null ? null : TesteVeredito.valueOf(e.getVereditoSugerido()),
                e.getVeredito() == null ? null : TesteVeredito.valueOf(e.getVeredito()),
                e.getAcaoReprovado() == null ? null : AcaoReprovado.valueOf(e.getAcaoReprovado()),
                e.getDecididoPor(), e.getDecididoEm(), e.getObservacao(), deJson(e.getId(), e.getMetricasSnapshot()),
                e.isDesativarAoZerarPendente(), e.getCreatedAt());
    }

    static String paraJson(TesteMetricas metricas) {
        if (metricas == null) {
            return null;
        }
        try {
            return JSON.writeValueAsString(metricas);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Não foi possível gravar as métricas do teste", ex);
        }
    }

    private static TesteMetricas deJson(Long id, String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        try {
            return JSON.readValue(json, TesteMetricas.class);
        } catch (JsonProcessingException ex) {
            log.error("produto_teste.snapshot.invalido id={} erro={}", id, ex.getMessage());
            return null;
        }
    }
}
