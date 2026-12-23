# Prompt para o frontend-admin: mostrar o uso de tokens do assistente

> Backend pronto e testado (feature `assistente-uso-tokens`, migration V246). Este prompt é para o
> `frontend-admin`. Antes de começar, regenere o client da API: atualize o `openapi.json` com o
> `/v3/api-docs` do backend e rode `npm run generate:api`.

## Objetivo

Cada usuário do assistente passa a ver quantos tokens gastou: na conversa aberta, em cada resposta e no mês.
Quem tem `INTEGRATION_MANAGE` também vê o custo estimado em dinheiro e o relatório da loja inteira, com o
limite mensal.

O gasto agora fica num registro que não se apaga. Apagar a conversa, "gerar de novo" ou ter um turno com erro
não devolve tokens. O número que o front mostra é, portanto, gasto real.

## Contrato

### Objeto de tokens (`AssistenteTokensDTO`, igual em todos os lugares)

```json
{
  "respostas": 3,
  "tokensEntrada": 207,
  "tokensSaida": 40,
  "tokensCache": 150,
  "tokensCacheEscrita": 20,
  "tokensNoLimite": 267,
  "custoEstimado": 0.0123,
  "moeda": "USD"
}
```

- Campos nulos **não vêm** no JSON. Trate todos como opcionais.
- `tokensNoLimite` = entrada + escrita no cache + saída. É **o número a mostrar** e a comparar com o limite.
- `tokensCache` é entrada lida do cache: custa ~5% e não conta no limite. Mostre só no detalhe e **nunca**
  some em `tokensNoLimite`.
- `respostas` só vem no total da conversa e do mês. Conta os turnos regerados e os que falharam, então pode
  ser maior que o número de respostas visíveis.
- `custoEstimado` e `moeda` só vêm para `INTEGRATION_MANAGE` e quando a loja configurou preço. Se não vierem,
  não mostre custo e não mostre "US$ 0".

### 1. `GET /assistente/conversas/{id}` (já usado por `assistente.service.ts`)

- Novo `uso` no topo: o total da conversa.
- Novo `mensagens[].uso`: os tokens daquela resposta, só nas mensagens do assistente. Fica ausente nas
  mensagens do usuário e nas respostas antigas, gravadas antes do registro, quando não há dado.

### 2. Stream (`assistente-stream.client.ts`)

- O `fim` ganha `uso` (este turno) e `usoConversa` (o total da conversa, já atualizado).
- O `erro` também traz `uso` e `usoConversa` quando o turno chegou a gastar.
- Os dois podem faltar. Nesse caso, mantenha o valor anterior.

```
event: fim
data: {"mensagemId":"…","perguntaId":"…","provedor":"ANTHROPIC","modelo":"claude-haiku-5-5",
       "uso":{"tokensEntrada":100,"tokensSaida":20,"tokensCache":50,"tokensCacheEscrita":10,"tokensNoLimite":130},
       "usoConversa":{"respostas":2,"tokensEntrada":200,"tokensSaida":40,"tokensCache":100,"tokensCacheEscrita":20,"tokensNoLimite":260}}
```

### 3. Novo `GET /assistente/uso/meu?mes=AAAA-MM` (`ASSISTENTE_USE`)

- Resposta: `{ "mes": "2026-12", "uso": AssistenteTokensDTO }`.
- Sem `mes`, vale o mês atual no fuso da loja. Um `mes` inválido devolve 400.
- Inclui conversas apagadas e turnos com erro. Sempre devolve só o usuário logado.

### 4. `GET /assistente/uso?mes=AAAA-MM` (`INTEGRATION_MANAGE`, sem tela no front hoje)

Resposta:

```
{ mes, limiteMensal, tokensNoLimite, tokensEntrada, tokensSaida, tokensCache,
  tokensCacheEscrita, custoEstimado, moeda, usuarios: [...] }
```

- Cada item de `usuarios` tem: `username`, `respostas`, `tokensEntrada`, `tokensSaida`, `tokensCache`,
  `tokensCacheEscrita`, `custoEstimado`.
- `usuarios` vem ordenado do maior gasto para o menor.
- `limiteMensal` nulo significa sem limite. `custoEstimado` nulo significa que falta o preço de algum modelo.

## O que fazer

### A. Modelos e stream
1. Em `assistente.models.ts`:
   - crie `AssistenteTokens`, com todos os campos opcionais exceto `tokensNoLimite`;
   - ponha `uso?: AssistenteTokens | null` na mensagem;
   - ponha `uso?` e `usoConversa?` nos eventos `fim` e `erro` de `AssistenteEvento`.
