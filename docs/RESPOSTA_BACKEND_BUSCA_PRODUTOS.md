# Resposta do backend: busca de produtos unificada

Resposta a `frontend-admin/Docs/PROMPT_BACKEND_BUSCA_PRODUTOS.md`. O trabalho foi dividido em fatias, uma por vez:

| Fatia | Conteúdo | Migration | Estado |
|---|---|---|---|
| A | normalização, documento de busca e casamento por palavras no `search` | V233 | testes passaram |
| B | nota, `sort=RELEVANCIA`, campos `busca`, fallback aproximado e `aproximada` no envelope | — | testes passaram |
| C | apelidos (`aliases`) | V234 | testes passaram |
| D | sinônimos | V235 | testes passaram |
| E | registro de buscas e relatório "sem resultado" | V236 | testes passaram |
| F | campos da variação (§7) | V237 | testes passaram |

Com as fatias A e B, o catálogo acha todos os casos da tabela do topo do prompt, inclusive o erro de digitação, e
ordena por relevância. Sinônimos (`narga`) e apelidos (`rosh`) chegam nas fatias C e D.

## Fatia A: o que saiu diferente do pedido

| Pedido | Como ficou | Motivo |
|---|---|---|
| Índices em `product.barcode` e `product_variant.barcode` | Não foram criados | Os índices únicos parciais da V91 (`uk_product_barcode`, `uk_product_variant_barcode`) já atendem a igualdade |
| Sem `incluirInativos`, inativos ficam de fora "como hoje" | Sem o parâmetro, nada mudou: o `active` continua filtrando só quando vem | Hoje a lista não esconde inativo sem `active=false`/`true`. Esconder por padrão mudaria a resposta de quem já chama. O catálogo pode mandar `active=true` junto da busca |
| (não pedido) | Toda chamada com `search` passa pela lista do catálogo no servidor, mesmo sem nenhum outro parâmetro novo | Um motor só para qualquer tela. A resposta ganha os campos calculados da lista (`estoqueAtual`, ...) e nenhum campo antigo some |

## Detalhes para o front (fatia A)

- A normalização do servidor está em `BuscaTexto` (Java) e, no Postgres, na função `busca_documento` da V233. As regras
  seguem a §1 à risca: plural pelas regras da tabela, só em palavras de 4 letras ou mais; medida
  `(\d+(?:[.,]\d+)?)\s?(kg|mg|ml|g|l|un|cm|mm)` nas duas grafias; hex de cor de 3 a 8 dígitos fora do documento.
- Palavras repetidas no termo contam uma vez.
- O código exato compara o termo inteiro, sem caixa, com o SKU e com o EAN, do produto e das variações (ativas ou
  não). Ele soma aos resultados por palavra, não os substitui.
- `incluirInativos` com valor que não seja `true`/`false` dá 400 `INVALID_FILTER`.

## Fatia B: o que saiu diferente do pedido

| Pedido | Como ficou | Motivo |
|---|---|---|
| Fallback com o operador `<%` e `pg_trgm.word_similarity_threshold = 0.4` | `word_similarity(palavra, search_document) >= 0.4` | O mesmo SQL roda no H2 dos testes, que ganhou um `word_similarity` em Java. A função não usa o índice GIN, mas a passada aproximada só roda quando a exata volta vazia. Vale medir com os 5.000 produtos; se passar de 150 ms, troco pelo operador só no Postgres |
| `aproximada: true` quando a página veio do fallback | Só quando o fallback achou algo | Fallback vazio é igual à busca exata vazia; não há aproximados para avisar |
| `vendidos30d` no desempate | Os últimos 30 dias corridos até agora, não 30 dias comerciais | É só desempate; usa o mesmo critério de venda da lista |
| `sinonimosAplicados` | Sempre `[]` por enquanto | Os sinônimos chegam na fatia D |

## Detalhes para o front (fatia B)

