package com.cernecommerce.core.domain.model.estoque.busca;

import com.cernecommerce.core.domain.exception.estoque.AliasInvalidoException;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Regras dos apelidos do produto (PROMPT_BACKEND_BUSCA_PRODUTOS §4, fatia C). */
class ApelidosProdutoTest {

    @Test
    void tiraEspacosDasPontas_eGuardaANormalizada() {
        assertThat(ApelidosProduto.validar(List.of("  Rosh  ", "Fornilho  Cerâmico"), "Fornilho"))
                .containsExactly(new ApelidosProduto.Apelido("Rosh", "rosh"),
                        new ApelidosProduto.Apelido("Fornilho  Cerâmico", "fornilho ceramico"));
    }

    @Test
    void repetidosNormalizadosViramUm_valendoAPrimeiraGrafia() {
        assertThat(ApelidosProduto.validar(List.of("Rosh", "ROSH", "rósh", "bowl"), null))
                .extracting(ApelidosProduto.Apelido::alias).containsExactly("Rosh", "bowl");
    }

    @Test
    void igualAoNomeDoProdutoEDescartado() {
        assertThat(ApelidosProduto.validar(List.of("fornilho aluminio", "rosh"), "Fornilho Alumínio"))
                .extracting(ApelidosProduto.Apelido::alias).containsExactly("rosh");
        // Sem o nome (conferência prévia), nada é descartado por isso.
        assertThat(ApelidosProduto.validar(List.of("fornilho aluminio"), null)).hasSize(1);
    }

    @Test
    void nuloEListaVazia() {
        assertThat(ApelidosProduto.validar(null, "x")).isEmpty();
        assertThat(ApelidosProduto.validar(List.of(), "x")).isEmpty();
    }

    @Test
    void vazio_nulo_ouSoEspacos_recusa() {
        assertThatThrownBy(() -> ApelidosProduto.validar(List.of("rosh", "   "), null))
                .isInstanceOf(AliasInvalidoException.class).hasMessageContaining("aliases[1]");
        assertThatThrownBy(() -> ApelidosProduto.validar(Arrays.asList("rosh", null), null))
                .isInstanceOf(AliasInvalidoException.class).hasMessageContaining("aliases[1]");
    }

    @Test
    void ate60Caracteres() {
        String sessenta = "a".repeat(60);
        assertThat(ApelidosProduto.validar(List.of(sessenta), null)).hasSize(1);
        assertThatThrownBy(() -> ApelidosProduto.validar(List.of(sessenta + "b"), null))
                .isInstanceOf(AliasInvalidoException.class).hasMessageContaining("60");
        // Os espaços das pontas não contam.
        assertThat(ApelidosProduto.validar(List.of("  " + sessenta + "  "), null)).hasSize(1);
    }

    @Test
    void ate20PorProduto_contadosDepoisDeJuntarOsRepetidos() {
        List<String> vinte = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            vinte.add("apelido " + i);
        }
        assertThat(ApelidosProduto.validar(vinte, null)).hasSize(20);

        List<String> comRepetidos = new ArrayList<>(vinte);
        comRepetidos.add("APELIDO 0");
        assertThat(ApelidosProduto.validar(comRepetidos, null)).hasSize(20);

        List<String> vinteEUm = new ArrayList<>(vinte);
        vinteEUm.add("outro");
        assertThatThrownBy(() -> ApelidosProduto.validar(vinteEUm, null))
                .isInstanceOf(AliasInvalidoException.class).hasMessageContaining("20");
    }
}
