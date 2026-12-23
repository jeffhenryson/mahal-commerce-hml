package com.cernecommerce.adapter.in.assistente;

import com.fasterxml.jackson.databind.node.ObjectNode;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class FerramentaSupportTest {

    @Test
    void json_tira_campos_nulos_em_qualquer_nivel() {
        ObjectNode raiz = FerramentaSupport.objeto().put("total", 2).put("observacao", (String) null);
        raiz.putArray("itens")
                .add(FerramentaSupport.objeto().put("sku", "A").put("preco", (String) null))
                .add(FerramentaSupport.objeto().put("sku", "B"));
        raiz.putObject("vazio").put("x", (String) null);

        assertThat(FerramentaSupport.json(raiz))
                .isEqualTo("{\"total\":2,\"itens\":[{\"sku\":\"A\"},{\"sku\":\"B\"}],\"vazio\":{}}");
    }

    @Test
    void json_de_mapa_tambem_sai_sem_nulos_e_sem_dado_pessoal() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("nome", "Ana");
        m.put("cidade", null);
        m.put("nota", "ligar (11) 98765-4321");
        m.put("lista", List.of(1, 2));

        assertThat(FerramentaSupport.json(m))
                .isEqualTo("{\"nome\":\"Ana\",\"nota\":\"ligar [telefone removido]\",\"lista\":[1,2]}");
    }
}
