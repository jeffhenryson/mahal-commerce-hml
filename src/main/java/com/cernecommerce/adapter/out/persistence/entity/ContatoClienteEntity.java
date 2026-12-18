package com.cernecommerce.adapter.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

/** Tabela {@code customer_contact} (V244). Lida e gravada por {@code ContatoJdbc}; existe para o schema do perfil dev. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "customer_contact")
public class ContatoClienteEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(length = 30)
    private String oportunidade;

    @Column(nullable = false, length = 20)
    private String canal;

    @Column(name = "enviado_por", length = 120)
    private String enviadoPor;

    @Column(name = "enviado_em", nullable = false)
    private Instant enviadoEm;

    @Column(name = "retorno_ate", nullable = false)
    private Instant retornoAte;

    @Column(name = "desfeito_em")
    private Instant desfeitoEm;

    @Column(name = "voltou_em")
    private Instant voltouEm;

    @Column(name = "pedido_retorno_id")
    private Long pedidoRetornoId;

    @Column(name = "valor_retorno", precision = 14, scale = 2)
    private BigDecimal valorRetorno;

    /** V245. */
    @Column(name = "presente_entry_id")
    private Long presenteEntryId;
}
