package com.cernecommerce.core.domain.model.estoque.caixa;

import com.cernecommerce.core.domain.exception.estoque.BoxNotClosedException;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StockBoxTest {

    private static final Instant T0 = Instant.parse("2026-12-01T12:00:00Z");
    private static final Instant T1 = Instant.parse("2026-12-02T12:00:00Z");

    @Test
    void fechada_nasceCheia() {
        StockBox b = StockBox.fechada("X", 1L, 12, 10L, 20L, T0);
        assertThat(b.status()).isEqualTo(StockBoxStatus.FECHADA);
        assertThat(b.remainingUnits()).isEqualTo(12);
        assertThat(b.entryMovementId()).isEqualTo(10L);
        assertThat(b.goodsReceiptId()).isEqualTo(20L);
        assertThat(b.receivedAt()).isEqualTo(T0);
        assertThat(b.ativa()).isTrue();
    }

    @Test
    void invariantes() {
        assertThatThrownBy(() -> StockBox.fechada("X", 1L, 0, null, null, T0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> StockBox.fechada(" ", 1L, 3, null, null, T0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> StockBox.fechada("X", null, 3, null, null, T0))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void abrir_gravaMotivoOperadorPedidoEMovimento() {
        StockBox b = StockBox.fechada("X", 1L, 12, null, null, T0).withCode("CX-0001")
                .abrir(BoxOpenReason.VENDA, "ana", 7L, 99L, T1);
        assertThat(b.status()).isEqualTo(StockBoxStatus.ABERTA);
        assertThat(b.remainingUnits()).isEqualTo(12);
        assertThat(b.openedAt()).isEqualTo(T1);
        assertThat(b.openedBy()).isEqualTo("ana");
        assertThat(b.openReason()).isEqualTo(BoxOpenReason.VENDA);
        assertThat(b.openOrderId()).isEqualTo(7L);
        assertThat(b.openMovementId()).isEqualTo(99L);
    }

    @Test
    void abrirCaixaQueNaoEstaFechada_409() {
        StockBox aberta = StockBox.fechada("X", 1L, 12, null, null, T0).withCode("CX-0001")
                .abrir(BoxOpenReason.MANUAL, "ana", null, null, T1);
        assertThatThrownBy(() -> aberta.abrir(BoxOpenReason.MANUAL, "ana", null, null, T1))
                .isInstanceOf(BoxNotClosedException.class)
                .hasMessageContaining("CX-0001");
    }

    @Test
    void consumirAteZerar_ficaVazia() {
        StockBox b = StockBox.fechada("X", 1L, 3, null, null, T0).abrir(BoxOpenReason.VENDA, "ana", null, null, T0);
        StockBox parcial = b.consumir(2, T1);
        assertThat(parcial.remainingUnits()).isEqualTo(1);
        assertThat(parcial.status()).isEqualTo(StockBoxStatus.ABERTA);

        StockBox vazia = parcial.consumir(1, T1);
        assertThat(vazia.remainingUnits()).isZero();
        assertThat(vazia.status()).isEqualTo(StockBoxStatus.VAZIA);
        assertThat(vazia.emptiedAt()).isEqualTo(T1);
        assertThat(vazia.ativa()).isFalse();
    }

    @Test
    void consumirAlemDoQueTem_ouFechada_eRecusado() {
        StockBox fechada = StockBox.fechada("X", 1L, 3, null, null, T0);
        assertThatThrownBy(() -> fechada.consumir(1, T1)).isInstanceOf(IllegalStateException.class);
        StockBox aberta = fechada.abrir(BoxOpenReason.VENDA, "ana", null, null, T0);
        assertThatThrownBy(() -> aberta.consumir(4, T1)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> aberta.consumir(0, T1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void desligarControle_esvaziaFechadaEAberta_comMotivo() {
        StockBox fechada = StockBox.fechada("X", 1L, 12, null, null, T0).desligarControle(T1);
        assertThat(fechada.status()).isEqualTo(StockBoxStatus.VAZIA);
        assertThat(fechada.remainingUnits()).isZero();
        assertThat(fechada.initialUnits()).isEqualTo(12);
        assertThat(fechada.closeReason()).isEqualTo(StockBox.CONTROLE_DESLIGADO);
        assertThat(fechada.emptiedAt()).isEqualTo(T1);

        StockBox aberta = StockBox.fechada("X", 1L, 12, null, null, T0)
                .abrir(BoxOpenReason.VENDA, "ana", null, null, T0).consumir(5, T0).desligarControle(T1);
        assertThat(aberta.status()).isEqualTo(StockBoxStatus.VAZIA);
        assertThat(aberta.closeReason()).isEqualTo(StockBox.CONTROLE_DESLIGADO);
    }

    @Test
    void naoAceitaFechadaPelaMetadeNemVaziaComUnidades() {
        assertThatThrownBy(() -> new StockBox(1L, "X", 1L, "CX-0001", 12, 5, StockBoxStatus.FECHADA, null, null, null,
                T0, null, null, null, null, null, null, null, null, null, 0L))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new StockBox(1L, "X", 1L, "CX-0001", 12, 5, StockBoxStatus.VAZIA, null, null, null,
                T0, null, null, null, null, null, null, null, null, null, 0L))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void codigoDoId_temNoMinimoQuatroDigitos() {
        assertThat(StockBox.codigo(142L)).isEqualTo("CX-0142");
        assertThat(StockBox.codigo(12345L)).isEqualTo("CX-12345");
    }

    @Test
    void perderNaContagem_eCriadaPelaContagem() {
        StockBox fechada = StockBox.fechada("PAPEL", 1L, 12, 5L, null, Instant.parse("2026-12-01T10:00:00Z"))
                .withId(3L);
        Instant t = Instant.parse("2026-12-09T15:00:00Z");
        StockBox perdida = fechada.perder(7L, t);
        assertThat(perdida.status()).isEqualTo(StockBoxStatus.PERDIDA);
        assertThat(perdida.lostCountId()).isEqualTo(7L);
        assertThat(perdida.lostAt()).isEqualTo(t);
        assertThat(perdida.ativa()).isFalse();
        assertThatThrownBy(() -> perdida.perder(7L, t)).isInstanceOf(BoxNotClosedException.class);

        StockBox nova = StockBox.daContagem("PAPEL", 1L, 12, 7L, t);
        assertThat(nova.status()).isEqualTo(StockBoxStatus.FECHADA);
        assertThat(nova.stockCountId()).isEqualTo(7L);
        assertThat(nova.remainingUnits()).isEqualTo(12);
    }
}
