package com.cernecommerce.adapter.out.persistence.entity;

import com.cernecommerce.core.domain.model.crm.MotivoAtencao;
import com.cernecommerce.core.domain.model.crm.NivelAtencao;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "cliente_atencao")
public class ClienteAtencaoEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "customer_id", nullable = false)
    private Long customerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private NivelAtencao nivel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private MotivoAtencao motivo;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String descricao;

    @Column(length = 280)
    private String orientacao;

    @Column(name = "revisar_em")
    private LocalDate revisarEm;

    @Column(name = "marcado_por", nullable = false, length = 120)
    private String marcadoPor;

    @Column(name = "marcado_em", nullable = false)
    private Instant marcadoEm;

    /** Nulo = marcação ativa. */
    @Column(name = "removido_em")
    private Instant removidoEm;

    @Column(name = "removido_por", length = 120)
    private String removidoPor;

    @Column(name = "motivo_remocao", columnDefinition = "TEXT")
    private String motivoRemocao;
}
