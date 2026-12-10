package com.cernecommerce.core.domain.model.estoque.caixa;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ConsumoCaixasTest {

    private static final Instant D1 = Instant.parse("2026-12-01T12:00:00Z");
    private static final Instant D2 = Instant.parse("2026-12-02T12:00:00Z");
    private static final Instant D3 = Instant.parse("2026-12-03T12:00:00Z");
    private static final Instant AGORA = Instant.parse("2026-12-09T12:00:00Z");
    private static final ConsumoCaixas.Abertura VENDA =
            new ConsumoCaixas.Abertura(BoxOpenReason.VENDA, "ana", 7L, 99L, AGORA);

    private static StockBox fechada(long id, int unidades, Instant recebida) {
        return StockBox.fechada("X", 1L, unidades, null, null, recebida).withId(id).withCode(StockBox.codigo(id));
    }

    private static StockBox aberta(long id, int inicial, int restam, Instant abertaEm) {
        StockBox b = fechada(id, inicial, D1).abrir(BoxOpenReason.MANUAL, "joao", null, null, abertaEm);
        return restam == inicial ? b : b.consumir(inicial - restam, abertaEm);
    }

    private static BigDecimal n(String v) {
        return new BigDecimal(v);
    }

    @Test
    void soltasCobrem_naoMexeEmCaixa() {
        // saldo 35 = 3 soltas + 32 em caixas
        List<StockBox> ativas = List.of(fechada(1, 12, D1), fechada(2, 12, D2), fechada(3, 8, D3));
        ConsumoCaixas.Resultado r = ConsumoCaixas.consumir(n("35"), n("3"), ativas, VENDA);
        assertThat(r.alteradas()).isEmpty();
        assertThat(r.abertasAgora()).isEmpty();
    }

    @Test
    void semSoltas_abreAFechadaMaisAntiga() {
        // QA 1: 3 caixas (12, 12, 8), vende 1 → abre a mais antiga, sobra 11 nela.
        List<StockBox> ativas = List.of(fechada(2, 12, D2), fechada(1, 12, D1), fechada(3, 8, D3));
        ConsumoCaixas.Resultado r = ConsumoCaixas.consumir(n("32"), n("1"), ativas, VENDA);

        assertThat(r.abertasAgora()).extracting(StockBox::id).containsExactly(1L);
        StockBox aberta = r.alteradas().get(0);
        assertThat(aberta.status()).isEqualTo(StockBoxStatus.ABERTA);
        assertThat(aberta.remainingUnits()).isEqualTo(11);
        assertThat(aberta.openReason()).isEqualTo(BoxOpenReason.VENDA);
        assertThat(aberta.openOrderId()).isEqualTo(7L);
        assertThat(aberta.openMovementId()).isEqualTo(99L);
        assertThat(aberta.openedBy()).isEqualTo("ana");
    }

    @Test
    void ordem_soltasDepoisAbertaMaisAntigaDepoisFechada() {
        // saldo 20 = 2 soltas + aberta antiga (3) + aberta nova (5) + fechada (10)
        List<StockBox> ativas = List.of(aberta(5, 6, 5, D3), aberta(4, 6, 3, D2), fechada(6, 10, D1));
        ConsumoCaixas.Resultado r = ConsumoCaixas.consumir(n("20"), n("12"), ativas, VENDA);

        // 2 soltas, 3 da aberta antiga (esvazia), 5 da aberta nova (esvazia), 2 da fechada (abre).
        assertThat(r.alteradas()).extracting(StockBox::id).containsExactly(4L, 5L, 6L);
        assertThat(r.alteradas().get(0).status()).isEqualTo(StockBoxStatus.VAZIA);
        assertThat(r.alteradas().get(0).emptiedAt()).isEqualTo(AGORA);
        assertThat(r.alteradas().get(1).status()).isEqualTo(StockBoxStatus.VAZIA);
        assertThat(r.alteradas().get(2).status()).isEqualTo(StockBoxStatus.ABERTA);
        assertThat(r.alteradas().get(2).remainingUnits()).isEqualTo(8);
        assertThat(r.abertasAgora()).extracting(StockBox::id).containsExactly(6L);
    }

    @Test
    void vendaAtravessaCaixas() {
        List<StockBox> ativas = List.of(fechada(1, 12, D1), fechada(2, 12, D2), fechada(3, 8, D3));
        ConsumoCaixas.Resultado r = ConsumoCaixas.consumir(n("32"), n("15"), ativas, VENDA);
        assertThat(r.alteradas()).extracting(StockBox::id).containsExactly(1L, 2L);
        assertThat(r.alteradas().get(0).status()).isEqualTo(StockBoxStatus.VAZIA);
        assertThat(r.alteradas().get(1).remainingUnits()).isEqualTo(9);
        assertThat(r.abertasAgora()).extracting(StockBox::id).containsExactly(1L, 2L);
    }

    @Test
    void fracao_tiraUmaUnidadeInteiraDaCaixa_eOResto_viraSolta() {
        List<StockBox> ativas = List.of(fechada(1, 12, D1));
        ConsumoCaixas.Resultado r = ConsumoCaixas.consumir(n("12"), n("0.5"), ativas, VENDA);
        assertThat(r.alteradas().get(0).remainingUnits()).isEqualTo(11);
    }

    @Test
    void soltasNegativasPorDrift_contamComoZero() {
        // saldo 10 mas as caixas somam 12: as "soltas" dariam -2.
        List<StockBox> ativas = List.of(fechada(1, 12, D1));
        ConsumoCaixas.Resultado r = ConsumoCaixas.consumir(n("10"), n("1"), ativas, VENDA);
        assertThat(r.alteradas().get(0).remainingUnits()).isEqualTo(11);
    }

    @Test
    void caixasNaoCobrem_consomeOQueTem_semErro() {
        List<StockBox> ativas = List.of(fechada(1, 2, D1));
        ConsumoCaixas.Resultado r = ConsumoCaixas.consumir(n("5"), n("5"), ativas, VENDA);
        // 3 soltas + 2 da caixa
        assertThat(r.alteradas().get(0).status()).isEqualTo(StockBoxStatus.VAZIA);
    }

    @Test
    void ignoraCaixaQueNaoEstaAtiva() {
        StockBox vazia = fechada(1, 3, D1).desligarControle(D2);
        ConsumoCaixas.Resultado r = ConsumoCaixas.consumir(n("1"), n("1"), List.of(vazia), VENDA);
        assertThat(r.alteradas()).isEmpty();
    }

    @Test
    void soltas_saldoMenosAbertasMenosFechadas() {
        List<StockBox> ativas = List.of(aberta(1, 12, 5, D1), fechada(2, 12, D2));
        assertThat(ConsumoCaixas.soltas(n("20"), ativas)).isEqualByComparingTo("3");
    }
}
