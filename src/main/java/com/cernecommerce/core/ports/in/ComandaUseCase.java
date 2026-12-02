package com.cernecommerce.core.ports.in;

import com.cernecommerce.core.domain.model.pagamento.OrderPayment;
import com.cernecommerce.core.domain.model.pdv.ComandaHistoryFilter;
import com.cernecommerce.core.domain.model.PageResult;
import com.cernecommerce.core.domain.model.estoque.KitSelection;
import com.cernecommerce.core.domain.model.pdv.Charcoal;
import com.cernecommerce.core.domain.model.pdv.Comanda;
import com.cernecommerce.core.domain.model.pdv.ComandaItem;
import com.cernecommerce.core.domain.model.pdv.ProporcaoMistura;
import com.cernecommerce.core.domain.model.pdv.SessionTimeline;
import com.cernecommerce.core.domain.model.pdv.StorePurchase;
import com.cernecommerce.core.domain.model.pdv.SessionStatus;
import com.cernecommerce.core.domain.model.pedido.ConsumptionMode;
import com.cernecommerce.core.domain.model.pedido.Order;
import com.cernecommerce.core.ports.in.PdvUseCase.PaymentCommand;
import com.cernecommerce.core.ports.in.PdvUseCase.SaleItemCommand;

import java.math.BigDecimal;
import java.util.List;

/**
 * Port de entrada do domínio <b>comanda de mesa</b> (PDV-F009).
 *
 * <p>Endpoints novos, separados de {@link PdvUseCase#registerSale}: a comanda modela um pedido
 * incremental de horas (lounge de narguilé), enquanto a venda de balcão continua sendo pontual.
 * O estoque é debitado item a item assim que ele é lançado — não no fechamento —, porque é isso
 * que o evento físico (essência preparada, carvão trocado) já significa. Ver
 * {@code ComandaService} para o porquê disso não ser transacionalmente atômico ao longo da vida
 * da comanda.</p>
 */
public interface ComandaUseCase {

    /**
     * Abre uma comanda nova na sessão do operador autenticado.
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.CashRegisterSessionNotOwnedException
     *         se a sessão não pertencer a quem está abrindo
     */
    default Comanda openComanda(Long sessionId, String tableOrCustomerLabel, String username) {
        return openComanda(sessionId, tableOrCustomerLabel, null, username);
    }

    /**
     * Abre uma comanda nova, opcionalmente vinculada a um cliente do CRM (PDV-F010).
     *
     * <p>{@code customerId} é o que faz o pedido da mesa sair com nome e gerar cashback — o rótulo
     * da mesa nunca foi vínculo de cadastro.</p>
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.CashRegisterSessionNotOwnedException
     *         se a sessão não pertencer a quem está abrindo
     */
    Comanda openComanda(Long sessionId, String tableOrCustomerLabel, Long customerId, String username);

    /**
     * PDV-C038 — confere, sem gravar nada, que {@code username} pode abrir mesa na sessão: aberta e
     * dele, a mesma regra de {@link #openComanda}. Existe para o controller conferir o caixa ANTES de
     * criar o lead no CRM — senão uma abertura recusada deixava um cliente criado por uma mesa que não
     * existe.
     */
    void requireCanOpenComanda(Long sessionId, String username);

    /**
     * Lança um item na comanda aberta, debitando o estoque na hora.
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.ComandaNotOpenException se a comanda já
     *         estiver fechada ou cancelada
     * @throws com.cernecommerce.core.domain.exception.pedido.ProductNotPricedException se o
     *         produto não tiver preço no catálogo
     * @throws com.cernecommerce.core.domain.exception.estoque.InsufficientStockException se o
     *         saldo for insuficiente
     */
    default Comanda addItem(Long comandaId, String sku, BigDecimal quantity, String username) {
        return addItem(comandaId, sku, quantity, ConsumptionMode.NORMAL, false, null, username);
    }

    /**
     * Lança uma linha de <b>sessão de narguilé</b> na comanda aberta (PDV-F010), debitando o
     * estoque na hora como qualquer outra linha.
     *
     * <p>O preço unitário é resolvido <b>aqui</b>, e não pelo chamador — mesma garantia de sempre.
     * A regra por modo: {@code NORMAL} e {@code SABOR_EXTRA} cobram o preço da variação do sabor;
     * {@code OPEN_ROSH} cobra o {@code openRoshPrice} do produto <b>pai</b>; cortesia e
     * {@code TROCA} gravam zero, sempre com o custo congelado normalmente.</p>
     *
     * @param mode por que a linha existe. Nulo resolve para {@code NORMAL}.
     * @param courtesy linha a preço zero que ainda baixa estoque. Quem chama é responsável por
     *        checar a permissão — ver {@code PdvComandaController}, mesmo padrão de
     *        {@code PDV_SALE_DISCOUNT}.
     * @param linkedItemId linha de origem na mesma comanda, obrigatória em {@code SABOR_EXTRA} e
     *        {@code TROCA}.
     * @throws com.cernecommerce.core.domain.exception.pdv.NotAvailableForTableException se o SKU
     *         não estiver disponível para mesa
     * @throws com.cernecommerce.core.domain.exception.pdv.NotASessionProductException se um modo
     *         de sessão for pedido para um SKU que não é produto de sessão
     * @throws com.cernecommerce.core.domain.exception.pdv.OpenRoshNotPricedException se
     *         {@code OPEN_ROSH} for pedido para produto sem preço de consumo livre
     * @throws com.cernecommerce.core.domain.exception.pdv.LinkedItemRequiredException se a linha
     *         de origem faltar ou não pertencer a esta comanda
     * @throws com.cernecommerce.core.domain.exception.pdv.NotAnOpenRoshException se a
     *         {@code TROCA} apontar para uma linha que não é consumo livre
     */
    default Comanda addItem(Long comandaId, String sku, BigDecimal quantity, ConsumptionMode mode,
            boolean courtesy, Long linkedItemId, String username) {
        return addItem(comandaId, sku, quantity, mode, courtesy, linkedItemId, null, null, username);
    }

    /**
     * Lança a linha carregando também o <b>setup da mesa</b> e o <b>acréscimo do open rosh</b>
     * (PDV-F011).
     *
     * <p>{@code notes} é texto opaco: o servidor grava e devolve, nunca interpreta. Existe porque
     * nem tudo que sai para a mesa é venda — a pinça é equipamento do salão, não é consumida, e
     * lançá-la como cortesia baixaria estoque e apareceria no cupom do cliente como um item de
     * R$ 0 que ele não pediu. Registro não é venda a zero.</p>
     *
     * <p>{@code surchargeAmount} é somado ao preço que o servidor resolve, e por isso só faz
     * sentido em {@code OPEN_ROSH}: nos demais modos a diferença do sabor caro já mora no
     * {@code pricing} da variante. <b>Não é um {@code discountAmount} negativo</b> — acréscimo e
     * desconto são operações opostas com o mesmo peso contábil, e o relatório precisa distinguir
     * "cobramos a mais" de "cobramos a menos". O {@code costPrice} segue congelado: acréscimo é
     * margem, não custo.</p>
     *
     * @param notes registro livre do setup, no máximo {@code ComandaItem.NOTES_MAX_LENGTH}.
     * @param surchargeAmount acréscimo sobre o preço resolvido. Quem chama é responsável por
     *        checar {@code PDV_COMANDA_SURCHARGE} — ver {@code PdvComandaController}, mesmo padrão
     *        de {@code courtesy}.
     * @throws com.cernecommerce.core.domain.exception.pdv.NotesTooLongException se {@code notes}
     *         passar do limite — recusa em vez de truncar, para o operador saber que perdeu o
     *         registro
     * @throws com.cernecommerce.core.domain.exception.pdv.SurchargeInvalidException se o acréscimo
     *         for negativo
     * @throws com.cernecommerce.core.domain.exception.pdv.SurchargeOnCourtesyException se houver
     *         acréscimo numa linha de cortesia
     * @throws com.cernecommerce.core.domain.exception.pdv.SurchargeNotApplicableException se
     *         houver acréscimo fora de {@code OPEN_ROSH}
     */
    Comanda addItem(Long comandaId, String sku, BigDecimal quantity, ConsumptionMode mode, boolean courtesy,
            Long linkedItemId, String notes, BigDecimal surchargeAmount, String username);

