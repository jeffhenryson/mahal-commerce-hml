package com.cernecommerce.core.domain.model.crm;

import com.cernecommerce.adapter.in.dtos.request.ClienteListaParams;
import com.cernecommerce.core.domain.exception.crm.InvalidCustomerFilterException;
import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.time.Instant;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SegmentoSalvoTest {

    private static SegmentoSalvo segmento(Map<String, ?> criterios) {
        return new SegmentoSalvo(1L, " Sumidos ", " ", SegmentoSalvo.lerCriterios(criterios), "ana", Instant.EPOCH,
                Instant.EPOCH);
    }

    private static void recusa(Map<String, ?> criterios, String param) {
        assertThatThrownBy(() -> SegmentoSalvo.lerCriterios(criterios))
                .isInstanceOfSatisfying(InvalidCustomerFilterException.class,
                        e -> assertThat(e.param()).isEqualTo(param));
    }

    /** Filtro novo na lista precisa entrar também no segmento. */
    @Test
    void aceitaOsMesmosParametrosDaLista() {
        RecordComponent[] campos = ClienteListaParams.class.getRecordComponents();
        assertThat(SegmentoSalvo.DE_A4).containsExactlyInAnyOrderElementsOf(
                Arrays.stream(campos).map(RecordComponent::getName).toList());
        assertThat(FiltroClienteParser.LISTAS).containsExactlyInAnyOrderElementsOf(Arrays.stream(campos)
                .filter(c -> c.getType() == List.class).map(RecordComponent::getName).collect(Collectors.toSet()));
    }

    @Test
    void jsonViraOFiltroDaLista() {
        SegmentoSalvo s = segmento(Map.of("semComprarDias", 60, "vip", true, "canal", List.of("balcao", "MESA"),
                "estagio", "cliente_ativo", "tagId", List.of(7), "atencao", List.of("SUSPEITO"), "search", "maria"));

        assertThat(s.nome()).isEqualTo("Sumidos");
        assertThat(s.descricao()).isNull();
        CustomerFilter f = s.filtro();
        assertThat(f.search()).isEqualTo("maria");
        assertThat(f.estagios()).containsExactly(CustomerStage.CLIENTE_ATIVO);
        assertThat(f.tagIds()).containsExactly(7L);
        assertThat(f.atencao()).containsExactly(NivelAtencao.SUSPEITO);
        assertThat(f.criterios().recencia().semComprarDias()).isEqualTo(60);
        assertThat(f.criterios().compra().canais()).containsExactly("BALCAO", "MESA");
        assertThat(f.criterios().cadastro().vip()).isTrue();
    }

    @Test
    void recusaOQueALista_naoEntende() {
        recusa(Map.of("xpto", "1"), "xpto");
        for (String daPagina : List.of("page", "size", "sort", "direction", "ids", "segmentoSalvoId")) {
            recusa(Map.of("vip", true, daPagina, "1"), daPagina);
        }
        recusa(Map.of("semComprarDias", "muitos"), "semComprarDias");
        recusa(Map.of("semComprarDias", List.of(30, 60)), "semComprarDias");
        recusa(Map.of("estagio", "XPTO"), "estagio");
        recusa(Map.of("segmento", "XPTO"), "segmento");
        recusa(Map.of("vip", Map.of("a", 1)), "vip");
        recusa(Map.of("produtoSku", "A", "compradoNosDias", 30, "compradoDe", "2026-01-01"), "compradoNosDias");
    }

    /** Vazio seria a base inteira, e uma automação dispararia para todos. */
    @Test
    void recusaSegmentoQueNaoFiltraNada() {
        recusa(null, "criterios");
        recusa(Map.of(), "criterios");
        recusa(Map.of("vip", false, "search", " "), "criterios");
        recusa(Map.of("periodo", "12M"), "criterios");
        recusa(Map.of("compradoNosDias", 30), "criterios");
        Map<String, Object> nulo = new HashMap<>();
        nulo.put("cidade", null);
        recusa(nulo, "criterios");
    }
}
