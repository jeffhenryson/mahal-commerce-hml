package com.cernecommerce.core.domain.model.pagamento;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Linha de pagamento de um {@link com.cernecommerce.core.domain.model.pedido.Order} (PDV-F006).
 *
 * <p>Pagamento mora em tabela própria, fora de {@code Order}, porque o que muda entre balcão e
 * marketplace é só <b>quem confirma</b> — o operador ou o webhook do gateway — não o que é
 * registrado. Várias linhas por pedido = pagamento dividido (ex.: R$50 dinheiro + R$30 débito).</p>
 *
 * <p><b>{@code amount} nunca é negativo, mesmo em dinheiro.</b> Troco não é uma linha de pagamento
 * — é {@code Order.changeAmount}, derivado. Modelar troco como pagamento negativo faria todo
 * {@code SUM(amount)} mentir sobre quanto entrou de fato.</p>
 */
public record OrderPayment(Long id, Long orderId, PaymentMethod method, BigDecimal amount,
        PaymentStatus status, Integer installments, String gatewayRef, Instant authorizedAt,
        Instant capturedAt, Instant createdAt, PaymentChannel channel, PaymentProvider provider,
        Long correctionId, Long originCorrectionId, Instant correctedAt, String correctedBy,
        java.time.LocalDate dueDate, Long refundSessionId, Long captureSessionId,
        PaymentMethod refundedFromMethod) {

    /**
     * Sem a forma de origem do estorno — toda linha que não é um estorno devolvido em outra forma
     * (PDV UX parte 4: {@code refundMethod = DINHEIRO}).
     */
    public OrderPayment(Long id, Long orderId, PaymentMethod method, BigDecimal amount,
            PaymentStatus status, Integer installments, String gatewayRef, Instant authorizedAt,
            Instant capturedAt, Instant createdAt, PaymentChannel channel, PaymentProvider provider,
            Long correctionId, Long originCorrectionId, Instant correctedAt, String correctedBy,
            java.time.LocalDate dueDate, Long refundSessionId, Long captureSessionId) {
        this(id, orderId, method, amount, status, installments, gatewayRef, authorizedAt, capturedAt, createdAt,
                channel, provider, correctionId, originCorrectionId, correctedAt, correctedBy, dueDate,
                refundSessionId, captureSessionId, null);
    }

    /**
     * Sem a sessão da captura — toda linha anterior a PED-F006, e toda captura que não é a diferença
     * de uma troca (essas contam na sessão do pedido).
     */
    public OrderPayment(Long id, Long orderId, PaymentMethod method, BigDecimal amount,
            PaymentStatus status, Integer installments, String gatewayRef, Instant authorizedAt,
            Instant capturedAt, Instant createdAt, PaymentChannel channel, PaymentProvider provider,
            Long correctionId, Long originCorrectionId, Instant correctedAt, String correctedBy,
            java.time.LocalDate dueDate, Long refundSessionId) {
        this(id, orderId, method, amount, status, installments, gatewayRef, authorizedAt, capturedAt, createdAt,
                channel, provider, correctionId, originCorrectionId, correctedAt, correctedBy, dueDate,
                refundSessionId, null);
    }

    /** Sem a sessão do estorno — toda linha que não é REFUNDED, e as REFUNDED anteriores a PED-F004. */
    public OrderPayment(Long id, Long orderId, PaymentMethod method, BigDecimal amount,
            PaymentStatus status, Integer installments, String gatewayRef, Instant authorizedAt,
            Instant capturedAt, Instant createdAt, PaymentChannel channel, PaymentProvider provider,
            Long correctionId, Long originCorrectionId, Instant correctedAt, String correctedBy,
            java.time.LocalDate dueDate) {
        this(id, orderId, method, amount, status, installments, gatewayRef, authorizedAt, capturedAt, createdAt,
                channel, provider, correctionId, originCorrectionId, correctedAt, correctedBy, dueDate, null);
    }

    public OrderPayment {
        if (orderId == null) {
            throw new IllegalArgumentException("orderId é obrigatório");
        }
        if (method == null) {
            throw new IllegalArgumentException("method é obrigatório");
        }
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("amount deve ser maior que zero");
        }
        if (status == null) {
            throw new IllegalArgumentException("status é obrigatório");
        }
        if (installments != null) {
            if (method != PaymentMethod.CREDITO) {
                throw new IllegalArgumentException("installments só existe em pagamento CREDITO");
            }
            if (installments < 1 || installments > 24) {
                throw new IllegalArgumentException("installments deve estar entre 1 e 24");
            }
        }
        if (createdAt == null) {
            throw new IllegalArgumentException("createdAt é obrigatório");
        }
        // PDV-F025 — espelha os CHECKs da V134.
        if (method == PaymentMethod.DINHEIRO && (channel != null || provider != null)) {
            throw new IllegalArgumentException("DINHEIRO não tem canal nem operadora");
        }
        if (provider != null && channel == null) {
            throw new IllegalArgumentException("operadora exige o canal (maquininha ou link)");
        }
        // Espelha o CHECK da V68/V136: status e captura não podem discordar. CORRECTED nasce de
        // CAPTURED e guarda o instante da captura original.
        if ((status == PaymentStatus.CAPTURED || status == PaymentStatus.CORRECTED) != (capturedAt != null)) {
            throw new IllegalArgumentException(
                    "status CAPTURED e capturedAt têm que coexistir: status=" + status + ", capturedAt=" + capturedAt);
        }
        // CRM-F010 — espelha ck_order_payment_on_account.
        if ((method == PaymentMethod.MARCADO) != (status == PaymentStatus.ON_ACCOUNT)
                || (method == PaymentMethod.MARCADO) != (dueDate != null)) {
            throw new IllegalArgumentException("MARCADO, ON_ACCOUNT e dueDate andam juntos");
        }
        // PED-F004 — a sessão do estorno só existe na linha do estorno.
        if (refundSessionId != null && status != PaymentStatus.REFUNDED) {
            throw new IllegalArgumentException("refundSessionId só existe em linha REFUNDED");
        }
        // PED-F006 — a sessão da captura só existe na linha capturada (e na corrigida, que nasce dela).
        if (refundedFromMethod != null && (status != PaymentStatus.REFUNDED || refundedFromMethod == method)) {
            throw new IllegalArgumentException("refundedFromMethod só existe em linha REFUNDED de outra forma");
        }
        if (captureSessionId != null && status != PaymentStatus.CAPTURED && status != PaymentStatus.CORRECTED) {
            throw new IllegalArgumentException("captureSessionId só existe em linha CAPTURED");
        }
        // PDV-F030 — espelha ck_order_payment_corrected.
        if ((status == PaymentStatus.CORRECTED)
                != (correctionId != null && correctedAt != null && correctedBy != null)) {
            throw new IllegalArgumentException("CORRECTED exige correctionId, correctedAt e correctedBy");
        }
    }

    /**
     * Pagamento de balcão: já nasce {@link PaymentStatus#CAPTURED} — o dinheiro está na gaveta no
     * instante da venda, sem passar por autorização assíncrona.
     */
    public static OrderPayment captured(Long orderId, PaymentMethod method, BigDecimal amount,
            Integer installments) {
        return captured(orderId, method, amount, installments, null, null);
    }

    /** Pagamento de balcão com o canal e a operadora da cobrança (PDV-F025). */
    public static OrderPayment captured(Long orderId, PaymentMethod method, BigDecimal amount,
            Integer installments, PaymentChannel channel, PaymentProvider provider) {
        return captured(orderId, method, amount, installments, channel, provider, null);
    }

    /**
     * Pagamento lançado por uma correção (PDV-F030): nasce CAPTURED, como o do balcão, mas carrega
     * a correção que o criou — é o "depois" do histórico de pagamento.
     */
    public static OrderPayment captured(Long orderId, PaymentMethod method, BigDecimal amount,
            Integer installments, PaymentChannel channel, PaymentProvider provider, Long originCorrectionId) {
        Instant now = Instant.now();
        return new OrderPayment(null, orderId, method, amount, PaymentStatus.CAPTURED, installments,
                null, now, now, now, channel, provider, null, originCorrectionId, null, null, null);
    }

    /**
     * PED-F006 — a diferença a pagar de uma troca: CAPTURED como no balcão, mas contada na sessão de
     * caixa <b>de quem fez a troca</b> ({@code captureSessionId}), que não é necessariamente a do
     * pedido — o cliente volta outro dia, em outro turno.
     */
    public static OrderPayment capturedInSession(Long orderId, PaymentMethod method, BigDecimal amount,
            Long captureSessionId) {
        if (captureSessionId == null) {
            throw new IllegalArgumentException("captureSessionId é obrigatório");
        }
        Instant now = Instant.now();
        return new OrderPayment(null, orderId, method, amount, PaymentStatus.CAPTURED, null,
                null, now, now, now, null, null, null, null, null, null, null, null, captureSessionId);
    }

    /**
     * PED-F006 — a diferença a devolver de uma troca: REFUNDED na forma escolhida, sem linha CAPTURED
     * de origem (o crédito é o item devolvido, não um pagamento). Conta na sessão de quem fez a
     * troca; em dinheiro, a cédula sai da gaveta dela.
     */
    public static OrderPayment refundedInSession(Long orderId, PaymentMethod method, BigDecimal amount,
            Long refundSessionId) {
        Instant now = Instant.now();
        return new OrderPayment(null, orderId, method, amount, PaymentStatus.REFUNDED, null, null, now, null,
                now, null, null, null, null, null, null, null, refundSessionId);
    }

    /**
     * Estorna um pagamento {@link PaymentStatus#CAPTURED} (PDV-F007): linha nova, nunca um
     * update na original — mesma regra append-only do resto do ledger. Nasce {@code REFUNDED},
     * com o MESMO método e valor do original: o que voltou é exatamente o que entrou.
     *
     * <p>{@code gatewayRef} não é herdado (fica {@code null}): o estorno é um evento novo, com sua
     * própria referência quando a Fatia 10 (gateway) existir — herdar arriscaria colidir com um
     * índice único de referência de gateway no futuro.</p>
     */
    public static OrderPayment refunded(OrderPayment original) {
        return refunded(original, original.amount(), null);
    }

    /**
     * Estorno de {@code amount} de um pagamento CAPTURED (PED-F004) — o valor inteiro ou só a parte
     * das unidades devolvidas. {@code refundSessionId} é a sessão de caixa <b>onde</b> o estorno foi
     * feito: é nela que o dinheiro sai da gaveta. Nula (quem estornou não tinha caixa aberto), a soma
     * do caixa cai na sessão do pedido, como antes.
     */
    public static OrderPayment refunded(OrderPayment original, BigDecimal amount, Long refundSessionId) {
        if (original.status() != PaymentStatus.CAPTURED) {
            throw new IllegalArgumentException("só se estorna um pagamento CAPTURED");
        }
        if (amount == null || amount.signum() <= 0 || amount.compareTo(original.amount()) > 0) {
            throw new IllegalArgumentException("valor do estorno fora do pagamento: " + amount);
        }
        Instant now = Instant.now();
        return new OrderPayment(null, original.orderId(), original.method(), amount,
                PaymentStatus.REFUNDED, original.installments(), null, now, null, now, original.channel(),
                original.provider(), null, null, null, null, null, refundSessionId);
    }

    /**
     * PDV UX parte 4 — estorno de {@code amount} de um pagamento CAPTURED devolvido em <b>dinheiro da
     * gaveta</b> ({@code refundMethod = DINHEIRO}), qualquer que tenha sido a forma original. A linha
     * nasce {@code DINHEIRO} (é a cédula que sai da gaveta de {@code refundSessionId}) e guarda em
     * {@code refundedFromMethod} a forma de que o valor é descontado. Pagamento original em dinheiro
     * é o estorno comum.
     */
    public static OrderPayment refundedInCash(OrderPayment original, BigDecimal amount, Long refundSessionId) {
        if (original.method() == PaymentMethod.DINHEIRO) {
            return refunded(original, amount, refundSessionId);
        }
        if (original.status() != PaymentStatus.CAPTURED) {
            throw new IllegalArgumentException("só se estorna um pagamento CAPTURED");
        }
        if (amount == null || amount.signum() <= 0 || amount.compareTo(original.amount()) > 0) {
            throw new IllegalArgumentException("valor do estorno fora do pagamento: " + amount);
        }
        if (refundSessionId == null) {
            throw new IllegalArgumentException("estorno em dinheiro exige a sessão de caixa de quem devolve");
        }
        Instant now = Instant.now();
        return new OrderPayment(null, original.orderId(), PaymentMethod.DINHEIRO, amount, PaymentStatus.REFUNDED,
                null, null, now, null, now, null, null, null, null, null, null, null, refundSessionId, null,
                original.method());
    }

    /**
     * A forma de que um estorno é descontado: {@code refundedFromMethod} quando o valor saiu em outra
     * forma (dinheiro da gaveta), senão a própria {@code method}.
     */
    public PaymentMethod sourceMethod() {
        return refundedFromMethod != null ? refundedFromMethod : method;
    }

    /** Reconstitui um pagamento a partir de persistência. */
    public static OrderPayment of(Long id, Long orderId, PaymentMethod method, BigDecimal amount,
            PaymentStatus status, Integer installments, String gatewayRef, Instant authorizedAt,
            Instant capturedAt, Instant createdAt) {
        return of(id, orderId, method, amount, status, installments, gatewayRef, authorizedAt, capturedAt,
                createdAt, null, null);
    }

    /** Reconstitui um pagamento com canal e operadora (PDV-F025). */
    public static OrderPayment of(Long id, Long orderId, PaymentMethod method, BigDecimal amount,
            PaymentStatus status, Integer installments, String gatewayRef, Instant authorizedAt,
            Instant capturedAt, Instant createdAt, PaymentChannel channel, PaymentProvider provider) {
        return of(id, orderId, method, amount, status, installments, gatewayRef, authorizedAt, capturedAt,
                createdAt, channel, provider, null, null, null, null);
    }

    /** Reconstitui um pagamento com o lastro de correção (PDV-F030). */
    public static OrderPayment of(Long id, Long orderId, PaymentMethod method, BigDecimal amount,
            PaymentStatus status, Integer installments, String gatewayRef, Instant authorizedAt,
            Instant capturedAt, Instant createdAt, PaymentChannel channel, PaymentProvider provider,
            Long correctionId, Long originCorrectionId, Instant correctedAt, String correctedBy) {
        return of(id, orderId, method, amount, status, installments, gatewayRef, authorizedAt, capturedAt,
                createdAt, channel, provider, correctionId, originCorrectionId, correctedAt, correctedBy, null);
    }

    /** Reconstitui um pagamento completo, inclusive o vencimento do MARCADO (CRM-F010). */
    public static OrderPayment of(Long id, Long orderId, PaymentMethod method, BigDecimal amount,
            PaymentStatus status, Integer installments, String gatewayRef, Instant authorizedAt,
            Instant capturedAt, Instant createdAt, PaymentChannel channel, PaymentProvider provider,
            Long correctionId, Long originCorrectionId, Instant correctedAt, String correctedBy,
            java.time.LocalDate dueDate) {
        return of(id, orderId, method, amount, status, installments, gatewayRef, authorizedAt, capturedAt,
                createdAt, channel, provider, correctionId, originCorrectionId, correctedAt, correctedBy, dueDate,
                null);
    }

    /** Reconstitui um pagamento completo, inclusive a sessão do estorno (PED-F004). */
    public static OrderPayment of(Long id, Long orderId, PaymentMethod method, BigDecimal amount,
            PaymentStatus status, Integer installments, String gatewayRef, Instant authorizedAt,
            Instant capturedAt, Instant createdAt, PaymentChannel channel, PaymentProvider provider,
            Long correctionId, Long originCorrectionId, Instant correctedAt, String correctedBy,
            java.time.LocalDate dueDate, Long refundSessionId) {
        return of(id, orderId, method, amount, status, installments, gatewayRef, authorizedAt, capturedAt,
                createdAt, channel, provider, correctionId, originCorrectionId, correctedAt, correctedBy, dueDate,
                refundSessionId, null);
    }

    /** Reconstitui um pagamento completo, inclusive a sessão da captura da troca (PED-F006). */
    public static OrderPayment of(Long id, Long orderId, PaymentMethod method, BigDecimal amount,
            PaymentStatus status, Integer installments, String gatewayRef, Instant authorizedAt,
            Instant capturedAt, Instant createdAt, PaymentChannel channel, PaymentProvider provider,
            Long correctionId, Long originCorrectionId, Instant correctedAt, String correctedBy,
            java.time.LocalDate dueDate, Long refundSessionId, Long captureSessionId) {
        return of(id, orderId, method, amount, status, installments, gatewayRef, authorizedAt, capturedAt,
                createdAt, channel, provider, correctionId, originCorrectionId, correctedAt, correctedBy, dueDate,
                refundSessionId, captureSessionId, null);
    }

    /** Reconstitui um pagamento completo, inclusive a forma de origem do estorno em dinheiro (PDV UX parte 4). */
    public static OrderPayment of(Long id, Long orderId, PaymentMethod method, BigDecimal amount,
            PaymentStatus status, Integer installments, String gatewayRef, Instant authorizedAt,
            Instant capturedAt, Instant createdAt, PaymentChannel channel, PaymentProvider provider,
            Long correctionId, Long originCorrectionId, Instant correctedAt, String correctedBy,
            java.time.LocalDate dueDate, Long refundSessionId, Long captureSessionId,
            PaymentMethod refundedFromMethod) {
        return new OrderPayment(id, orderId, method, amount, status, installments, gatewayRef,
                authorizedAt, capturedAt, createdAt, channel, provider, correctionId, originCorrectionId,
                correctedAt, correctedBy, dueDate, refundSessionId, captureSessionId, refundedFromMethod);
    }

    /**
     * Cobrança de gateway criada no checkout (ECM-F004), aguardando confirmação do webhook.
     * {@code gatewayRef} ainda não existe aqui de propósito — o InfinitePay só o revela via
     * webhook, não na criação do link de checkout.
     */
    public static OrderPayment pending(Long orderId, PaymentMethod method, BigDecimal amount) {
        Instant now = Instant.now();
        return new OrderPayment(null, orderId, method, amount, PaymentStatus.PENDING, null,
                null, null, null, now, null, null, null, null, null, null, null);
    }

    /**
     * Confirma um pagamento {@link PaymentStatus#PENDING} como {@link PaymentStatus#CAPTURED}
     * (ECM-F004) — atualiza a MESMA linha, ao contrário de {@link #refunded}. Exceção documentada
     * à regra append-only do ledger: {@code uk_order_payment_gateway_ref} é único, e diferente do
     * estorno (que ganha uma referência própria), a confirmação não tem um segundo identificador
     * para usar — uma segunda linha colidiria no índice. {@code OrderPaymentRepositoryImpl.save}
     * já faz UPDATE (não INSERT) quando o id não é nulo, então nenhuma mudança de persistência é
     * necessária além de não gerar um id novo aqui.
     */
    public OrderPayment confirmCaptured(String gatewayRef, Instant capturedAt) {
        if (status != PaymentStatus.PENDING) {
            throw new IllegalArgumentException("só se confirma um pagamento PENDING");
        }
        if (gatewayRef == null || gatewayRef.isBlank()) {
            throw new IllegalArgumentException("gatewayRef é obrigatório na confirmação");
        }
        if (capturedAt == null) {
            throw new IllegalArgumentException("capturedAt é obrigatório na confirmação");
        }
        return new OrderPayment(id, orderId, method, amount, PaymentStatus.CAPTURED, installments,
                gatewayRef, capturedAt, capturedAt, createdAt, channel, provider, null, null, null, null, null);
    }

    /**
     * Encerra uma cobrança {@link PaymentStatus#PENDING} que nunca vai ser confirmada (PDV-C015) —
     * o pedido montado no app e pago no balcão. Atualiza a MESMA linha, como
     * {@link #confirmCaptured}, e pela mesma razão de fundo: <b>nenhum dinheiro se moveu</b>.
     *
     * <p>A regra append-only do ledger existe para movimento de dinheiro — captura e estorno são
     * eventos, e evento não se apaga. Uma cobrança em aberto não é um evento, é um estado; e uma
     * linha {@code CANCELLED} nova ao lado da {@code PENDING} deixaria a {@code PENDING} de pé,
     * que é exatamente o que este método existe para não deixar.</p>
     */
    public OrderPayment cancelled() {
        if (status != PaymentStatus.PENDING) {
            throw new IllegalArgumentException("só se cancela uma cobrança PENDING");
        }
        return new OrderPayment(id, orderId, method, amount, PaymentStatus.CANCELLED, installments,
                gatewayRef, authorizedAt, null, createdAt, channel, provider, null, null, null, null, null);
    }

    /**
     * Aposenta um pagamento {@link PaymentStatus#CAPTURED} lançado na forma errada (PDV-F030).
     * Atualiza a MESMA linha — a correção é o evento, registrado em {@code order_payment_correction};
     * a linha antiga fica de pé, riscada, como lastro. Sai de toda soma de caixa, que só conta CAPTURED.
     */
    public OrderPayment corrected(Long correctionId, String correctedBy, Instant correctedAt) {
        if (status != PaymentStatus.CAPTURED) {
            throw new IllegalArgumentException("só se corrige um pagamento CAPTURED");
        }
        return new OrderPayment(id, orderId, method, amount, PaymentStatus.CORRECTED, installments,
                gatewayRef, authorizedAt, capturedAt, createdAt, channel, provider, correctionId,
                originCorrectionId, correctedAt, correctedBy, dueDate, null, captureSessionId);
    }

    /**
     * A parte marcada da venda (CRM-F010): ON_ACCOUNT, com vencimento, sem captura — não há dinheiro
     * nenhum na gaveta. Quem acompanha o recebimento é o recebível, não esta linha.
     */
    public static OrderPayment onAccount(Long orderId, BigDecimal amount, java.time.LocalDate dueDate) {
        return new OrderPayment(null, orderId, PaymentMethod.MARCADO, amount, PaymentStatus.ON_ACCOUNT, null,
                null, null, null, Instant.now(), null, null, null, null, null, null, dueDate);
    }
}
