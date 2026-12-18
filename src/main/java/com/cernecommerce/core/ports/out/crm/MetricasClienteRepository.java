package com.cernecommerce.core.ports.out.crm;

import com.cernecommerce.core.domain.model.crm.CalculadoraRfm.Compra;
import com.cernecommerce.core.domain.model.crm.CortesRfm;
import com.cernecommerce.core.domain.model.crm.MatrizRfm;
import com.cernecommerce.core.domain.model.crm.MetricasCliente;
import com.cernecommerce.core.domain.model.crm.SegmentoRfm;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** {@code customerId} nulo é a base inteira. Cliente anonimizado nunca entra. */
public interface MetricasClienteRepository {

    /**
     * Cria as linhas que faltam e trava todas até o fim da transação. Só depois disso os pedidos podem ser lidos: é
     * o que impede dois recálculos ao mesmo tempo de gravarem o número mais velho.
     */
    List<Long> travar(Long customerId, LocalDate hoje, Instant agora);

    List<Compra> compras(Long customerId);

    Optional<CortesRfm> cortes();

    void gravarCortes(CortesRfm cortes);

    /** A data de entrada no segmento só muda quando ele muda. */
    void gravar(List<MetricasCliente> metricas, LocalDate hoje, Instant agora);

    /** Copia o segmento atual para o mês {@code yyyy-MM} do histórico. */
    void gravarHistorico(Long customerId, String mes);

    /** Só as células com alguém. */
    List<MatrizRfm.Celula> celulas();

    /** Só os segmentos com alguém; cliente sem linha conta em SEM_COMPRAS. */
    Map<SegmentoRfm, Long> contarPorSegmento();

    List<MatrizRfm.MesRfm> historico(Long customerId, String desdeMes);

    /** Exclusão do perfil. */
    void apagar(Long customerId);
}
