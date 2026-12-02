# Resposta do backend: sessão "Essência do cliente" (PDV-F064)

Resposta a `frontend-admin/Docs/PROMPT_BACKEND_ESSENCIA_CLIENTE.md`. **Implementado**, com a migração **V214**.
O código foi escrito sem compilar nem rodar testes neste ambiente.

Quando os testes passarem, o front pode ligar `ESSENCIA_CLIENTE_ENABLED`.

> **Sobre o aviso "O servidor ainda não tem a lista de essências do cliente":** o front mostra esse texto
> quando recebe **404** do `GET /pdv/clientes/{id}/essencias-compradas`. Isso acontece num backend que ainda
> não tem a V214. O contrato já é o que o front usa (`orderId`, `usos`, `limiteUsos`…), então o aviso some
> quando este código subir.

## O que segue o pedido

- **Modalidade:** `ESSENCIA_CLIENTE` tem os flags pedidos.
  - Não chama `consumeEssence`: o sabor só é marcado, sem lata, estoque, linhas de pacote ou `moveStock`.
  - Remover ou cancelar a sessão também não devolve nada ao estoque (`ComandaItem.consumedStock()` é falso para ela).
- **Preço:** faixa da ficha do SKU − `essenciaClienteDesconto`, com piso 0. Adicionais, vaso grande e jumbo somam como na padrão.
  - O `tierId` do pedido é ignorado: vale só a faixa da ficha.
  - O nome da linha é "Sessão {faixa} (essência do cliente)".
- **`POST /pdv/comandas/{id}/sessoes`:** recebe `pedidoItemId` e `usarAcimaDoLimite`. As validações e os códigos seguem a ordem pedida:
  1. `SESSION_CUSTOMER_REQUIRED`;
  2. `CUSTOMER_PACKAGE_INVALID`;
  3. `CUSTOMER_PACKAGE_INVALID`;
  4. `CUSTOMER_PACKAGE_EXPIRED`;
  5. **409** `CUSTOMER_PACKAGE_LIMIT`, com `usos` e `limite` no corpo.
- **Repetir** (`POST …/repetir`): é um novo uso do mesmo pacote, com as mesmas validações. `RepeatSessionRequest` ganhou `usarAcimaDoLimite`.
  - Com `repeticao: "PADRAO"` vira sessão padrão da casa, como nas outras modalidades.
- **Edição** (`PUT …/sessoes/{itemId}`): a modalidade e o pacote não mudam. O sabor tem de continuar o do pacote, senão a resposta é `CUSTOMER_PACKAGE_INVALID`.
- **Estorno do uso:** acontece na remoção, na desistência e no cancelamento da mesa. A sessão paga não estorna, porque essas três rotas já recusam linha paga.
- **`GET /pdv/clientes/{customerId}/essencias-compradas`:** traz o JSON pedido. Aceita `PDV_COMANDA_MANAGE`
  (lançar sessão) ou `CRM_CUSTOMER_READ` (ficha do cliente no CRM).
- **`GET /pdv/essencias-compradas/por-compra?numero=3921`** ("Buscar pela compra"):
  - Acha o pedido pelo número do cupom. Aceita `#` na frente. Usa a mesma permissão da lista.
  - Resposta: `{ orderId, orderNumber, status, customerId, customerName, essencias: [...] }`.
    Cada item de `essencias` tem o mesmo formato da lista do cliente.
  - **Pedido com cliente:** vêm o cliente e **todas** as essências dele. O PDV vincula o cliente à mesa
    e segue como hoje.
  - **Pedido anônimo** (`customerId: null`): vêm só as essências daquele pedido.
    - O pacote vale **em qualquer mesa**, com ou sem cliente: quem tem o cupom tem a essência.
    - O PDV libera o modo sem vincular cliente e manda o `pedidoItemId` do item.
    - O uso é gravado com `customer_id` nulo.
  - **Pedido fora de `CONCLUIDO`** (reembolsado, cancelado…): `essencias` vazia, com o `status` para a mensagem.
  - **Número inexistente:** 404 `ORDER_NOT_FOUND`.
  - **Para o front:** este endpoint substitui o `GET /orders?orderNumber=` em `buscarPedidoPorNumero`.
    O `GET /orders` pede a permissão de pedidos e recusava o pedido anônimo.
