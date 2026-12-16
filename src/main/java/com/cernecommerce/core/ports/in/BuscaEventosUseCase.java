package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.estoque.busca.TelaBusca;
import com.cernecommerce.core.domain.model.estoque.busca.TermoSemResultado;
import com.cernecommerce.core.domain.model.estoque.busca.TipoEventoBusca;

import java.time.LocalDate;
import java.util.List;

/** Registro de buscas e o relatório de termos sem resultado (PROMPT_BACKEND_BUSCA_PRODUTOS §6, fatia E). */
public interface BuscaEventosUseCase {

    /** Dias de guarda do registro (§2.4). */
    int RETENCAO_DIAS = 180;
    /** Eventos aceitos por usuário por minuto; acima disso, descartados sem erro. */
    int LIMITE_POR_MINUTO = 60;

    /**
     * Registra o evento, se ele valer registro (ver {@code EventoBusca.registravel}) e o usuário não tiver passado do
     * limite do minuto. Nunca falha por isso: descartar é silencioso.
     *
     * @return se gravou
     */
    boolean registrar(String termo, TelaBusca tela, TipoEventoBusca tipo, Integer resultados, String sku,
            String username);

    /**
     * Termos sem resultado no período, os mais vezes primeiro. Datas no fuso da loja, as duas inclusivas.
     *
     * @param de nula = 29 dias antes de {@code ate} (30 dias ao todo)
     * @param ate nula = hoje
     * @param tela nula = todas
     * @throws com.cernecommerce.core.domain.exception.estoque.InvalidCatalogFilterException {@code ate} antes de
     *         {@code de}
     */
    List<TermoSemResultado> semResultado(LocalDate de, LocalDate ate, TelaBusca tela, int limite);

    /** Apaga o registro com mais de {@code dias}; devolve quantos eventos. */
    long aplicarRetencao(int dias);
}
