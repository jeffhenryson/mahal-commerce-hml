# Resposta do backend: RFM, Oportunidades e contatos do CRM

Resposta a `frontend-admin/Docs/PROMPT_BACKEND_CRM_OPORTUNIDADES.md`. Saíram a **fatia A** (V242), a
**fatia B** (sem migração), a **fatia C** (V243), a **fatia D** (V244) e a **fatia E** (V245), todas com os testes
passando.

## Fatia A: o que saiu diferente do pedido

| Pedido | Como ficou | Motivo |
|---|---|---|
| Colunas `r`, `f`, `m` | `nota_r`, `nota_f`, `nota_m` no banco. Na API continuam `r`, `f`, `m` | Nome de uma letra confunde na consulta |
| "Guardar os cortes do dia" | Tabela própria, `customer_rfm_cortes`, com uma linha | O recálculo depois da venda precisa deles |
| Janela de 12 meses | 365 dias | É o limite de `PERDIDOS`. Assim, todo cliente ou tem notas ou está perdido |

## Detalhes para o front (fatia A)

- Depois de uma venda, o RFM atualiza em instantes, não na mesma resposta. As notas dos outros clientes só mudam às 3h.
- `desde` conta a partir do dia em que a V242 subir: antes disso ninguém guardava o segmento. É nulo em cliente
  cadastrado depois da última rodada e ainda sem compra.
- `nivel`, `rfm`, `intervaloMedianoDias` e `proximaCompraEsperada` vêm na lista e no GET por id. Nas respostas de criar e
  editar vêm nulos, como `pedidosCount`.
- Cliente `NOVOS` tem notas, mas não aparece nas células da matriz. Por isso `rfmR=5&rfmF=1` na lista pode trazer mais
  gente que a célula: para bater, mande também o `segmentoRfm` da célula.
- `atualizadoEm` da matriz é a hora da última rodada completa, e é nulo antes da primeira.
- `historico`: mês sem registro não vem. `meses` de 1 a 36; fora disso, 400 `INVALID_FILTER`.
- `proximaCompraEsperada` pode estar no passado.
- `segmentoRfm` aceita vários. Os quatro filtros novos valem no export e nos segmentos salvos.

## Fatia B: o que saiu diferente do pedido

| Pedido | Como ficou | Motivo |
|---|---|---|
| Filtro sem permissão é ignorado | `oportunidade=fiado-vencido` sem `RECEIVABLE_READ` e `cashback-parado` sem `CASHBACK_READ` devolvem lista **vazia** | Ignorar o filtro mostraria a base inteira numa tela feita para mandar mensagem |
| Meses desde a primeira compra | Dias × 12 ÷ 365, com fração, no mínimo 1 | Contar meses cheios faria o valor pular de um dia para o outro |
| Ordem de `primeira-compra` e `nunca-compraram` | Compra e cadastro mais recentes primeiro | O pedido não dizia |
| `aniversario` com outra oportunidade | 400 `INVALID_FILTER` | Seria ignorado em silêncio |

## Detalhes para o front (fatia B)

- Os cartões vêm sempre os nove, na mesma ordem, com `quantidade` 0 quando não há ninguém. Só faltam os que o usuário
  não pode ver.
- O painel pode estar até 60 segundos atrasado em relação à lista.
- O cartão de aniversariantes conta o **mês**, inclusive quem já fez aniversário nele. `7D` vai de hoje até daqui a 7 dias.
- `resgatar` e `atrasados` pedem 3 pedidos **e** 3 dias diferentes de compra: sem isso não há intervalo.
- Quem sumiu há mais de 365 dias aparece em `resgatar` com gasto médio 0: não houve gasto na janela.
- `cashback-parado`: "ganho ou uso" são os lançamentos de compra e de resgate. Estorno não conta como movimento.
- Empate no corte do top 10% entra, então a lista pode passar um pouco de 10%. O corte é da base inteira, mesmo com
  busca ou outros filtros.
- `faltaParaTopo` é nulo em quem já está no topo. `primeiraCompra.em` é o dia na loja. `itens` não traz o que foi todo
  devolvido.
- `produtoFavorito`: a variação conta no produto pai.
- Sem `sort`, vale a ordem da oportunidade e o `direction` é ignorado.
- `oportunidade` vale no export e **não** entra em segmento salvo (400).
- `semAniversario` conta quem não tem dia e mês (fatia C).

