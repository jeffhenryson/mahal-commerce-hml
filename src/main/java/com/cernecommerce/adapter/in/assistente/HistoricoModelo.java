package com.cernecommerce.adapter.in.assistente;

import com.cernecommerce.adapter.in.dtos.response.AssistenteBlocoDTO;
import com.cernecommerce.adapter.in.dtos.response.AssistenteColunaDTO;
import com.cernecommerce.core.domain.model.assistente.AcaoPendente;
import com.cernecommerce.core.domain.model.assistente.Mensagem;
import com.cernecommerce.core.domain.model.assistente.PapelMensagem;
import com.cernecommerce.core.ports.out.llm.AssistenteLlmPort.MensagemHistorico;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Monta o histórico enviado ao modelo. Cada resposta anterior do assistente leva, além do texto:
 * <ul>
 *   <li>{@code <dados_consultados>}: as tabelas, cartões e gráficos que as ferramentas devolveram, em texto
 *       compacto. Sem isso, "e o segundo da lista?" chega ao modelo sem os SKUs e ids da lista;</li>
 *   <li>uma linha {@code [ação …]} por cartão proposto, com o estado atual (o usuário pode ter confirmado ou
 *       recusado depois da resposta).</li>
 * </ul>
 * O total respeita um orçamento em caracteres, cortando das mensagens mais antigas, e o histórico sempre
 * começa por uma pergunta do usuário.
 */
final class HistoricoModelo {

    /** Teto dos dados anexados a uma resposta: o suficiente para uma tabela de 20 linhas. */
    static final int DADOS_MAX = 2_000;
    static final int LINHAS_MAX = 20;
    static final int RESULTADO_ACAO_MAX = 300;

    private HistoricoModelo() { }

    static List<MensagemHistorico> montar(List<Mensagem> mensagens, List<AcaoPendente> acoes, Instant agora,
            int orcamentoCaracteres) {
        Map<String, List<AcaoPendente>> porMensagem = acoes.stream()
                .collect(Collectors.groupingBy(AcaoPendente::mensagemId));
        List<MensagemHistorico> todas = mensagens.stream()
                .map(m -> m.papel() == PapelMensagem.USUARIO
                        ? new MensagemHistorico(true, m.texto().isBlank() ? "(sem texto)" : m.texto())
                        : new MensagemHistorico(false, resposta(m, porMensagem.getOrDefault(m.id(), List.of()), agora)))
                .toList();
        return cortar(todas, orcamentoCaracteres);
    }

    /** Das mais novas para as mais antigas, até o orçamento; a mais nova entra sempre. */
    static List<MensagemHistorico> cortar(List<MensagemHistorico> todas, int orcamento) {
        List<MensagemHistorico> escolhidas = new ArrayList<>();
        int total = 0;
        for (int i = todas.size() - 1; i >= 0; i--) {
            int tamanho = todas.get(i).texto().length();
            if (!escolhidas.isEmpty() && total + tamanho > orcamento) {
                break;
            }
            escolhidas.add(todas.get(i));
            total += tamanho;
        }
        Collections.reverse(escolhidas);
        // Começar por uma resposta solta confunde o modelo (e alguns provedores recusam).
        while (!escolhidas.isEmpty() && !escolhidas.get(0).doUsuario()) {
            escolhidas.remove(0);
        }
        return escolhidas;
    }

    private static String resposta(Mensagem m, List<AcaoPendente> acoes, Instant agora) {
        StringBuilder sb = new StringBuilder(m.texto() == null ? "" : m.texto().strip());
        String dados = dados(AssistenteMapper.blocos(m.blocosJson()));
        if (!dados.isEmpty()) {
            separar(sb).append("<dados_consultados>\n").append(dados).append("</dados_consultados>");
        }
        for (AcaoPendente a : acoes) {
            separar(sb).append("[ação \"").append(a.titulo()).append("\": ")
                    .append(AssistenteMapper.estadoApi(a.estadoEm(agora)));
            if (a.resultado() != null && !a.resultado().isBlank()) {
                sb.append(" — ").append(cortarTexto(a.resultado().strip(), RESULTADO_ACAO_MAX));
            }
            sb.append(']');
        }
        return sb.isEmpty() ? "(sem texto)" : PiiSanitizer.limpar(sb.toString());
    }

    static String dados(List<AssistenteBlocoDTO> blocos) {
        StringBuilder sb = new StringBuilder();
        for (AssistenteBlocoDTO b : blocos) {
            if (sb.length() >= DADOS_MAX) {
                break;
            }
            switch (b.tipo() == null ? "" : b.tipo()) {
                case "tabela" -> tabela(sb, b);
                case "kpi" -> kpi(sb, b);
                case "grafico" -> grafico(sb, b);
                default -> { }
            }
        }
        if (sb.length() > DADOS_MAX) {
            sb.setLength(DADOS_MAX);
            sb.append("…(cortado)\n");
        }
        return sb.toString();
    }

    private static void tabela(StringBuilder sb, AssistenteBlocoDTO b) {
        sb.append(titulo(b));
        if (b.colunas() != null) {
            sb.append(b.colunas().stream().map(AssistenteColunaDTO::rotulo).collect(Collectors.joining(" | ")))
                    .append('\n');
        }
        List<List<String>> linhas = b.linhas() == null ? List.of() : b.linhas();
        linhas.stream().limit(LINHAS_MAX).forEach(l -> sb.append(String.join(" | ", l)).append('\n'));
        if (linhas.size() > LINHAS_MAX) {
            sb.append("(+").append(linhas.size() - LINHAS_MAX).append(" linhas)\n");
        }
    }

    private static void kpi(StringBuilder sb, AssistenteBlocoDTO b) {
        sb.append(titulo(b));
        if (b.itens() != null) {
            for (AssistenteBlocoDTO.KpiItem k : b.itens()) {
                sb.append(k.rotulo()).append(": ").append(k.valor());
                if (k.variacao() != null) {
                    sb.append(" (").append(k.variacao()).append(')');
                }
                sb.append('\n');
            }
        }
    }

    private static void grafico(StringBuilder sb, AssistenteBlocoDTO b) {
        sb.append(titulo(b));
        if (b.pontos() != null) {
            sb.append(b.pontos().stream().map(p -> p.x() + "=" + numero(p.y())).collect(Collectors.joining("; ")))
                    .append('\n');
        }
    }

    private static String titulo(AssistenteBlocoDTO b) {
        return b.titulo() == null || b.titulo().isBlank() ? "" : "# " + b.titulo() + "\n";
    }

    private static String numero(double y) {
        return y == Math.rint(y) ? String.valueOf((long) y) : String.valueOf(Math.round(y * 100) / 100.0);
    }

    private static StringBuilder separar(StringBuilder sb) {
        return sb.isEmpty() ? sb : sb.append("\n\n");
    }

    private static String cortarTexto(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max) + "…";
    }
}