    /**
     * Remove uma linha da comanda aberta, devolvendo ao estoque o que ela havia debitado
     * (PDV-F012).
     *
     * <p>Existe porque, até aqui, lançamento errado numa mesa só saía cancelando a comanda
     * <b>inteira</b> — o que devolve tudo ao estoque, encerra a mesa e obriga a relançar item a
     * item um consumo que continua acontecendo.</p>
     *
     * <p><b>As {@code TROCA} penduradas na linha saem junto.</b> Elas são cortesia e não existem
     * sem o consumo livre que as originou, e {@code linked_item_id} é FK auto-referente: deixá-las
     * para trás produziria linha apontando para id inexistente. O {@code SABOR_EXTRA}, ao
     * contrário, é linha própria e pode estar sendo cobrada — a presença dele <b>barra</b> a
     * remoção em vez de ser arrastado, para não tirar valor da conta sem o operador pedir.</p>
     *
     * <p>A devolução é uma {@code ENTRADA} por linha removida, o mesmo padrão de
     * {@link #cancelComanda}. Não exige posse do caixa, como o resto da operação de mesa.</p>
     *
     * @return a comanda sem a linha e sem as trocas dela
     * @throws com.cernecommerce.core.domain.exception.pdv.ComandaNotOpenException se a comanda já
     *         estiver fechada ou cancelada — linha de mesa fechada é histórico, e o pedido gerado
     *         já foi pago
     * @throws com.cernecommerce.core.domain.exception.pdv.ComandaItemNotFoundException se a linha
     *         não estiver nesta comanda
     * @throws com.cernecommerce.core.domain.exception.pdv.LinkedItemIsChargedException se houver
     *         {@code SABOR_EXTRA} pendurado na linha
     */
    Comanda removeItem(Long comandaId, Long itemId, String username);

    /**
     * PDV-C036 — remoção com motivo. Sessão do cardápio já servida (em preparo ou na mesa) e não paga
     * não é apagada: vira desistência — recolhida, cortesia a R$ 0, com o motivo e quem registrou —, e
     * o narguilé volta à casa. Sem motivo nesse caso,
     * {@link com.cernecommerce.core.domain.exception.pdv.SessionWithdrawalReasonRequiredException}; com
     * rosh ligado ainda no salão,
     * {@link com.cernecommerce.core.domain.exception.pdv.LinkedSessionStillActiveException}. Nas demais
     * linhas o motivo é ignorado e a remoção é a de sempre.
     */
    Comanda removeItem(Long comandaId, Long itemId, String username, String reason);

    /**
     * PDV-F019 — lança um kit montável na comanda: uma linha por item escolhido, todas com o mesmo
     * pacote e cada uma com a sua parte do desconto do kit. Preço congelado agora, como todo
     * lançamento; o estoque de cada item sai agora, como em {@link #addItem}.
     *
     * @throws com.cernecommerce.core.domain.exception.estoque.InvalidKitSelectionException se a
     *         escolha não fecha um kit válido no PDV
     */
    Comanda addKit(Long comandaId, KitSelection selection,
            String username);

    /**
     * Tira o pacote inteiro da comanda e devolve o estoque de cada linha.
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.ComandaItemNotFoundException se o pacote
     *         não tiver linha aberta nesta comanda
     */
    Comanda removeKit(Long comandaId, String kitBundleId, String username);

    /**
     * Busca uma comanda pelo id.
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.ComandaNotFoundException se não existir
     */
    Comanda getComanda(Long comandaId);

    /**
     * Comandas abertas — a lista de "mesas ocupadas" (PDV-C007).
     *
     * <p>Os dois filtros são <b>opcionais</b>. Sem {@code sessionId} a listagem é da <b>loja</b>, e
     * não de um caixa: a decisão do dono é <i>caixa por atendente, mesas compartilhadas</i>, e quem
     * assume o posto do colega precisa ver o salão inteiro. Era isso que forçava o cliente a
     * buscar as sessões abertas e disparar uma chamada por sessão.</p>
     *
     * <p>Paginada desde PDV-C012: a rota devolvia {@code List} sem teto, o que era contido pelo
     * tamanho do salão enquanto a listagem era de um caixa só — e deixa de ser quando ela passa a
     * ser da loja.</p>
     */
    PageResult<Comanda> listOpenComandas(Long sessionId, String warehouseCode, int page, int size);

    /** As mesas abertas do cliente, de qualquer caixa, com os itens — o "suas mesas" do QR do Salão. */
    List<Comanda> listOpenComandasByCustomer(Long customerId);

    /**
     * PDV-C056 — dos {@code comandaIds}, os ainda ABERTOS, sem carregar as comandas. Para quem só
     * precisa saber se a mesa continua aberta (a ocupação do QR do Salão, relida a cada poucos segundos).
     */
    java.util.Set<Long> findOpenComandaIds(java.util.Collection<Long> comandaIds);

    /** PDV-C059 — as comandas dos ids, com os itens, numa consulta (em lotes). Id inexistente fica de fora. */
    List<Comanda> listComandasByIds(List<Long> comandaIds);

    /**
     * Fecha a comanda: converte os itens acumulados num {@code Order} concluído, validando os
     * pagamentos contra o total (mesmo contrato de {@link PdvUseCase#registerSale}). O estoque já
     * foi debitado item a item em {@link #addItem} — o fechamento não toca em saldo de novo.
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.ComandaNotOpenException se a comanda já
     *         estiver fechada ou cancelada
     * @throws com.cernecommerce.core.domain.exception.pdv.ComandaEmptyException se não houver
     *         nenhum item lançado
     * <p><b>Desconto (PDV-F014)</b> é de nível de conta — "tira 20 reais" —, mas é <b>rateado entre
     * os itens</b> antes de virar pedido, proporcionalmente ao valor de cada linha
     * ({@code DiscountProration}). Sem o rateio a casa pagaria cashback sobre dinheiro que não
     * recebeu e a margem por item mostraria a venda cheia. O teto é o mesmo do balcão
     * ({@code pdv.sale.max-discount-percent}); quem chama é responsável por checar
     * {@code PDV_COMANDA_DISCOUNT} — ver {@code PdvComandaController}, mesmo padrão de
     * {@code courtesy}.</p>
     *
     * <p><b>Taxa de serviço (PDV-F015)</b> é o oposto: um acréscimo, calculado pelo servidor como
     * percentual sobre o líquido (portanto <b>depois</b> do desconto) e gravado em campo próprio,
     * fora do {@code netAmount} — o líquido é receita da casa, a taxa é repasse ao garçom. Vem
     * aplicada por padrão porque é o padrão do salão; {@code applyServiceFee = false} é o cliente
     * recusando.</p>
     *
     * @param discountAmount abatimento sobre a conta inteira. Nulo ou zero é o caso comum.
     * @param applyServiceFee {@code false} remove a taxa que seria cobrada.
     * @throws com.cernecommerce.core.domain.exception.pedido.DiscountLimitExceededException se o
     *         desconto passar do teto configurado
     * @throws com.cernecommerce.core.domain.exception.pagamento.InsufficientPaymentException se a
     *         soma dos pagamentos não cobrir o total, <b>já com a taxa somada</b>
     */
    default Order closeComanda(Long comandaId, List<PaymentCommand> payments, BigDecimal discountAmount,
            boolean applyServiceFee, String username) {
        return closeComanda(comandaId, payments, discountAmount, applyServiceFee, null, username);
    }

