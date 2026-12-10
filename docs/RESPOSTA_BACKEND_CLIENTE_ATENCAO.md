# Resposta do backend: clientes "de olho" (CRM-F014)

Resposta a `frontend-admin/Docs/PROMPT_BACKEND_CLIENTE_ATENCAO.md`. **Implementado**, com a migração **V231**
(`V231__cliente_atencao.sql`). O código foi escrito sem compilar nem rodar testes neste ambiente.

Quando os testes passarem e o backend subir, o front roda `npm run generate:api` e liga `CLIENTE_ATENCAO_ENABLED`.

## Rotas

| Rota | Permissão |
|---|---|
| `GET /crm/customers/{id}/atencao` | `CRM_CUSTOMER_ATENCAO_READ` ou `_MANAGE` |
| `PUT /crm/customers/{id}/atencao` | `CRM_CUSTOMER_ATENCAO_MANAGE` |
| `POST /crm/customers/{id}/atencao/ocorrencias` | `CRM_CUSTOMER_ATENCAO_MANAGE` |
| `POST /crm/customers/{id}/atencao/remover` | `CRM_CUSTOMER_ATENCAO_MANAGE` |

As quatro devolvem o detalhe completo (`atual`, `ocorrencias`, `remocoes`). Só com `READ`, `descricao` vem `""`.

| Erro | Quando |
|---|---|
| 400 `INVALID_ATENCAO` | Descrição com menos de 20 caracteres, motivo da remoção com menos de 5, nível, motivo ou data ausente. A mensagem pode ir para a tela |
| 404 | Cliente inexistente ou excluído (`CUSTOMER_NOT_FOUND`), ou pedido da ocorrência inexistente |
| 409 `ATENCAO_NOT_ACTIVE` | Remover de quem não está marcado |

## Resumo `atencao` (nível, orientação, última ocorrência)

O campo não aparece no JSON quando o cliente não está marcado.

- **Cliente:** lista, ficha, buscas (lookups) e respostas de edição.
- **Mesa/comanda:** todas as respostas de comanda, sessão e kit, menos a do cancelamento, que também não traz o nome do cliente.
- **Pedido do app:** pendentes no painel do PDV e Central de pedidos.
- **Fora:** app do cliente, QR da mesa, links de pagamento, exportação CSV e assistente de IA.

## Efeitos

- **Filtro:** `GET /crm/customers?atencao=SUSPEITO&atencao=CONFIRMADO`. Sem `READ` nem `MANAGE`, o parâmetro é ignorado.
- **Marcar:** `CONFIRMADO` bloqueia no balcão, na mesa e no pedido do app, com 422 `CUSTOMER_ATENCAO_BLOCKED`. O mesmo código entra em `reasons` da elegibilidade.
- **Campanhas:** o cliente marcado, em qualquer nível, não recebe disparo manual, entrada de estágio, cliente criado, aniversário, inatividade, cashback expirando, carrinho abandonado nem produto de volta. Mensagens de pedido, pagamento, venda, cobrança do Marcar e encomenda que chegou continuam.
- **Dashboard:** item `ATENCAO_REVISAR` em `/dashboard/atencao` ("2 clientes de olho para revisar"), só para quem tem `MANAGE`.
- **Auditoria:** marcação, alteração, ocorrência e remoção, com o nível antes e depois. A descrição não é gravada na auditoria.

Para desligar o bloqueio ou a exclusão de campanhas, mude para `false` em `system_config`:
`crm.atencao.bloquear-fiado-confirmado` e `crm.atencao.excluir-de-campanhas`. Não há tela para isso.

## Diferenças em relação ao pedido

1. **Datas sem fuso.** `marcadoEm`, `registradoEm`, `removidoEm` e `ocorridoEm` saem na hora da loja, sem `Z`. A tela corta os 10 primeiros caracteres; em UTC, o que passasse das 21h apareceria no dia seguinte.
2. **Sem job diário de revisão.** O painel consulta na hora, então o item some assim que a revisão é feita.
3. **Perfil gerente.** O sistema não cria um `ROLE_GERENTE`. A V231 dá as permissões a admin, dev e a um perfil com esse nome, se existir. Se o da loja tiver outro nome, conceda pela tela de perfis.
4. **Exclusão do cliente (LGPD).** Apaga as marcações e as ocorrências junto com as notas. O documento não tratava disso.
5. **`revisarEm` ausente** vira hoje + 90 dias ao marcar e mantém a data atual ao editar.
