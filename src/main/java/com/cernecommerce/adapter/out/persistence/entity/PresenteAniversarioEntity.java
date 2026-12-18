package com.cernecommerce.adapter.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Tabela {@code customer_birthday_gift} (V245). Como {@link ContatoClienteEntity}, só para o schema do perfil dev. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "customer_birthday_gift", uniqueConstraints = @UniqueConstraint(
        name = "uk_customer_birthday_gift_ano", columnNames = {"customer_id", "ano"}))
public class PresenteAniversarioEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(nullable = false)
    private Integer ano;

    @Column(name = "entry_id", nullable = false)
    private Long entryId;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;
}
