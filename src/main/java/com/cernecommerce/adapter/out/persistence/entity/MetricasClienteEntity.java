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
import java.time.LocalDate;

/** V242. Só dá a tabela ao schema do perfil dev: leitura e escrita são do {@code MetricasClienteJdbc}. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "customer_metrics")
public class MetricasClienteEntity {

    @Id
    @Column(name = "customer_id")
    private Long customerId;

    @Column(name = "primeira_compra_em")
    private Instant primeiraCompraEm;

    @Column(name = "primeiro_pedido_valor", precision = 14, scale = 2)
    private BigDecimal primeiroPedidoValor;

    @Column(name = "ultima_compra_em")
    private Instant ultimaCompraEm;

    @Column(name = "pedidos_12m", nullable = false)
    private Integer pedidos12m;

    @Column(name = "gasto_12m", nullable = false, precision = 14, scale = 2)
    private BigDecimal gasto12m;

    @Column(name = "gasto_90d", nullable = false, precision = 14, scale = 2)
    private BigDecimal gasto90d;

    @Column(name = "ticket_medio", nullable = false, precision = 14, scale = 2)
    private BigDecimal ticketMedio;

    @Column(name = "intervalo_mediano_dias")
    private Integer intervaloMedianoDias;

    @Column(name = "proxima_compra_esperada")
    private LocalDate proximaCompraEsperada;

    @Column(name = "nota_r")
    private Integer notaR;

    @Column(name = "nota_f")
    private Integer notaF;

    @Column(name = "nota_m")
    private Integer notaM;

    @Column(name = "segmento_rfm", nullable = false, length = 20)
    private String segmentoRfm;

    @Column(name = "segmento_desde", nullable = false)
    private LocalDate segmentoDesde;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
