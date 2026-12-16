# Resposta do backend: base de clientes e fichas

Resposta a `frontend-admin/Docs/PROMPT_BACKEND_CRM_FICHAS.md`. **Saíram a correção dos kits e as fatias A, B e C**, com
os testes passando. A **D** (D1 a D4, V238 e V239) também, com os testes passando.
A **E** (V240) também passou. A **F** (V241) passou nos testes em H2, falta rodar em Postgres; com ela o pedido termina.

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

## Fatia B: o que saiu diferente do pedido

| Pedido | Como ficou | Motivo |
|---|---|---|
| Critério dos tops não definido | Por total e, no empate, por quantidade | Quantidade mistura unidade e grama; o total compara tudo |
| `faixaHoraria` | Janela de 3 horas com mais pedidos; `fim` é exclusivo (19 a 22 = das 19:00 às 21:59) e pode atravessar a meia-noite (23 a 2). No empate, a que começa mais cedo | O salão funciona de madrugada |
| `diaSemana` | No empate, o dia da compra mais recente | Precisava de um desempate |
| `autor` do `PEDIDO` | Sempre nulo | O pedido não guarda o operador. O do caixa está em `GET /orders` (`operatorName`) |
| `ATENCAO` | Dois eventos: a marcação e a remoção. Quem só vê a atenção recebe nível e motivo, sem a descrição nem o motivo da remoção | A V231 só mostra a descrição a quem gerencia |
| `MENSAGEM` | Só os envios de automação que deram certo (`ENVIADO`) | Falha e "sem contato" não chegaram ao cliente |
| (não pedido) `canais` do resumo | Por número de pedidos; no empate, por total | Precisava de uma ordem |

## Detalhes para o front (fatia B)

- `comprasPorMes` vai do mês mais antigo ao atual, sempre 12.
- `quantidade` dos tops vem sem zeros à direita (`7`, `0.5`).
- O adicional de sessão (`ADIC-*`) também é `SESSAO`, como nos relatórios.
- `cashback.pendente` é o ganho ainda na carência; o ganho anulado não conta.
- Na linha do tempo, `id` é opaco (`TIPO:número`) e o `cursor` também: só devolver o `proximoCursor` recebido.
- O `valor` de `CASHBACK` tem sinal: ganho positivo, uso e estorno negativos.
- `tipo` aceita repetição (`?tipo=PEDIDO&tipo=NOTA`) ou vírgula. Tipo sem permissão some sem erro; tipo
  desconhecido dá 400 `INVALID_FILTER`.
- `GET /orders?produto=` com 1 caractere, ou mais de 80, dá 400 `INVALID_FILTER`.

## Fatia C: o que saiu diferente do pedido

| Pedido | Como ficou | Motivo |
|---|---|---|
| Permissão das leituras não definida | `por-pedido` e `por-mes` pedem `CRM_CUSTOMER_READ`, como o extrato atual. Sem `CASHBACK_READ`, vêm vazios com 200 | A regra de omissão em vez de 403 |
| `tipo` único | Aceita repetição ou vírgula, como a linha do tempo | Mesmo jeito de filtrar nas duas telas |
| (não pedido) `motivo` no extrato atual | `GET /crm/customers/{id}/cashback` e `/cashback/customers/{id}/entries` trazem `revokeReason` | Para o motivo aparecer também no extrato por lançamento |
| `nextExpiryAt`/`nextExpiryAmount` | O vencimento mais próximo do que ainda pode vencer, e a sobra que vence no mesmo dia da loja | É a regra do `cashbackExpiraEm`/`Valor` da lista; os números batem |
| `por-mes` | `usado` = resgatado menos o resgate devolvido; o estorno de ganho (`REVERSED`) fica fora | Estorno desfaz o ganho; não é uso nem vencimento |

## Detalhes para o front (fatia C)

- Na linha `EARNED`, `total` continua sendo o ganho original depois da revogação; o estorno aparece na linha
  `REVERSED` do mesmo pedido, com o `motivo`. Os itens do ganho passam a `anulado: true` e `revogavel` a `false`.
