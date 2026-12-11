# Resposta do backend: base de clientes e fichas

Resposta a `frontend-admin/Docs/PROMPT_BACKEND_CRM_FICHAS.md`. **Saíram a correção dos kits e a fatia A.** As fatias
B a F ainda não começaram. O código compila, mas os testes ainda não foram rodados e o tempo da consulta não foi medido.

## Correção dos itens do kit

`CoreBeanConfig` montava o `EstoqueService` sem o `KitItemRepository`. Corrigido, com teste que sobe o contexto
(`KitPreMontadoIT`).

## Fatia A: o que saiu diferente do pedido

| Pedido | Como ficou | Motivo |
|---|---|---|
| Tabela `customer_metrics`, job e backfill | Não existe. Os agregados são calculados na consulta da lista | Não há número guardado para ficar desatualizado. Se a medição passar de 300 ms, a tabela volta à mesa |
| `ltv` e `ticketMedio` como hoje | Descontam o reembolso parcial e a peça devolvida em troca, na lista, na ficha e no LTV médio | O valor do pedido não muda no reembolso parcial. Alguns clientes terão LTV menor que antes. Os relatórios de vendas não mudaram |
| (não pedido) `compradoNosDias` | Alternativa a `compradoDe`/`compradoAte`; mandar os dois dá 400 | A fatia E vai precisar dela |
| `cashback` nulo sem `CASHBACK_READ` | O campo `cashback` continua vindo para todos, como hoje. Só os campos novos saem nulos | Não mudar a resposta atual |
| Fiado nulo sem `RECEIVABLE_READ` | Vale na lista. No GET por id continua vindo para todos, como hoje | O mesmo |

## Detalhes para o front

- Pedido com cashback resgatado: o reembolso desconta só a parte que foi paga em dinheiro.
- `compradoDe`/`compradoAte` sem `produtoSku`, `categoriaId`, `marcaId` ou `canal` não filtra nada.
- Item comprado e todo devolvido não conta em "o que compra". Devolvido em parte, conta.
- `frequentaSalao` olha a sessão paga; mesa ainda aberta não conta.
- Duplicados: os grupos são achados na base inteira e os outros filtros vêm depois. Grupo que sobra com um só cliente
  não aparece. Um grupo pode ficar dividido entre duas páginas, sempre em sequência. `grupo` é o menor id dele.
- `sort` inválido e `direction` inválida agora respondem `INVALID_FILTER` (antes, `BAD_REQUEST`). Continuam 400.
- Nos parâmetros repetíveis, uma vírgula dentro de um valor único separa dois valores, como já acontecia em `origem`.
- `GET /crm/customers/export` aceita até 1000 `ids`. O CSV tem as mesmas colunas de antes.

## Para as próximas fatias

- `GET /estoque/products` já devolve o custo a quem tem `ESTOQUE_PRODUCT_READ`. A permissão `ESTOQUE_COST_READ` da
  fatia D só protegerá os endpoints novos, a não ser que vocês peçam para mudar o catálogo.
- `segmentoAlvo` das automações é o estágio do funil. O segmento salvo da fatia E valerá para `MANUAL` e `EVENTO`.
