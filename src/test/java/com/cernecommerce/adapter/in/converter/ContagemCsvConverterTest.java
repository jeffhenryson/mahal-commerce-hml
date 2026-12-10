package com.cernecommerce.adapter.in.converter;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class ContagemCsvConverterTest {

    private final ContagemCsvConverter converter = new ContagemCsvConverter();

    private String[] linhas(com.cernecommerce.core.ports.in.ContagemCegaUseCase.ItemRevisao... itens) {
        return new String(converter.toCsv(RevisaoDeTeste.revisao(itens)), StandardCharsets.UTF_8).split("\r\n");
    }

    @Test
    void comecaComBom_paraOExcelLerOsAcentos() {
        byte[] csv = converter.toCsv(RevisaoDeTeste.revisao());
        assertThat(csv).startsWith((byte) 0xEF, (byte) 0xBB, (byte) 0xBF);
        assertThat(new String(csv, StandardCharsets.UTF_8)).contains("SKU;Produto;Variação;");
    }

    @Test
    void numerosComVirgula_dataDaLoja_eMesmoNumeroDeColunas() {
        String[] l = linhas(RevisaoDeTeste.comFalta("A", "Seda", "caiu"));
        assertThat(l).hasSize(2);
        assertThat(l[1].split(";", -1)).hasSameSizeAs(l[0].split(";", -1))
                .contains("10", "8,5", "-1,5", "-1234,50", "09/12/2026 12:00", "Aprovado", "Outro", "caiu");
    }

    @Test
    void textoComSeparadorOuAspas_vaiEntreAspas() {
        assertThat(linhas(RevisaoDeTeste.comFalta("A", "Seda \"king\"; azul", null))[1])
                .startsWith("A;\"Seda \"\"king\"\"; azul\";");
    }

    @Test
    void textoQueOExcelExecutaria_viraTexto() {
        String linha = linhas(RevisaoDeTeste.comFalta("A", "=HYPERLINK(1)", "@cmd"))[1];
        assertThat(linha).contains(";'=HYPERLINK(1);").contains(";'@cmd;").doesNotContain(";=HYPERLINK");
    }

    @Test
    void naoContado_deixaContadoEDiferencaEmBranco() {
        String[] c = linhas(RevisaoDeTeste.naoContado("A", "Seda"))[1].split(";", -1);
        assertThat(c[5]).isEqualTo("1");
        assertThat(c[6]).isEmpty();
        assertThat(c[7]).isEmpty();
    }
}
