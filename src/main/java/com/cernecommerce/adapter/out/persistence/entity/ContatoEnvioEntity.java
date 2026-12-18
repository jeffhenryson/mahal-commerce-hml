package com.cernecommerce.adapter.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Tabela {@code customer_contact_envio} (V244). Como {@link ContatoClienteEntity}, só para o schema do perfil dev. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "customer_contact_envio")
public class ContatoEnvioEntity {

    @Id
    @Column(length = 64)
    private String chave;

    @Column(name = "enviado_por", nullable = false, length = 120)
    private String enviadoPor;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    /** JSON de {@code ResultadoContatos}. */
    @Column(columnDefinition = "TEXT")
    private String resposta;
}