    /**
     * Fecha <b>parte</b> da conta (PDV-F017): gera um pedido só com as linhas de {@code itemIds},
     * marca-as como cobradas e deixa a comanda <b>ABERTA</b> com o restante. Repetido até não sobrar
     * linha, o último fechamento encerra a mesa. {@code itemIds} nulo ou vazio cobra tudo que está
     * em aberto — o comportamento de sempre.
     *
     * <p>É assim que "cada um paga o que consumiu" existe no modelo. O split que já havia
     * (PDV-F006) é de <b>forma de pagamento</b>: divide como se paga, não quem paga o quê.</p>
     *
     * <p>Desconto, taxa de serviço, troco e cashback incidem sobre <b>o escopo</b>, não sobre a mesa
     * inteira — cada conta é um pedido completo e independente, e somar a taxa do salão sobre o
     * consumo alheio seria cobrar duas vezes pelo mesmo serviço.</p>
     *
     * <p>Uma seleção não pode separar linhas amarradas por {@code linkedItemId}: um {@code OPEN_ROSH}
     * e as trocas dele saem na mesma conta ou em nenhuma.</p>
     *
     * @param itemIds linhas a cobrar; nulo/vazio cobra todas as abertas
     * @throws com.cernecommerce.core.domain.exception.pdv.ItemNotOpenInComandaException se algum id
     *         não for de linha aberta desta comanda
     * @throws com.cernecommerce.core.domain.exception.pdv.LinkedItemMustCloseTogetherException se a
     *         seleção separar linhas ligadas
     */
    default Order closeComanda(Long comandaId, List<PaymentCommand> payments, BigDecimal discountAmount,
            boolean applyServiceFee, List<Long> itemIds, String username) {
        return closeComanda(comandaId, payments, discountAmount, applyServiceFee, itemIds, BigDecimal.ZERO, username);
    }

    /**
     * Igual à anterior, com resgate de cashback do cliente da comanda (V186). O resgate abate do
     * total a pagar deste fechamento — depois do desconto e da taxa de serviço (que continua sobre
     * a mercadoria, não encolhe) — e o teto é sobre a mercadoria do escopo. Nulo ou zero: sem resgate.
     *
     * @throws com.cernecommerce.core.domain.exception.cashback.CashbackRedemptionNotAllowedException
     *         fora das regras do programa (422 CASHBACK_*)
     */
    default Order closeComanda(Long comandaId, List<PaymentCommand> payments, BigDecimal discountAmount,
            boolean applyServiceFee, List<Long> itemIds, BigDecimal cashbackToRedeem, String username) {
        return closeComanda(comandaId, payments, discountAmount, applyServiceFee, itemIds, cashbackToRedeem,
                PdvUseCase.BossDiscountRequest.legacy(), username);
    }

    /**
     * Igual à anterior, com o desconto do chefe: {@code discountAmount} tem que bater com
     * {@code bossDiscount.percent() × base elegível} das linhas em aberto (linhas fora dos benefícios
     * ficam de fora, e o rateio é só entre as elegíveis). Só no fechamento da conta inteira (sem
     * {@code itemIds}); com resgate de cashback é {@code 409 BENEFIT_CONFLICT}.
     */
    Order closeComanda(Long comandaId, List<PaymentCommand> payments, BigDecimal discountAmount,
            boolean applyServiceFee, List<Long> itemIds, BigDecimal cashbackToRedeem,
            PdvUseCase.BossDiscountRequest bossDiscount, String username);

    /**
     * Percentual da taxa de serviço vigente (PDV-F015), para a tela mostrar ao operador quanto será
     * cobrado <b>antes</b> de ele fechar — e para o cliente poder recusar com o número na mão.
     *
     * <p>Existe porque a taxa é aplicada por padrão: sem uma forma de consultá-la, a única maneira
     * de descobrir o valor seria fechar a conta, que é tarde demais.</p>
     */
    BigDecimal getServiceFeePercent();

    /**
     * Abandona a comanda sem cobrança, devolvendo ao estoque cada item já debitado
     * ({@code ENTRADA}, mesmo padrão de {@code OrderService.refundOrder}).
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.ComandaNotOpenException se a comanda já
     *         estiver fechada ou cancelada
     */
    Comanda cancelComanda(Long comandaId, String username);

    /** PDV-F029 — idem, com o motivo, que fica no histórico da mesa. */
    Comanda cancelComanda(Long comandaId, String username, String reason);

    /**
     * PDV-F029 — mesas encerradas (FECHADA e CANCELADA), da mais recente para a mais antiga, com os
     * pedidos MESA que geraram e os totais derivados deles.
     */
    PageResult<ComandaHistoryEntry> listHistory(ComandaHistoryFilter filter, int page, int size);

    /** PDV-F029 — uma comanda em qualquer status, com os pedidos que gerou e os pagamentos de cada um. */
    ComandaHistoryEntry getHistoryEntry(Long comandaId);

    /**
     * PDV-F029 — indicadores das mesas FECHADAS no período (encerradas entre {@code from} e
     * {@code to}). Intervalo máximo de 366 dias.
     *
     * @throws com.cernecommerce.core.domain.exception.pedido.InvalidReportPeriodException
     */
    ComandaAnalytics analytics(java.time.Instant from, java.time.Instant to, String warehouseCode);

    /**
     * PDV-F036 — grava a resposta a "o cliente comprou algo na loja?". Uma por mesa, em qualquer
     * status: a pergunta é feita ao recolher a última sessão ou ao encerrar, e pode ser corrigida pelo
     * histórico. Responder de novo sobrescreve.
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.ComandaNotFoundException
     */
    default void recordStorePurchase(Long comandaId, boolean boughtInStore, String username) {
        recordStorePurchase(comandaId, boughtInStore, null, username);
    }

    /**
     * PDV-F036 — como {@link #recordStorePurchase(Long, boolean, String)}, ligando a venda da loja à
     * mesa. Com {@code orderId} a resposta é sempre "comprou"; ligar a mesma venda de novo não duplica.
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.ComandaNotFoundException
     * @throws com.cernecommerce.core.domain.exception.pedido.OrderNotFoundException
     */
    void recordStorePurchase(Long comandaId, boolean boughtInStore, Long orderId, String username);

    /** PDV-F036 — as vendas da loja ligadas à mesa, na ordem em que foram ligadas. */
    List<Order> listStorePurchases(Long comandaId);

    /**
     * PDV-C060 — {@link #listStorePurchases} de várias mesas em duas consultas: comanda → vendas, na
     * ordem do vínculo. A mesa sem venda ligada não aparece no mapa.
     */
    java.util.Map<Long, List<Order>> listStorePurchasesByComandas(java.util.Collection<Long> comandaIds);

