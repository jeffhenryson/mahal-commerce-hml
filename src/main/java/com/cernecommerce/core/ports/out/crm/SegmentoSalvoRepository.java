package com.cernecommerce.core.ports.out.crm;

import com.cernecommerce.core.domain.model.crm.SegmentoSalvo;

import java.util.List;
import java.util.Optional;

/** Segmentos salvos ({@code customer_segment}, V240). */
public interface SegmentoSalvoRepository {

    /** Por nome. */
    List<SegmentoSalvo> findAll();

    Optional<SegmentoSalvo> findById(Long id);

    /** Sem diferenciar maiúsculas. */
    Optional<SegmentoSalvo> findByNome(String nome);

    SegmentoSalvo save(SegmentoSalvo segmento);

    void deleteById(Long id);
}
