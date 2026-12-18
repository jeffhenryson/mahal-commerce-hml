package com.cernecommerce.core.ports.out.crm;

import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.crm.ClienteMetricas;
import com.cernecommerce.core.domain.model.crm.CustomerFilter;
import com.cernecommerce.core.domain.model.crm.DetectorDuplicados;
import com.cernecommerce.core.domain.model.crm.LimitesOportunidade;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Base de clientes filtrada, ordenada e paginada no banco, com os números de cada cliente agregados na mesma
 * consulta (PROMPT_BACKEND_CRM_FICHAS, fatia A). Nunca devolve cliente anonimizado.
 *
 * <p>É a única fonte de LTV, pedidos e ticket por cliente: a lista e a ficha passam por aqui, para os números
 * baterem.</p>
 */
public interface ClienteListaQuery {

    PageResult<ClienteMetricas> listar(Consulta consulta, int page, int size);

    /** Mesmo filtro e mesma ordem, sem paginar. */
    List<ClienteMetricas> listarTodos(Consulta consulta);

    /** Id, nome e telefone da base inteira, para procurar duplicados. */
    List<DetectorDuplicados.Identidade> identidades();

    /** Origens em uso, em ordem alfabética. */
    List<String> origens();

    /** Cidades em uso, em ordem alfabética. */
    List<String> cidades();

    /**
     * @param limiteBalcao limite do "Marcar" no balcão para quem não tem o próprio
     * @param limiteMesa   o mesmo, na mesa
     * @param limites      das regras de oportunidade
     */
    record Consulta(CustomerFilter filtro, Instant agora, BigDecimal limiteBalcao, BigDecimal limiteMesa,
            LimitesOportunidade limites) {

        public Consulta(CustomerFilter filtro, Instant agora, BigDecimal limiteBalcao, BigDecimal limiteMesa) {
            this(filtro, agora, limiteBalcao, limiteMesa, LimitesOportunidade.PADRAO);
        }
    }
}
