package com.cernecommerce.adapter.in.converter;

import com.cernecommerce.core.ports.in.ContagemCegaUseCase.ItemRevisao;
import com.cernecommerce.core.ports.in.ContagemCegaUseCase.Revisao;
import org.openpdf.text.Document;
import org.openpdf.text.Element;
import org.openpdf.text.Font;
import org.openpdf.text.FontFactory;
import org.openpdf.text.PageSize;
import org.openpdf.text.Paragraph;
import org.openpdf.text.Phrase;
import org.openpdf.text.Rectangle;
import org.openpdf.text.pdf.PdfPCell;
import org.openpdf.text.pdf.PdfPTable;
import org.openpdf.text.pdf.PdfWriter;

import java.io.ByteArrayOutputStream;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Revisão da contagem em PDF, para imprimir e assinar: totais, os itens com diferença e as linhas de assinatura. A
 * lista completa é a do CSV.
 */
public class ContagemPdfConverter {

    private static final Font TITULO = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15);
    private static final Font TEXTO = FontFactory.getFont(FontFactory.HELVETICA, 9);
    private static final Font CELULA = FontFactory.getFont(FontFactory.HELVETICA, 8);
    private static final Font CELULA_FORTE = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8);
    private static final float[] LARGURAS = {34, 11, 11, 11, 14, 14, 24};

    public byte[] toPdf(Revisao r) {
        List<ItemRevisao> comDiferenca = r.items().stream().filter(ContagemPdfConverter::temDiferenca).toList();
        long naoContados = r.items().stream().filter(i -> i.counted() == null).count();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
        PdfWriter.getInstance(doc, out);
        doc.open();
        doc.add(new Paragraph("Contagem de estoque #" + (r.displayNumber() == null ? r.id() : r.displayNumber()),
                TITULO));
        doc.add(new Paragraph("Situação: " + ContagemTexto.status(r.status()) + "   Iniciada por " + r.startedBy()
                + " em " + ContagemTexto.data(r.snapshotAt())
                + (r.submittedAt() == null ? "" : "   Enviada em " + ContagemTexto.data(r.submittedAt())), TEXTO));
        if (r.approvedBy() != null) {
            doc.add(new Paragraph("Encerrada por " + r.approvedBy() + " em " + ContagemTexto.data(r.approvedAt()),
                    TEXTO));
        }
        doc.add(new Paragraph("Itens: " + r.totals().items() + "   Com diferença: " + r.totals().withDiff()
                + "   Não contados: " + naoContados + "   Caixas fechadas faltando: "
                + r.totals().closedBoxesMissing(), TEXTO));
        doc.add(new Paragraph("Diferença a custo: R$ " + ContagemTexto.reais(r.totals().diffCost())
                + "   A preço de venda: R$ " + ContagemTexto.reais(r.totals().diffSale()), TEXTO));

        if (comDiferenca.isEmpty()) {
            Paragraph p = new Paragraph("Nenhum item com diferença.", TEXTO);
            p.setSpacingBefore(14);
            doc.add(p);
        } else {
            doc.add(tabela(comDiferenca));
        }
        doc.add(assinaturas(r));
        doc.close();
        return out.toByteArray();
    }

    /** A flag pega a caixa faltando compensada por soltas (diferença zero em unidades). */
    private static boolean temDiferenca(ItemRevisao i) {
        return i.counted() != null && (i.diffUnits().signum() != 0 || !i.flags().isEmpty());
    }

    private static PdfPTable tabela(List<ItemRevisao> itens) {
        PdfPTable t = new PdfPTable(LARGURAS);
        t.setWidthPercentage(100);
        t.setSpacingBefore(14);
        t.setHeaderRows(1);
        for (String titulo : List.of("Produto", "Esperado", "Contado", "Diferença", "Custo (R$)", "Venda (R$)",
                "Decisão")) {
            PdfPCell c = celula(titulo, CELULA_FORTE, Element.ALIGN_LEFT);
            t.addCell(c);
        }
        for (ItemRevisao i : itens) {
            String variacao = i.variantLabel() == null || i.variantLabel().isBlank() ? "" : " · " + i.variantLabel();
            t.addCell(celula(i.productName() + variacao + "\n" + i.sku(), CELULA, Element.ALIGN_LEFT));
            t.addCell(celula(ContagemTexto.quantidade(i.expected().total()), CELULA, Element.ALIGN_RIGHT));
            t.addCell(celula(ContagemTexto.quantidade(i.counted().total()), CELULA, Element.ALIGN_RIGHT));
            t.addCell(celula(ContagemTexto.quantidade(i.diffUnits()), CELULA_FORTE, Element.ALIGN_RIGHT));
            t.addCell(celula(ContagemTexto.reais(i.diffCost()), CELULA, Element.ALIGN_RIGHT));
            t.addCell(celula(ContagemTexto.reais(i.diffSale()), CELULA, Element.ALIGN_RIGHT));
            t.addCell(celula(decisao(i), CELULA, Element.ALIGN_LEFT));
        }
        return t;
    }

    private static String decisao(ItemRevisao i) {
        return List.of(ContagemTexto.decisao(i.decision()), ContagemTexto.motivo(i.reason()),
                        Objects.requireNonNullElse(i.reasonText(), "")).stream()
                .filter(s -> !s.isBlank()).collect(Collectors.joining(" - "));
    }

    private static PdfPCell celula(String texto, Font fonte, int alinhamento) {
        PdfPCell c = new PdfPCell(new Phrase(texto, fonte));
        c.setHorizontalAlignment(alinhamento);
        c.setPadding(4);
        return c;
    }

    private static PdfPTable assinaturas(Revisao r) {
        String contaram = r.items().stream().map(ItemRevisao::countedBy).filter(Objects::nonNull).distinct().sorted()
                .collect(Collectors.joining(", "));
        PdfPTable t = new PdfPTable(2);
        t.setWidthPercentage(100);
        t.setSpacingBefore(50);
        t.addCell(assinatura("Contagem" + (contaram.isEmpty() ? "" : ": " + contaram)));
        t.addCell(assinatura("Aprovação" + (r.approvedBy() == null ? "" : ": " + r.approvedBy())));
        return t;
    }

    private static PdfPCell assinatura(String legenda) {
        PdfPCell c = new PdfPCell(new Phrase("______________________________________\n" + legenda, TEXTO));
        c.setBorder(Rectangle.NO_BORDER);
        c.setHorizontalAlignment(Element.ALIGN_CENTER);
        return c;
    }
}
