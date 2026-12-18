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

/** V242. Só dá a tabela ao schema do perfil dev: leitura e escrita são do {@code MetricasClienteJdbc}. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "customer_segment_history",
        uniqueConstraints = @UniqueConstraint(name = "ux_customer_segment_history", columnNames = {"customer_id", "mes"}))
public class HistoricoSegmentoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Column(nullable = false, length = 7)
    private String mes;

    @Column(nullable = false, length = 20)
    private String segmento;
}
