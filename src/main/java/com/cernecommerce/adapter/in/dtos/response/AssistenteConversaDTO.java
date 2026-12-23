package com.cernecommerce.adapter.in.dtos.response;

import java.util.List;

/**
 * {@code turnoEmAndamento}: o servidor ainda está escrevendo uma resposta nesta conversa (o stream
 * pode ter caído no front). Quando passa a {@code false} sem resposta nova, ela não vai chegar.
 * {@code uso}: tokens gastos na conversa inteira, com os turnos regerados e os que falharam (V246).
 */
public record AssistenteConversaDTO(String id, String titulo, List<AssistenteMensagemDTO> mensagens,
        boolean turnoEmAndamento, AssistenteTokensDTO uso) { }
