package com.cernecommerce.adapter.in.converter;

import com.cernecommerce.core.ports.in.ContagemCegaUseCase.ItemRevisao;
import com.cernecommerce.core.ports.in.ContagemCegaUseCase.Quantidades;
import com.cernecommerce.core.ports.in.ContagemCegaUseCase.Revisao;

import java.nio.charset.StandardCharsets;

/**
 * Revisão da contagem em CSV para o Excel em português: BOM UTF-8, {@code ;} e vírgula decimal. Uma linha por item,
 * com ou sem diferença.
 */
public class ContagemCsvConverter {

    private static final String BOM = "﻿";
    private static final String LINHA = "\r\n";
    private static final String CABECALHO = String.join(";", "SKU", "Produto", "Variação", "Categoria", "Tipo",
            "Esperado", "Contado", "Diferença", "Caixas esperadas", "Caixas contadas", "Soltas esperadas",
            "Soltas contadas", "Diferença a custo (R$)", "Diferença a venda (R$)", "Vendas durante", "Contado por",
            "Contado em", "Recontado", "Primeira contagem", "Decisão", "Motivo", "Observação", "Decidido por");

    public byte[] toCsv(Revisao r) {
        StringBuilder csv = new StringBuilder(BOM).append(CABECALHO).append(LINHA);
        for (ItemRevisao i : r.items()) {
            csv.append(linha(i)).append(LINHA);
        }
        return csv.toString().getBytes(StandardCharsets.UTF_8);
    }

    private static String linha(ItemRevisao i) {
        Quantidades esperado = i.expected();
        Quantidades contado = i.counted();
        return String.join(";",
                texto(i.sku()),
                texto(i.productName()),
                texto(i.variantLabel()),
                texto(i.category()),
                i.kind().name(),
                ContagemTexto.quantidade(esperado == null ? null : esperado.total()),
                ContagemTexto.quantidade(contado == null ? null : contado.total()),
                contado == null ? "" : ContagemTexto.quantidade(i.diffUnits()),
                ContagemTexto.quantidade(esperado == null ? null : esperado.closedBoxes()),
                ContagemTexto.quantidade(contado == null ? null : contado.closedBoxes()),
                ContagemTexto.quantidade(esperado == null ? null : esperado.loose()),
                ContagemTexto.quantidade(contado == null ? null : contado.loose()),
                contado == null ? "" : ContagemTexto.reais(i.diffCost()),
                contado == null ? "" : ContagemTexto.reais(i.diffSale()),
                ContagemTexto.quantidade(i.salesDuring()),
                texto(i.countedBy()),
                ContagemTexto.data(i.countedAt()),
                i.recounted() ? "Sim" : "Não",
                ContagemTexto.quantidade(i.firstAttempt()),
                ContagemTexto.decisao(i.decision()),
                ContagemTexto.motivo(i.reason()),
                texto(i.reasonText()),
                texto(i.decidedBy()));
    }

    /**
     * Texto vindo do cadastro ou digitado: começando com {@code = + - @}, o Excel executaria como fórmula; o apóstrofo
     * na frente o mantém como texto. Depois, aspas quando o conteúdo tem separador, aspas ou quebra de linha.
     */
    private static String texto(String s) {
        if (s == null || s.isEmpty()) {
            return "";
        }
        String t = "=+-@\t\r".indexOf(s.charAt(0)) >= 0 ? "'" + s : s;
        boolean aspas = t.contains(";") || t.contains("\"") || t.contains("\n") || t.contains("\r");
        return aspas ? "\"" + t.replace("\"", "\"\"") + "\"" : t;
    }
}
