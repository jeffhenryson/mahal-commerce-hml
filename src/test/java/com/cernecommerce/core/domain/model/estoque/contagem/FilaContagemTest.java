package com.cernecommerce.core.domain.model.estoque.contagem;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class FilaContagemTest {

    private static final Instant T = Instant.parse("2026-12-09T15:00:00Z");

    private static ItemContagem item(String sku, Long categoria, String sortKey) {
        return ItemContagem.pendente(sku, TipoItemContagem.UNIDADES, categoria, sortKey);
    }

    private static ItemContagem contado(ItemContagem i) {
        return i.registrar(ValoresContados.unidades(BigDecimal.ONE), EsperadoNoMomento.unidades(BigDecimal.ONE),
                true, "ana", T).item();
    }

    @Test
    void ordemPelaChave_eProximoEhOPrimeiroPendente() {
        List<ItemContagem> itens = new ArrayList<>();
        for (int i = 1; i <= 50; i++) {
            ItemContagem it = item("S" + i, 1L, String.format("%04d", i));
            itens.add(i <= 40 ? contado(it) : it);
        }
        FilaContagem fila = FilaContagem.de(itens, Set.of(), Set.of());
        // QA 2: pausou no 40, retomou em outro aparelho → o 41.
        assertThat(fila.proximo(null)).hasValueSatisfying(i -> assertThat(i.sku()).isEqualTo("S41"));
        assertThat(fila.posicao("S41")).isEqualTo(41);
        assertThat(fila.total()).isEqualTo(50);
    }

    @Test
    void depoisDe_pulaParaOPendenteSeguinte_eDaVoltaNoFim() {
        FilaContagem fila = FilaContagem.de(List.of(item("A", 1L, "1"), contado(item("B", 1L, "2")),
                item("C", 1L, "3")), Set.of(), Set.of());
        assertThat(fila.proximo("A")).hasValueSatisfying(i -> assertThat(i.sku()).isEqualTo("C"));
        assertThat(fila.proximo("C")).hasValueSatisfying(i -> assertThat(i.sku()).isEqualTo("A"));
    }

    @Test
    void puladosVaoParaOFim() {
        FilaContagem fila = FilaContagem.de(List.of(item("A", 1L, "1").pular(), item("B", 1L, "2")),
                Set.of(), Set.of());
        assertThat(fila.proximo(null)).hasValueSatisfying(i -> assertThat(i.sku()).isEqualTo("B"));
        assertThat(fila.ordem()).extracting(ItemContagem::sku).containsExactly("B", "A");
    }

    @Test
    void dividida_minhasCategoriasPrimeiro_depoisSemDono_depoisDosOutros() {
        List<ItemContagem> itens = List.of(item("OUTRO", 3L, "1"), item("LIVRE", 2L, "2"), item("MEU", 1L, "3"));
        FilaContagem fila = FilaContagem.de(itens, Set.of(1L), Set.of(3L));
        assertThat(fila.ordem()).extracting(ItemContagem::sku).containsExactly("MEU", "LIVRE", "OUTRO");
    }

    @Test
    void tudoContado_semProximo() {
        FilaContagem fila = FilaContagem.de(List.of(contado(item("A", 1L, "1"))), Set.of(), Set.of());
        assertThat(fila.proximo(null)).isEmpty();
    }

    @Test
    void recontagemAtribuida_vemPrimeiroParaAPessoa_eDepoisParaOsOutros() {
        ItemContagem a = item("A", 1L, "0001");
        ItemContagem b = item("B", 1L, "0002");
        ItemContagem pedida = contado(b).pedirRecontagem(DecisaoDoItem.pedida(DecisaoContagem.RECONTAGEM, null, null,
                "joao", "gerente", T));
        List<ItemContagem> itens = List.of(a, pedida);
        assertThat(FilaContagem.de(itens, java.util.Set.of(), java.util.Set.of(), "joao").proximo(null))
                .get().extracting(ItemContagem::sku).isEqualTo("B");
        assertThat(FilaContagem.de(itens, java.util.Set.of(), java.util.Set.of(), "ana").proximo(null))
                .get().extracting(ItemContagem::sku).isEqualTo("A");
    }
}