    /**
     * Uma mesa encerrada com o que ela gerou. Os totais vêm dos pedidos MESA (inclusive os parciais);
     * {@code totalPaid} ignora pedido reembolsado. {@code paymentsByOrder} só vem no detalhe.
     *
     * <p>PDV-F035: {@code sessions} (a linha do tempo de cada sessão) e os dois intervalos da mesa só
     * vêm no detalhe; na listagem, {@code sessions} é vazia.</p>
     */
    record ComandaHistoryEntry(Comanda comanda, String closedBy, String cancelReason, List<Order> orders,
            java.util.Map<Long, List<OrderPayment>> paymentsByOrder, Long durationMinutes, BigDecimal totalPaid,
            BigDecimal serviceFeeTotal, BigDecimal discountTotal, BigDecimal courtesyTotal, int sessionsCount,
            StorePurchase storePurchase, List<SessionTimeline> sessions, Long aberturaAtePrimeiraSessaoMin,
            Long ultimoRecolhimentoAteEncerramentoMin) {

        public ComandaHistoryEntry {
            sessions = sessions == null ? List.of() : List.copyOf(sessions);
        }

        public ComandaHistoryEntry(Comanda comanda, String closedBy, String cancelReason, List<Order> orders,
                java.util.Map<Long, List<OrderPayment>> paymentsByOrder, Long durationMinutes, BigDecimal totalPaid,
                BigDecimal serviceFeeTotal, BigDecimal discountTotal, BigDecimal courtesyTotal, int sessionsCount) {
            this(comanda, closedBy, cancelReason, orders, paymentsByOrder, durationMinutes, totalPaid,
                    serviceFeeTotal, discountTotal, courtesyTotal, sessionsCount, null, List.of(), null, null);
        }
    }

    /** Indicadores de mesas — os nomes de campo são o contrato do front (Vendas › Mesas). */
    record ComandaAnalytics(int mesas, BigDecimal ticketMedio, long permanenciaMediaMin, BigDecimal receitaTotal,
            BigDecimal taxaServicoTotal, BigDecimal descontoTotal, SessoesNarguile sessoesNarguile,
            List<PorAtendente> porAtendente, List<PorMesa> porMesa, List<PorHora> porHora,
            CompraNaLoja compraNaLoja) {
    }

    /**
     * Sessões das mesas do período. PDV-F035: médias de fase em minutos, sobre as linhas SESSAO que
     * passaram pela fase (nulas sem nenhuma). {@code esperaMediaMin} ignora as pagas no final, que
     * não esperam.
     */
    record SessoesNarguile(int quantidade, BigDecimal receita, Long esperaMediaMin, Long preparoMedioMin,
            Long naMesaMediaMin, int pagasNoFinal, int desistidas) {
    }

    /**
     * PDV-F036 — quantas mesas com sessão terminaram em compra na loja. {@code taxaConversao} é
     * percentual (0–100, duas casas) sobre as respondidas; nulo sem nenhuma resposta.
     */
    record CompraNaLoja(int mesasComSessao, int respondidas, int compraram, BigDecimal taxaConversao) {
    }

    record PorAtendente(String username, int mesas, BigDecimal receita) {
    }

    record PorMesa(String tableLabel, int mesas, BigDecimal receita, long permanenciaMediaMin) {
    }

    record PorHora(int hora, int mesasAbertas, BigDecimal receita) {
    }

    /**
     * Troca o rótulo da mesa (PDV-F016) — o cliente mudou de lugar no salão.
     *
     * <p>Antes disto {@code tableOrCustomerLabel} era imutável, e trocar de mesa só era possível
     * cancelando (o que devolvia tudo ao estoque e encerrava a conta) e relançando item a item.
     * Nada de físico acontece aqui: itens, depósito e sessão de origem seguem os mesmos.</p>
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.ComandaNotOpenException se a comanda não
     *         estiver aberta
     */
    Comanda renameComanda(Long comandaId, String newLabel, String username);

    /**
     * Vincula, troca ou remove ({@code customerId = null}) o cliente do CRM da mesa aberta
     * (PDV-F020). A existência do cliente é checada por quem chama — o controller resolve o
     * cliente no CRM (id existente ou find-or-create do lead) antes de chegar aqui. Vale para as
     * linhas ainda não cobradas: o que já foi pago numa conta dividida mantém o cliente da época.
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.ComandaNotOpenException se a comanda não
     *         estiver aberta
     */
    Comanda linkCustomer(Long comandaId, Long customerId, String username);

    /**
     * Lança uma sessão do cardápio da mesa (PDV-F021): cobra o preço da faixa, mais o upgrade se
     * {@code vasoGrande}, registra a essência (texto) e aloca vaso + utensílios inclusos. Não move
     * estoque.
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.SessionTierNotFoundException faixa
     *         inexistente ou inativa
     * @throws com.cernecommerce.core.domain.exception.pdv.SessionAssetUnavailableException sem
     *         utensílio livre
     * @throws com.cernecommerce.core.domain.exception.pdv.SessionMenuConflictException vaso não
     *         configurado
     */
    Comanda addSession(Long comandaId, Long tierId, String essencia, boolean vasoGrande, String username);

    /**
     * Lança uma sessão com carvão, adicionais pagos e, no rosh duplo, o 2º rosh já pago (PDV-F024).
     * Preço da sessão = faixa + upgrade de vaso + Σ adicionais. No {@code duplo} as duas linhas nascem
     * na mesma transação: a sessão em {@code AGUARDANDO_PAGAMENTO} (PDV-F027 — o pagamento a leva ao
     * preparo) e o rosh a R$ 0 (cortesia, ligado) em {@code NA_FILA}, sem utensílio novo. PDV-F027: a
     * mesa aceita sessões em paralelo; o limite é o utensílio livre.
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.SessionAddonNotFoundException adicional
     *         inexistente ou inativo
     */
    Comanda addSession(Long comandaId, AddSessionCommand command, String username);

    /**
     * PDV-F027 — lança outra sessão com a configuração de {@code sourceItemId} (faixa, vaso, carvão e
     * adicionais), pelo preço <b>atual</b> do cardápio. Sabor nulo repete o da sessão de origem. A
     * origem pode estar em qualquer status, inclusive recolhida: os utensílios são reservados de novo.
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.NotASessionLineException se
     *         {@code sourceItemId} não for uma sessão desta comanda
     */
    Comanda repeatSession(Long comandaId, Long sourceItemId, RepeatSessionCommand command, String username);

