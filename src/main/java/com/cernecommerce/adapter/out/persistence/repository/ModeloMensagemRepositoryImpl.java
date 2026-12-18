package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.ModeloMensagemEntity;
import com.cernecommerce.core.domain.model.crm.ModeloMensagem;
import com.cernecommerce.core.ports.out.crm.ModeloMensagemRepository;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Repository
@Transactional
public class ModeloMensagemRepositoryImpl implements ModeloMensagemRepository {

    private final ModeloMensagemJpaRepository jpaRepository;

    public ModeloMensagemRepositoryImpl(ModeloMensagemJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ModeloMensagem> listar() {
        return jpaRepository.findAllByOrderByOportunidade().stream().map(e -> new ModeloMensagem(e.getOportunidade(),
                e.getTexto(), e.getTemplateMeta(), e.getTemplateIdioma())).toList();
    }

    @Override
    public void salvar(ModeloMensagem modelo, String username, Instant agora) {
        ModeloMensagemEntity e = new ModeloMensagemEntity();
        e.setOportunidade(modelo.oportunidade());
        e.setTexto(modelo.texto());
        e.setTemplateMeta(modelo.templateMeta());
        e.setTemplateIdioma(modelo.templateIdioma());
        e.setAtualizadoPor(username);
        e.setAtualizadoEm(agora);
        jpaRepository.save(e);
    }
}
