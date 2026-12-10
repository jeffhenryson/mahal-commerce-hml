package com.cernecommerce.core.domain.model.crm;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Marcação interna de um cliente que exige atenção. No máximo uma ativa ({@code removidoEm} nulo) por cliente;
 * as removidas ficam como histórico.
 *
 * @param descricao relato factual, só para quem gerencia
 * @param orientacao o que a equipe deve fazer, visível a todo operador
 */
public record ClienteAtencao(Long id, Long customerId, NivelAtencao nivel, MotivoAtencao motivo, String descricao,
        String orientacao, LocalDate revisarEm, String marcadoPor, Instant marcadoEm, Instant removidoEm,
        String removidoPor, String motivoRemocao) {

    public static ClienteAtencao nova(Long customerId, NivelAtencao nivel, MotivoAtencao motivo, String descricao,
            String orientacao, LocalDate revisarEm, String marcadoPor, Instant agora) {
        return new ClienteAtencao(null, customerId, nivel, motivo, descricao, orientacao, revisarEm, marcadoPor, agora,
                null, null, null);
    }

    /** Altera a marcação ativa; quem marcou e quando continuam os da criação. */
    public ClienteAtencao alterada(NivelAtencao novoNivel, MotivoAtencao novoMotivo, String novaDescricao,
            String novaOrientacao, LocalDate novaRevisao) {
        return new ClienteAtencao(id, customerId, novoNivel, novoMotivo, novaDescricao, novaOrientacao, novaRevisao,
                marcadoPor, marcadoEm, removidoEm, removidoPor, motivoRemocao);
    }

    public ClienteAtencao comNivel(NivelAtencao novoNivel) {
        return alterada(novoNivel, motivo, descricao, orientacao, revisarEm);
    }

    public ClienteAtencao removida(String por, String motivoDaRemocao, Instant agora) {
        return new ClienteAtencao(id, customerId, nivel, motivo, descricao, orientacao, revisarEm, marcadoPor,
                marcadoEm, agora, por, motivoDaRemocao);
    }

    /** A descrição é sensível: fora do {@code toString} para não vazar num log. */
    @Override
    public String toString() {
        return "ClienteAtencao[id=" + id + ", customerId=" + customerId + ", nivel=" + nivel + "]";
    }
}
