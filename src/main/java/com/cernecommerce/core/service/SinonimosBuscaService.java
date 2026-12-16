package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.estoque.SinonimoDuplicadoException;
import com.cernecommerce.core.domain.exception.estoque.SinonimoNaoEncontradoException;
import com.cernecommerce.core.domain.model.estoque.busca.SinonimoBusca;
import com.cernecommerce.core.ports.in.SinonimosBuscaUseCase;
import com.cernecommerce.core.ports.out.estoque.SinonimoBuscaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.List;

/** Sinônimos de busca (PROMPT_BACKEND_BUSCA_PRODUTOS §5, fatia D). A busca os lê em {@code CatalogoListaService}. */
public class SinonimosBuscaService implements SinonimosBuscaUseCase {

    private final SinonimoBuscaRepository repository;
    private final Clock clock;

    public SinonimosBuscaService(SinonimoBuscaRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public List<SinonimoBusca> listar() {
        return repository.findAll();
    }

    @Override
    @Transactional
    public SinonimoBusca criar(String termo, List<String> expandePara, String usuario) {
        SinonimoBusca novo = SinonimoBusca.novo(termo, expandePara, usuario, clock.instant());
        if (repository.findByTermoNorm(novo.termoNorm()).isPresent()) {
            throw new SinonimoDuplicadoException(novo.termo());
        }
        return repository.save(novo);
    }

    @Override
    @Transactional
    public SinonimoBusca atualizar(Long id, String termo, List<String> expandePara) {
        SinonimoBusca atual = repository.findById(id).orElseThrow(() -> new SinonimoNaoEncontradoException(id));
        SinonimoBusca editado = atual.editado(termo, expandePara, clock.instant());
        repository.findByTermoNorm(editado.termoNorm())
                .filter(outro -> !outro.id().equals(id))
                .ifPresent(outro -> {
                    throw new SinonimoDuplicadoException(editado.termo());
                });
        return repository.save(editado);
    }

    @Override
    @Transactional
    public void excluir(Long id) {
        if (repository.findById(id).isEmpty()) {
            throw new SinonimoNaoEncontradoException(id);
        }
        repository.deleteById(id);
    }
}
