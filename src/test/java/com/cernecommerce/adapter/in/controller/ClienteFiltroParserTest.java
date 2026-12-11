package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.in.dtos.request.ClienteListaParams;
import com.cernecommerce.core.domain.exception.crm.InvalidCustomerFilterException;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ClienteFiltroParserTest {

    /** Monta o record pelos nomes dos parâmetros; o que não vier fica nulo. */
    private static ClienteListaParams params(Map<String, String> valores) {
        try {
            RecordComponent[] campos = ClienteListaParams.class.getRecordComponents();
            assertThat(Arrays.stream(campos).map(RecordComponent::getName)).containsAll(valores.keySet());
            Object[] args = Arrays.stream(campos).map(c -> {
                String v = valores.get(c.getName());
                return v != null && c.getType() == List.class ? List.of(v.split(";")) : v;
            }).toArray();
            return (ClienteListaParams) ClienteListaParams.class.getDeclaredConstructors()[0].newInstance(args);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void semNada_naoFiltra() {
        assertThat(ClienteFiltroParser.parse(null)).isEqualTo(CriteriosCliente.NENHUM);
        assertThat(ClienteFiltroParser.parse(params(Map.of()))).isEqualTo(CriteriosCliente.NENHUM);
        assertThat(ClienteFiltroParser.parse(params(Map.of("semComprarDias", " ", "vip", "false"))))
                .isEqualTo(CriteriosCliente.NENHUM);
    }

    @Test
    void convertePorTipo() {
        CriteriosCliente c = ClienteFiltroParser.parse(params(Map.of("periodo", "12m", "semComprarDias", "60",
                "pedidosMin", "3", "gastoMax", "99.90", "canal", "balcao;MESA;balcao", "categoriaId", "7;8",
                "compradoDe", "2026-11-01", "cidade", "Recife; ", "vip", "TRUE")));

        assertThat(c.ultimos12Meses()).isTrue();
        assertThat(c.recencia().semComprarDias()).isEqualTo(60);
        assertThat(c.valores().pedidos().min()).isEqualByComparingTo("3");
        assertThat(c.valores().gasto().max()).isEqualTo(new BigDecimal("99.90"));
        assertThat(c.compra().canais()).containsExactly("BALCAO", "MESA");
        assertThat(c.compra().categorias()).containsExactly(7L, 8L);
        assertThat(c.compra().de()).isEqualTo(LocalDate.of(2026, 11, 1));
        assertThat(c.cadastro().cidades()).containsExactly("Recife");
        assertThat(c.cadastro().vip()).isTrue();
    }

    @ParameterizedTest
    @CsvSource({
            "periodo, 6M", "semComprarDias, 0", "semComprarDias, abc", "comprouNosDias, -1", "comprouNosDias, 3651",
            "ultimaCompraDe, 01/02/2026", "ultimaCompraAte, 2026-02-30", "pedidosMin, x", "gastoMax, R$5",
            "ticketMin, x", "fiadoAberto, sim", "fiadoVencido, 1", "limiteEstourado, x", "cashbackMin, x",
            "cashbackExpiraDias, x", "categoriaId, x", "marcaId, 0", "canal, SITE", "compradoDe, x",
            "compradoAte, x", "compradoNosDias, x", "frequentaSalao, x", "salaoDe, x", "salaoAte, x",
            "essenciaPropria, x", "aniversarioMes, 13", "aniversarioDias, 366", "cadastradoDe, x",
            "cadastradoAte, x", "semTagId, x", "vip, x", "deOlho, x", "semTelefone, x", "semEmail, x", "semCpf, x",
            "possiveisDuplicados, x"
    })
    void valorInvalido_dizQualParametro(String param, String valor) {
        assertInvalido(param, Map.of(param, valor));
    }

    @Test
    void intervaloInvertido_dizQualParametro() {
        assertInvalido("pedidosMax", Map.of("pedidosMin", "5", "pedidosMax", "4"));
        assertInvalido("ultimaCompraAte", Map.of("ultimaCompraDe", "2026-02-02", "ultimaCompraAte", "2026-02-01"));
        assertInvalido("compradoNosDias", Map.of("compradoNosDias", "30", "compradoDe", "2026-02-01"));
    }

    @Test
    void idsDoExport() {
        assertThat(ClienteFiltroParser.idsDoExport(null)).isNull();
        assertThat(ClienteFiltroParser.idsDoExport(List.of("3", "3", "4"))).containsExactly(3L, 4L);
        assertThatThrownBy(() -> ClienteFiltroParser.idsDoExport(List.of("x")))
                .isInstanceOf(InvalidCustomerFilterException.class);
    }

    private static void assertInvalido(String param, Map<String, String> valores) {
        assertThatThrownBy(() -> ClienteFiltroParser.parse(params(valores)))
                .isInstanceOfSatisfying(InvalidCustomerFilterException.class,
                        e -> assertThat(e.param()).isEqualTo(param));
    }
}