    /**
     * O pedido de "repetir sessão" (PDV-F027). Tudo opcional.
     *
     * @param essencia sabor da nova sessão; nulo repete o da origem
     * @param duplo rosh duplo: cria também o 2º rosh já pago, com {@code essenciaRosh}
     * @param tierIdRosh faixa do 2º rosh; nula usa a da sessão
     * @param pagarNoFinal PDV-F034 — ver {@link AddSessionCommand}. Não herda da origem: é decisão
     *        de quem lança agora, e a permissão é conferida no controller sobre o corpo.
     * @param essenciaSku PDV-F042 — sabor do catálogo da nova sessão. Nulo <b>com</b> {@code essencia}
     *        nula repete o da origem; nulo com {@code essencia} em texto é sessão só em texto.
     * @param essenciaRoshSku PDV-F042 — sabor do catálogo do 2º rosh, no duplo
     * @param essenciaSku2 PDV-F051 — 2º sabor da mescla. Sem sabor novo, a mescla da origem se repete;
     *        com {@code essenciaSku} novo e este nulo, a sessão sai com um sabor só
     * @param carvaoCortesia PDV-F057 — o jumbo da origem sai de cortesia. Não herda da origem: sem o
     *        campo o jumbo vai cobrado. Quem chama confere {@code PDV_COMANDA_COURTESY}
     */
    record RepeatSessionCommand(String essencia, boolean duplo, String essenciaRosh, Long tierIdRosh,
            boolean pagarNoFinal, String essenciaSku, String essenciaRoshSku, String essenciaSku2,
            boolean carvaoCortesia, RepeatMode repeticao, boolean usarAcimaDoLimite) {

        /** Sem {@code usarAcimaDoLimite} (PDV-F064): o limite de usos do pacote do cliente vale. */
        public RepeatSessionCommand(String essencia, boolean duplo, String essenciaRosh, Long tierIdRosh,
                boolean pagarNoFinal, String essenciaSku, String essenciaRoshSku, String essenciaSku2,
                boolean carvaoCortesia, RepeatMode repeticao) {
            this(essencia, duplo, essenciaRosh, tierIdRosh, pagarNoFinal, essenciaSku, essenciaRoshSku, essenciaSku2,
                    carvaoCortesia, repeticao, false);
        }

        /** Sem {@code repeticao} (PDV-F061): na origem das modalidades novas, repete com as essências compradas. */
        public RepeatSessionCommand(String essencia, boolean duplo, String essenciaRosh, Long tierIdRosh,
                boolean pagarNoFinal, String essenciaSku, String essenciaRoshSku, String essenciaSku2,
                boolean carvaoCortesia) {
            this(essencia, duplo, essenciaRosh, tierIdRosh, pagarNoFinal, essenciaSku, essenciaRoshSku, essenciaSku2,
                    carvaoCortesia, null);
        }

        public RepeatSessionCommand(String essencia, boolean duplo, String essenciaRosh, Long tierIdRosh,
                boolean pagarNoFinal, String essenciaSku, String essenciaRoshSku, String essenciaSku2) {
            this(essencia, duplo, essenciaRosh, tierIdRosh, pagarNoFinal, essenciaSku, essenciaRoshSku, essenciaSku2,
                    false);
        }

        public RepeatSessionCommand(String essencia, boolean duplo, String essenciaRosh, Long tierIdRosh,
                boolean pagarNoFinal, String essenciaSku, String essenciaRoshSku) {
            this(essencia, duplo, essenciaRosh, tierIdRosh, pagarNoFinal, essenciaSku, essenciaRoshSku, null);
        }

        public RepeatSessionCommand(String essencia, boolean duplo, String essenciaRosh, Long tierIdRosh,
                boolean pagarNoFinal) {
            this(essencia, duplo, essenciaRosh, tierIdRosh, pagarNoFinal, null, null, null);
        }

        public RepeatSessionCommand(String essencia, boolean duplo, String essenciaRosh, Long tierIdRosh) {
            this(essencia, duplo, essenciaRosh, tierIdRosh, false);
        }
    }

    /**
     * O pedido de sessão (PDV-F024).
     *
     * @param adicionalIds adicionais pagos; id repetido cobra duas vezes
     * @param duplo rosh duplo: cria também o 2º rosh já pago, com {@code essenciaRosh}
     * @param tierIdRosh faixa do 2º rosh; nula usa a da sessão
     * @param pagarNoFinal PDV-F034 — a sessão vai direto ao preparo e fica a receber até a conta.
     *        Quem chama confere {@code PDV_SESSION_PAY_LATER}.
     * @param essenciaSku PDV-F042 — sabor do catálogo (SKU da variação). Opcional: com ele a sessão
     *        consome uso da lata aberta (ou 1 unidade como uso da loja, sem lata configurada); sem
     *        ele, a essência fica só em texto, como antes.
     * @param essenciaRoshSku PDV-F042 — o mesmo para o 2º rosh do duplo
     * @param essenciaSku2 PDV-F051 — 2º sabor da sessão mesclada (exige {@code essenciaSku})
     * @param essenciaRoshSku2 PDV-F051 — 2º sabor do 2º rosh do duplo
     * @param tierId PDV-F050 — faixa do pedido: só vale para sessão em texto e essência sem faixa na
     *        ficha; com faixa na ficha, é a dela (a maior, na mescla)
     * @param essenciaProporcao quanto de cada sabor vai na mescla; ignorada sem {@code essenciaSku2}
     * @param carvaoCortesia PDV-F057 — o acréscimo do jumbo não entra no subtotal. Só vale com
     *        {@code JUMBO}; com outro carvão é ignorado. Quem chama confere {@code PDV_COMANDA_COURTESY}
     */
    record AddSessionCommand(Long tierId, String essencia, boolean vasoGrande, Charcoal carvao,
            List<Long> adicionalIds, boolean duplo, String essenciaRosh, Long tierIdRosh, boolean pagarNoFinal,
            String essenciaSku, String essenciaRoshSku, String essenciaSku2, String essenciaRoshSku2,
            ProporcaoMistura essenciaProporcao, boolean carvaoCortesia,
            com.cernecommerce.core.domain.model.pdv.SessionModality modalidade, List<PackageChoice> pacotes,
            Long pedidoItemId, boolean usarAcimaDoLimite) {

        public AddSessionCommand {
            adicionalIds = adicionalIds == null ? List.of() : List.copyOf(adicionalIds);
            carvaoCortesia = carvaoCortesia && carvao == Charcoal.JUMBO;
            modalidade = modalidade == null ? com.cernecommerce.core.domain.model.pdv.SessionModality.PADRAO
                    : modalidade;
            pacotes = pacotes == null ? List.of() : List.copyOf(pacotes);
        }

        /** Sem o pacote do cliente (PDV-F064): toda modalidade menos {@code ESSENCIA_CLIENTE}. */
        public AddSessionCommand(Long tierId, String essencia, boolean vasoGrande, Charcoal carvao,
                List<Long> adicionalIds, boolean duplo, String essenciaRosh, Long tierIdRosh, boolean pagarNoFinal,
                String essenciaSku, String essenciaRoshSku, String essenciaSku2, String essenciaRoshSku2,
                ProporcaoMistura essenciaProporcao, boolean carvaoCortesia,
                com.cernecommerce.core.domain.model.pdv.SessionModality modalidade, List<PackageChoice> pacotes) {
            this(tierId, essencia, vasoGrande, carvao, adicionalIds, duplo, essenciaRosh, tierIdRosh, pagarNoFinal,
                    essenciaSku, essenciaRoshSku, essenciaSku2, essenciaRoshSku2, essenciaProporcao, carvaoCortesia,
                    modalidade, pacotes, null, false);
        }

        /** Sem pacotes (PDV-F061): só a sessão padrão o dispensa. */
        public AddSessionCommand(Long tierId, String essencia, boolean vasoGrande, Charcoal carvao,
                List<Long> adicionalIds, boolean duplo, String essenciaRosh, Long tierIdRosh, boolean pagarNoFinal,
                String essenciaSku, String essenciaRoshSku, String essenciaSku2, String essenciaRoshSku2,
                ProporcaoMistura essenciaProporcao, boolean carvaoCortesia,
                com.cernecommerce.core.domain.model.pdv.SessionModality modalidade) {
            this(tierId, essencia, vasoGrande, carvao, adicionalIds, duplo, essenciaRosh, tierIdRosh, pagarNoFinal,
                    essenciaSku, essenciaRoshSku, essenciaSku2, essenciaRoshSku2, essenciaProporcao, carvaoCortesia,
                    modalidade, null);
        }

        /** Sem modalidade (PDV-F061): sessão padrão. */
        public AddSessionCommand(Long tierId, String essencia, boolean vasoGrande, Charcoal carvao,
                List<Long> adicionalIds, boolean duplo, String essenciaRosh, Long tierIdRosh, boolean pagarNoFinal,
                String essenciaSku, String essenciaRoshSku, String essenciaSku2, String essenciaRoshSku2,
                ProporcaoMistura essenciaProporcao, boolean carvaoCortesia) {
            this(tierId, essencia, vasoGrande, carvao, adicionalIds, duplo, essenciaRosh, tierIdRosh, pagarNoFinal,
                    essenciaSku, essenciaRoshSku, essenciaSku2, essenciaRoshSku2, essenciaProporcao, carvaoCortesia,
                    null, null);
        }

        public AddSessionCommand(Long tierId, String essencia, boolean vasoGrande, Charcoal carvao,
                List<Long> adicionalIds, boolean duplo, String essenciaRosh, Long tierIdRosh, boolean pagarNoFinal,
                String essenciaSku, String essenciaRoshSku, String essenciaSku2, String essenciaRoshSku2,
                ProporcaoMistura essenciaProporcao) {
            this(tierId, essencia, vasoGrande, carvao, adicionalIds, duplo, essenciaRosh, tierIdRosh, pagarNoFinal,
                    essenciaSku, essenciaRoshSku, essenciaSku2, essenciaRoshSku2, essenciaProporcao, false);
        }

        public AddSessionCommand(Long tierId, String essencia, boolean vasoGrande, Charcoal carvao,
                List<Long> adicionalIds, boolean duplo, String essenciaRosh, Long tierIdRosh, boolean pagarNoFinal,
                String essenciaSku, String essenciaRoshSku, String essenciaSku2, String essenciaRoshSku2) {
            this(tierId, essencia, vasoGrande, carvao, adicionalIds, duplo, essenciaRosh, tierIdRosh, pagarNoFinal,
                    essenciaSku, essenciaRoshSku, essenciaSku2, essenciaRoshSku2, null);
        }

        public AddSessionCommand(Long tierId, String essencia, boolean vasoGrande, Charcoal carvao,
                List<Long> adicionalIds, boolean duplo, String essenciaRosh, Long tierIdRosh, boolean pagarNoFinal,
                String essenciaSku, String essenciaRoshSku) {
            this(tierId, essencia, vasoGrande, carvao, adicionalIds, duplo, essenciaRosh, tierIdRosh, pagarNoFinal,
                    essenciaSku, essenciaRoshSku, null, null);
        }

        public AddSessionCommand(Long tierId, String essencia, boolean vasoGrande, Charcoal carvao,
                List<Long> adicionalIds, boolean duplo, String essenciaRosh, Long tierIdRosh, boolean pagarNoFinal) {
            this(tierId, essencia, vasoGrande, carvao, adicionalIds, duplo, essenciaRosh, tierIdRosh, pagarNoFinal,
                    null, null);
        }

        public AddSessionCommand(Long tierId, String essencia, boolean vasoGrande, Charcoal carvao,
                List<Long> adicionalIds, boolean duplo, String essenciaRosh, Long tierIdRosh) {
            this(tierId, essencia, vasoGrande, carvao, adicionalIds, duplo, essenciaRosh, tierIdRosh, false);
        }

        public static AddSessionCommand simple(Long tierId, String essencia, boolean vasoGrande) {
            return new AddSessionCommand(tierId, essencia, vasoGrande, null, List.of(), false, null, null);
        }
    }