- `em`, `disponivelEm` e `expiraEm` da linha são os menores do grupo. `quantidade` vem sem zeros à direita; nos tipos
  sem item (resgate, devolução de resgate), os campos do item vêm nulos.
- A revogação do pedido estorna o valor cheio, mesmo a parte já resgatada (a regra atual da revogação por item). O
  saldo pode ficar negativo nesse caso, como já acontece hoje.
- Na revogação, o `motivo` é guardado sem espaços nas pontas. Na revogação por item, motivo em branco conta como
  ausente.
- `meses` fora de 1 a 36 dá 400 `INVALID_FILTER`.

## Fatia D, parte D4: de que caixa saiu cada unidade

A D foi dividida: a D4 saiu antes porque não tem como preencher o passado, e cada saída sem ela é informação perdida.
Nada muda para o front ainda; os dados aparecem em `origemCaixas`, na D3.

| Pedido | Como ficou | Motivo |
|---|---|---|
| Uma linha por caixa, soma igual à do movimento | Assim, também quando a saída sai só das avulsas ou quando não há caixa ativa | `origemCaixas` nulo fica só para "sem registro" |
| (não previsto) saldo e caixas descasados | O que as caixas não cobrem conta como avulsa | A soma precisa bater com o movimento |
| (não pedido) pedido do app | A baixa da reserva passou a tirar das caixas também | Antes baixava o saldo e deixava a caixa cheia. As caixas que já ficaram erradas se corrigem na contagem |

## Fatia D, parte D1: resumo do produto

| Pedido | Como ficou | Motivo |
|---|---|---|
| (não pedido) `produtoSku` e `rotulo` | O SKU do pai e, na variação, os atributos dela ("Laranja · 50 g") | `nome` é o do produto; sem o rótulo a ficha da variação não diria qual é |
| `sugestaoCompra` do produto com variações | Soma do que falta em cada SKU | A sobra de um sabor não cobre a falta de outro |
| Cobertura e ritmo | Vendas sem os itens reembolsados | É a regra comum da fatia D. A lista do catálogo conta o reembolso parcial como venda, então os números podem diferir quando há um |
| `ultimaEntradaEm` | Só compra e entrada manual, de qualquer armazém | Devolução, transferência, embalagem aberta e contagem não são entrada de mercadoria |
| `ROLE_GERENTE` | Recebe `ESTOQUE_COST_READ` só se a loja tiver um perfil com esse nome | O sistema não cria esse perfil; com outro nome, é pela tela de perfis |

## Detalhes para o front (D1)

- `warehouseCode` vale para estoque, caixas e ponto de reposição. Sem ele, o armazém padrão (sem padrão, todos). Vendas
  e última entrada não dependem dele. Armazém inexistente dá 400 `INVALID_FILTER`.
- Na ficha de uma variação, `variantes` traz só ela e `atributos` são os dela. `preco` e `custo` já vêm com a herança.
- O saldo do pai é a soma das variações, como na lista; o que ficou na base não entra. As vendas na base entram no giro.
- Kit de receita: `saldo` e `disponivel` são quantos dá para montar; sem ponto de reposição nem sugestão.
- Sessão e adicional (`SESS-*`, `ADIC-*`): `tipo` `SESSAO`, com `estoque`, custo e `coberturaDias` nulos. As marcas da
  faixa vêm em `description`. Faixa apagada continua abrindo enquanto houver venda dela.
- `pontoReposicao` e `sugestaoCompra` nulos = nenhum mínimo configurado.

## Fatia D, parte D2: vendas do produto

| Pedido | Como ficou | Motivo |
|---|---|---|
| `de` e `ate` | Dia comercial da loja (vira na hora configurada), inclusivos; sem eles, os últimos 30 dias | Igual aos relatórios: a venda de 1h30 é da noite anterior. `horarios` usa a hora do relógio |
| `lucro` e `margemPercent` | Nulos quando nenhuma venda da janela tem custo; a margem é sobre a receita **com** custo | Lucro 0 diria que vendeu sem ganhar |
| `receitaSemCusto` | Também vem nulo sem `ESTOQUE_COST_READ` | Só faz sentido ao lado do lucro |
| `compradoJunto` | Variações contam no produto pai; as do próprio produto ficam de fora; item todo reembolsado não conta | Senão o mesmo produto aparece várias vezes, ou ao lado dele mesmo |
| Cadastro excluído | Fora de `topClientes`, mas não entra em `semCadastroPercent` | O pedido teve cliente; o nome foi apagado |

