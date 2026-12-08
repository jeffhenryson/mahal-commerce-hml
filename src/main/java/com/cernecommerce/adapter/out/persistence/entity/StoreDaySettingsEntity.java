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

/** Virada do dia comercial da loja (V218). Uma linha só, {@code id = 1}. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "store_day_settings")
public class StoreDaySettingsEntity {

    public static final short ID = 1;

    @Id
    private Short id;

    @Column(name = "virada_dia", nullable = false)
    private LocalTime viradaDia;

    @Column(name = "updated_by", length = 80)
    private String updatedBy;

    @Column(name = "updated_at")
    private Instant updatedAt;
}