    /**
     * Lança o 2º rosh de uma sessão (PDV-F021): nova essência, mesmos utensílios, ligado à sessão
     * (fecha junto com ela). De graça no primeiro rosh extra da sessão quando a mesa foi aberta em
     * dia de duplo rosh; pelo preço da faixa ({@code tierId}, ou a da sessão se nulo) nos demais.
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.NotASessionLineException se
     *         {@code sessionItemId} não for uma sessão em aberto desta comanda
     */
    Comanda addRoshExtra(Long comandaId, Long sessionItemId, Long tierId, String essencia, String username);

    /**
     * {@link #addRoshExtra(Long, Long, Long, String, String)} com o sabor do catálogo (PDV-F042):
     * {@code essenciaSku} consome uso da lata do sabor (ou 1 unidade como uso da loja). Abstrato, e
     * não {@code default}: default da interface perde a transação (PLAT-C047).
     */
    Comanda addRoshExtra(Long comandaId, Long sessionItemId, Long tierId, String essencia, String essenciaSku,
            String username);

    /**
     * PDV-F053 — converte em duplo a sessão lançada como simples: cria o mesmo 2º rosh do duplo
     * lançado sem sabor (PDV-F044) — cortesia a R$ 0, {@code NA_FILA}, sabor pendente, sem baixa de
     * estoque e sem utensílio novo, herdando o "pagar no final" da sessão. O preço da sessão não muda.
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.NotASessionLineException se
     *         {@code sessionItemId} não for uma sessão desta comanda ainda no salão
     * @throws com.cernecommerce.core.domain.exception.pdv.SessionAlreadyDuploException se a sessão já
     *         tem rosh extra ligado
     */
    Comanda convertToDuplo(Long comandaId, Long sessionItemId, String username);

    /**
     * PDV-F061 — inclui um adicional (filtro de gelo, piteira) na sessão já lançada, até ela ser
     * recolhida. Na sessão ainda sem pedido, ele entra nos adicionais dela e o valor sobe; na já paga,
     * vira uma linha nova em aberto ({@code ADICIONAL_SESSAO}), ligada à sessão, e o valor pago não muda.
     * Na sessão {@code ENTREGUE}, só vale adicional marcado {@code permitePosEntrega}.
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.SessionCollectedException sessão recolhida ou
     *         desistida
     * @throws com.cernecommerce.core.domain.exception.pdv.SessionAddonNotAfterDeliveryException adicional
     *         sem a marca, com a sessão entregue
     * @throws com.cernecommerce.core.domain.exception.pdv.SessionAddonNotFoundException adicional inativo ou
     *         inexistente
     */
    Comanda addSessionAddon(Long comandaId, Long sessionItemId, Long addonId, String username);

    /**
     * PDV-F055 — desfaz o "Tornar duplo" (pedido do front em 2026-10-18): remove o 2º rosh cortesia
     * ligado à sessão enquanto ele ainda está {@code NA_FILA}. Nada foi consumido além, talvez, do uso
     * da lata do sabor já escolhido — esse volta, como na remoção de item. Vale também para o duplo
     * lançado sem sabor (PDV-F044).
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.NotASessionLineException se
     *         {@code sessionItemId} não for uma sessão desta comanda
     * @throws com.cernecommerce.core.domain.exception.pdv.SessionNotDuploException sessão sem rosh
     *         extra ligado
     * @throws com.cernecommerce.core.domain.exception.pdv.RoshAlreadyChargedException 2º rosh cobrado
     *         (não cortesia) ou já fechado num pedido
     * @throws com.cernecommerce.core.domain.exception.pdv.RoshAlreadyStartedException 2º rosh fora
     *         da fila — o caminho é a desistência
     */
    DuploUndone undoDuplo(Long comandaId, Long sessionItemId, String username);