## Detalhes para o front (D2)

- O desconto dado no pedido inteiro não é rateado: a receita é a da linha, como nos relatórios.
- `serie.pontos[0].inicio` pode cair antes de `de` (a segunda-feira ou o dia 1º), mas só soma o que está na janela. Doze
  semanas que não começam na segunda dão 13 pontos.
- `cliente` nulo: sem `clienteId`, sem `CRM_CUSTOMER_READ`, ou cliente inexistente/excluído. Cliente que nunca comprou
  vem com `vezes` 0.
- Data inválida, `ate` antes de `de` ou mais de 366 dias: 400 `INVALID_FILTER`.

## Fatia D, parte D3: movimentações do produto

| Pedido | Como ficou | Motivo |
|---|---|---|
| `categoria` | Mesmos critérios de `ficha-metricas.ts`, com uma diferença: a quebra de embalagem é `ABERTURA_CAIXA` (o front a punha em `OUTRO`). Lata aberta e conversão são `OUTRO`; saída manual é `AJUSTE` | O filtro no servidor tem de dar o mesmo resultado da tela |
| Histórico sem origem (antes da V181) | A categoria sai do começo do motivo, que o sistema escreve sempre igual; `orderId` fica nulo | Sem isso, o filtro `VENDA` esconderia as vendas antigas |
| Comanda com vários pedidos | Vale o pedido que cobrou a linha do SKU (ou da essência da sessão). Se mais de um cobrou, ou a linha está em aberto, `orderId` nulo | É o "sem chutar" do pedido |
| `warehouseCode` ausente | Todos os armazéns, e não o padrão como no resumo | Igual a `GET /estoque/movements`; e o pedido destacado pode ser de outro armazém |
| `unitCost` | Nulo sem `ESTOQUE_COST_READ` | Regra comum da fatia D |
| Abertura de caixa (`stock_box`) | Não vira linha | Não é movimentação: não muda o saldo. A caixa aparece em `origemCaixas` da saída |

## Detalhes para o front (D3)

- `id` é número na movimentação e texto (`venda-123`) na sessão, como `ficha-historico` já espera.
- "Primeiro movimento do pedido" é o primeiro da lista, que vem do mais novo para o mais antigo. `destaque.indices` são
  as posições nessa página; o pedido pode continuar na seguinte.
- `destacarPedidoId` respeita os outros filtros: se eles escondem o pedido, `destaque` é nulo e vem a página pedida.
- `clienteId` filtra mesmo sem `CRM_CUSTOMER_READ`; só `customerName` fica nulo.
- Na sessão, `quantity` já vem sem o reembolsado, e a venda toda reembolsada não aparece.
- Componente de kit vendido em comanda dividida fica sem `orderId`: a linha da conta é do kit, não do componente.
- Com a D3, `FICHA_PRODUTO_API` pode ser ligada.

## Fatia E: o que saiu diferente do pedido

| Pedido | Como ficou | Motivo |
|---|---|---|
| `criterios` com os nomes de A4 | Também aceita `search`, `estagio`, `segmento`, `origem`, `tagId` e `atencao` | São filtros da mesma tela |
| Validar como a lista | Além disso, segmento sem nenhum filtro dá 400 `INVALID_FILTER` (só `periodo` ou só uma janela de datas também) | Seria a base inteira, e uma automação dispararia para todos |
| `segmentoSalvoId` na lista | Vale também no export. Id que não existe: 400 `INVALID_FILTER` | A6 pede os mesmos filtros no export |
| Automações | Vale em `MANUAL` (público) e `EVENTO` (filtro). Em `ENTRADA_ESTAGIO`, junto com `segmentoAlvo`, ou inexistente: 400 `INVALID_AUTOMATION` | Na entrada de estágio quem dispara é o estágio |

