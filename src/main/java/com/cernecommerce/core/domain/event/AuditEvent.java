package com.cernecommerce.core.domain.event;

import java.time.Instant;
import java.util.Map;

/**
 * Evento de auditoria do domínio.
 *
 * <p>Publicado via {@link org.springframework.context.ApplicationEventPublisher} pelos controllers
 * (adapter/in) e consumido por {@code AuditEventListener} na camada de infra.
 * Por ser um record de domínio sem dependências de framework, pode ser publicado
 * por qualquer camada sem quebrar o isolamento da arquitetura hexagonal.</p>
 */
public record AuditEvent(EventType type, String username, Instant timestamp, Map<String, Object> details) {

    public enum EventType {
        // Auth
        USER_LOGGED_IN, USER_LOGGED_OUT, USER_SESSIONS_CLEARED,
        LOGIN_FAILED, ACCOUNT_LOCKED, TOKEN_THEFT_DETECTED, ACCESS_DENIED,
        // User lifecycle
        USER_REGISTERED, USER_EMAIL_VERIFIED,
        USER_CREATED, USER_DELETED, USER_UPDATED, USER_EMAIL_CHANGED,
        USER_ROLE_ASSIGNED, USER_ROLE_REMOVED, USER_ENABLED, USER_DISABLED,
        USER_PASSWORD_CHANGED, USER_INVITE_ACCEPTED,
        // Ações de um admin sobre a conta de outra pessoa
        USER_PASSWORD_RESET_SENT, USER_TEMP_PASSWORD_SET, USER_2FA_REQUIRED, USER_2FA_RESET,
        USER_SESSIONS_REVOKED, USER_EMAIL_FORCED, USER_RESTORED,
        // Password reset
        PASSWORD_RESET_REQUESTED, PASSWORD_RESET_COMPLETED,
        // Email change
        EMAIL_CHANGE_REQUESTED, EMAIL_CHANGE_CONFIRMED,
        // RBAC management
        ROLE_CREATED, ROLE_DELETED,
        PERMISSION_CREATED, PERMISSION_DELETED,
        PERMISSION_ASSIGNED_TO_ROLE, PERMISSION_REMOVED_FROM_ROLE,
        // 2FA
        TOTP_ENABLED, TOTP_DISABLED, TOTP_BACKUP_CODES_REGENERATED, TOTP_REPLACED,
        // DEV elevation
        DEV_ELEVATION_COMPLETED,
        // OAuth
        OAUTH_GOOGLE_LOGIN, OAUTH_GOOGLE_DISABLED_ATTEMPT,
        // Conta criada ou vinculada ao Google neste login — vira alerta de segurança para o dono.
        OAUTH_GOOGLE_LINKED,
        // Estoque
        PRODUCT_CREATED, WAREHOUSE_CREATED, STOCK_MOVEMENT_REGISTERED, REORDER_POINT_SET,
        // EST-F025 — a conversão entre SKUs é UM ato do operador que produz DOIS movimentos. Um
        // STOCK_MOVEMENT_REGISTERED por ponta descreveria uma saída e uma entrada sem relação
        // aparente, e a trilha perderia justamente o que importa auditar: que foram a mesma decisão.
        // Mesma lição de PDV-C014, que tirou a comanda do EventType emprestado.
        STOCK_CONVERTED,
        // EST-F039 — transferência entre depósitos: mesmo raciocínio, um ato com duas pontas.
        STOCK_TRANSFERRED,
        // EST-F027 — descartar uma lata pela metade é uma DECISÃO do atendente, e é a única parte
        // da lata que não aparece em stock_movement: a SAIDA da lata nova está lá, o descarte da
        // velha não movimenta nada (a unidade já tinha saído do saldo quando foi aberta).
        OPEN_PACKAGE_REPLACED,
        // EST-F037 — "Acabou": a lata fechada à mão, sem abrir outra. Também sem movimento de estoque.
        OPEN_PACKAGE_FINISHED,
        // EST-F033 — cadastrar uma lata que já estava aberta é a única entrada no contador sem
        // SAIDA por trás: sem este evento, nada diria quem declarou quantas sessões ela tinha.
        OPEN_PACKAGE_REGISTERED,
        // "Repor sozinha" (V202) — quem ligou a troca automática e com que limite; e cada troca feita
        // pelo SISTEMA, que não tem autor humano (mesma lógica de STOCK_PACKAGE_BROKEN).
        OPEN_PACKAGE_AUTO_REPLACE_SET, OPEN_PACKAGE_AUTO_REPLACED,
        // O gerente corrigiu quantas sessões a lata aberta já fez (PATCH /open-packages/{sku}/uses):
        // só a contagem muda, sem stock_movement, então o antes/depois só existe aqui.
        OPEN_PACKAGE_USES_ADJUSTED,
        // EST-F032 — ligar/desligar embalagem muda o que a próxima venda faz sozinha (abrir maço,
        // abrir carteira); a quebra em si é decisão do SISTEMA, sem autor humano, e por isso tem
        // evento próprio além dos dois movimentos no ledger.
        PACKAGING_DEFINED, PACKAGING_REMOVED, STOCK_PACKAGE_BROKEN,
        // PDV-F043 — venda offline: o lote sincronizado (contagens), a venda recusada que foi para
        // revisão, e as duas saídas da revisão — reenviada ou descartada com motivo, que é dinheiro
        // acertado fora do sistema e precisa de autor.
        OFFLINE_SALES_SYNCED, OFFLINE_SALE_REJECTED, OFFLINE_SALE_RETRIED, OFFLINE_SALE_DISCARDED,
        // COM-F001 — cadastro de fornecedor é dado de compliance (taxId entra em nota fiscal), e
        // ativar/desativar tem evento próprio pelo mesmo motivo de PRODUCT_DEACTIVATED: tirar um
        // fornecedor de circulação é uma decisão, corrigir a razão social dele é uma digitação.
        SUPPLIER_CREATED, SUPPLIER_UPDATED, SUPPLIER_ACTIVATED, SUPPLIER_DEACTIVATED,
        PRODUCT_UPDATED, PRODUCT_ACTIVATED, PRODUCT_DEACTIVATED, PRODUCT_PRICE_CHANGED,
        // V219/V222 — Produto em teste marcado/desmarcado (abre ou descarta o teste).
        PRODUCT_TEST_FLAG_CHANGED,
        // V222 — decisão do teste (Aprovar/Observar/Reprovar), troca de início/prazo e a configuração do estoque.
        PRODUTO_TESTE_DECIDIDO, PRODUTO_TESTE_ALTERADO, ESTOQUE_CONFIG_UPDATED,
        // V223/V224 — caixas: interruptor "Controlar por caixas" e abertura de caixa (venda, manual).
        STOCK_BOX_CONTROL_CHANGED, STOCK_BOX_OPENED,
        // EST-F026 — distinto de PRODUCT_DEACTIVATED pela mesma razão que aquele é distinto de
        // PRODUCT_UPDATED: desativar preserva a linha e a trilha, excluir apaga as duas. Só
        // alcançável para rascunho, e é o único evento do módulo cujo objeto não existe mais
        // depois dele — daí gravar o nome junto do SKU, que é tudo o que restará.
        PRODUCT_DELETED,
        // EST-F054 — exclusão lógica de produto publicado e o caminho de volta.
        PRODUCT_ARCHIVED,
        PRODUCT_RESTORED,
        // EST-F030 — troca de SKU reescreve a identidade do produto em todo o histórico; o evento
        // guarda antigo e novo, porque depois dele o SKU antigo não aparece em lugar nenhum.
        PRODUCT_SKU_CHANGED,
        // EST-F031 — cadastro do kit montável.
        KIT_TEMPLATE_CREATED, KIT_TEMPLATE_UPDATED, KIT_TEMPLATE_DELETED,
        // Promoção por quantidade ("leve 4 por R$ 10").
        QUANTITY_PROMOTION_CREATED, QUANTITY_PROMOTION_UPDATED, QUANTITY_PROMOTION_ACTIVATED,
        QUANTITY_PROMOTION_DEACTIVATED, QUANTITY_PROMOTION_DELETED,
        WAREHOUSE_UPDATED, WAREHOUSE_ACTIVATED, WAREHOUSE_DEACTIVATED,
        STOCK_COUNT_OPENED, STOCK_COUNT_CLOSED, STOCK_COUNT_CANCELLED, STOCK_COUNT_PAUSED, STOCK_COUNT_RESUMED,
        STOCK_COUNT_ASSIGNED, STOCK_COUNT_ITEM_COUNTED, STOCK_COUNT_SUBMITTED, STOCK_COUNT_ITEM_DECIDED,
        STOCK_COUNT_APPROVED, STOCK_BOX_LOST, STOCK_BOX_CREATED, KIT_RECIPE_CHANGED,
        PRODUCT_LOT_TRACKED_ENABLED, PRODUCT_LOT_TRACKED_DISABLED,
        PRODUCT_IMAGE_UPLOADED,
        CATEGORY_CREATED, CATEGORY_UPDATED, CATEGORY_ACTIVATED, CATEGORY_DEACTIVATED, CATEGORY_MERGED,
        BRAND_CREATED, BRAND_UPDATED, BRAND_ACTIVATED, BRAND_DEACTIVATED, BRAND_MERGED,
        REORDER_POINT_DELETED,
        ATTRIBUTE_TYPE_CREATED,
        REPLENISHMENT_ITEM_ADDED, REPLENISHMENT_ITEM_UPDATED, REPLENISHMENT_ITEM_REMOVED,
        REPLENISHMENT_LIST_CLEARED,
        // Pedidos de clientes (V208): produtos que a loja não tem. Payload com productRequestId.
        PRODUCT_REQUEST_CREATED, PRODUCT_REQUEST_STATUS_CHANGED, PRODUCT_REQUEST_ENTRY_ADDED,
        PRODUCT_REQUEST_LINKED, PRODUCT_REQUEST_NOTIFIED,
        // CRM
        CUSTOMER_CREATED, CUSTOMER_UPDATED, CUSTOMER_NOTE_ADDED, CUSTOMER_STAGE_CHANGED,
        /** V206 — perfil do cliente excluído (anonimização LGPD). Payload só com customerId. */
        CUSTOMER_DELETED,
        /** V231 — cliente "de olho". Payload com customerId e nível antes/depois, nunca a descrição. */
        CUSTOMER_ATENCAO_MARKED, CUSTOMER_ATENCAO_UPDATED, CUSTOMER_ATENCAO_OCCURRENCE_ADDED,
        CUSTOMER_ATENCAO_REMOVED,
        /** V240 — segmento salvo. Payload com segmentId e nome. */
        CUSTOMER_SEGMENT_CREATED, CUSTOMER_SEGMENT_UPDATED, CUSTOMER_SEGMENT_DELETED,
        /** V241 — dois cadastros viraram um. Payload com customerId (quem ficou), origemId e os ids por tabela. */
        CUSTOMER_MERGED,
        /** V245 — limites, textos e presente das oportunidades. Payload com os campos que mudaram. */
        CRM_OPORTUNIDADES_CONFIG_CHANGED,
        // Ecommerce (ECM-F001, Fatia 8) — distinto de CUSTOMER_CREATED: nasce de autocadastro
        // público em /shop/register, não de um operador com CRM_CUSTOMER_MANAGE.
        CUSTOMER_MARKETPLACE_REGISTERED,
        TAG_CREATED, TAG_DELETED, CUSTOMER_TAG_ADDED, CUSTOMER_TAG_REMOVED,
        CAMPAIGN_AUTOMATION_CREATED, CAMPAIGN_AUTOMATION_DELETED, CAMPAIGN_AUTOMATION_DISPATCHED,
        CAMPAIGN_AUTOMATION_TOGGLED, CAMPAIGN_AUTOMATION_UPDATED, CAMPAIGN_AUTOMATION_TESTED,
        CUSTOMER_LIST_EXPORTED,
        // PDV — ciclo de caixa
        CASH_SESSION_OPENED, CASH_SESSION_CLOSED, CASH_MOVEMENT_REGISTERED,
        // PDV — comanda de mesa (PDV-C014). Até aqui a comanda inteira andava pendurada em
        // STOCK_MOVEMENT_REGISTERED, discriminada por `origin`. No lançamento e no cancelamento
        // isso era ao menos fiel (o estoque de fato se move); no FECHAMENTO não era — closeComanda
        // não toca em saldo, e o evento entrava na trilha de movimentação de estoque descrevendo
        // algo que não aconteceu. Abrir mesa, por sua vez, não deixava rastro nenhum, ao contrário
        // de abrir caixa. O rastro item a item continua onde sempre esteve: em stock_movement.
        COMANDA_OPENED, COMANDA_CLOSED, COMANDA_CANCELLED,
        COMANDA_ITEM_ADDED, COMANDA_ITEM_REMOVED,
        // PDV-F019 — kit montável lançado/retirado da mesa, como pacote.
        COMANDA_KIT_ADDED, COMANDA_KIT_REMOVED,
        // PDV-F021 — cardápio de sessão da mesa.
        COMANDA_SESSION_ADDED, COMANDA_ROSH_EXTRA_ADDED, SESSION_MENU_CHANGED,
        // PDV-F023
        COMANDA_SESSION_STATUS_CHANGED, COMANDA_FINISHED,
        // PDV-C036 — sessão servida que sai da mesa por desistência, com motivo (a linha não é apagada).
        COMANDA_SESSION_WITHDRAWN,
        // PDV-F044 — o sabor do 2º rosh do duplo, escolhido quando a 1ª sessão acaba.
        COMANDA_ROSH_FLAVOR_SET,
        // PDV-F055 — o "Tornar duplo" desfeito enquanto o 2º rosh ainda estava na fila.
        COMANDA_ROSH_EXTRA_REMOVED,
        // PDV-F058 — sessão editada antes da entrega, com o antes e o depois; PDV-F059 — sessão que
        // passou a pagar no final depois de lançada.
        COMANDA_SESSION_EDITED, COMANDA_SESSION_PAY_LATER,
        // PDV-F061 — adicional incluído na sessão depois do lançamento (inclusive já entregue).
        COMANDA_SESSION_ADDON_ADDED,
        // PDV-F016. COMANDA_MERGED é o que distingue, na trilha, a origem de uma junção de uma
        // mesa abandonada: as duas terminam CANCELADA, mas só o abandono devolveu estoque.
        COMANDA_RENAMED, COMANDA_MERGED, COMANDA_CUSTOMER_LINKED,
        // PDV-F054 — passagem de turno: as mesas abertas mudam de caixa, sem tocar em linha nem estoque.
        COMANDA_TRANSFERRED,
        // PDV-F036 — resposta a "o cliente comprou algo na loja?".
        COMANDA_STORE_PURCHASE_RECORDED,
        // Salão — o cliente entrou na mesa pelo CPF/celular (QR), e as confirmações recusadas (entrar,
        // ver as próprias comandas, chamar na comanda do PDV).
        SALAO_MESA_ENTRADA, SALAO_CONFIRMACAO_RECUSADA,
        // Pedido
        ORDER_STATUS_CHANGED, ORDER_CANCELLED, ORDER_REFUNDED, ORDER_PAYMENT_CORRECTED,
        // PED-F006 — troca de item: devolve um item e entrega outro no mesmo pedido.
        ORDER_ITEM_EXCHANGED,
        // PDV UX parte 4 — cliente vinculado ou trocado depois da venda.
        ORDER_CUSTOMER_LINKED,
        RECEIVABLE_CREATED, RECEIVABLE_PAID, RECEIVABLE_DUE_DATE_CHANGED, RECEIVABLE_CANCELLED,
        // V173 — estorno de um recebimento de marcado lançado por engano (caixa 62).
        RECEIVABLE_PAYMENT_REVERSED,
        CUSTOMER_CREDIT_LIMIT_CHANGED,
        // PDV-F046 — o gerente trocou o teto do limite que o vendedor pode dar.
        ATTENDANT_CREDIT_LIMIT_CAP_CHANGED,
        // PDV-F047 — atividade do operador anotada na sessão de caixa (varrer, trocar dinheiro...).
        CASH_SESSION_ACTIVITY_REGISTERED,
        // Valor recebido por fora do sistema (Pix/cartão na maquininha), lançado ou apagado no caixa.
        OFF_SYSTEM_RECEIPT_REGISTERED, OFF_SYSTEM_RECEIPT_DELETED,
        // PDV-F022 — códigos da 99, rastreio, entregador preenchidos depois da venda.
        ORDER_DELIVERY_UPDATED,
        // Falha ao processar notificação do gateway de pagamento — vira alerta para os devs.
        PAYMENT_WEBHOOK_FAILED,
        // Fatos de negócio que disparam automações do CRM (AutomationEventListener).
        // ORDER_CREATED: checkout da loja online; PDV_SALE_COMPLETED: venda de balcão concluída;
        // PAYMENT_APPROVED/DECLINED: resposta do gateway (≠ PAYMENT_WEBHOOK_FAILED, falha técnica);
        // STOCK_BELOW_REORDER_POINT: mesma regra do e-mail de reposição.
        ORDER_CREATED, PDV_SALE_COMPLETED, PAYMENT_APPROVED, PAYMENT_DECLINED, STOCK_BELOW_REORDER_POINT,
        // Cashback (CRM-F003)
        CASHBACK_RATE_CHANGED, CASHBACK_EARNED,
        // V186 — resgate no balcão/comanda/app e ajuste dos parâmetros do programa.
        CASHBACK_REDEEMED, CASHBACK_SETTINGS_CHANGED,
        // Support
        BUG_REPORT_CREATED,
        // Integrações da loja (e-mail/Resend, WhatsApp, n8n/Make)
        INTEGRATION_UPDATED,
        // Pendência 9 — meta mensal de faturamento.
        SALES_GOAL_UPDATED,
        SALES_GOAL_DELETED,
        // Indicadores — meta de mês já fechado alterada/excluída com confirmação (valores antes e depois).
        SALES_GOAL_CLOSED_MONTH_CHANGED,
        // V215 — horário de funcionamento da loja física.
        STORE_HOURS_UPDATED, STORE_CLOSED_DAY_ADDED, STORE_CLOSED_DAY_REMOVED,
        // Financeiro (FIN-F004)
        CASH_FLOW_ENTRY_CREATED, CASH_FLOW_ENTRY_UPDATED, CASH_FLOW_ENTRY_DELETED
    }

    public static AuditEvent of(EventType type, String username) {
        return new AuditEvent(type, username, Instant.now(), Map.of());
    }

    public static AuditEvent of(EventType type, String username, Map<String, Object> details) {
        return new AuditEvent(type, username, Instant.now(), Map.copyOf(details));
    }
}