## Fatia C: o que saiu diferente do pedido

| Pedido | Como ficou | Motivo |
|---|---|---|
| Evento `ANIVERSARIO_CLIENTE` passa a usar os campos novos | Nada mudou | Nenhum job dispara esse evento hoje, e ficou decidido não criá-lo agora |
| (não dizia) `PUT` só com dia e mês, em quem já tem a data completa | O dia muda e **o ano fica**. Só em 29/02 de um ano não bissexto a data sai e ficam dia e mês | Corrigir o dia não deve apagar o ano |
| (não dizia) Dia e mês diferentes dos de `dataNascimento` no mesmo pedido, ou só um dos dois | 400 | Não dá para saber qual vale |
| (não dizia) Lead com data completa de outro dia | O aniversário gravado fica | O lead só completa |

## Detalhes para o front (fatia C)

- `perguntarAniversarioApos` é um dia (`yyyy-MM-dd`), nulo em quem já tem aniversário. No próprio dia já pode perguntar.
- `POST .../aniversario` devolve 200 com o cliente. `.../adiar` e `/aniversario/pedir` devolvem 204.
- `adiar` em quem já tem aniversário não faz nada e também devolve 204.
- Na mescla, 12/03 e 12/03/1990 não são conflito: fica a data completa. Em conflito, o lado sem ano vem como `"12/03"`,
  e a escolha continua na chave `dataNascimento`.
- `semAniversario` também vale em segmento salvo e no export.
- O lead enviado ao **abrir comanda** agora grava o nascimento. Antes ele era descartado em silêncio; por isso, menor de
  18 anos ali também passa a dar 400 `CUSTOMER_UNDERAGE`.
- App: `POST /shop/register` aceita `aniversarioDia` e `aniversarioMes`. Não existe rota de editar o perfil no app.
- O QR do salão continua exigindo a data completa, para conferir a idade.

## Fatia D: o que saiu diferente do pedido

| Pedido | Como ficou | Motivo |
|---|---|---|
| Toda automação `ENVIADO` grava contato | Só as de **marketing** (as manuais, as de estágio e os eventos de relacionamento) | Com a confirmação de pedido contando, toda compra deixaria o cliente "contatado" por 14 dias |
| Quatro motivos (`OPT_OUT`, `DE_OLHO`, `SEM_TELEFONE`, `FALHA_ENVIO`) e `BLOQUEADO` | Mais `NAO_ENCONTRADO`: id que não existe ou de perfil excluído. | Um cliente excluído não pode derrubar o lote |
| `SEM_TELEFONE` | Não vale para `COPIADO` | O texto copiado pode ir pelo Instagram ou por e-mail |
| `ultimoContato.oportunidade` | Nula, sem `RECEIVABLE_READ`, quando é `fiado-vencido`. A linha do tempo também omite esse assunto | Revelaria o fiado |

## Detalhes para o front (fatia D)

- `retorno` conta **contatos**, não pessoas, feitos no mês corrente (dia na loja). Sem nenhum, vem zerado, nunca nulo.
- O retorno de um contato é a **primeira** compra que ele recebeu. Em `fiado-vencido`, é a soma dos pagamentos no prazo.
- Uma compra depois de um contato sobre fiado conta para o contato anterior, de outro assunto, se ainda estiver no prazo.
- Automação mais recente que o contato da loja fica com a compra.
- O prazo é fixado no envio: mudar `retornoDias` vale para os próximos contatos.
- Depois da venda, o retorno aparece em instantes. O painel pode atrasar até 60 segundos.
- Contatado há menos de 14 dias vai para o fim só na ordem padrão da oportunidade. Com `sort`, vale o `sort`.
- `ignorados` não impede os outros: a resposta é 200 mesmo com todos ignorados.
- `DELETE` repetido devolve 204. Passadas 24 h: 409 `CONTACT_UNDO_EXPIRED`. Cliente já voltou: 409
  `CONTACT_HAS_RETURN`. Contato de automação: 409 `CONTACT_NOT_UNDOABLE`.
- `aceitaMensagens` entra no POST e no PUT de clientes (ausente mantém) e vem em todas as respostas. O lead ignora.
- Na mescla, basta um dos dois cadastros não aceitar mensagens para o resultado não aceitar.
- Excluir o perfil apaga os contatos dele, que deixam de contar no `retorno` do mês.
- Permissão `CRM_CONTACT_SEND`: admin, dev e `ROLE_GERENTE`, se a loja já tiver um papel com esse nome.