## Detalhes para o front (fatia E)

- `criterios` na entrada aceita texto, número, `true`/`false` ou lista. Na saída os valores vêm em **texto**, e os que
  aceitam vários, sempre em lista: dá para jogar direto na URL da lista.
- `totalClientes` é contado na hora. Critério de fiado, cashback ou atenção que o usuário não pode ver é ignorado na
  conta e na lista, então duas pessoas podem ver totais diferentes. A automação usa o segmento inteiro.
- `totalClientes` nulo: um critério gravado deixou de valer. Basta editar o segmento.
- `PUT` troca tudo (nome, descrição e critérios) e muda o público das automações que usam o segmento.
- `SEGMENT_IN_USE` traz na mensagem o nome das automações. Automação desativada também conta.
- Clientes "de olho" continuam fora do disparo manual e dos eventos de marketing.
- Permissão nova `CRM_SEGMENT_MANAGE` (admin, dev e o perfil `ROLE_GERENTE`, se existir). Ler pede `CRM_CUSTOMER_READ`.

## Fatia F: o que saiu diferente do pedido

| Pedido | Como ficou | Motivo |
|---|---|---|
| `campos` com a escolha por campo | Campo sem escolha fica com o destino. Lado escolhido sem o dado: entra o do outro | Mesclar nunca apaga um dado que só um dos dois tinha |
| Bloqueio por comanda aberta | Pedido de mesa esperando resposta também bloqueia (`MERGE_OPEN_COMANDA`) | É a regra da exclusão do perfil |
| Origem ligada a conta do app | Qualquer conta, inclusive de operador ligado ao cliente | A conta ficaria apontando para um cadastro anonimizado |
| Origem igual ao destino | 409 `MERGE_SAME_CUSTOMER` | O pedido não dava o código |
| (não pedido) `fiadoAcimaDoLimite` | Aviso na prévia quando o fiado somado passa do limite do destino. Não bloqueia | O limite não se soma, então o cliente pode amanhecer sem crédito |
| (não pedido) Venda offline | A venda feita sem rede para a origem, sincronizada depois, vai para quem ficou | Sem isso, cairia no cadastro anonimizado |
| Métricas do destino | Só o segmento é recalculado | As métricas são calculadas na consulta (fatia A) |

## Detalhes para o front (fatia F)

- **Não tem volta.** Peça confirmação com os dois nomes na tela.
- `{id}` é quem fica. Com `MERGE_APP_ACCOUNT` ou `MERGE_OPEN_COMANDA`, a saída costuma ser trocar os lados.
- Campos: `nome`, `contato`, `email`, `cpf`, `origem`, `dataNascimento`, `cidade`, `avatarUrl`. Só os que vêm em
  `conflitos` pedem escolha. Outro nome: 400 `MERGE_INVALID_FIELD`. `motivo` é obrigatório, até 300 caracteres.
- Na prévia os bloqueios vêm com status 200, em `bloqueios: [{ codigo, mensagem }]`. O código é o `errorCode` do POST, que
  responde só o primeiro.
- Ficam o estágio e o limite de crédito do destino e a data de cadastro mais antiga. A tag VIP da origem passa junto.
- Fiado, cashback e atenção vêm nulos na prévia, e fora de `movidos`, para quem não pode vê-los.
- O 404 da origem traz `mergedInto`: dá para redirecionar. Aponta sempre para o cadastro atual, mesmo após outra mescla.
- Tela do PDV aberta com a origem selecionada continua com o id antigo: escolha o cliente de novo depois de mesclar.
- Permissão nova `CRM_CUSTOMER_MERGE` (admin e dev).

## Observações gerais

- `GET /estoque/products` já devolve o custo a quem tem `ESTOQUE_PRODUCT_READ`. A permissão `ESTOQUE_COST_READ` da
  fatia D só protegerá os endpoints novos, a não ser que vocês peçam para mudar o catálogo.
- `segmentoAlvo` das automações é o estágio do funil. O segmento salvo é `segmentoSalvoId`.