- **Resposta da comanda:** `ComandaItemResponseDTO` traz `pedidoItemId` e `essenciaClienteUso`.
- **Linha do tempo:** `sessions[]` do detalhe traz `modalidade` em todas as sessões (nula no 2º rosh) e `essenciaClienteUso`.
- **Configuração:** `GET`/`PUT /pdv/sessao/config` trazem `essenciaClienteDesconto` (>= 0) e `essenciaClienteValidadeDias` (null ou > 0).

## O que ficou diferente do pedido

1. **Não há coluna `pedidoItemId` em `comanda_item`.** O vínculo da sessão com o item do pedido é a própria linha de `essence_package_usage`, ligada por `comanda_item_id`.
   - O contrato não muda: `pedidoItemId` aparece na resposta igual.
   - `comanda_item_id` fica sem FK. Quando a sessão é removida, a linha sai de `comanda_item` e o uso continua, estornado.
   - Juntar mesas preserva os ids das linhas, então o vínculo sobrevive.
2. **Variação.** `sessions_per_unit` só existe no produto, não na variação. O limite usa o "rende" do produto, mesmo quando o item é uma variação.
3. **O limite desconta o reembolso.** As duas partes do pedido não batiam: a validação usava `sessions_per_unit` e a lista usava `sessions_per_unit × quantidade`.
   - Ficou `sessions_per_unit × (quantidade − reembolsada)` nos dois lugares.
   - `quantidade` na lista são as unidades que continuam do cliente.
4. **Dono do pacote.** Vale só `sales_order.customer_id`.
   - Pacote de pedido anônimo não tem dono e vale em qualquer mesa.
   - Pacote com dono numa mesa sem cliente continua dando `SESSION_CUSTOMER_REQUIRED`.
   - Por isso `essence_package_usage.customer_id` aceita NULL. O vínculo de cliente depois da venda (`PATCH /orders/{id}/customer`) já grava ali o dono novo, e `order_customer_link` é só o histórico.
5. **Essência sem faixa na ficha:** `CUSTOMER_PACKAGE_INVALID` no lançamento, porque sem faixa não há preço.
   - Na lista ela aparece com `tierId: null`, para a ficha do CRM mostrar a compra.
   - O PDV deve desabilitar esse item.
6. **Um sabor só.** `essenciaSku2` na `ESSENCIA_CLIENTE` dá `CUSTOMER_PACKAGE_INVALID`.
7. **`essenciaClienteValidadeDias` no `PUT`.** Mandar `null` explícito limpa a validade. Omitir o campo mantém a atual.
8. **`sabor` e `peso` na lista.**
   - `sabor` é o atributo "Sabor" da variação. Sem esse atributo, os atributos da variação juntos; sem variação, o nome do produto.
   - `peso` é o atributo "Peso" da variação ou do produto. Sem o atributo, vem `null`.
   - `marca` é a `brand` do produto.

## Testes

`EssenciaClienteIT` cobre a lista de testes do pedido. Para rodar:

```
./mvnw test -Dtest='EssenciaClienteIT,HexagonalArchitectureTest,SessionSettingsTest,PdvSessaoMenuAuditPayloadTest,ComandaSessao*Test'
```

## Itens só de front (do pedido "completar o modo Essência do cliente")

Estes itens não têm nada a mudar no backend:
- busca de cliente na nova mesa com o primeiro resultado destacado e Enter selecionando;
- cabeçalho "Mesa 01 · Cliente";
- `matTooltip` escuro.

## Testes da busca pela compra

`EssenciaClienteIT` também cobre:
- busca de pedido com cliente, que traz o cliente e todas as essências dele;
- pedido anônimo, com só as essências dele, o lançamento em mesa sem cliente e na mesa de um cliente, e o uso com `customer_id` nulo;
- pacote com dono numa mesa sem cliente, que dá `SESSION_CUSTOMER_REQUIRED`;
- número inexistente, que dá `ORDER_NOT_FOUND`;
- pedido reembolsado, que vem com `essencias` vazia.