- `busca.nota` segue a escala da §3.3. Na passada aproximada, todo produto vale 1, menos o código exato, que vale 6.
- `variacaoCasada.rotulo` junta os valores dos atributos da variação em ordem alfabética do **tipo** de atributo
  (`Sabor` antes de `Tamanho`), sem o hex da cor. `estoque` é o saldo da variação no armazém da lista
  (`depositoId`/`warehouseCode`, senão o padrão da loja, senão a soma dos armazéns), como `estoqueAtual`.
- `termosCasados`: para cada palavra, entram a palavra e/ou a raiz que aparecem no documento. Na passada
  aproximada, a palavra digitada errada entra como a palavra do documento mais parecida (`gorrila` vem como
  `gorila`), para o negrito cair no que está escrito.
- `sort=RELEVANCIA` ignora `direction`.
- O envelope continua com o nome de schema `PageResultProductResponseDTO`; só ganhou `aproximada` e
  `sinonimosAplicados`. Vem também na lista sem busca, com `aproximada: false`.
- `aproximada` com valor que não seja `true`/`false` dá 400 `INVALID_FILTER`.

## Fatia C: o que saiu diferente do pedido

| Pedido | Como ficou | Motivo |
|---|---|---|
| 400 `ALIAS_INVALIDO` com `detail` indicando qual | O apelido e o motivo vão em `message` (ex.: `aliases[1] está vazio`) | O erro padrão da API (`ApiError`) não tem `detail`; `message` é o campo que o front já mostra |
| `alias_norm = busca_normalizar(alias)` | A aplicação grava `BuscaTexto.normalizar(alias)` | É o mesmo resultado, e ainda junta espaços repetidos, como o termo da busca |
| Cada apelido "sem espaços nas pontas" | Os espaços das pontas são tirados, não recusados | `" rosh "` vira `"rosh"`. Só dá 400 se sobrar vazio ou passar de 60 |

## Detalhes para o front (fatia C)

- `aliases` vem em todo item de `GET /estoque/products` (`[]` quando não tem), no detalhe, no POST e no PATCH.
- No PATCH, `aliases` ausente ou `null` mantém a lista; `[]` apaga todos.
- A resposta devolve a lista como ficou gravada: sem os repetidos e sem o igual ao nome. Vale mostrar essa lista
  depois de salvar, não a digitada.
- Repetidos se comparam sem caixa e sem acento (`Rosh` e `rósh` são o mesmo); fica a primeira grafia.
- O apelido igual ao nome é comparado com o nome **depois** do PATCH: renomear o produto para o apelido no mesmo
  pedido descarta o apelido.
- Apelido inválido recusa o pedido inteiro antes de gravar qualquer coisa: o produto não nasce e o PATCH não muda
  o nome.
- Na nota, nas faixas 5, 4 e 3, o apelido vale como nome. Na 3, todas as palavras precisam estar no nome ou todas
  num mesmo apelido.

## Fatia D: o que saiu diferente do pedido

| Pedido | Como ficou | Motivo |
|---|---|---|
| `expande_para TEXT[]` | Tabela filha `search_synonym_expansion` (sinônimo, ordem, expansão) | O H2 dos testes e do perfil dev monta o schema pelas entities. A lista ordenada é o mesmo padrão de `product_image`, e não precisa de mapeamento de array nos dois bancos |
| `termo` de 1 a 60 caracteres | E uma palavra só (`SINONIMO_INVALIDO` com espaço) | A expansão é palavra por palavra (§3.2, passo 2): um termo com espaço nunca casaria com nada |
| Expansões repetidas | Viram uma só, como nos apelidos | Recusar a lista inteira por um repetido seria pior para quem digita |
| 404 ao editar ou excluir id inexistente | `SINONIMO_NAO_ENCONTRADO` | O pedido não dizia o código |

## Detalhes para o front (fatia D)

- `GET /estoque/busca/sinonimos` vem ordenado pelo termo normalizado; `expandePara` vem normalizado e `termo`, como
  foi digitado.
- Uma expansão com espaço ("narguile egipcio") casa como frase no documento.
- A palavra casa pelo sinônimo da própria palavra e também pelo da raiz: com `narga → narguile`, "nargas" acha
  narguilé. A expansão de uma palavra só casa também pela raiz dela.
