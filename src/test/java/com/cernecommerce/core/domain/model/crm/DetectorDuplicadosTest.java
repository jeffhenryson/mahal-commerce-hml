package com.cernecommerce.core.domain.model.crm;

import com.cernecommerce.core.domain.model.crm.DetectorDuplicados.Duplicado;
import com.cernecommerce.core.domain.model.crm.DetectorDuplicados.Identidade;
import com.cernecommerce.core.domain.model.crm.DetectorDuplicados.Motivo;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class DetectorDuplicadosTest {

    private static Identidade c(long id, String nome, String telefone) {
        return new Identidade(id, nome, telefone);
    }

    @Test
    void mesmoNome_semAcentoCaixaEEspaco() {
        Map<Long, Duplicado> d = DetectorDuplicados.detectar(List.of(
                c(7, "Jefferson Henrique", "83911112222"), c(3, "  JÉFFERSON   henrique ", null),
                c(9, "Maria Souza", "83933334444")));

        assertThat(d).containsOnlyKeys(7L, 3L);
        assertThat(d.get(7L)).isEqualTo(new Duplicado(3L, List.of(Motivo.NOME)));
    }

    @Test
    void ateDuasLetrasDeDiferenca() {
        assertThat(DetectorDuplicados.detectar(List.of(c(1, "Jefferson Henrique", null), c(2, "Jeferson Henriqe", null))))
                .hasSize(2);
        assertThat(DetectorDuplicados.detectar(List.of(c(1, "Jefferson Henrique", null), c(2, "Jeferson Henriq", null))))
                .isEmpty();
    }

    @Test
    void nomeDeUmaPalavraNaoAgrupa_masTelefoneSim() {
        assertThat(DetectorDuplicados.detectar(List.of(c(1, "Maria", null), c(2, "Maria", null)))).isEmpty();
        assertThat(DetectorDuplicados.detectar(List.of(c(1, "Maria", "83911112222"), c(2, "José", "83911112222"))))
                .containsEntry(2L, new Duplicado(1L, List.of(Motivo.TELEFONE)));
    }

    @Test
    void telefoneDeEnchimentoNaoConta() {
        assertThat(DetectorDuplicados.detectar(List.of(c(1, "Ana Lima", "00000000000"), c(2, "Rui Melo", "00000000000"))))
                .isEmpty();
    }

    @Test
    void grupoETransitivo_eCadaUmComSeuMotivo() {
        Map<Long, Duplicado> d = DetectorDuplicados.detectar(List.of(
                c(1, "Carlos Andrade", null), c(2, "Carlos Andrade", "83911112222"),
                c(3, "Loja Central", "83911112222")));

        assertThat(d.values()).extracting(Duplicado::grupo).containsOnly(1L);
        assertThat(d.get(1L).motivos()).containsExactly(Motivo.NOME);
        assertThat(d.get(2L).motivos()).containsExactly(Motivo.TELEFONE, Motivo.NOME);
        assertThat(d.get(3L).motivos()).containsExactly(Motivo.TELEFONE);
    }

    /** O atalho por pedaços não pode perder par que a comparação de todos com todos acharia. */
    @Test
    void achaOsMesmosParesQueAComparacaoCompleta() {
        Random r = new Random(42);
        List<Identidade> base = new ArrayList<>();
        for (int i = 0; i < 400; i++) {
            StringBuilder nome = new StringBuilder();
            int tamanho = 4 + r.nextInt(3);
            for (int k = 0; k < tamanho; k++) {
                nome.append(k == 2 ? ' ' : (char) ('a' + r.nextInt(6)));
            }
            base.add(c(i + 1, nome.toString(), null));
        }
        Set<Long> esperado = new HashSet<>();
        for (Identidade a : base) {
            for (Identidade b : base) {
                if (!a.id().equals(b.id()) && DetectorDuplicados.distancia(DetectorDuplicados.normalizar(a.nome()),
                        DetectorDuplicados.normalizar(b.nome())) <= 2) {
                    esperado.add(a.id());
                }
            }
        }
        assertThat(DetectorDuplicados.detectar(base).keySet()).isEqualTo(esperado);
    }
}
