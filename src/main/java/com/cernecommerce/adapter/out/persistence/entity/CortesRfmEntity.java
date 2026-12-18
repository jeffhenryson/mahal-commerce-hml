package com.cernecommerce.adapter.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;


/** V242, uma linha só. Só dá a tabela ao schema do perfil dev: leitura e escrita são do {@code MetricasClienteJdbc}. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "customer_rfm_cortes")
public class CortesRfmEntity {

    @Id
    private Integer id;

    @Column(precision = 14, scale = 2)
    private BigDecimal r1;

    @Column(precision = 14, scale = 2)
    private BigDecimal r2;

    @Column(precision = 14, scale = 2)
    private BigDecimal r3;

    @Column(precision = 14, scale = 2)
    private BigDecimal r4;

    @Column(precision = 14, scale = 2)
    private BigDecimal f1;

    @Column(precision = 14, scale = 2)
    private BigDecimal f2;

    @Column(precision = 14, scale = 2)
    private BigDecimal f3;

    @Column(precision = 14, scale = 2)
    private BigDecimal f4;

    @Column(precision = 14, scale = 2)
    private BigDecimal m1;

    @Column(precision = 14, scale = 2)
    private BigDecimal m2;

    @Column(precision = 14, scale = 2)
    private BigDecimal m3;

    @Column(precision = 14, scale = 2)
    private BigDecimal m4;

    @Column(name = "ticket_medio_loja", nullable = false, precision = 14, scale = 2)
    private BigDecimal ticketMedioLoja;

    @Column(name = "calculado_em", nullable = false)
    private Instant calculadoEm;
}
