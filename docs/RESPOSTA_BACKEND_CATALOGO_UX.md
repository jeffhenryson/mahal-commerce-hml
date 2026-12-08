# Resposta do backend: catálogo de produtos e cadastro/edição (EST-F055 a EST-F060)

Resposta a `frontend-admin/Docs/PROMPT_BACKEND_CATALOGO_UX.md`. **Implementado**, com a migração **V217**
(`V217__catalogo_ux.sql`). O código foi escrito sem compilar nem rodar testes neste ambiente.

Quando os testes passarem e o backend subir, o front roda `npm run generate:api` e liga as flags. O
contrato a detectar:

| Item | Como detectar no `openapi.json` |
|---|---|
| 1. Item do salão | `USO_SALAO` no enum de `type` (`ProductRequest`, `ProductPatchRequest`, filtro de `GET /estoque/products`) |
| 2. Foto por variante | `imageUrl` em `ProductVariantResponseDTO` |
| 3. Mesclar | rotas `POST /estoque/categories/{id}/merge-into/{alvoId}` e `/estoque/brands/...` |
| 4. Disponibilidade | rota `GET /estoque/products/availability` |
| 5. Apagar código da variante | sem campo novo: o padrão de `barcode` em `ProductVariantPatchRequest` passa a aceitar `""` |
| 6. Busca e essência | parâmetro `search` em `GET /estoque/categories` e `essencia` em `CategoryResponseDTO` |

## O que segue o pedido

### 1. `ProductType.USO_SALAO` (EST-F055)

- **Cadastro:** `POST /estoque/products` com `"type": "USO_SALAO"`.
  - `visibleInPos`, `visibleInMarketplace`, `availableForTable` e `kitComponentEligible` ficam sempre `false`, seja qual for o valor mandado. A regra fica no domínio (`Product`), então vale também no PATCH, na alternância em massa do app (`PATCH /estoque/products/visibility`) e no assistente.
- **Venda:** o SKU é recusado com **422 `PRODUCT_NOT_FOR_SALE`**. A checagem está em `resolveSaleInfo`, o ponto único por onde passam:
  - venda do PDV, inclusive a sincronização offline (código `PRODUCT_NOT_FOR_SALE` no resultado da venda rejeitada);
  - item e kit na mesa/comanda;
  - checkout do app e troca.
  - Também recusa ao pôr no carrinho do app e no montador de kit.
- **Listagens de venda:** sai do catálogo do app (inclusive o de "ativos com preço"), do cardápio do autoatendimento do salão e das opções do kit montável.
- **Estoque:** nada muda. Continua com saldo, movimentações, ponto de reposição e alertas.
- **Relatórios:** fica fora dos produtos parados (`slowMovers`) e do ranking de produtos (receita, quantidade e margem). Metas e totais de venda vêm do cabeçalho do pedido; como o SKU não é mais vendido, não precisaram mudar.
- **Kits:** não pode ser componente (`KIT_COMPONENT_NOT_SIMPLE`, ou antes disso `KIT_COMPONENT_NOT_ELIGIBLE`) e não vira kit pela receita (422 `PRODUCT_TYPE_CHANGE_INVALID`).
- **Filtro:** `GET /estoque/products?type=USO_SALAO`.
- **Resumo:** `GET /estoque/summary` ganhou `totalItensSalao`.
  - Os itens do salão **saem** de `totalProdutos` e `totalVariantes`.
  - Continuam **dentro** de `valorEstoqueCusto`, porque são patrimônio guardado.

### 2. Foto por variante (EST-F056)

- `imageUrl` (até 2048 caracteres, opcional) foi adicionado a `ProductVariantRequest` (criação e `POST .../variants`), `ProductVariantPatchRequest` e `ProductVariantResponseDTO`.
- O upload continua sendo `POST /estoque/products/images`.
- `PATCH /estoque/products/{sku}/variants/{v}`: `imageUrl` nulo mantém a foto, `""` apaga.
- O app recebe `imageUrl` em cada variante de `GET /shop/catalog/{sku}` (`ShopCatalogVariantResponseDTO`). Quando vem nulo, a vitrine usa a capa. O PDV lê o `ProductResponseDTO`, que já traz o campo em `variants[]`.

### 3. Mesclar categorias e marcas (EST-F057)

- **Rotas:**
  - `POST /estoque/categories/{id}/merge-into/{alvoId}` (`ESTOQUE_CATEGORY_MANAGE`).
  - `POST /estoque/brands/{id}/merge-into/{alvoId}` (`ESTOQUE_BRAND_MANAGE`).
  - São as mesmas permissões de editar.
- **Resposta:** `200 { "produtosMovidos": n }`.
- **Erros:**
  - 404 `CATEGORY_NOT_FOUND` / `BRAND_NOT_FOUND` quando um dos ids não existe;
  - 409 `CATEGORY_MERGE_SAME` / `BRAND_MERGE_SAME` quando `id == alvoId`.
- **O que é movido:**
  - Produtos vinculados pelo id ganham `categoryId`/`brandId` e o nome denormalizado do alvo, com o mesmo efeito do rename.
- **Depois:** a origem é apagada.
- **Auditoria:** registra `CATEGORY_MERGED` / `BRAND_MERGED` com `fromId`, `fromName`, `toId`, `toName` e `produtosMovidos`.

### 4. Disponibilidade de SKU e código de barras (EST-F058)

- **Rota:** `GET /estoque/products/availability?sku=X&barcode=Y` (`ESTOQUE_PRODUCT_READ`).
- **Resposta:**

