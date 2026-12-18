package com.cernecommerce.core.domain.model.crm;

import com.cernecommerce.core.domain.model.crm.CalculadoraRetorno.Entrada;
import com.cernecommerce.core.domain.model.crm.CalculadoraRetorno.Retorno;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class CalculadoraRetornoTest {

    private static final Instant INICIO = Instant.parse("2026-12-01T12:00:00Z");

    private static Instant dia(int n) {
        return INICIO.plus(n, ChronoUnit.DAYS);
    }

    private static ContatoCliente contato(long id, String oportunidade, int dia) {
        return new ContatoCliente(id, 1L, oportunidade, CanalContato.WHATSAPP_LINK, "maria", dia(dia), dia(dia + 14),
                null, null, null);
    }

    private static Entrada compra(long pedido, int dia, String valor) {
        return new Entrada(pedido, dia(dia), new BigDecimal(valor));
    }

    private static Entrada pagamento(int dia, String valor) {
        return new Entrada(null, dia(dia), new BigDecimal(valor));
    }

    @Test
    void compra_contaSoNoContatoMaisRecente_eSoAPrimeira() {
        List<ContatoCliente> contatos = List.of(contato(1, "resgatar", 0), contato(2, "atrasados", 3));

        assertThat(CalculadoraRetorno.calcular(contatos, List.of(compra(20, 6, "30"), compra(10, 5, "120")), List.of()))
                .containsOnlyKeys(2L).containsEntry(2L, new Retorno(dia(5), 10L, new BigDecimal("120")));
    }

    @Test
    void compraEntreOsDois_contaNoPrimeiro() {
        List<ContatoCliente> contatos = List.of(contato(1, "resgatar", 0), contato(2, "resgatar", 3));

        assertThat(CalculadoraRetorno.calcular(contatos, List.of(compra(10, 2, "50"), compra(11, 4, "60")), List.of()))
                .containsOnlyKeys(1L, 2L);
    }

    @Test
    void prazo_oUltimoInstanteConta_antesEDepoisNao() {
        List<ContatoCliente> contatos = List.of(contato(1, "resgatar", 0));

        assertThat(CalculadoraRetorno.calcular(contatos, List.of(compra(10, 14, "50")), List.of())).hasSize(1);
        assertThat(CalculadoraRetorno.calcular(contatos, List.of(compra(10, -1, "50"), compra(11, 15, "50")),
                List.of())).isEmpty();
    }

    @Test
    void fiadoVencido_somaOsPagamentos_eACompraVaiParaOOutroContato() {
        List<ContatoCliente> contatos = List.of(contato(1, "resgatar", 0), contato(2, "fiado-vencido", 1));

        assertThat(CalculadoraRetorno.calcular(contatos, List.of(compra(10, 2, "80")),
                List.of(pagamento(4, "15"), pagamento(3, "20"))))
                .containsEntry(1L, new Retorno(dia(2), 10L, new BigDecimal("80")))
                .containsEntry(2L, new Retorno(dia(3), null, new BigDecimal("35")));
        assertThat(CalculadoraRetorno.calcular(List.of(contatos.get(1)), List.of(compra(10, 2, "80")), List.of()))
                .isEmpty();
    }
}