    /** Resultado de {@link #undoDuplo}: a comanda salva e a linha de rosh removida (para a auditoria). */
    record DuploUndone(Comanda comanda, Long roshItemId) {
    }

    /**
     * PDV-F058 — edita a sessão enquanto ela não foi entregue ({@code AGUARDANDO_PAGAMENTO},
     * {@code NA_FILA} ou {@code PREPARANDO}): faixa, sabores, vaso, carvão e adicionais, recalculando o
     * subtotal com as regras do lançamento. Sabor trocado devolve o uso da lata antiga e consome a nova;
     * vaso trocado libera um utensílio e aloca o outro. O 2º rosh ligado e o "pagar no final" não mudam.
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.NotASessionLineException linha que não é
     *         sessão desta comanda, ou desistida
     * @throws com.cernecommerce.core.domain.exception.pdv.SessionNotEditableException sessão entregue
     *         ou recolhida
     * @throws com.cernecommerce.core.domain.exception.pdv.SessionPaidPriceChangeException sessão já
     *         paga cujo subtotal mudaria
     */
    SessionEdited editSession(Long comandaId, Long sessionItemId, EditSessionCommand command, String username);

    /**
     * O pedido de edição da sessão (PDV-F058): a configuração completa, como no lançamento, sem modo,
     * duplo e pagar no final.
     */
    record EditSessionCommand(Long tierId, String essencia, String essenciaSku, String essenciaSku2,
            ProporcaoMistura essenciaProporcao, boolean vasoGrande, Charcoal carvao, boolean carvaoCortesia,
            List<Long> adicionalIds, List<PackageChoice> pacotes) {

        public EditSessionCommand {
            adicionalIds = adicionalIds == null ? List.of() : List.copyOf(adicionalIds);
            carvaoCortesia = carvaoCortesia && carvao == Charcoal.JUMBO;
            pacotes = pacotes == null ? null : List.copyOf(pacotes);
        }

        /** Sem {@code pacotes}: os pacotes da sessão ficam como estão (PDV-F061). */
        public EditSessionCommand(Long tierId, String essencia, String essenciaSku, String essenciaSku2,
                ProporcaoMistura essenciaProporcao, boolean vasoGrande, Charcoal carvao, boolean carvaoCortesia,
                List<Long> adicionalIds) {
            this(tierId, essencia, essenciaSku, essenciaSku2, essenciaProporcao, vasoGrande, carvao, carvaoCortesia,
                    adicionalIds, null);
        }
    }

    /** PDV-F061 — um pacote da loja escolhido para a sessão: SKU e quantidade (≥ 1). */
    record PackageChoice(String sku, int quantidade) {
    }

    /**
     * PDV-F061 — como repetir uma sessão das modalidades novas: com as essências que o cliente já
     * comprou (mesma modalidade e preço, sem pacote novo) ou como sessão padrão da casa.
     */
    enum RepeatMode { ESSENCIAS_COMPRADAS, PADRAO }

    /** Resultado de {@link #editSession}: a comanda salva e a linha antes e depois (para a auditoria). */
    record SessionEdited(Comanda comanda, ComandaItem before, ComandaItem after) {
    }

    /**
     * PDV-F059 — passa para "pagar no final" a sessão lançada para pagar agora e ainda não paga: o
     * mesmo efeito de lançá-la com {@code pagarNoFinal} — vai ao preparo, o tempo começa, e o 2º rosh
     * ligado herda a marca. Quem chama confere {@code PDV_SESSION_PAY_LATER}.
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.SessionNotAwaitingPaymentException sessão
     *         fora de {@code AGUARDANDO_PAGAMENTO} ou já num pedido
     */
    Comanda convertSessionToPayLater(Long comandaId, Long sessionItemId, String username);

    /**
     * PDV-F060 — lança na conta da mesa a compra na loja de quem tem sessão paga no final em aberto: cada
     * item vira uma linha {@code NORMAL} marcada como compra na loja, com o preço do catálogo e o
     * desconto da linha sob o teto do caixa. Baixa o estoque agora, do depósito da comanda, e marca a
     * mesa como "comprou na loja" (PDV-F036). As linhas ficam fora da taxa de serviço.
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.NoPayLaterSessionException mesa sem sessão
     *         paga no final ainda em aberto
     */
    default Comanda addStorePurchaseToTab(Long comandaId, List<SaleItemCommand> items, String username) {
        return addStorePurchaseToTab(comandaId, items, username, PdvUseCase.PromotionCheck.strict(null));
    }

    /**
     * Igual à anterior, com a conferência da promoção por quantidade do balcão (canal PDV): divergiu do
     * {@code expectedPromotionDiscount} da tela, {@code 409 PROMOTION_CHANGED}.
     */
    Comanda addStorePurchaseToTab(Long comandaId, List<SaleItemCommand> items, String username,
            PdvUseCase.PromotionCheck promotionCheck);

    /**
     * Encerra a mesa cujas linhas já foram todas cobradas em fechamentos parciais (PDV-F023). Não
     * gera pedido: o cabeçalho aponta o último pedido que cobrou a mesa.
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.ComandaEmptyException mesa sem nenhuma
     *         linha — a saída é cancelar
     * @throws com.cernecommerce.core.domain.exception.pdv.ComandaHasOpenItemsException ainda há
     *         linha a cobrar
     * @throws com.cernecommerce.core.domain.exception.pdv.SessionNotCollectedException sessão ainda
     *         no salão
     */
    Comanda finishComanda(Long comandaId, String username);

    /**
     * Avança o status de uma sessão (PDV-F023): {@code NA_FILA → PREPARANDO → ENTREGUE → RECOLHIDO},
     * mais {@code PREPARANDO → RECOLHIDO}. Recolher libera os utensílios quando a sessão e os roshs
     * ligados a ela estão todos recolhidos, e promove a próxima linha da fila para o preparo.
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.NotASessionLineException linha sem status
     * @throws com.cernecommerce.core.domain.exception.pdv.InvalidSessionTransitionException
     *         transição fora da ordem
     */
    Comanda updateSessionStatus(Long comandaId, Long itemId, SessionStatus status, String username);

    /**
     * PDV-F044 — escolhe o sabor do 2º rosh do duplo, lançado sem ele. Grava a essência e a faixa
     * ({@code tierId}, ou a da sessão-pai se nulo; o preço continua R$ 0), consome a lata do sabor
     * como o lançamento faria e, com a sessão-pai já recolhida, põe o rosh no preparo. Com ela ainda
     * no salão, o rosh espera na fila e o recolhimento o promove.
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.ComandaItemNotFoundException item inexistente
     * @throws com.cernecommerce.core.domain.exception.pdv.ItemNotRoshExtraException o item não é um 2º rosh
     * @throws com.cernecommerce.core.domain.exception.pdv.RoshFlavorNotPendingException o rosh já tem sabor
     */
    Comanda setRoshFlavor(Long comandaId, Long itemId, String essencia, String essenciaSku, Long tierId,
            String username);

    /**
     * PDV-F051 — {@link #setRoshFlavor(Long, Long, String, String, Long, String)} com o 2º sabor da
     * mescla: 1 uso da lata de cada um. Abstrato pelo mesmo motivo de {@code addRoshExtra} (PLAT-C047).
     */
    Comanda setRoshFlavor(Long comandaId, Long itemId, String essencia, String essenciaSku, String essenciaSku2,
            Long tierId, String username);

