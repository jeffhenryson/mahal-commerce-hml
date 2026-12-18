package com.cernecommerce.adapter.in.dtos.response;

import io.swagger.v3.oas.annotations.media.Schema;
import com.cernecommerce.core.domain.model.crm.CustomerStage;
import lombok.Data;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Data
public class CustomerResponseDTO {
    private Long id;
    private String nome;
    private String contato;
    private String email;
    private String cpf;
    private String origem;
    private Instant cadastradoEm;

    // Estágio manual do Kanban de atendimento (crm/kanban-segmentacao) — valor real, persistido.
    private CustomerStage estagio;

    @Schema(description = "CRM-F012 — data de nascimento (yyyy-MM-dd), se informada.", example = "1990-05-17")
    private LocalDate dataNascimento;

    @Schema(description = "V243 — dia do aniversário; pode existir sem `dataNascimento`.", nullable = true, example = "12")
    private Integer aniversarioDia;

    @Schema(nullable = true, example = "3")
    private Integer aniversarioMes;

    @Schema(description = "V243 — o PDV não pergunta o aniversário antes deste dia (yyyy-MM-dd). Nulo: pode perguntar, se "
            + "não houver aniversário.", nullable = true)
    private LocalDate perguntarAniversarioApos;

    @Schema(description = "Pendência 8 — soma do líquido dos pedidos pagos (PAGO, SEPARADO, ENVIADO, ENTREGUE, "
            + "CONCLUIDO, RESERVADO). Desconta o reembolso parcial. Na lista, do `periodo` pedido; no GET "
            + "por id, de sempre. Nulo só em respostas de escrita (POST/PUT/PATCH), "
            + "que não recalculam.", nullable = true)
    private BigDecimal ltv;

    @Schema(description = "Pendência 8 — saldo de cashback disponível agora. Real na lista e no GET por id; nulo nas "
            + "respostas de escrita.", nullable = true)
    private BigDecimal cashback;

    @Schema(description = "V183 — segmento: Novo, Recorrente, VIP, Em Risco ou Inativo. Recalculado todo dia e ao "
            + "mexer na tag VIP; congelado quando `segmentoManual`. Não confundir com `estagio` (funil manual).",
            example = "Recorrente")
    private String segmento;

    @Schema(description = "V183 — true quando o segmento foi escolhido à mão (PATCH /crm/customers/{id}/segmento).")
    private boolean segmentoManual;

    @Schema(description = "V183 — cidade, opcional.", nullable = true)
    private String cidade;

    @Schema(description = "V183 — URL da foto do cliente.", nullable = true)
    private String avatarUrl;

    @Schema(description = "V206 — true quando o perfil foi excluído (anonimizado, LGPD): nome \"Cliente excluído\" "
            + "e dados pessoais nulos. As listagens e a ficha não devolvem cliente anonimizado.")
    private boolean anonymized;

    @Schema(description = "Pendência 8 — quantidade de pedidos pagos.", nullable = true)
    private Long pedidosCount;

    @Schema(description = "Pendência 8 — LTV dividido pelos pedidos pagos.", nullable = true)
    private BigDecimal ticketMedio;

    @Schema(description = "Pendência 8 — data do último pedido pago; nulo se nunca comprou.", nullable = true)
    private Instant ultimaCompraEm;

    @Schema(description = "Nomes das tags. Reais na lista (em lote, sem N+1), no GET por id e no PATCH de estágio.")
    private List<String> tags;

    @Schema(description = "CRM-F010 — limite de crédito do \"Marcar\": o teto total do cliente, se houver; senão, "
            + "a soma dos limites efetivos de balcão e mesa (CRM-F011). O detalhe por canal está em "
            + "on-account-eligibility.limitsByChannel. No GET por id e, com RECEIVABLE_READ, na lista.",
            nullable = true)
    private BigDecimal creditLimit;

    @Schema(description = "CRM-F010 — saldo marcado em aberto. No GET por id e, com RECEIVABLE_READ, na lista.",
            nullable = true)
    private BigDecimal openBalance;

    @Schema(description = "CRM-F010 — parte do saldo em aberto já vencida. No GET por id e, com RECEIVABLE_READ, "
            + "na lista.", nullable = true)
    private BigDecimal overdueBalance;

    @Schema(description = "CRM-F015 — próximo dia em que algum cashback disponível vence. Nulo sem vencimento ou sem "
            + "CASHBACK_READ.", nullable = true)
    private LocalDate cashbackExpiraEm;

    @Schema(description = "CRM-F015 — quanto vence em cashbackExpiraEm, já sem o que foi resgatado.", nullable = true)
    private BigDecimal cashbackExpiraValor;

    @Schema(description = "CRM-F015 — canal com mais pedidos pagos (no empate, o mais recente): BALCAO, MESA ou "
            + "MARKETPLACE.", nullable = true, example = "BALCAO")
    private String canalPreferido;

    @Schema(description = "CRM-F015 — média de dias entre compras, contando uma por dia. Nulo com menos de 3 dias "
            + "de compra.", nullable = true)
    private Integer frequenciaDias;

    @Schema(description = "V242 — VIP (tem a etiqueta VIP) ou REGULAR. Na lista e no GET por id; nulo nas respostas de "
            + "escrita. O `segmento` VIP fixado à mão, sem a etiqueta, é REGULAR.", nullable = true)
    private com.cernecommerce.core.domain.model.crm.NivelCliente nivel;

    @Schema(description = "V242 — RFM. Nunca nulo na lista e no GET por id; r, f e m nulos em SEM_COMPRAS e PERDIDOS. "
            + "Depois de uma venda, atualiza em instantes.", nullable = true)
    private com.cernecommerce.core.domain.model.crm.ClienteRfm rfm;

    @Schema(description = "V242 — mediana de dias entre compras, contando uma por dia. Nulo com menos de 3 dias de "
            + "compra.", nullable = true)
    private Integer intervaloMedianoDias;

    @Schema(description = "V242 — última compra mais intervaloMedianoDias. Pode estar no passado.", nullable = true)
    private LocalDate proximaCompraEsperada;

    @Schema(description = "V244 — false: pediu para não receber mensagens.")
    private boolean aceitaMensagens;

    @Schema(description = "V244 — o contato mais recente, sem os desfeitos. Na lista e no GET por id; nulo nas respostas de "
            + "escrita e em quem nunca foi contatado. `oportunidade` é nula em AUTOMACAO e, sem RECEIVABLE_READ, em "
            + "fiado-vencido; `por` é nulo em AUTOMACAO.", nullable = true)
    private com.cernecommerce.core.domain.model.crm.UltimoContato ultimoContato;

    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    @Schema(description = "Só na lista com `oportunidade`: os números que explicam por que o cliente está nela.",
            nullable = true)
    private com.cernecommerce.core.domain.model.crm.DadosOportunidade oportunidade;

    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    @Schema(description = "CRM-F015 — só com possiveisDuplicados=true: `grupo` é o menor id do grupo e `motivos`, "
            + "TELEFONE e/ou NOME.", nullable = true)
    private com.cernecommerce.core.domain.model.crm.DetectorDuplicados.Duplicado duplicado;

    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    @Schema(description = "V231 — cliente \"de olho\": só nas respostas internas, e ausente sem marcação ativa.",
            nullable = true)
    private com.cernecommerce.core.domain.model.crm.AtencaoResumo atencao;
}
