# Resposta do backend: PDV, correções finais (F-01)

Resposta a `frontend-admin/Docs/PROMPT_BACKEND_PDV_CORRECOES_FINAIS.md`. Sem migration e sem mudança de
contrato. O código foi escrito sem compilar nem rodar testes neste ambiente.

## F-01: o reembolso devolve o valor da venda, não o recebido: **Implementado**

Agora a linha `CAPTURED` de `DINHEIRO` entra no estorno **sem o troco** (`OrderService.netCaptured`). O troco
do pedido (`Order.changeAmount`) sai das linhas de dinheiro, começando pela última. Com isso:

| Caso | Antes | Agora |
|---|---|---|
| Completo, 12,20 pago com 20,00 | `REFUNDED` 20,00 | `REFUNDED` 12,20 |
| Parcial, 1 de 2 itens de 6,10 | 6,10 | 6,10 |
| Parcial e depois completo | 6,10 + 13,90 | 6,10 + 6,10 |
| Misto: dinheiro 25 (troco 5) + crédito 20, parcial de 20 | rateio 25/20 | 10 + 10 (rateio 20/20) |
| Esperado na gaveta depois do completo | 167,20 → 147,20 | 167,20 → 155,00 |

- A prévia (`POST /orders/{id}/refund/preview`) e o reembolso usam o mesmo plano. Os dois passam a mostrar e
  a devolver 12,20, com `drawerDelta` −12,20.
- `hasCashLeftToRefund` (a regra que pede caixa aberto, PED-C009) também usa o valor líquido.
- O javadoc de `OrderJpaRepository.sumChangeAmountBySessionId` foi reescrito: o troco segue fora da gaveta
  nos dois lados porque o estorno devolve só o líquido.

### A guarda ficou diferente do pedido

Pediram uma guarda `soma ≤ requested + já reembolsado`. Ela recusaria o reembolso completo de pedidos com
**taxa de serviço ou de entrega**: `requested` soma só os itens, e o estorno completo devolve as taxas de
propósito. A guarda implementada vale para o completo e para o parcial: o dinheiro devolvido nunca passa
do que resta nas linhas `CAPTURED` depois de tirar o troco e o que já foi devolvido. Se passar, o estorno é
recusado com erro 500 em vez de tirar da gaveta o que não entrou nela. Com o cálculo novo isso não
deve acontecer.

### Front

Não precisa mexer. O aviso de `limitarPreviaAoValorDosItens` some sozinho, porque `excesso = 0`.

## Dados já gravados: relatório, sem migração

São os reembolsos em dinheiro de vendas com troco que devolveram mais que o líquido. A correção de caixa já
fechado fica com o operador, por ajuste manual na sessão do estorno (`refund_session_id`).

```sql
SELECT o.id, o.order_number, o.session_id, o.change_amount,
       cap.total_cash                                   AS recebido_dinheiro,
       ref.total_cash                                   AS devolvido_dinheiro,
       ref.total_cash - (cap.total_cash - o.change_amount) AS devolvido_a_mais,
       ref.sessions                                     AS sessoes_do_estorno
FROM sales_order o
JOIN (SELECT order_id, SUM(amount) AS total_cash
      FROM order_payment
      WHERE status = 'CAPTURED' AND method = 'DINHEIRO'
      GROUP BY order_id) cap ON cap.order_id = o.id
JOIN (SELECT order_id, SUM(amount) AS total_cash,
             STRING_AGG(DISTINCT refund_session_id::text, ',') AS sessions
      FROM order_payment
      WHERE status = 'REFUNDED' AND COALESCE(refunded_from_method, method) = 'DINHEIRO'
      GROUP BY order_id) ref ON ref.order_id = o.id
WHERE o.status = 'REEMBOLSADO'
  AND o.change_amount > 0
  AND ref.total_cash > cap.total_cash - o.change_amount
ORDER BY o.id;
```

`devolvido_a_mais` é o valor que saiu a mais da gaveta. No 000003949 dá 7,80.

## Testes

- `OrderServiceTest`: completo com troco, parcial com troco, parcial seguido do completo, rateio misto
  pelo líquido, prévia com troco, e estorno de PIX sem caixa aberto quando o dinheiro líquido já foi todo
  devolvido.
- `PdvCashCycleIT`: abertura com 155, venda de 22 paga com 30 (troco 8), esperado de 177. Depois do
  reembolso completo, devolve 22 e o esperado volta para 155, sem divergência.
