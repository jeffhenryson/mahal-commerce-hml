package com.cernecommerce.adapter.in.dtos.request;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.List;

/**
 * Filtros novos de {@code GET /crm/customers} e do export (PROMPT_BACKEND_CRM_FICHAS, A4). Todos opcionais e em
 * texto: quem converte e valida é {@code ClienteFiltroParser}, que responde 400 {@code INVALID_FILTER} com o
 * nome do parâmetro em vez do erro genérico de conversão.
 *
 * <p>Datas {@code yyyy-MM-dd} em dias da loja; valores em reais; listas por parâmetro repetido. As flags só
 * filtram com {@code true}.</p>
 */
public record ClienteListaParams(
        @Schema(description = "SEMPRE (padrão) ou 12M: base de pedidos, gasto e ticket nos filtros, nos campos e na "
                + "ordem. ultimaCompraEm é sempre de toda a história", example = "12M")
        String periodo,
        @Schema(description = "Última compra há N dias ou mais; quem nunca comprou fica fora") String semComprarDias,
        @Schema(description = "Comprou nos últimos N dias") String comprouNosDias,
        @Schema(description = "Última compra a partir deste dia") String ultimaCompraDe,
        @Schema(description = "Última compra até este dia, inclusive") String ultimaCompraAte,
        String pedidosMin,
        String pedidosMax,
        @Schema(description = "ltv mínimo, no periodo") String gastoMin,
        @Schema(description = "ltv máximo, no periodo") String gastoMax,
        String ticketMin,
        String ticketMax,
        @Schema(description = "Tem saldo marcado em aberto. Ignorado sem RECEIVABLE_READ") String fiadoAberto,
        @Schema(description = "Tem saldo marcado vencido. Ignorado sem RECEIVABLE_READ") String fiadoVencido,
        @Schema(description = "Saldo aberto maior que o limite efetivo. Ignorado sem RECEIVABLE_READ")
        String limiteEstourado,
        @Schema(description = "Cashback disponível mínimo. Ignorado sem CASHBACK_READ") String cashbackMin,
        @Schema(description = "Tem cashback que vence em até N dias. Ignorado sem CASHBACK_READ")
        String cashbackExpiraDias,
        @Schema(description = "Comprou algum destes SKUs; o SKU do produto conta as variações")
        List<String> produtoSku,
        @Schema(description = "Comprou algum produto destas categorias") List<String> categoriaId,
        @Schema(description = "Comprou algum produto destas marcas") List<String> marcaId,
        @Schema(description = "Comprou por algum destes canais: BALCAO, MESA, MARKETPLACE") List<String> canal,
        @Schema(description = "Início da janela de produtoSku, categoriaId, marcaId e canal") String compradoDe,
        @Schema(description = "Fim da mesma janela, inclusive") String compradoAte,
        @Schema(description = "A mesma janela como últimos N dias; não combina com compradoDe/compradoAte")
        String compradoNosDias,
        @Schema(description = "Teve sessão de mesa na janela salaoDe/salaoAte") String frequentaSalao,
        String salaoDe,
        String salaoAte,
        @Schema(description = "Já usou essência própria") String essenciaPropria,
        @Schema(description = "Mês do aniversário, 1 a 12") String aniversarioMes,
        @Schema(description = "Aniversário de hoje até daqui a N dias") String aniversarioDias,
        String cadastradoDe,
        String cadastradoAte,
        @Schema(description = "Sem acento e sem caixa") List<String> cidade,
        @Schema(description = "Não tem nenhuma destas tags") List<String> semTagId,
        @Schema(description = "Tem a tag VIP") String vip,
        @Schema(description = "Qualquer marcação \"de olho\" ativa. Ignorado sem permissão de ver a atenção")
        String deOlho,
        String semTelefone,
        String semEmail,
        String semCpf,
        @Schema(description = "Só quem não tem dia e mês de aniversário") String semAniversario,
        @Schema(description = "Só clientes com par na base, os do mesmo grupo juntos; preenche duplicado")
        String possiveisDuplicados,
        @Schema(description = "VIP (tem a etiqueta VIP) ou REGULAR") String nivel,
        @Schema(description = "SEM_COMPRAS, PERDIDOS, NOVOS, CAMPEOES, FIEIS, PROMISSORES, PRECISAM_ATENCAO, EM_RISCO "
                + "ou HIBERNANDO") List<String> segmentoRfm,
        @Schema(description = "Nota de recência, 1 a 5") String rfmR,
        @Schema(description = "Nota de frequência, 1 a 5") String rfmF) {
}
