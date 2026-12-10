package com.cernecommerce.adapter.in.converter;

import org.junit.jupiter.api.Test;
import org.openpdf.text.pdf.PdfReader;
import org.openpdf.text.pdf.parser.PdfTextExtractor;

import static org.assertj.core.api.Assertions.assertThat;

class ContagemPdfConverterTest {

    private final ContagemPdfConverter converter = new ContagemPdfConverter();

    private static String texto(byte[] pdf) throws Exception {
        PdfReader reader = new PdfReader(pdf);
        try {
            StringBuilder s = new StringBuilder();
            for (int i = 1; i <= reader.getNumberOfPages(); i++) {
                s.append(new PdfTextExtractor(reader).getTextFromPage(i));
            }
            return s.toString();
        } finally {
            reader.close();
        }
    }

    @Test
    void trazNumero_soOsItensComDiferenca_eAssinaturas() throws Exception {
        String t = texto(converter.toPdf(RevisaoDeTeste.revisao(RevisaoDeTeste.comFalta("SKU-FALTA", "Papel", null),
                RevisaoDeTeste.semDiferenca("SKU-CERTO", "Piteira"))));
        assertThat(t).contains("#12").contains("SKU-FALTA").contains("-1234,50").contains("ana")
                .doesNotContain("SKU-CERTO");
    }

    @Test
    void semDiferenca_aindaGeraOPdf() throws Exception {
        String t = texto(converter.toPdf(RevisaoDeTeste.revisao(
                RevisaoDeTeste.semDiferenca("SKU-CERTO", "Piteira"))));
        assertThat(t).contains("Nenhum item");
    }
}
