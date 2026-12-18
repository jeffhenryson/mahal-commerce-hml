package com.cernecommerce.core.domain.model.crm;

import java.time.Instant;

/**
 * Uma mensagem da loja para um cliente.
 *
 * @param oportunidade nula em {@link CanalContato#AUTOMACAO}
 * @param enviadoPor   nulo em {@link CanalContato#AUTOMACAO}
 * @param retornoAte   até quando uma compra conta como retorno; fixado no envio
 * @param presenteEntryId o ganho de cashback que foi junto; quase sempre nulo
 */
public record ContatoCliente(Long id, Long customerId, String oportunidade, CanalContato canal, String enviadoPor,
        Instant enviadoEm, Instant retornoAte, Instant desfeitoEm, Instant voltouEm,
        Long presenteEntryId) {

    public static ContatoCliente novo(Long customerId, String oportunidade, CanalContato canal, String enviadoPor,
            Instant enviadoEm, Instant retornoAte) {
        return new ContatoCliente(null, customerId, oportunidade, canal, enviadoPor, enviadoEm, retornoAte, null,
                null, null);
    }

    public ContatoCliente comPresente(Long entryId) {
        return new ContatoCliente(id, customerId, oportunidade, canal, enviadoPor, enviadoEm, retornoAte, desfeitoEm,
                voltouEm, entryId);
    }

    /** O retorno é o pagamento do marcado, não uma compra nova. */
    public boolean cobranca() {
        return Oportunidade.FIADO_VENCIDO.codigo().equals(oportunidade);
    }
}
