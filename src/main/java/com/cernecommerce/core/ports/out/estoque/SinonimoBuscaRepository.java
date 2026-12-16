package com.cernecommerce.core.ports.out.estoque;

import com.cernecommerce.core.domain.model.estoque.busca.SinonimoBusca;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Sinônimos de busca (V235, {@code search_synonym} e {@code search_synonym_expansion}). */
public interface SinonimoBuscaRepository {

    /** Todos, ordenados pelo termo normalizado. */
    List<SinonimoBusca> findAll();

    Optional<SinonimoBusca> findById(Long id);

    Optional<SinonimoBusca> findByTermoNorm(String termoNorm);

    SinonimoBusca save(SinonimoBusca sinonimo);

    void deleteById(Long id);

    /** As expansões de cada termo normalizado dado que tem sinônimo; os sem sinônimo não aparecem. */
    Map<String, List<String>> expansoes(Collection<String> termosNorm);
}