    /**
     * Junta duas mesas que viraram uma conta só (PDV-F016): as linhas em aberto de
     * {@code fromComandaId} passam para {@code toComandaId}, e a origem é encerrada.
     *
     * <p><b>PDV-F031 — origem com linha já cobrada também junta.</b> Vão as linhas em aberto e o
     * grupo inteiro de toda sessão de narguilé ainda no salão (paga ou não), com os utensílios. A
     * linha cobrada que não está no salão fica na origem, e os pedidos pagos continuam apontando
     * para ela: a origem termina {@code FECHADA} no último pedido dela.</p>
     *
     * <p><b>Nenhum estoque se move.</b> A mercadoria não voltou para a prateleira nem saiu de novo —
     * ela mudou de conta. Por isso o merge <b>não</b> passa por {@code cancelComanda}, que devolveria
     * tudo por {@code ENTRADA}: a origem sem nada cobrado termina {@code CANCELADA} por um caminho
     * próprio, sem tocar em saldo. O status é o mesmo, o significado não, e é o evento
     * {@code COMANDA_MERGED} e o motivo "Juntada à comanda #X" que guardam a diferença.</p>
     *
     * <p>As linhas mantêm os ids ao mudar de comanda, o que preserva os vínculos de
     * {@code linkedItemId} — um {@code OPEN_ROSH} e as trocas dele chegam juntos e ainda ligados.</p>
     *
     * @throws com.cernecommerce.core.domain.exception.pdv.ComandaNotOpenException se qualquer uma
     *         das duas não estiver aberta
     * @throws com.cernecommerce.core.domain.exception.pdv.ComandaMergeNotAllowedException se for a
     *         mesma comanda, ou se os depósitos diferirem
     */
    Comanda mergeComanda(Long fromComandaId, Long toComandaId, String username);

    /**
     * PDV-F054 — passagem de turno: as mesas abertas do caixa {@code fromSessionId} passam para o caixa
     * aberto {@code toSessionId}. Sem isso o caixa de quem sai ficava preso às mesas que abriu
     * ({@code closeSession} recusa caixa com mesa aberta, PDV-C005) até a última fechar.
     *
     * <p><b>Nenhum estoque se move</b> e nenhuma linha muda: só o caixa de origem da mesa, que é o que
     * o fechamento de caixa confere. O pedido de cada fechamento já ia para o caixa de quem fecha.</p>
     *
     * <p>Pode transferir o dono de qualquer um dos dois caixas — quem sai entrega, quem assume puxa —
     * ou quem tem {@code PDV_SESSION_CLOSE_ANY} ({@code canTransferAny}). As comandas são travadas
     * em ordem de id e antes das sessões, a mesma ordem de {@code addItem}, sem ciclo de trava.</p>
     *
     * @param comandaIds as mesas a transferir; nulo ou vazio transfere todas as abertas da origem
     * @return as comandas transferidas, na ordem de id
     * @throws com.cernecommerce.core.domain.exception.pdv.ComandaTransferNotAllowedException mesmo
     *         caixa, mesa de outro caixa ou depósito diferente
     * @throws com.cernecommerce.core.domain.exception.pdv.CashRegisterSessionNotOwnedException sem
     *         ser dono de nenhum dos dois caixas nem ter a permissão
     * @throws com.cernecommerce.core.domain.exception.pdv.CashRegisterSessionClosedException caixa
     *         fechado num dos lados
     */
    List<Comanda> transferComandas(Long fromSessionId, Long toSessionId, List<Long> comandaIds, String username,
            boolean canTransferAny);

    /**
     * Varre as comandas esquecidas abertas (PDV-F013) — as que passaram de {@code staleHours} sem
     * serem fechadas nem canceladas.
     *
     * <p><b>Age apenas nas que não devem nada, e essa assimetria é o desenho, não uma etapa
     * faltando.</b> As VAZIAS são canceladas; as TODAS PAGAS sem sessão no salão são encerradas como
     * um {@link #finishComanda} que ninguém apertou (PDV-F032, {@code closedBy = system}). Nenhuma das
     * duas mexe em estoque nem em dinheiro, e o único efeito delas abertas é travar o fechamento do
     * caixa (PDV-C005).</p>
     *
     * <p>Mesa que ainda deve algo não é tocada. Cancelar devolveria o estoque por {@code ENTRADA}, e
     * numa mesa com consumo real a essência já foi <i>queimada</i>: a devolução automática criaria
     * saldo que fisicamente não existe — o saldo mentindo para cima, que só apareceria no próximo
     * balanço. Essas geram <b>uma</b> notificação agregada para quem tem {@code PDV_COMANDA_MANAGE};
     * a decisão entre cobrar, fechar como perda ou cancelar é humana. Vêm de consulta separada, lidas
     * sem trava, para não ocuparem o lote das que a varredura resolve (PDV-C024).</p>
     *
     * <p><b>Não exige sessão de caixa aberta</b>, ao contrário de {@link #cancelComanda}. É
     * deliberado: a comanda mais presa de todas é a órfã de um caixa já fechado (possível para o que
     * existia antes de PDV-C005), e exigir sessão aberta faria a varredura recusar exatamente o caso
     * que ela existe para resolver.</p>
     *
     * <p><b>PDV-C054 — três passos, cada um na sua transação</b>, orquestrados pelo scheduler
     * ({@code StaleComandaSweepService}). Era uma transação só: as travas de todas as mesas
     * resolvidas ficavam presas até o fim, enquanto as alertadas eram lidas uma a uma e as
     * notificações saíam. Agora cada mesa é travada, resolvida e liberada sozinha
     * ({@link #resolveStaleComanda}), e o alerta roda sem trava nenhuma.</p>
     *
     * @param staleHours horas desde a abertura a partir das quais a mesa conta como esquecida
     * @param batchSize teto de comandas por consulta (as resolvidas e as alertadas, cada uma)
     * @return ids das que não devem nada, candidatas a {@link #resolveStaleComanda}
     */
    List<Long> findStaleResolvableComandaIds(int staleHours, int batchSize);

    /**
     * PDV-C054 — trava UMA mesa candidata da varredura, reconfere sobre o estado travado e a cancela
     * (vazia) ou encerra (toda paga). Ver {@link #findStaleResolvableComandaIds} para a regra.
     *
     * @return o que foi feito; {@code SKIPPED} quando a mesa mudou entre a consulta e a trava
     */
    StaleComandaOutcome resolveStaleComanda(Long comandaId);

    /**
     * PDV-C054 — a parte só de aviso da varredura: lê sem trava as mesas esquecidas que ainda devem
     * algo e manda uma notificação agregada por destinatário. Ver {@link #findStaleResolvableComandaIds}.
     *
     * @return quantas mesas entraram no alerta
     */
    int alertStaleComandasWithConsumption(int staleHours, int batchSize);

    /** PDV-C054 — o desfecho de {@link #resolveStaleComanda} para uma mesa. */
    enum StaleComandaOutcome { CANCELLED, FINISHED, SKIPPED }

    /**
     * Resultado de uma passada da varredura: {@code cancelled} são as vazias que foram canceladas,
     * {@code finished} as todas pagas que foram encerradas (PDV-F032), e {@code flagged} as que
     * ainda devem algo e só entraram no alerta.
     */
    record StaleComandaSweepResult(int cancelled, int finished, int flagged) {
    }
}
