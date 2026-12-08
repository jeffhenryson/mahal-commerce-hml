package com.cernecommerce.adapter.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

/** Dia em que a loja física não abre, por cima da semana padrão (V215). */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "store_closed_day")
public class StoreClosedDayEntity {

    @Id
    private LocalDate dia;

    @Column(length = 120)
    private String motivo;

    @Column(name = "created_by", nullable = false, length = 80)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;
}
