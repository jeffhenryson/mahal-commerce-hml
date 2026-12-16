package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.estoque.busca.SinonimoBusca;

import java.util.List;

/** Sinônimos de busca da loja (PROMPT_BACKEND_BUSCA_PRODUTOS §5, fatia D). */
public interface SinonimosBuscaUseCase {

    /** Todos, ordenados pelo termo. */
    List<SinonimoBusca> listar();

    /**
     * @throws com.cernecommerce.core.domain.exception.estoque.SinonimoInvalidoException fora das regras
     * @throws com.cernecommerce.core.domain.exception.estoque.SinonimoDuplicadoException termo já cadastrado
     */
    SinonimoBusca criar(String termo, List<String> expandePara, String usuario);

    /**
     * @throws com.cernecommerce.core.domain.exception.estoque.SinonimoNaoEncontradoException id inexistente
     * @throws com.cernecommerce.core.domain.exception.estoque.SinonimoInvalidoException fora das regras
     * @throws com.cernecommerce.core.domain.exception.estoque.SinonimoDuplicadoException termo de outro sinônimo
     */
    SinonimoBusca atualizar(Long id, String termo, List<String> expandePara);

    /** @throws com.cernecommerce.core.domain.exception.estoque.SinonimoNaoEncontradoException id inexistente */
    void excluir(Long id);
}
