package com.cernecommerce.adapter.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Tabela {@code crm_oportunidade_modelo} (V245). */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "crm_oportunidade_modelo")
public class ModeloMensagemEntity {

    @Id
    @Column(length = 30)
    private String oportunidade;

    @Column(nullable = false, length = 1000)
    private String texto;

    @Column(name = "template_meta", length = 512)
    private String templateMeta;

    @Column(name = "template_idioma", nullable = false, length = 10)
    private String templateIdioma;

    @Column(name = "atualizado_por", nullable = false, length = 120)
    private String atualizadoPor;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;
}