- `sinonimosAplicados` traz cada sinônimo usado uma vez, com o `termo` cadastrado (normalizado), não a palavra
  digitada: "nargas" vem como `{ termo: "narga", expandiuPara: ["narguile"] }`.
- `termosCasados` traz a palavra digitada e as expansões que aparecem no produto (`["nargas", "narguile"]`).
- Na nota, a palavra que casa pelo sinônimo vale como casada: "narga" num "Narguilé Aladin" dá nota 3 (todas as
  palavras no nome). As notas 5 e 4 continuam olhando o termo como foi digitado.
- O fallback aproximado continua comparando só a palavra digitada, não as expansões.

## Fatia E: o que saiu diferente do pedido

| Pedido | Como ficou | Motivo |
|---|---|---|
| `vezes` | Todos os eventos do termo no período, dos dois tipos | Cada `APROXIMADA_CLICADA` também é uma busca exata que não achou |
| Relatório sem limite | Até 100 termos por padrão, `limite` até 500 | Cada termo do relatório roda uma busca exata para o `achaHoje` |
| "Cara de telefone/CPF": só dígitos, 10 ou 11 | Antes de contar, tiro espaço, ponto, traço, barra e parênteses | `(11) 98765-4321` e `123.456.789-01` também são dado de cliente |
| Termo acima de 100 caracteres | Cortado em 100, não recusado | O registro nunca pode atrapalhar a tela |
| `tela` e `tipo` | Também 400 `INVALID_FILTER` quando faltam | Sem eles o evento não tem sentido |
| Limite de 60 por minuto | Janela fixa por minuto do relógio, em memória, por usuário | É uma trava contra rajada; com mais de uma instância, cada uma conta a sua |

## Detalhes para o front (fatia E)

- `POST /estoque/busca/eventos` responde 204 também quando descarta. Só `tela`/`tipo` ausentes ou fora da lista dão
  400. Termo descartado (curto ou com cara de telefone/CPF) não gasta a cota do minuto.
- `GET /estoque/busca/sem-resultado?de=&ate=&tela=&limite=`: `de` e `ate` são datas (`2026-12-01`), no fuso da loja e
  inclusivas. Sem `ate`, é hoje; sem `de`, 29 dias antes de `ate`. `ate` antes de `de` dá 400 `INVALID_FILTER`.
- Ordem: `vezes` DESC, depois o mais recente.
- `ultimaVez` vem com o fuso da loja (`-03:00`).
- `telas` vem da que mais registrou para a que menos. `skusClicados`, do mais clicado para o menos.
- `achaHoje` usa a busca exata de hoje com sinônimos e apelidos (sem o fallback), fora os excluídos.
- A retenção apaga o registro com mais de 180 dias, todo dia às 4h15 (`busca.registro.retencao-dias` e
  `busca.registro.retencao.cron`).

## Fatia F: o que saiu diferente do pedido

| Pedido | Como ficou | Motivo |
|---|---|---|
| `createdAt` | Data estimada para as variações anteriores à V237 | O banco não guardava essa data. A estimativa vem do primeiro movimento, recebimento ou venda, e nunca contraria a ordem de cadastro (o `id`) |
| `vendidos30d` na mesma agregação da lista (§8) | Consulta própria, uma por página, nunca uma por item | A agregação da lista soma por produto; esta precisa do número de cada variação, e só dos produtos da página |
| `imageUrl` | Já existia (EST-F056) | Nada a fazer |

## Detalhes para o front (fatia F)

- Os campos vêm em toda resposta com o produto completo: lista, detalhe, código de barras, cadastro, PATCH do produto e
  endpoints de variação.
- **Ordem de criação: ordenar por `createdAt` e desempatar por `id`.** Variações antigas podem ter a mesma data.
- `vendidos30d` são as unidades dos últimos 30 dias, com os mesmos status de venda da lista (reembolsado não conta); `0`
  sem venda. Venda feita no SKU do produto pai não entra em nenhuma variação, então a soma delas pode ser menor que
  a do produto.
- `imageUrl` nulo = variação sem foto própria (usa a capa do produto).
