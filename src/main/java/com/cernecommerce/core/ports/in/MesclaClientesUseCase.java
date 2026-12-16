package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.exception.crm.MesclaClientesException.Motivo;
import com.cernecommerce.core.domain.model.crm.CampoMescla;
import com.cernecommerce.core.domain.model.crm.Customer;
import com.cernecommerce.core.domain.model.crm.LadoMescla;
import com.cernecommerce.core.domain.model.crm.NivelAtencao;
import com.cernecommerce.core.domain.model.crm.QuantidadesCliente;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Mescla de dois cadastros da mesma pessoa (PROMPT_BACKEND_CRM_FICHAS, fatia F). O destino fica com tudo o que era da
 * origem, e a origem vira um cadastro anonimizado que aponta para ele. <b>Não tem volta.</b>
 */
public interface MesclaClientesUseCase {

    /** O que aconteceria, sem mudar nada. Os bloqueios vêm na lista, não como erro. */
    Previa previa(Long destinoId, Long origemId);

    /**
     * @param campos campo da API → lado que vale; campo ausente fica com o destino
     * @throws com.cernecommerce.core.domain.exception.crm.MesclaClientesException no primeiro bloqueio
     */
    Resultado mesclar(Long destinoId, Long origemId, Map<String, LadoMescla> campos, String motivo, String username);

    /** @param fiadoAcimaDoLimite o fiado somado passa do limite do destino; não impede a mescla */
    record Previa(Lado destino, Lado origem, List<CampoMescla> conflitos, List<Motivo> bloqueios,
            boolean fiadoAcimaDoLimite) {
    }

    /** @param atencao nulo quando não está "de olho" */
    record Lado(Customer cliente, List<String> tags, QuantidadesCliente quantidades, BigDecimal fiadoAberto,
            BigDecimal limiteCredito, BigDecimal cashbackDisponivel, NivelAtencao atencao) {
    }

    /** @param movidos tabela → ids que trocaram de dono; tabela sem nada não aparece */
    record Resultado(Long destinoId, Long origemId, Map<String, List<Long>> movidos) {
    }
}