```json
{
  "sku":     { "livre": false, "usadoPor": { "sku": "ESS-01-A", "nome": "Essência Zomo", "arquivado": true } },
  "barcode": { "livre": true }
}
```

- **O que considera:** produto, variação e arquivados.
- **Campos de `usadoPor`:**
  - `sku` é o SKU que usa o valor; quando é uma variação, vem o SKU dela.
  - `nome` é o nome do produto pai.

### 5. Apagar o código de barras da variante (EST-F059)

- `PATCH /estoque/products/{sku}/variants/{v}` aceita `barcode: ""`, que apaga o código. O padrão passou a ser `^$|^[0-9]{8,14}$`.
- Nulo continua mantendo o código. É a mesma convenção do PATCH do produto.

### 6. Busca de categorias e marcação de essência (EST-F060)

- **Busca:** `GET /estoque/categories?search=` filtra por trecho do nome, sem diferenciar maiúsculas.
  - Mesma regra de `/brands`, inclusive sem tirar acentos.
  - A ordem da listagem não muda.
- **Campo `essencia: boolean`:**
  - Está em `CategoryResponseDTO`, `POST /estoque/categories` (omitido vale `false`) e `PATCH /estoque/categories/{id}` (omitido não muda).
  - A V217 marcou como essência as categorias que já tinham "essenc" no nome, sem acento e sem diferenciar maiúsculas. O front pode trocar `ehCategoriaDeEssencia` pelo campo.

## O que ficou diferente do pedido

1. **Preço:** o pedido diz que hoje o preço é obrigatório e maior que 0. Não é: `pricing.salePrice` já aceita 0 ou ausência em qualquer produto (`@PositiveOrZero`, `CHECK sale_price >= 0`). **Nenhuma regra de preço mudou.** O "erro" de R$ 0,00 no catálogo é decisão do front; para `USO_SALAO`, basta não marcar.
2. **Reclassificar itens já cadastrados:** o pedido não previa como transformar os itens que hoje são `SIMPLES` R$ 0. Para isso, o `PATCH /estoque/products/{sku}` ganhou `type`:
   - aceita só `SIMPLES ↔ USO_SALAO`;
   - pedir `KIT`, ou mudar o tipo de um kit, dá **422 `PRODUCT_TYPE_CHANGE_INVALID`** (kit continua entrando e saindo pela receita);
   - virar `USO_SALAO` sendo componente de alguma receita de kit (o produto ou uma variação dele) dá **409 `PRODUCT_IS_KIT_COMPONENT`**;
   - repetir o tipo atual passa.
3. **Rotas:** o pedido cita `/products/...`. As rotas reais são sempre `/estoque/products/...`; não existe prefixo sem `/estoque`.
4. **Mesclagem, além do pedido:**
   - Move também os **produtos legados sem vínculo** (`categoryId`/`brandId` nulos) cujo texto é o nome da origem, sem diferenciar maiúsculas. O rename atual não alcança esses produtos e eles continuariam aparecendo como "Essências".
   - Reaponta as outras referências à categoria antes de apagar: etapas de kit montável (`kit_template_step`), itens de kit pré-montado (`kit_item`, que também referencia a marca) e pedidos de produto (`product_requests`). Sem isso o `DELETE` falharia pela FK.
   - `produtosMovidos` conta só produtos.
5. **O que a mesclagem não leva da origem:**
   - A marcação de cigarros, a de fora dos benefícios, a de essência e a cor **não passam** para o alvo, que fica com as dele.
   - A taxa de cashback por categoria é guardada pelo **nome**, então uma taxa cadastrada para a origem deixa de valer para os produtos movidos. Se precisar, recadastre a taxa no alvo.
6. **Disponibilidade:**
   - Mandar `sku` e `barcode` é opcional, mas é preciso mandar pelo menos um, senão a resposta é **400 `BAD_REQUEST`**.
   - O que não foi consultado não vem no corpo (chave ausente, não `null`).
   - `usadoPor` também some quando `livre: true`.
7. **Código de erro da venda:** o pedido diz "422 com código próprio", e o código é `PRODUCT_NOT_FOR_SALE`. Os outros bloqueios de produto (`PRODUCT_ARCHIVED`, `PRODUCT_NOT_PRICED`) continuam em 409.

## Testes

- `EstoqueCatalogoUxIT` (novo, contra banco real) cobre:
  - item do salão: flags forçados, recusa na venda, resumo, reclassificação de ida e volta, `KIT` → 422, componente de kit → 409;
  - foto e código de barras da variante gravando e apagando;
  - disponibilidade com variação arquivada e o 400;
  - mesclagem de categoria (vinculado + legado, origem apagada, 409, 404) e de marca;
  - busca de categorias com `essencia`.
- `EstoqueControllerTest`: as rotas e campos novos chegando ao use case e os códigos de erro. As chamadas existentes foram ajustadas às novas assinaturas.
- `EstoqueControllerSecurityTest`: permissões da mesclagem e da disponibilidade.
- `EstoqueServiceTest`: resumo, recusa na venda, troca de tipo e mesclagem (ordem: mover → repontar → apagar, mais a auditoria).
- Domínio: `ProductTest`, `ProductVariantTest`, `CategoryTest`.

```
./mvnw test -Dtest='EstoqueCatalogoUxIT,EstoqueControllerTest,EstoqueControllerSecurityTest,EstoqueServiceTest,ProductTest,ProductVariantTest,CategoryTest'
```

## Fora de escopo (sem mudança)

- Preço por canal.
- Reordenar imagens: o front continua mandando a lista `images` na ordem.
