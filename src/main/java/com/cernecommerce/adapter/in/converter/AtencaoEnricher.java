package com.cernecommerce.adapter.in.converter;

import com.cernecommerce.adapter.in.dtos.response.ComandaResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.CustomerResponseDTO;
import com.cernecommerce.adapter.in.dtos.response.OrderResponseDTO;
import com.cernecommerce.core.domain.model.crm.AtencaoResumo;
import com.cernecommerce.core.ports.in.ClienteAtencaoUseCase;

import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;

/**
 * V231 — põe o resumo "de olho" nas respostas <b>internas</b> (CRM e PDV), em lote.
 *
 * <p>Fica fora dos conversores de propósito: {@code OrderDTOConverter} também monta a resposta do app do cliente,
 * e o resumo nunca pode sair numa rota do cliente. Só controller de operador chama esta classe.</p>
 */
public class AtencaoEnricher {

    private final ClienteAtencaoUseCase atencao;

    public AtencaoEnricher(ClienteAtencaoUseCase atencao) {
        this.atencao = atencao;
    }

    public <T extends CustomerResponseDTO> List<T> clientes(List<T> dtos) {
        return aplicar(dtos, CustomerResponseDTO::getId, CustomerResponseDTO::setAtencao);
    }

    public <T extends CustomerResponseDTO> T cliente(T dto) {
        clientes(List.of(dto));
        return dto;
    }

    public List<ComandaResponseDTO> comandas(List<ComandaResponseDTO> dtos) {
        return aplicar(dtos, ComandaResponseDTO::getCustomerId, ComandaResponseDTO::setAtencao);
    }

    public ComandaResponseDTO comanda(ComandaResponseDTO dto) {
        comandas(List.of(dto));
        return dto;
    }

    public List<OrderResponseDTO> pedidos(List<OrderResponseDTO> dtos) {
        return aplicar(dtos, OrderResponseDTO::getCustomerId, OrderResponseDTO::setAtencao);
    }

    private <T> List<T> aplicar(List<T> dtos, Function<? super T, Long> customerId,
            BiConsumer<? super T, AtencaoResumo> setter) {
        List<Long> ids = dtos.stream().<Long>map(customerId).filter(java.util.Objects::nonNull).distinct().toList();
        if (ids.isEmpty()) {
            return dtos;
        }
        Map<Long, AtencaoResumo> resumos = atencao.resumos(ids);
        if (!resumos.isEmpty()) {
            dtos.forEach(dto -> {
                Long id = customerId.apply(dto);
                if (id != null) {
                    setter.accept(dto, resumos.get(id));
                }
            });
        }
        return dtos;
    }
}
