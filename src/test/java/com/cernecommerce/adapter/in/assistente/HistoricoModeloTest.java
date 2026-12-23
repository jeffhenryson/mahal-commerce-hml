package com.cernecommerce.adapter.in.assistente;

import com.cernecommerce.adapter.in.dtos.response.AssistenteBlocoDTO;
import com.cernecommerce.adapter.in.dtos.response.AssistenteColunaDTO;
import com.cernecommerce.core.domain.model.assistente.AcaoPendente;
import com.cernecommerce.core.domain.model.assistente.EstadoAcao;
import com.cernecommerce.core.domain.model.assistente.Mensagem;
import com.cernecommerce.core.domain.model.assistente.PapelMensagem;
import com.cernecommerce.core.ports.out.llm.AssistenteLlmPort.MensagemHistorico;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class HistoricoModeloTest {

    private static final Instant AGORA = Instant.parse("2026-12-21T15:00:00Z");

    @Test
    void resposta_leva_a_tabela_consultada_em_texto_compacto() {
        String blocos = AssistenteMapper.json(List.of(AssistenteBlocoDTO.tabela("Produtos",
                List.of(AssistenteColunaDTO.de("SKU"), AssistenteColunaDTO.de("Produto")),
                List.of(List.of("ESS-001", "Essência Menta"), List.of("ESS-002", "Essência Uva")))));

        List<MensagemHistorico> h = HistoricoModelo.montar(List.of(
                usuario("u1", "essências de menta"),
                assistente("a1", "Achei 2 produtos.", blocos)), List.of(), AGORA, 10_000);

        assertThat(h).hasSize(2);
        assertThat(h.get(1).texto())
                .startsWith("Achei 2 produtos.")
                .contains("<dados_consultados>\n# Produtos\nSKU | Produto\nESS-001 | Essência Menta\n"
                        + "ESS-002 | Essência Uva\n</dados_consultados>");
    }

    @Test
    void kpi_e_grafico_viram_linhas_legiveis() {
        String blocos = AssistenteMapper.json(List.of(
                AssistenteBlocoDTO.kpi("Vendas", List.of(
                        new AssistenteBlocoDTO.KpiItem("Total", "R$ 1.234,56", "+12%", "alta", true))),
                AssistenteBlocoDTO.grafico("Por dia", "linha", "dia", "R$", true, List.of(
                        new AssistenteBlocoDTO.Ponto("01/12", 100), new AssistenteBlocoDTO.Ponto("02/12", 50.5)))));

        String texto = HistoricoModelo.montar(List.of(usuario("u1", "vendas"), assistente("a1", "", blocos)),
                List.of(), AGORA, 10_000).get(1).texto();

        assertThat(texto).contains("Total: R$ 1.234,56 (+12%)").contains("01/12=100; 02/12=50.5");
    }

    @Test
    void tabela_grande_e_cortada_em_linhas_e_no_teto_de_caracteres() {
        List<List<String>> linhas = IntStream.range(0, 50)
                .mapToObj(i -> List.of("SKU-" + i, "x".repeat(150))).toList();
        String dados = HistoricoModelo.dados(List.of(AssistenteBlocoDTO.tabela("Muitos",
                List.of(AssistenteColunaDTO.de("SKU"), AssistenteColunaDTO.de("Nome")), linhas)));

        assertThat(dados.length()).isLessThanOrEqualTo(HistoricoModelo.DADOS_MAX + 20);
        assertThat(dados).endsWith("…(cortado)\n").doesNotContain("SKU-20");
    }

    @Test
    void acao_aparece_com_o_estado_atual_e_o_resultado() {
        AcaoPendente executada = acao("x1", "a1", "Criar tag VIP", EstadoAcao.EXECUTADA, "Tag VIP (id 7) criada.",
                AGORA.plusSeconds(60));
        AcaoPendente vencida = acao("x2", "a1", "Criar tag Velha", EstadoAcao.PENDENTE, null, AGORA.minusSeconds(1));

        String texto = HistoricoModelo.montar(List.of(usuario("u1", "crie as tags"),
                assistente("a1", "Confirme nos cartões.", null)), List.of(executada, vencida), AGORA, 10_000)
                .get(1).texto();

        assertThat(texto)
                .contains("[ação \"Criar tag VIP\": EXECUTADA — Tag VIP (id 7) criada.]")
                // Pendente vencida já conta como expirada para o modelo, como para o front.
                .contains("[ação \"Criar tag Velha\": EXPIRADA]");
    }

    @Test
    void resposta_so_com_cartao_nao_vira_sem_texto() {
        AcaoPendente a = acao("x1", "a1", "Criar tag", EstadoAcao.RECUSADA, null, AGORA.plusSeconds(60));

        String texto = HistoricoModelo.montar(List.of(usuario("u1", "crie"), assistente("a1", "", null)),
                List.of(a), AGORA, 10_000).get(1).texto();

        assertThat(texto).isEqualTo("[ação \"Criar tag\": RECUSADA]");
    }

    @Test
    void dado_pessoal_no_resultado_da_acao_sai_sanitizado() {
        AcaoPendente a = acao("x1", "a1", "Observação", EstadoAcao.EXECUTADA, "Ligar para (11) 98765-4321",
                AGORA.plusSeconds(60));

        String texto = HistoricoModelo.montar(List.of(usuario("u1", "anote"), assistente("a1", "Ok.", null)),
                List.of(a), AGORA, 10_000).get(1).texto();

        assertThat(texto).doesNotContain("98765-4321").contains("[telefone removido]");
    }

    @Test
    void orcamento_corta_as_mais_antigas_e_comeca_pelo_usuario() {
        List<Mensagem> mensagens = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            mensagens.add(usuario("u" + i, "pergunta " + i + " " + "p".repeat(80)));
            mensagens.add(assistente("a" + i, "resposta " + i + " " + "r".repeat(80), null));
        }

        // Cada mensagem tem 91 caracteres: cabem 3, e a resposta solta que sobraria no começo é descartada.
        List<MensagemHistorico> h = HistoricoModelo.montar(mensagens, List.of(), AGORA, 330);

        assertThat(h).hasSize(2);
        assertThat(h.get(0).doUsuario()).isTrue();
        assertThat(h.get(0).texto()).startsWith("pergunta 4");
        assertThat(h.get(1).texto()).startsWith("resposta 4");
    }

    @Test
    void mensagem_mais_nova_entra_mesmo_acima_do_orcamento() {
        List<MensagemHistorico> h = HistoricoModelo.cortar(List.of(
                new MensagemHistorico(true, "x".repeat(500))), 100);

        assertThat(h).hasSize(1);
    }

    private static Mensagem usuario(String id, String texto) {
        return new Mensagem(id, "c1", PapelMensagem.USUARIO, texto, null, null, null, null, AGORA);
    }

    private static Mensagem assistente(String id, String texto, String blocosJson) {
        return new Mensagem(id, "c1", PapelMensagem.ASSISTENTE, texto, blocosJson, null, "ANTHROPIC", "m", AGORA);
    }

    private static AcaoPendente acao(String id, String mensagemId, String titulo, EstadoAcao estado, String resultado,
            Instant expiraEm) {
        return new AcaoPendente(id, "c1", mensagemId, "u", "CRIAR_TAG", "{}", titulo, "[]", estado,
                AGORA.minusSeconds(600), expiraEm, resultado, null, null);
    }
}