2. Em `assistente-stream.client.ts`, leia `uso` e `usoConversa` com um parser defensivo, como os outros
   campos:
   - número finito ≥ 0, senão descarta;
   - objeto sem `tokensNoLimite` válido vira `null`.
3. Em `assistente.store.ts`:
   - guarde `usoConversa` num signal da conversa aberta;
   - no `fim` e no `erro`, atualize esse signal e grave `uso` na mensagem da resposta (`respostaId`);
   - ao abrir ou recarregar a conversa (o caminho de recuperação também relê com `GET`), pegue o `uso` do
     topo e o de cada mensagem;
   - ao trocar de conversa ou criar uma nova, zere o signal.

### B. Na conversa
4. **Cabeçalho do painel** (`assistente-painel.component.ts`, `<header class="ap__cab">`):
   - mostre um contador discreto, por exemplo "12,4 mil tokens", só quando houver `usoConversa`;
   - o tooltip mostra respostas, entrada, saída, cache lido e cache escrito;
   - para `INTEGRATION_MANAGE` com `custoEstimado`, acrescente "≈ US$ 0,03";
   - o contador não pode empurrar nem esconder os botões que já estão no cabeçalho.
5. **Rodapé da resposta** (`assistente-mensagem.component.ts`, junto do selo `am__provedor`):
   - mostre "1,2 mil tokens" com o mesmo estilo apagado do selo;
   - o tooltip traz o detalhe;
   - nada aparece na mensagem do usuário nem quando `uso` está ausente.

### C. Meu uso no mês
6. Ponha uma entrada "Meu uso no mês" no menu do assistente (onde já estão o histórico e as conversas
   salvas). Ela chama `/assistente/uso/meu` e mostra:
   - o total;
   - o número de respostas;
   - o detalhe em tokens;
   - um seletor de mês (o atual e os 11 anteriores).

### D. Relatório da loja (só `INTEGRATION_MANAGE`)
7. Em Configurações › Integrações › IA (`assistant-integration`), adicione um cartão "Uso do assistente" que
   chama `GET /assistente/uso`, com o mesmo seletor de mês. Ele mostra:
   - uma barra de progresso de `tokensNoLimite` contra `limiteMensal`. Se `limiteMensal` for nulo, mostre
     "sem limite". A barra fica em alerta a partir de 80% e em erro em 100%;
   - o custo estimado, quando vier;
   - uma tabela por usuário: username, respostas, tokens no limite e custo.

### Formatação
- Números em pt-BR: até 999 sai como está; a partir de mil, "1,2 mil"; a partir de um milhão, "3,4 mi".
- O número exato vai no tooltip (`Intl.NumberFormat('pt-BR')`).
- Custo com `Intl.NumberFormat('pt-BR', { style: 'currency', currency: moeda })`. Use até 4 casas quando o
  valor for menor que 0,01.
- Crie um util `assistente-tokens.util.ts` com `formatarTokens`, `formatarCusto` e `detalheTokens`, para os
  três lugares usarem igual.

## O que não fazer
- Não calcular custo no front nem inferir preço por modelo: o custo vem pronto ou não aparece.
- Não somar os tokens das mensagens para obter o total da conversa. O total vem pronto e inclui turnos que
  não aparecem na lista.
- Não esconder o assistente nem bloquear o envio por causa do uso. O bloqueio por limite já vem do backend,
  como 409 `ASSISTENTE_LIMITE_MENSAL`, e já é tratado.
- Não mostrar o custo para quem não tem `INTEGRATION_MANAGE`, nem mesmo como "—".

## Observação sobre o modelo da resposta
Perguntas curtas, só de consulta, agora podem ser respondidas por um modelo mais leve (`claude-haiku-5-5`). O
`modelo` do `fim` e o de cada mensagem já mostram quem de fato respondeu, e o selo atual funciona sem mudança.

## Testes (Jest)
- **`assistente-stream.client.spec.ts`:**
  - um `fim` com `uso` e `usoConversa` é lido;
  - um `fim` sem eles continua funcionando;
  - um valor inválido (negativo, string, sem `tokensNoLimite`) vira `null`.
- **`assistente.store.spec.ts`:**
  - o `fim` atualiza o contador da conversa e o `uso` da resposta;
  - o `erro` com `usoConversa` também atualiza;
  - trocar de conversa zera o contador;
  - o `GET` da conversa preenche os dois.
- **Util de formatação:** 0, 999, 1.000, 12.400, 3.400.000; custo menor que 0,01.
- **Componentes:**
  - o contador e o rodapé só aparecem com dado;
  - o custo só aparece com `custoEstimado`;
  - o cartão de relatório só aparece com `INTEGRATION_MANAGE`.
