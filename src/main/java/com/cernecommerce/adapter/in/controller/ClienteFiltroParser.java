package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.in.dtos.request.ClienteListaParams;
import com.cernecommerce.core.domain.model.crm.CriteriosCliente;
import com.cernecommerce.core.domain.model.crm.FiltroClienteParser;

import java.lang.reflect.RecordComponent;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Leva os parâmetros da requisição, pelo nome, ao {@link FiltroClienteParser}, que é quem converte e valida. */
final class ClienteFiltroParser {

    private ClienteFiltroParser() {
    }

    static CriteriosCliente parse(ClienteListaParams p) {
        if (p == null) {
            return CriteriosCliente.NENHUM;
        }
        Map<String, List<String>> valores = new HashMap<>();
        for (RecordComponent campo : ClienteListaParams.class.getRecordComponents()) {
            Object valor;
            try {
                valor = campo.getAccessor().invoke(p);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
            if (valor instanceof String texto) {
                valores.put(campo.getName(), List.of(texto));
            } else if (valor instanceof List<?> lista) {
                valores.put(campo.getName(), lista.stream().filter(String.class::isInstance).map(String.class::cast)
                        .toList());
            }
        }
        return FiltroClienteParser.parse(valores);
    }

    static List<Long> idsDoExport(List<String> valores) {
        return FiltroClienteParser.idsDoExport(valores);
    }
}