## Fatia E: o que saiu diferente do pedido

| Pedido | Como ficou | Motivo |
|---|---|---|
| `presente`: `SEM_CPF` ou `JA_RECEBEU` | Mais `CONCEDIDO` e **`FORA_DA_DATA`**: sem aniversário no cadastro, ou fora do mês corrente e dos próximos 7 dias | Sem a janela, dois presentes em dias seguidos cairiam em anos diferentes |
| "Um por cliente por ano" | O ano é o do **aniversário**: presente dado em 28/12 para quem faz em 02/01 conta para o ano seguinte | Senão quem faz em janeiro poderia ganhar em dezembro e de novo em janeiro |
| `modelos` | O GET traz só os textos que a loja já salvou. No PUT, modelo ausente continua como estava | A tela já tem as sugestões dela, e duas cópias iam divergir |
| `cashbackParadoMin` | Aceita 0, e aí entra quem tem qualquer saldo maior que zero | Com 0, quem não tem saldo apareceria na lista |
| (não dizia) Envio interrompido no meio | 409 `SEND_IN_PROGRESS` ao repetir a chave | Reenviar poderia mandar a mensagem duas vezes |

## Detalhes para o front (fatia E)

- **Ajuste necessário:** `enviar-mensagem.drawer.ts` mostra "presente creditado" para qualquer valor que não conhece. Falta
  o rótulo de `FORA_DA_DATA`, senão a tela afirma um crédito que não houve.
- **`WHATSAPP_API` envia o texto salvo na configuração**, não o que foi editado na gaveta: a rota não recebe texto.
- O template aprovado na Meta precisa ter **uma** variável no corpo. Ela recebe o texto pronto, em uma linha só.
- As palavras usadas quando falta um dado são as mesmas da tela ("o seu favorito", "alguns").
- Com `SEM_CPF`, `JA_RECEBEU` ou `FORA_DA_DATA` a mensagem **vai assim mesmo**. Se o texto promete o presente, confira antes.
- O envio responde só depois de tentar todos, 8 por vez. Com 200 clientes e a Meta lenta pode levar minutos; se a chamada
  cair, repita com a mesma chave.
- `FALHA_ENVIO` inclui falta de resposta da Meta. Nesse caso a mensagem pode ter chegado.
- Quem falhou não fica como contatado, e o presente é estornado.
- Erros do PUT: 400 `VALIDATION_ERROR`, com o campo em `message`. Número inteiro ausente: 400 `UNREADABLE_BODY`, sem dizer
  qual. Presente de R$ 0,01 a R$ 1.000, e texto até 1.000
  caracteres.
- Salvar a configuração refaz os cartões na hora. Com mais de uma instância do backend, as outras demoram até 60 segundos.
- No extrato, o presente tem `motivo` "Presente de aniversário" e `orderId` nulo. Em `/cashback/customers/{id}/entries`,
  `reason` é `BIRTHDAY_GIFT`.
- Desfazer o contato estorna o presente e libera o ano. Se parte já foi usada, o presente fica e o ano conta.
- `presente` em outra oportunidade dá 400. Com o presente inativo, 409 `GIFT_NOT_AVAILABLE`.
- Permissão `CRM_OPORTUNIDADES_MANAGE`: admin, dev e `ROLE_GERENTE`, se a loja já tiver um papel com esse nome.

## VIP fixado à mão sem a etiqueta

Esses clientes saem `REGULAR`. Não tenho acesso à produção, então o número precisa sair desta consulta:

```sql
SELECT c.id, c.nome FROM customers c
WHERE c.anonymized_at IS NULL AND c.segmento_manual AND UPPER(c.segmento) = 'VIP'
  AND NOT EXISTS (SELECT 1 FROM customer_tags ct JOIN tags t ON t.id = ct.tag_id
                  WHERE ct.customer_id = c.id AND UPPER(TRIM(t.nome)) = 'VIP')
ORDER BY c.nome;
```

## Avisos

- **Nada dispara `ANIVERSARIO_CLIENTE` hoje.** O evento existe nas automações, mas nenhum job o publica, e ficou decidido
  não criar um agora. Automação com esse evento não envia nada.
- Quem tem `aceitaMensagens = false` também sai das automações de marketing. Mensagem de pedido e cobrança continua.
