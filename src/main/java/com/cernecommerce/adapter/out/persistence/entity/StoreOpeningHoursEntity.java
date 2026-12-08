package com.cernecommerce.adapter.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalTime;

/** Semana padrão da loja física (V215): uma linha por dia, 1 = segunda … 7 = domingo. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "store_opening_hours")
public class StoreOpeningHoursEntity {

    @Id
    @Column(name = "dia_semana")
    private Short diaSemana;

    @Column(nullable = false)
    private boolean aberto;

    private LocalTime abre;

    private LocalTime fecha;

    @Column(name = "updated_by", nullable = false, length = 80)
    private String updatedBy;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
