package com.cernecommerce.adapter.out.persistence.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Configuração do estoque da loja, linha única id = 1 (V222). */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "estoque_config")
public class EstoqueConfigEntity {

    public static final short SINGLETON_ID = 1;

    @Id
    private Short id;

    @Column(name = "teste_prazo_dias", nullable = false)
    private int testePrazoDias;

    @Column(name = "teste_aprovar_percent", nullable = false)
    private int testeAprovarPercent;

    @Column(name = "teste_reprovar_percent", nullable = false)
    private int testeReprovarPercent;

    @Column(name = "reposicao_semanas", nullable = false)
    private int reposicaoSemanas;

    @Column(name = "recompra_semanas", nullable = false)
    private int recompraSemanas;

    /** V224 — caixa aberta sem venda há mais disto vira alerta ({@code boxIdleDays}). */
    @Column(name = "caixa_parada_dias", nullable = false)
    @org.hibernate.annotations.ColumnDefault("7")
    private int caixaParadaDias = 7;

    /** V225 — contagem cega: item que diverge do esperado é pedido de novo uma vez ({@code countAutoRecount}). */
    @Column(name = "count_auto_recount", nullable = false)
    @org.hibernate.annotations.ColumnDefault("true")
    private boolean recontagemAutomatica = true;

    @Column(name = "updated_at")
    private Instant updatedAt;

    @Column(name = "updated_by", length = 100)
    private String updatedBy;
}
