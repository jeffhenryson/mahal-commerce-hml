package com.cernecommerce.core.domain.model.estoque.contagem;

import com.cernecommerce.core.domain.exception.estoque.InvalidCountItemException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ItemContagemTest {

    private static final Instant T = Instant.parse("2026-12-09T15:00:00Z");

    private static ItemContagem unidades() {
        return ItemContagem.pendente("SEDA", TipoItemContagem.UNIDADES, 3L, "0001");
    }

    private static ItemContagem caixas() {
        return ItemContagem.pendente("PAPEL", TipoItemContagem.CAIXAS, 3L, "0002");
    }

    @Test
    void bateuComOEsperado_aceitaDePrimeira() {
        var r = unidades().registrar(ValoresContados.unidades(new BigDecimal("5")),
                EsperadoNoMomento.unidades(new BigDecimal("5")), true, "ana", T);
        assertThat(r.resultado()).isEqualTo(ResultadoContagem.ACCEPTED);
        assertThat(r.item().contado()).isTrue();
        assertThat(r.item().countedQuantity()).isEqualByComparingTo("5");
        assertThat(r.item().expectedAtCount()).isEqualByComparingTo("5");
        assertThat(r.item().countedBy()).isEqualTo("ana");
        assertThat(r.item().recounted()).isFalse();
    }

    @Test
    void divergiu_pedeRecontagem_guardaAPrimeira_eNaoFicaContado() {
        var r = unidades().registrar(ValoresContados.unidades(new BigDecimal("4")),
                EsperadoNoMomento.unidades(new BigDecimal("5")), true, "ana", T);
        assertThat(r.resultado()).isEqualTo(ResultadoContagem.RECOUNT_REQUESTED);
        assertThat(r.item().recounted()).isTrue();
        assertThat(r.item().firstAttempt()).isEqualByComparingTo("4");
        assertThat(r.item().contado()).isFalse();
        assertThat(r.item().countedQuantity()).isNull();

        // Segunda vez vale o que vier, igual ou não.
        var r2 = r.item().registrar(ValoresContados.unidades(new BigDecimal("4")),
                EsperadoNoMomento.unidades(new BigDecimal("5")), true, "ana", T);
        assertThat(r2.resultado()).isEqualTo(ResultadoContagem.ACCEPTED);
        assertThat(r2.item().countedQuantity()).isEqualByComparingTo("4");
        assertThat(r2.item().firstAttempt()).isEqualByComparingTo("4");
    }

    @Test
    void recontagemAutomaticaDesligada_aceitaADivergencia() {
        var r = unidades().registrar(ValoresContados.unidades(new BigDecimal("4")),
                EsperadoNoMomento.unidades(new BigDecimal("5")), false, "ana", T);
        assertThat(r.resultado()).isEqualTo(ResultadoContagem.ACCEPTED);
        assertThat(r.item().recounted()).isFalse();
    }

    @Test
    void caixas_comparaFechadasESoltas_eOTotalUsaAsCaixasMaisAntigas() {
        EsperadoNoMomento e = EsperadoNoMomento.comCaixas(new BigDecimal("31"), List.of(12, 8));
        // Total igual (12 + 19 = 31) mas uma fechada a menos: diverge.
        var r = caixas().registrar(ValoresContados.caixas(1, new BigDecimal("19"), List.of()), e, true, "ana", T);
        assertThat(r.resultado()).isEqualTo(ResultadoContagem.RECOUNT_REQUESTED);
        assertThat(r.item().firstAttempt()).isEqualByComparingTo("31");

        var ok = caixas().registrar(ValoresContados.caixas(2, new BigDecimal("11"), List.of("CX-0001")), e, true,
                "ana", T);
        assertThat(ok.resultado()).isEqualTo(ResultadoContagem.ACCEPTED);
        assertThat(ok.item().countedClosedBoxes()).isEqualTo(2);
        assertThat(ok.item().countedLoose()).isEqualByComparingTo("11");
        assertThat(ok.item().countedQuantity()).isEqualByComparingTo("31");
        assertThat(ok.item().expectedClosedAtCount()).isEqualTo(2);
        assertThat(ok.item().expectedLooseAtCount()).isEqualByComparingTo("11");
        assertThat(ok.item().scannedBoxCodes()).containsExactly("CX-0001");
    }

    @Test
    void naoEncontrado_valeZero() {
        var r = caixas().registrar(ValoresContados.naoEncontrado(),
                EsperadoNoMomento.comCaixas(BigDecimal.ZERO, List.of()), true, "ana", T);
        assertThat(r.resultado()).isEqualTo(ResultadoContagem.ACCEPTED);
        assertThat(r.item().notFound()).isTrue();
        assertThat(r.item().countedQuantity()).isEqualByComparingTo("0");
        assertThat(r.item().countedClosedBoxes()).isZero();
    }

    @Test
    void valoresQueNaoServemAoTipo_400() {
        EsperadoNoMomento e = EsperadoNoMomento.unidades(BigDecimal.ONE);
        assertThatThrownBy(() -> unidades().registrar(ValoresContados.caixas(1, BigDecimal.ONE, List.of()), e,
                true, "ana", T)).isInstanceOf(InvalidCountItemException.class);
        assertThatThrownBy(() -> caixas().registrar(ValoresContados.unidades(BigDecimal.ONE), e, true, "ana", T))
                .isInstanceOf(InvalidCountItemException.class);
        assertThatThrownBy(() -> new ValoresContados(new BigDecimal("-1"), null, null, null, null, false))
                .isInstanceOf(InvalidCountItemException.class);
        // Fatia C: packaging vale, mas só no item de cigarro e com nível conhecido.
        assertThatThrownBy(() -> unidades().registrar(ValoresContados.cigarro(java.util.Map.of("MACO", 1)), e,
                true, "ana", T)).isInstanceOf(InvalidCountItemException.class);
        assertThatThrownBy(() -> ValoresContados.cigarro(java.util.Map.of("PACOTE", 1)))
                .isInstanceOf(InvalidCountItemException.class);
        assertThatThrownBy(() -> ValoresContados.cigarro(java.util.Map.of("MACO", -1)))
                .isInstanceOf(InvalidCountItemException.class);
    }

    @Test
    void contarDepoisDePular_tiraOPulo() {
        ItemContagem pulado = unidades().pular();
        assertThat(pulado.skipped()).isTrue();
        var r = pulado.registrar(ValoresContados.unidades(BigDecimal.ONE), EsperadoNoMomento.unidades(BigDecimal.ONE),
                true, "ana", T);
        assertThat(r.item().skipped()).isFalse();
    }

    // ── Fatia C: cigarro por modelo e decisões ────────────────────────────────────────────────

    private static CigarroDoItem niveis() {
        return CigarroDoItem.niveis(java.util.Map.of(NivelCigarro.CARTEIRA, "CART", NivelCigarro.MACO, "MACO",
                NivelCigarro.UNIDADE, "UN"), java.util.Map.of(NivelCigarro.CARTEIRA, 200, NivelCigarro.MACO, 20,
                NivelCigarro.UNIDADE, 1));
    }

    private static ItemContagem cigarro() {
        return ItemContagem.pendenteCigarro("UN", niveis(), 9L, "0003");
    }

    private static EsperadoNoMomento esperadoCigarro(int cart, int maco, int un) {
        return EsperadoNoMomento.cigarro(niveis(), java.util.Map.of(NivelCigarro.CARTEIRA, BigDecimal.valueOf(cart),
                NivelCigarro.MACO, BigDecimal.valueOf(maco), NivelCigarro.UNIDADE, BigDecimal.valueOf(un)));
    }

    @Test
    void cigarro_bateNivelANivel_totalEmUnidades() {
        var r = cigarro().registrar(ValoresContados.cigarro(java.util.Map.of("CARTEIRA", 1, "MACO", 3, "UNIDADE", 4)),
                esperadoCigarro(1, 3, 4), true, "ana", T);
        assertThat(r.resultado()).isEqualTo(ResultadoContagem.ACCEPTED);
        assertThat(r.item().countedQuantity()).isEqualByComparingTo("264");
        assertThat(r.item().cigarro().contado()).containsEntry(NivelCigarro.MACO, 3);
        assertThat(r.item().cigarro().esperado().get(NivelCigarro.UNIDADE)).isEqualByComparingTo("4");
    }

    @Test
    void cigarro_mesmoTotalComNiveisTrocados_pedeRecontagem() {
        // 1 carteira a menos e 10 maços a mais: o total bate (200 = 10 × 20), mas a prateleira não.
        var r = cigarro().registrar(ValoresContados.cigarro(java.util.Map.of("CARTEIRA", 0, "MACO", 13, "UNIDADE", 4)),
                esperadoCigarro(1, 3, 4), true, "ana", T);
        assertThat(r.resultado()).isEqualTo(ResultadoContagem.RECOUNT_REQUESTED);
        assertThat(r.item().contado()).isFalse();
        assertThat(r.item().cigarro().contado()).isEmpty();
    }

    @Test
    void cigarro_semTodosOsNiveis_400() {
        assertThatThrownBy(() -> cigarro().registrar(ValoresContados.cigarro(java.util.Map.of("MACO", 3)),
                esperadoCigarro(0, 3, 0), true, "ana", T)).isInstanceOf(InvalidCountItemException.class);
        assertThatThrownBy(() -> cigarro().registrar(ValoresContados.unidades(BigDecimal.ONE),
                esperadoCigarro(0, 0, 1), true, "ana", T)).isInstanceOf(InvalidCountItemException.class);
    }

    @Test
    void pedirRecontagem_zeraOContado_atribuiAPessoa_eContarDeNovoLimpaADecisao() {
        ItemContagem contado = unidades().registrar(ValoresContados.unidades(new BigDecimal("3")),
                EsperadoNoMomento.unidades(new BigDecimal("3")), true, "ana", T).item();
        DecisaoDoItem d = DecisaoDoItem.pedida(DecisaoContagem.RECONTAGEM, MotivoDiferenca.SUMICO, "x", "joao",
                "gerente", T);

        ItemContagem pedido = contado.pedirRecontagem(d);
        assertThat(pedido.contado()).isFalse();
        assertThat(pedido.aguardandoRecontagem()).isTrue();
        assertThat(pedido.assignedTo()).isEqualTo("joao");
        assertThat(pedido.expectedAtCount()).isNull();
        assertThat(d.reason()).isNull();

        var r = pedido.registrar(ValoresContados.unidades(new BigDecimal("3")),
                EsperadoNoMomento.unidades(new BigDecimal("3")), true, "joao", T);
        assertThat(r.item().decisao()).isNull();
        assertThat(r.item().countedBy()).isEqualTo("joao");
    }
}
