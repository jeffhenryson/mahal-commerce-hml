# API Reference — mahal-commerce

**Base URL (dev):** `http://localhost:8080` 
**Auth:** `Authorization: Bearer <accessToken>` em todos os endpoints, exceto os marcados como **Público**.

> Swagger UI disponível em `http://localhost:8080/swagger-ui.html` — em `dev` e `hml` apenas.
> Em `prod` o springdoc é desabilitado (PLAT-C029), e nem a UI nem `/v3/api-docs/**` são servidos.

---

## Formato de erro padrão

Todos os erros retornam `ApiError`:

```json
{
  "message": "Mensagem legível",
  "errorCode": "SNAKE_CASE_CODE",
  "timestamp": "2026-05-30T16:00:00Z",
  "path": "/auth/login",
  "traceId": "uuid-para-correlação-de-log"
}
```

### Tabela de error codes

| errorCode | HTTP | Quando ocorre |
|-----------|------|---------------|
| `INVALID_CREDENTIALS` | 401 | Username/senha errados ou conta desabilitada |
| `ACCOUNT_LOCKED` | 401 | Conta bloqueada por tentativas excessivas |
| `ACCESS_DENIED` | 403 | Token válido mas sem a permissão necessária |
| `INVALID_REFRESH_TOKEN` | 401 | Refresh token inválido |
| `REFRESH_TOKEN_EXPIRED` | 401 | Refresh token expirado — redirecionar para login |
| `REFRESH_TOKEN_REUSED` | 401 | Token já usado — possível roubo, todas as sessões encerradas |
| `TOTP_CHALLENGE_EXPIRED` | 401 | Challenge de 2FA expirou (5 min) |
| `INVALID_TOTP_CODE` | 400 | Código TOTP ou backup code inválido |
| `TOTP_CODE_REQUIRED` | 400 | Operação requer código 2FA mas ele não foi enviado (usuário tem 2FA ativo) |
| `TOTP_NOT_CONSECUTIVE` | 400 | Segundo código DEV não pertence ao período T+1 do primeiro |
| `DEV_CHALLENGE_EXPIRED` | 410 | devToken DEV expirou (TTL 90s) ou já foi consumido |
| `TOTP_ALREADY_ENABLED` | 409 | 2FA já está ativo |
| `KIT_TEMPLATE_NOT_FOUND` | 404 | Kit montável inexistente, ou inativo/invisível no canal (EST-F031) |
| `DUPLICATE_KIT_TEMPLATE_NAME` | 409 | Nome de kit montável já em uso |
| `KIT_NOT_AVAILABLE` | 422 | Kit inativo ou fora de venda no canal |
| `KIT_EMPTY` | 422 | Nenhum item escolhido |
| `KIT_REQUIRED_STEP_MISSING` | 422 | Passo obrigatório sem escolha |
| `KIT_STEP_NOT_FOUND` | 422 | Passo não pertence ao kit |
| `KIT_STEP_MAX_ITEMS_EXCEEDED` | 422 | Mais escolhas que o `maxItems` do passo |
| `KIT_ITEM_NOT_IN_STEP_CATEGORY` | 422 | Produto não é da categoria do passo |
| `KIT_ITEM_NOT_SELLABLE` | 422 | Produto inexistente, inativo, rascunho, sem preço, kit, ou invisível no canal |
| `KIT_ITEM_REMOVAL_NOT_ALLOWED` | 409 | Remoção avulsa de linha de kit na comanda — remova o kit inteiro |
| `TOTP_NOT_ENABLED` | 400 | Operação requer 2FA ativo |
| `TOTP_SETUP_REQUIRED` | 403 | Login bloqueado: `security.2fa.required=true` e o usuário ainda não ativou 2FA |
| `INVALID_PASSWORD` | 400 | Senha atual incorreta |
| `PASSWORD_RESET_TOKEN_INVALID` | 400 | Token de reset inválido |
| `PASSWORD_RESET_TOKEN_EXPIRED` | 400 | Token de reset expirado |
| `USERNAME_ALREADY_EXISTS` | 409 | Username já cadastrado |
| `EMAIL_ALREADY_EXISTS` | 409 | Email já cadastrado |
| `EMAIL_ALREADY_VERIFIED` | 409 | Email já verificado |
| `VERIFICATION_CODE_INVALID` | 400 | Código de verificação de email inválido |
| `VERIFICATION_CODE_EXPIRED` | 400 | Código de verificação expirado |
| `USER_NOT_FOUND` | 404 | Usuário não encontrado |
| `ROLE_NOT_FOUND` | 404 | Role não encontrada |
| `PERMISSION_NOT_FOUND` | 404 | Permissão não encontrada |
| `SESSION_NOT_FOUND` | 404 | Sessão não encontrada |
| `ROLE_ALREADY_EXISTS` | 409 | Role já existe |
| `PERMISSION_ALREADY_EXISTS` | 409 | Permissão já existe |
| `SKU_ALREADY_EXISTS` | 409 | SKU já cadastrado — vale para o SKU pai e para os de variação, que dividem o mesmo espaço de nomes |
| `PRODUCT_NOT_FOUND` | 404 | SKU não existe no catálogo (nem como SKU pai, nem como SKU de variação). Barra movimentação e ponto de reposição para SKU inexistente ou digitado errado |
| `DATA_INTEGRITY_VIOLATION` | 409 | Conflito com um registro já existente que escapou da validação de aplicação — tipicamente uma corrida entre duas requisições simultâneas. Refazer a operação costuma resolver |
| `OAUTH_TOKEN_INVALID` | 401 | Token Google inválido, expirado ou audience incorreto |
| `AVATAR_TOO_LARGE` | 400 | Arquivo de avatar excede 2 MB |
| `INVALID_AVATAR_FORMAT` | 400 | Formato não suportado — aceito JPEG, PNG, WebP |
| `VALIDATION_ERROR` | 400 | Campos inválidos (bean validation) |
| `UNREADABLE_BODY` | 400 | Body ausente ou JSON malformado |
| `MISSING_PARAMETER` | 400 | Parâmetro de query obrigatório ausente — a mensagem nomeia o parâmetro |
| `EMAIL_DELIVERY_FAILED` | 503 | Falha ao enviar email |
| `SALAO_MESA_NOT_FOUND` | 404 | QR inválido ou mesa desativada (autoatendimento do Salão) |
| `SALAO_MESA_NOME_DUPLICADO` | 409 | Já existe mesa do QR com este nome |
| `SALAO_DADOS_INVALIDOS` | 400 | Dados do QR inválidos (CPF, celular, conta sem forma de pagamento, adicional inativo…) |
| `CLIENTE_NAO_IDENTIFICADO` | 404 | CPF/celular sem cadastro, ou pedido sem identificação de aparelho sem acesso à mesa |
| `CLIENTE_JA_CADASTRADO` | 409 | Cadastro público com CPF ou celular já usado |
| `MESA_OCUPADA` | 403 | Mesa do QR com outro cliente / aparelho sem acesso / comanda de outro cliente |
| `CODIGO_MESA_INVALIDO` | 403 | Código de 4 dígitos da mesa incorreto |
| `CONFIRMACAO_INVALIDA` | 403 | Dígitos de confirmação (4 últimos do celular / 3 primeiros do CPF) não conferem |
| `CONFIRMACAO_BLOQUEADA` | 429 | 5 confirmações erradas em 15 min para o cliente — `Retry-After` |
| `ESSENCIA_INDISPONIVEL` | 409 | Essência pedida pelo QR sem lata (aberta ou fechada) no Salão ou sem faixa |
| `SOLICITACAO_JA_PENDENTE` | 409 | Já há pedido do QR aguardando o atendente (por cliente; do acompanhante, por aparelho) |
| `SOLICITACAO_NOT_FOUND` | 404 | Solicitação do QR inexistente |
| `SOLICITACAO_NAO_PENDENTE` | 409 | Solicitação já aceita, recusada ou expirada |
| `CHAMADO_JA_ABERTO` | 409 | Já há chamado aberto do mesmo tipo na comanda |
| `CHAMADO_NOT_FOUND` | 404 | Chamado inexistente |
| `PEDIDO_APP_NOT_FOUND` | 404 | Pedido sem atendimento do app (não é pedido do app, ou é do fluxo do gateway) |
| `PEDIDO_APP_TRANSICAO_INVALIDA` | 409 | Etapa do pedido do app fora de ordem (ex.: liquidar antes do aceite, aceitar duas vezes) |
| `PEDIDO_APP_OUTRO_CAIXA` | 409 | O pedido do app está com outro caixa aberto |
| `PEDIDO_APP_NAO_PAGO` | 409 | Entrega do app marcada como saída antes da liquidação |
| `ORDER_NOT_MARKETPLACE` | 400 | Aceite/recusa pela Central de Pedidos em pedido que não é do app (ECM-F012) |
| `ORDER_NOT_PENDING_ACCEPT` | 409 | Pedido do app já saiu da fase de aceite: liquidado, ou atendimento recusado/cancelado/expirado/concluído |
| `ORDER_ALREADY_ACCEPTED` | 409 | Pedido do app já aceito por um caixa |
| `INVALID_REJECTION` | 400 | Recusa com `OUTRO` sem `note`, ou `note` acima de 200 caracteres |
| `INVALID_CENTRAL_CONFIG` | 400 | Configuração da Central de Pedidos com regra violada; a mensagem lista todos os problemas (ECM-F013) |
| `LOJA_FECHADA` | 409 | Checkout do app com o app pausado ou fora do horário da Central de Pedidos (ECM-F013) |
| `MODALIDADE_INDISPONIVEL` | 409 | Checkout com entrega ou retirada desligada na Central de Pedidos (ECM-F013) |
| `PEDIDO_MINIMO` | 409 | Entrega abaixo do pedido mínimo da Central de Pedidos (ECM-F013) |
| `FORA_DA_AREA` | 409 | Entrega num bairro fora da lista de bairros atendidos (ECM-F013) |
| `QR_PAUSADO` | 409 | Nova solicitação pelo QR da mesa com o QR pausado na Central de Pedidos (ECM-F013) |
| `INVALID_TRACKING_URL` | 400 | Link da viagem que não é http(s) ou passa de 500 caracteres (ECM-F013) |
| `SSE_CONNECTION_LIMIT` | 429 | `GET /notifications/stream` com o usuário já no limite de streams abertos; vem com `Retry-After` (ECM-F013) |
| `BENEFIT_CONFLICT` | 409 | Desconto do chefe (`bossDiscountPercent`) e resgate de cashback (`cashbackToRedeem > 0`) na mesma venda ou fechamento de mesa — é um ou outro |
| `INTERNAL_ERROR` | 500 | Erro interno inesperado |

---

## Auth — `/auth`

### POST /auth/login — Público

```json
// Request
{ "username": "string", "password": "string" }

// Response 200 — login completo (sem 2FA)
{
  "accessToken": "eyJ...",
  "refreshToken": "opaque-token",
  "tokenType": "Bearer",
  "expiresIn": 900
}

// Response 200 — 2FA ativado (precisa de verificação)
{
  "status": "PENDING_2FA",
  "challengeToken": "string",
  "expiresInSeconds": 300
}
```

**Cookie:** `refreshToken` HttpOnly setado em `Path=/auth`, `Max-Age=604800` (7 dias), `SameSite=Strict`.  
O `refreshToken` também vem no body como fallback para clientes que não lêem cookies.  
Usar `withCredentials: true` nas chamadas a `/auth/*` para que o browser envie o cookie automaticamente.

**Erros:** `401 INVALID_CREDENTIALS`, `401 ACCOUNT_LOCKED`, `429` (rate-limit — header `Retry-After: <seg>`)

---

### POST /auth/2fa/verify — Público · Rate-limited

Completa o login quando 2FA está ativo. Usar o `challengeToken` recebido no `/login`.

```json
// Request
{
  "challengeToken": "string",
  "code": "123456"  // TOTP 6 dígitos OU backup code formato XXXX-XXXX-XXXX
}

// Response 200 → TokenPairResponse (igual ao login sem 2FA)
```

**Erros:** `400 INVALID_TOTP_CODE`, `401 TOTP_CHALLENGE_EXPIRED`, `429` rate-limit

---

### POST /auth/refresh — Público

Rotaciona o refresh token e emite novo par de tokens. Aceita cookie ou body.

```json
// Request (opcional — usa cookie automaticamente se omitido)
{ "refreshToken": "string" }

// Response 200 → TokenPairResponse
```

**Erros:** `401 INVALID_REFRESH_TOKEN`, `401 REFRESH_TOKEN_EXPIRED`, `401 REFRESH_TOKEN_REUSED`

> Ao receber `REFRESH_TOKEN_REUSED`, todas as sessões do usuário são invalidadas por suspeita de roubo de token. Redirecionar para login.

---

### POST /auth/logout — Público

```json
// Request (opcional — usa cookie se omitido)
{ "refreshToken": "string" }

// Response 204
```

Limpa o cookie `refreshToken` na resposta mesmo que o token não exista.

---

### DELETE /auth/sessions — Autenticado

Revoga **todas** as sessões do usuário logado (logout total).

```
// Response 204
```

---

### GET /auth/sessions — Autenticado

Lista as sessões ativas do usuário logado.

```json
// Response 200
[
  {
    "id": 1,
    "createdAt": "2026-05-30T10:00:00Z",
    "expiresAt": "2026-06-06T10:00:00Z",
    "ipAddress": "192.168.1.1",
    "userAgent": "Mozilla/5.0..."
  }
]
```

---

### DELETE /auth/sessions/{id} — Autenticado

Revoga uma sessão específica do usuário logado.

```
// Response 204 / 404 SESSION_NOT_FOUND
```

---

### POST /auth/forgot-password — Público

Inicia o fluxo de recuperação de senha. Sempre retorna 204 (sem disclosure de email).

```json
{ "email": "string" }
// Response 204
```

---

### POST /auth/reset-password — Público

```json
{
  "token": "string",          // token recebido por email
  "newPassword": "string"     // deve respeitar PasswordPolicy
}
// Response 204
```

**Erros:** `400 PASSWORD_RESET_TOKEN_INVALID`, `400 PASSWORD_RESET_TOKEN_EXPIRED`, `400 VALIDATION_ERROR`

> Com o token de um convite, a resposta é a mesma, mas o evento é `USER_INVITE_ACCEPTED`: o e-mail fica verificado e não sai o alerta de senha redefinida. O link do convite termina em `&convite=1`.
>
> O link do e-mail usa `password-reset.frontend-url` para operadores. Para clientes do app, usa `password-reset.customer-frontend-url` quando configurada.

---

### POST /auth/confirm-email-change — Público

Confirma a troca de email usando o código enviado ao novo endereço.

```json
{ "code": "ABC123DEF456" }   // exatamente 12 chars [A-Z0-9]
// Response 204 / 400 VERIFICATION_CODE_INVALID / 400 VERIFICATION_CODE_EXPIRED
```

---

## Registration — `/auth`

### POST /auth/register — Público

```json
// Request
{
  "username": "string",   // 3–80 chars, obrigatório
  "password": "string",   // PasswordPolicy, obrigatório
  "email": "string"       // email válido, max 254 chars, obrigatório
}
// Response 201
```

Conta criada com `enabled=false`. Email de verificação enviado automaticamente.  
**Erros:** `409 USERNAME_ALREADY_EXISTS`, `409 EMAIL_ALREADY_EXISTS`, `400 VALIDATION_ERROR`

---

### POST /auth/verify-email — Público

```json
{ "code": "ABC123DEF456" }   // 12 chars [A-Z0-9]
// Response 204 — ativa a conta (enabled=true, emailVerified=true)
```

**Erros:** `400 VERIFICATION_CODE_INVALID`, `400 VERIFICATION_CODE_EXPIRED`, `409 EMAIL_ALREADY_VERIFIED`

> `409 EMAIL_ALREADY_VERIFIED` é retornado quando o email da conta associada ao código já foi verificado. Isso permite ao frontend distinguir "reload após verificação bem-sucedida" (conta já está ativa — pode redirecionar ao login) de "código inválido" (400 — usuário digitou código errado).

---

### POST /auth/resend-verification — Público

```json
{ "email": "string" }
// Response 204 (sempre, sem disclosure). Cooldown 60s por email.
```

> Conta desativada não recebe código: a verificação liga a conta, e o endpoint é público.

---

## OAuth — `/auth/oauth2`

### POST /auth/oauth2/google — Público

Login ou cadastro via conta Google. O frontend obtém um `id_token` usando o [Google Identity Services](https://developers.google.com/identity/gsi/web) e envia ao backend para validação.

```json
// Request
{ "idToken": "eyJ..." }   // id_token retornado pelo Google Sign-In

// Response 200 → TokenPairResponse (igual ao login com senha)
{
  "accessToken": "eyJ...",
  "refreshToken": "opaque-token",
  "tokenType": "Bearer",
  "expiresIn": 900
}
```

**Cookie:** mesmo comportamento do `POST /auth/login` — `refreshToken` HttpOnly em `Path=/auth`.  
Usar `withCredentials: true` para que o browser armazene o cookie.

**Comportamento no servidor:**

| Situação | O que acontece |
|----------|----------------|
| Google ID (`sub`) já vinculado a uma conta | Login direto na conta existente |
| Email do Google já existe em conta local | Google ID vinculado automaticamente — login na conta local |
| Email não existe | Nova conta criada com `ROLE_USER`, `emailVerified=true`, sem senha |

> Usuários criados via Google **não têm senha** e não podem usar `POST /auth/forgot-password` nem `PUT /users/me/password`. O `authProvider` deles é `GOOGLE`.

**Erro:** `401 OAUTH_TOKEN_INVALID` — token inválido, expirado ou `aud` não corresponde ao `GOOGLE_CLIENT_ID` configurado.

**No Angular (exemplo básico com Google Identity Services):**
```typescript
google.accounts.id.initialize({
  client_id: environment.googleClientId,
  callback: async ({ credential }) => {
    const res = await http.post('/auth/oauth2/google',
      { idToken: credential },
      { withCredentials: true }
    ).toPromise();
    // res = TokenPairResponse
  }
});
```

---

## 2FA TOTP — `/auth/2fa`

Todos os endpoints abaixo requerem `Authorization: Bearer <accessToken>`.

### GET /auth/2fa/status

```json
// Response 200
{
  "enabled": true,
  "backupCodesRemaining": 5   // 0 quando enabled=false
}
```

---

### POST /auth/2fa/setup

Inicia o setup de 2FA. Retorna o segredo e o URI para gerar o QR code.

```json
// Response 200
{
  "secret": "BASE32SECRET",
  "otpauthUri": "otpauth://totp/mahal-commerce:username?secret=...&issuer=mahal-commerce"
}
```

O frontend deve renderizar o `otpauthUri` como QR code (ex: biblioteca `qrcode`).  
**Erro:** `409 TOTP_ALREADY_ENABLED`

---

### POST /auth/2fa/confirm

Confirma o setup escaneando o QR e enviando o primeiro código.

```json
// Request
{ "code": "123456" }   // exatamente 6 dígitos

// Response 200
{
  "backupCodes": ["ABCD-1234-EF56", "..."]  // 8 códigos, guardar agora
}
```

**Erro:** `400 INVALID_TOTP_CODE`

> Os backup codes são exibidos **uma única vez**. O frontend deve orientar o usuário a salvá-los antes de fechar o modal.

---

### DELETE /auth/2fa

Desativa o 2FA.

```json
// Request
{
  "currentPassword": "string",
  "code": "123456"   // TOTP 6 dígitos OU backup code XXXX-XXXX-XXXX
}
// Response 204
```

**Erros:** `400 INVALID_PASSWORD`, `400 INVALID_TOTP_CODE`, `400 TOTP_NOT_ENABLED`

---

### POST /auth/2fa/replace

Troca o dispositivo 2FA: valida o código do app atual, apaga a configuração vigente e inicia um novo setup. Confirmar com `POST /auth/2fa/confirm` para ativar o novo dispositivo.

```json
// Request
{ "currentTotpCode": "123456" }   // código atual do app (6 dígitos)

// Response 200
{
  "secret": "BASE32SECRET",
  "otpauthUri": "otpauth://totp/..."
}
```

**Erros:** `400 INVALID_TOTP_CODE`, `400 TOTP_NOT_ENABLED`

---

### POST /auth/2fa/backup-codes/regenerate

Gera novos backup codes (invalida os anteriores).

```json
// Request
{ "currentPassword": "string" }

// Response 200
{ "backupCodes": ["ABCD-1234-EF56", "..."] }  // 8 novos códigos
```

**Erros:** `400 INVALID_PASSWORD`, `400 TOTP_NOT_ENABLED`

---

## DEV Elevation — `/auth/dev`

Fluxo de elevação de privilégio para a área de desenvolvedor via **duplo TOTP consecutivo**. Exige que o usuário tenha `ROLE_DEV` e 2FA ativo. O token resultante contém a authority `DEV_ELEVATED`, que protege endpoints sensíveis como `/actuator/**`.

> O access token DEV-elevado **não tem refresh token** — expira em 1h e não pode ser renovado. Novo duplo TOTP necessário após expirar.

### POST /auth/dev/first-code — Bearer + `ROLE_DEV`

Etapa 1: valida o código atual do app autenticador e reserva o período T. Retorna um `devToken` temporário (TTL 90s) para ser usado na etapa 2.

```json
// Request
{ "totpCode": "123456" }   // exatamente 6 dígitos

// Response 200
{
  "devToken": "opaque-token-base64url",
  "expiresIn": 90   // segundos até o devToken expirar
}
```

**Erros:** `400 INVALID_TOTP_CODE`, `403 ACCESS_DENIED` (sem `ROLE_DEV`)

> Após receber o `devToken`, o frontend deve aguardar o próximo ciclo de 30s do app TOTP antes de prosseguir para a etapa 2.

---

### POST /auth/dev/complete — Público

Etapa 2: valida que o segundo código pertence ao período T+1 (imediatamente consecutivo ao T registrado na etapa 1). Emite o access token DEV-elevado com TTL de 1h.

```json
// Request
{
  "devToken": "opaque-token-base64url",   // obtido na etapa 1
  "totpCode": "654321"                    // novo código do próximo período
}

// Response 200
{
  "accessToken": "eyJ...",   // JWT com DEV_ELEVATED + todas as authorities ROLE_DEV
  "tokenType": "Bearer",
  "expiresIn": 3600
}
```

**Erros:** `400 TOTP_NOT_CONSECUTIVE`, `400 INVALID_TOTP_CODE`, `410 DEV_CHALLENGE_EXPIRED`

> `DEV_CHALLENGE_EXPIRED` (410) ocorre quando o `devToken` expirou (após 90s) ou já foi usado. O frontend deve reiniciar pelo `POST /auth/dev/first-code`.

---

## Users — `/users`

> **Dois formatos de resposta de usuário:**
> - `UserProfileResponse` — retornado por `GET /users/me` e `PATCH /users/me`. Inclui `pendingEmail`.
> - `UserResponse` — retornado pelos demais endpoints (`GET /users`, `GET /users/{id}`, `POST /users`, `PATCH /users/{id}`). Inclui `avatarUrl` e `createdAt`, mas **não** inclui `pendingEmail`.

### GET /users/me — Autenticado

```json
// Response 200 → UserProfileResponse
```

---

### PATCH /users/me — Autenticado

Atualiza username e/ou email do próprio perfil.

```json
// Request
{
  "username": "string",       // 3–80 chars, obrigatório
  "email": "string",          // email válido, min 1 char, max 254, opcional (null = não altera)
  "currentPassword": "string" // obrigatório SOMENTE ao trocar email
}
// Response 200 → UserProfileResponse
```

**Fluxo de troca de email:**  
- A conta **não** é desabilitada.  
- `UserProfileResponse.pendingEmail` recebe o novo email.  
- Um código é enviado ao novo endereço — confirmar via `POST /auth/confirm-email-change`.  
- Enquanto pendente: `.email` = email atual, `.pendingEmail` = novo email.  
- Frontend pode usar `pendingEmail != null` para exibir banner "confirme seu novo e-mail".

**Erros:** `409 USERNAME_ALREADY_EXISTS`, `409 EMAIL_ALREADY_EXISTS`, `400 INVALID_PASSWORD`

---

### POST /users/me/avatar — Autenticado

Faz upload do avatar. Enviar como `multipart/form-data`, campo `file`.

```
Content-Type: multipart/form-data
file: <binary>

// Response 200
{ "avatarUrl": "http://localhost:8080/avatars/f47ac10b-uuid.jpg" }
```

**Limites de tamanho:**
- Conteúdo do arquivo: máximo **2 MB** (validado no service → `AVATAR_TOO_LARGE`)
- Boundary multipart: máximo **3 MB** (limite do servidor → `413 Payload Too Large` antes de chegar ao controller)

**Validação de formato:** feita por magic bytes (não por extensão ou `Content-Type`). Formatos aceitos: JPEG, PNG, WebP.  
**Erros:** `400 AVATAR_TOO_LARGE`, `400 INVALID_AVATAR_FORMAT`

> Ao fazer upload quando já existe um avatar, o arquivo anterior é deletado automaticamente no servidor.

---

### DELETE /users/me/avatar — Autenticado

Remove o avatar do usuário.

```
// Response 204
```

---

### GET /avatars/{filename} — **Público**

Serve o arquivo de avatar. Sem autenticação. Filename gerado pelo servidor (UUID).

```
// Response 200  Content-Type: image/jpeg | image/png | image/webp
//               Cache-Control: max-age=31536000, immutable
// Response 404  arquivo não encontrado ou filename inválido (contém ..)
```

> Como os filenames são UUIDs aleatórios, não há enumeração. Use sempre a `avatarUrl` retornada pelo perfil — nunca construa a URL manualmente.

**No Angular**, para forçar recarregamento após upload (o browser cacheia a URL antiga):
```typescript
// Adicione um query param após o upload para bustar o cache do browser:
this.avatarUrl = response.avatarUrl + '?v=' + Date.now();
```

---

### PUT /users/me/password — Autenticado

```json
// Request
{
  "currentPassword": "string",
  "newPassword": "string",        // deve respeitar PasswordPolicy
  "totpCode": "123456",           // obrigatório se o usuário tiver 2FA ativo (6 dígitos ou backup code)
  "revokeOtherSessions": false    // se true, revoga todos os refresh tokens e bloqueia JWTs anteriores
}
// Response 204
```

**Comportamento de sessão:**
- `revokeOtherSessions: false` (padrão) — apenas a senha é trocada; sessões em outros dispositivos continuam ativas.
- `revokeOtherSessions: true` — todos os refresh tokens são revogados e todos os JWTs emitidos antes deste momento são bloqueados.

**Erros:** `400 INVALID_PASSWORD`, `400 TOTP_CODE_REQUIRED`, `400 INVALID_TOTP_CODE`, `400 VALIDATION_ERROR`

---

### GET /users — Permissão: USER_READ

```
Query params:
  search:  string   (filtra username/email, parcial, case-insensitive)
  enabled: boolean
  sortBy:  "id" | "username" | "email" | "enabled" | "createdAt"  (default: "id")
  sortDir: "asc" | "desc"                           (default: "asc")
  page:    int  (default: 0)
  size:    int  (default: 20, max: 100)
```

```json
// Response 200
{
  "content": [UserResponse],
  "page": 0,
  "size": 20,
  "totalElements": 100,
  "totalPages": 5
}
```

---

### POST /users — Permissão: USER_CREATE

```json
// Request
{
  "username": "string",   // 3–80, obrigatório
  "password": "string",   // PasswordPolicy, obrigatório
  "email": "string",      // email válido, max 254, opcional
  "roles": ["ROLE_USER"]  // opcional, padrão []
}
// Response 201 + header Location: /users/{id}
```

**Erros:** `409 USERNAME_ALREADY_EXISTS`, `400 VALIDATION_ERROR`

---

### GET /users/{id} — Permissão: USER_READ

```
// Response 200 → UserResponse / 404 USER_NOT_FOUND
```

PLAT-F005: `UserResponse` (aqui, em `GET /users` e em `PATCH /users/{id}`) traz `customerId` e
`customerName` — o cadastro de cliente do CRM ligado à conta, nulos sem vínculo.

---

### PUT /users/{id}/customer — Permissão: USER_UPDATE

PLAT-F005 — liga a conta de operador ao cadastro de cliente de quem opera o PDV e também compra na loja.

```json
{ "customerId": 50 }   // obrigatório
// 200 → UserResponse com customerId e customerName
// 404 USER_NOT_FOUND / CUSTOMER_NOT_FOUND
// 409 CUSTOMER_ALREADY_LINKED (o cliente já está ligado a outra conta)
// 409 CUSTOMER_ACCOUNT_LINK_IMMUTABLE (conta de cliente da loja: nasce ligada e não troca)
```

Um cliente fica ligado a no máximo um usuário (checagem + índice `uk_users_customer_id`). Religar o mesmo
cliente é idempotente. Auditoria `USER_UPDATED` com `customerId`.

### DELETE /users/{id}/customer — Permissão: USER_UPDATE

PLAT-F005 — desfaz o vínculo. Idempotente. `200` com o usuário; `409 CUSTOMER_ACCOUNT_LINK_IMMUTABLE` em
conta de cliente da loja. Excluir o operador também solta o cliente.

---

### PATCH /users/{id} — Permissão: USER_UPDATE

```json
// Request
{
  "username": "string",  // 3–80, obrigatório
  "email": "string"      // email válido, min 1 char, max 254, opcional (null = não altera)
}
// Response 200 → UserResponse / 404 / 409
```

> `currentPassword` é ignorado nesta rota (admin não precisa de confirmação de senha).

**Fluxo de troca de email (admin):** idêntico ao `PATCH /users/me` — a conta **não** é desabilitada, `pendingEmail` é definido e um código é enviado ao novo endereço. O usuário confirma normalmente via `POST /auth/confirm-email-change`. O evento auditado é `EMAIL_CHANGE_REQUESTED`.

---

### PUT /users/{id}/enable — Permissão: USER_STATUS

```
// Response 204 / 404 USER_NOT_FOUND
```

---

### PUT /users/{id}/disable — Permissão: USER_STATUS

```
// Response 204 / 404 USER_NOT_FOUND
```

---

### DELETE /users/{id} — Permissão: USER_DELETE

**Soft delete** — o registro é marcado como deletado (`deleted_at`) mas não removido do banco.  
Audit logs do usuário são preservados. O username e email ficam liberados para reuso.

```
// Response 204 / 404 USER_NOT_FOUND
```

---

### POST /users/{username}/roles/{roleName} — Permissão: USER_ROLE_ASSIGN

```
// Response 204 / 404 USER_NOT_FOUND
```

---

### DELETE /users/{username}/roles/{roleName} — Permissão: USER_ROLE_ASSIGN

```
// Response 204 / 404
```

---

## Roles — `/roles`

### GET /roles — Permissão: ROLE_READ

```
Query: search (string, opcional), page, size
```

```json
// Response 200
{
  "content": [RoleResponse],
  "page": 0, "size": 20, "totalElements": 5, "totalPages": 1
}
```

---

### GET /roles/{name} — Permissão: ROLE_READ

```json
// Response 200 → RoleResponse / 404 ROLE_NOT_FOUND
```

---

### POST /roles — Permissão: DEV_ROLE_MANAGE

> Exige token **DEV-elevado** (`POST /auth/dev/complete`). `ROLE_ADMIN` não tem essa permissão — apenas `ROLE_DEV` pós-elevação.

```json
{ "name": "ROLE_ANALYST" }   // 3–80 chars, prefixo ROLE_ por convenção
// Response 201 + Location / 409 ROLE_ALREADY_EXISTS
```

---

### DELETE /roles/{name} — Permissão: DEV_ROLE_MANAGE

> Exige token **DEV-elevado**.

```
// Response 204 / 404 ROLE_NOT_FOUND
```

---

### POST /roles/{roleName}/permissions/{permissionName} — Permissão: ROLE_MANAGE_PERMISSIONS

```
// Response 204 / 404
```

> **Guard DEV_ELEVATED:** atribuir `DEV_ROLE_MANAGE` ou `DEV_PERMISSION_MANAGE` a qualquer role exige, além da permissão `ROLE_MANAGE_PERMISSIONS`, que o token carregue a authority `DEV_ELEVATED` (obtida via `POST /auth/dev/complete`). Tentar sem elevação resulta em `403 ACCESS_DENIED`.

---

### DELETE /roles/{roleName}/permissions/{permissionName} — Permissão: ROLE_MANAGE_PERMISSIONS

```
// Response 204 / 404
```

> **Guard DEV_ELEVATED:** remover `DEV_ROLE_MANAGE` ou `DEV_PERMISSION_MANAGE` de qualquer role exige, além da permissão `ROLE_MANAGE_PERMISSIONS`, que o token carregue a authority `DEV_ELEVATED`. O guard é idêntico ao `assignPermission` — as permissões DEV são protegidas em ambas as direções.

---

## Permissions — `/permissions`

### GET /permissions — Permissão: PERMISSION_READ

```
Query: page, size
// Response 200 → PageResult<PermissionResponse>
```

---

### GET /permissions/{name} — Permissão: PERMISSION_READ

```json
// Response 200 → PermissionResponse / 404 PERMISSION_NOT_FOUND
```

---

### POST /permissions — Permissão: DEV_PERMISSION_MANAGE

> Exige token **DEV-elevado** (`POST /auth/dev/complete`). `ROLE_ADMIN` não tem essa permissão.

```json
{ "name": "REPORTS_READ" }   // 3–80 chars
// Response 201 + Location / 409 PERMISSION_ALREADY_EXISTS
```

---

### DELETE /permissions/{name} — Permissão: DEV_PERMISSION_MANAGE

> Exige token **DEV-elevado**.

```
// Response 204 / 404 PERMISSION_NOT_FOUND
```

---

## Estoque — `/estoque`

### GET /estoque/products — Permissão: ESTOQUE_PRODUCT_READ

```
Query: page (default 0, >= 0), size (default 20, 1..100)
       search — até 100 caracteres (acima: 400 INVALID_FILTER). EST-F065: separado em palavras, sem caixa nem acento;
                o produto entra se TODAS aparecem, em qualquer ordem, no documento de busca (nome, SKU, marca,
                categoria, EAN, atributos, as variações — SKU, EAN e atributos, ativas ou não — e, desde a
                fatia C, os apelidos). Na nota, o apelido conta como nome: vale o maior. Plural = singular
                ("carvoes" acha Carvão), medida com e sem espaço ("50g" acha "50 g"). O termo inteiro igual ao SKU
                ou EAN do produto ou de uma variação também acha. Com search, a resposta vem sempre pela lista do
                catálogo no servidor (com os campos calculados).
       incluirInativos — EST-F065: true inclui inativos e arquivados; se vier situacao, ela manda
       sort=RELEVANCIA — EST-F065 (fatia B): nota DESC, vendas dos últimos 30 dias DESC, nome; ignora direction;
                sem search vale NAME ASC
       aproximada — EST-F065 (fatia B): false desliga o fallback. Sem resultado exato, a busca repete aceitando
                word_similarity >= 0.4 nas palavras de 4+ letras, e a página vem com aproximada: true
// Cada item com search traz busca: { nota (1–6), variacaoCasada: { sku, rotulo, estoque } | null, termosCasados }
// Cada item traz aliases: string[] (fatia C; [] quando não tem)
// Envelope (PageResultProductResponseDTO): content, page, size, totalElements, totalPages, aproximada,
//   sinonimosAplicados: [{ termo, expandiuPara }] — fatia D: os sinônimos que expandiram alguma palavra
// Sinônimos (fatia D): cada palavra (ou a raiz) com sinônimo casa também por cada expansão (ou a raiz dela), na
//   busca, na nota 3 ("palavras no nome") e na variação casada; termosCasados traz a palavra digitada e a expansão
       archived — EST-F054: omitido/false exclui os arquivados; true devolve SÓ os arquivados (filtro Excluídos)
       type — SIMPLES, KIT ou USO_SALAO (EST-F055: item de uso do salão)
// Response 200 → PageResult<ProductResponse> / 400 VALIDATION_ERROR ou INVALID_FILTER
```

---

### POST /estoque/products — Permissão: ESTOQUE_PRODUCT_MANAGE

```json
{
  "sku": "NARG-001",        // 3–50 chars, obrigatório
  "name": "Narguile Aladin", // obrigatório
  "category": "narguile",    // opcional
  "variants": [               // opcional — produto pode não ter variações
    {
      "sku": "NARG-001-M",   // 3–50 chars, obrigatório
      "attributes": [
        { "type": "sabor", "value": "menta" }
      ]
    }
  ]
}
// Response 201 + Location → ProductResponse / 409 SKU_ALREADY_EXISTS / 400 VALIDATION_ERROR
```

> **EST-F023 (rascunho):** aceita também `"status": "RASCUNHO" | "ATIVO"` (default `ATIVO`).
> Rascunho não exige nenhum campo além de `sku`/`name`. Teto de 5 rascunhos no catálogo — o 6º
> devolve `409 DRAFT_LIMIT_REACHED`. `GET /estoque/products` aceita `status` como filtro. `PATCH
> /estoque/products/{sku}` também aceita `status` (promover/rebaixar).

```json
// ProductResponse
{
  "id": 1,
  "sku": "NARG-001",
  "name": "Narguile Aladin",
  "category": "narguile",
  "active": true,
  "variants": [
    { "id": 1, "sku": "NARG-001-M", "active": true, "attributes": [{ "type": "sabor", "value": "menta" }] }
  ]
}
```

---

### PATCH /estoque/products/{sku}/sku — Permissão: ESTOQUE_PRODUCT_MANAGE (EST-F030)

```json
{ "newSku": "SEDA-ALF-KS" }   // 3–50 chars
// 200 → ProductResponse (o produto pai) · 404 PRODUCT_NOT_FOUND · 409 DUPLICATE_SKU
```

Aceita SKU pai ou de variação. Reescreve o SKU numa única transação em **todas** as tabelas que o guardam como texto (catálogo, saldo, lotes, movimentos, reservas, ponto de reposição, balanço, lata aberta, carrinho, comanda, pedidos, recebimentos, lista de reposição, NF-e e receitas de kit) — inclusive o histórico. Auditoria `PRODUCT_SKU_CHANGED` com `oldSku`/`newSku`. Mesmo SKU atual é no-op.

---

### Sinônimos de busca — /estoque/busca/sinonimos (EST-F065, fatia D, V235)

```
GET    /estoque/busca/sinonimos        — qualquer usuário logado
       → [{ id, termo, expandePara: string[], criadoEm, criadoPor }], ordenado pelo termo (normalizado)
POST   /estoque/busca/sinonimos        — ESTOQUE_PRODUCT_MANAGE  { termo, expandePara: string[] } → 201 + Location
PUT    /estoque/busca/sinonimos/{id}   — ESTOQUE_PRODUCT_MANAGE  { termo, expandePara }           → 200
DELETE /estoque/busca/sinonimos/{id}   — ESTOQUE_PRODUCT_MANAGE                                    → 204
// 400 SINONIMO_INVALIDO · 409 SINONIMO_DUPLICADO · 404 SINONIMO_NAO_ENCONTRADO
```

### GET /estoque/products/{sku}/resumo — Permissão: ESTOQUE_PRODUCT_READ (CRM fichas, fatia D1)

```
?warehouseCode= (padrão: o armazém padrão da loja; inexistente → 400 INVALID_FILTER)
sku: produto (soma as variações), variação (só ela) ou sessão (SESS-*, ADIC-*); inexistente → 404
→ { tipo: PRODUTO|KIT|SESSAO, sku, produtoSku, barcode, nome, rotulo, marca, categoria, imageUrl, images, description,
    preco, precoOriginal, custo, margemPercent,          // custo e margem nulos sem ESTOQUE_COST_READ (V239)
    status { ativo, arquivado, emTeste, promocao, superPromo }, visibilidade { pdv, salao, marketplace },
    estoque { saldo, disponivel, unidade, caixas { fechadas, abertas [{ code, restantes, inicial }], avulsas } | null },
    variantes [{ sku, rotulo, preco, saldo, ativo }], atributos [{ tipo, valor }],
    giro { coberturaDias, ritmoSemanal, pontoReposicao, sugestaoCompra },   // 30 dias, sem os reembolsados
    teste { diaAtual, prazoDias, percentVendido } | null, ultimaEntradaEm, ultimaVendaEm }
Sessão: estoque nulo.
```

### GET /estoque/products/{sku}/vendas — Permissão: ESTOQUE_PRODUCT_READ (CRM fichas, fatia D2)

```
?de=&ate= (yyyy-MM-dd, inclusivos, dia comercial; padrão: últimos 30 dias; até 366) &clienteId= (só preenche `cliente`)
→ { de, ate,
    totais, anterior { unidades, faturamento, lucro, margemPercent, receitaSemCusto, pedidos },
    serie { granularidade: DIA|SEMANA|MES, pontos [{ inicio, unidades, faturamento }] },
    canais [{ canal, unidades, faturamento }], horarios [24 × { hora, unidades }],
    topClientes [3 × { customerId, nome, unidades, total, ultimaCompraEm }], semCadastroPercent,
    compradoJunto [5 × { sku, nome, imageUrl, tipo, pedidos, percentual }],
    cliente { nome, vezes, unidades, ultimaCompraEm } | null }
Sem ESTOQUE_COST_READ: lucro, margemPercent e receitaSemCusto nulos. Sem CRM_CUSTOMER_READ: topClientes vazio, cliente nulo.
400 INVALID_FILTER (data ou janela); 404 SKU inexistente.
```

### GET /estoque/products/{sku}/movimentos — Permissão: ESTOQUE_PRODUCT_READ (CRM fichas, fatia D3)

```
?de=&ate= (yyyy-MM-dd, dia comercial; padrão: tudo) &tipo= (categoria, repetível) &clienteId= &destacarPedidoId=
&warehouseCode= (padrão: todos) &page=0&size=20 (1 a 100)
→ { content [{ …campos de GET /estoque/movements, categoria, orderId, orderNumber, customerId, customerName,
      origemCaixas [{ code | null, unidades }] | null }], page, size, totalElements, totalPages,
    destaque { page, indices } | null }
categoria: ENTRADA, VENDA, AJUSTE, DEVOLUCAO, ABERTURA_CAIXA, CONTAGEM, TRANSFERENCIA, OUTRO.
Sessão: linhas das vendas, id "venda-…", saldos nulos. Sem ESTOQUE_COST_READ: unitCost nulo. Sem CRM_CUSTOMER_READ:
customerName nulo. 400 INVALID_FILTER (data, tipo, armazém); 404 SKU inexistente.
```

### Registro de buscas e termos sem resultado — /estoque/busca (EST-F065, fatia E, V236)

```
POST /estoque/busca/eventos — qualquer usuário logado (usuário vem do token)
     { termo, tela, tipo, resultados?, sku? } → 204
     tela: CATALOGO | PDV | SKU_SELECT | KIT | NFE | AJUSTE | CONTAGEM | PROMOCAO | ESSENCIAS
     tipo: SEM_RESULTADO | APROXIMADA_CLICADA
     // 204 também ao descartar: termo < 2 caracteres, cara de telefone/CPF (só dígitos, 10 ou 11, ignorando
     // espaço . - / ( )), mais de 60 eventos no minuto do usuário. tela/tipo ausentes ou fora da lista → 400 INVALID_FILTER
GET  /estoque/busca/sem-resultado?de=&ate=&tela=&limite= — ESTOQUE_PRODUCT_MANAGE
     de/ate: datas no fuso da loja, inclusivas (padrão: últimos 30 dias); limite 1..500 (padrão 100)
     → [{ termo, vezes, ultimaVez, telas, aproximadasClicadas, skusClicados, temSinonimo, achaHoje }]
     // agrupado pelo termo normalizado, vezes DESC; termo = grafia mais recente; vezes conta os dois tipos
```

Retenção: `BuscaRetencaoJob` apaga os eventos com mais de 180 dias, todo dia (`busca.registro.retencao.cron`,
padrão `0 15 4 * * *`).

Num sentido só: `narga → narguile` faz "narga" (e "nargas") achar narguilé, não o contrário. `termo` é **uma
palavra**, de 1 a 60 caracteres, guardada como digitada; `expandePara` tem de 1 a 10 itens de 1 a 60 caracteres,
gravados normalizados (sem caixa nem acento), sem repetidos e nenhum igual ao termo. Uma expansão com espaço casa
como frase. O PUT substitui termo e expansões.

---

### PATCH /estoque/products/{sku} — Permissão: ESTOQUE_PRODUCT_MANAGE

```json
{
  "name": "Narguilé Aladin 2.0",  // opcional, 1–255 — ausente ou null = manter
  "category": "narguile-premium"   // opcional, até 100 — ausente ou null = manter
}
// Response 200 → ProductResponse / 404 PRODUCT_NOT_FOUND / 400 VALIDATION_ERROR
```

Alteração **parcial**: corpo `{}` é um no-op válido. Não altera `sku` nem as variações — o SKU é
referenciado como texto livre por `stock_balance`, `stock_movement` e `stock_reorder_point`, sem
FK, então renomeá-lo tornaria órfão todo o histórico do produto. Limitação da semântica
"null = manter": não há como **limpar** a `category`, só trocá-la.

**Faixa da sessão (PDV-F048).** `sessionTierId` (também no `POST /estoque/products` e no `ProductResponse`)
liga a essência à faixa (`session_tier`) que o PDV sugere na sessão — o operador pode trocar. No PATCH,
nulo mantém e `"clearSessionTier": true` apaga (vence `sessionTierId`). Faixa inexistente → `404
SESSION_TIER_NOT_FOUND`. A V159 migrou o antigo atributo "Faixa da sessão" para este campo (casando o
nome sem acento e sem caixa) e removeu o atributo.

**Apelidos (EST-F065, fatia C, V234).** `aliases: string[]` no POST e no PATCH; no PATCH, ausente ou
`null` mantém a lista e, se vier, substitui (`[]` apaga todos). Cada apelido tem de 1 a 60 caracteres sem os
espaços das pontas, até 20 por produto; repetidos (sem caixa nem acento) viram um só, valendo a primeira
grafia; o igual ao nome do produto é descartado. Fora disso: `400 ALIAS_INVALIDO`, com a mensagem dizendo qual,
e nada é gravado (nem o resto do POST/PATCH). Dois produtos podem ter o mesmo apelido. `ProductResponse.aliases`
vem na lista, no detalhe, no POST e no PATCH. Os apelidos entram no documento de busca (trigger de
`product_alias`) e contam como nome na nota.

**Item do salão (EST-F055).** `"type": "USO_SALAO"` (no POST e no PATCH) marca item de uso interno do
salão: tem estoque, mas não é vendido. `visibleInPos`, `visibleInMarketplace`, `availableForTable` e
`kitComponentEligible` ficam sempre `false`. Venda (PDV, mesa, app, troca, offline) → `422
PRODUCT_NOT_FOR_SALE`. No PATCH, `type` só troca entre `SIMPLES` e `USO_SALAO`: `KIT` → `422
PRODUCT_TYPE_CHANGE_INVALID`; componente de kit virando `USO_SALAO` → `409 PRODUCT_IS_KIT_COMPONENT`.
`GET /estoque/summary` traz `totalItensSalao` e tira esses itens de `totalProdutos`/`totalVariantes`.

**Variação (EST-F056/EST-F059).** `PATCH /estoque/products/{sku}/variants/{variantSku}` aceita
`imageUrl` (foto própria; `""` apaga e volta a valer a capa) e `barcode: ""` (apaga o código).

**Variação, campos de leitura (EST-F065, fatia F, V237).** Cada item de `variants` traz `createdAt` (cadastro;
estimado para as anteriores à V237, empate pelo `id`) e `vendidos30d` (unidades nos últimos 30 dias, nos status de
venda da lista do catálogo; 0 sem venda), na lista, no detalhe e nas respostas de escrita do produto.

---

### GET /estoque/products/availability — Permissão: ESTOQUE_PRODUCT_READ (EST-F058)

```
Query: sku, barcode — pelo menos um (sem nenhum → 400 BAD_REQUEST)
// Response 200
{
  "sku":     { "livre": false, "usadoPor": { "sku": "ESS-01-A", "nome": "Essência", "arquivado": true } },
  "barcode": { "livre": true }
}
```

Considera produto, variação **e arquivados**. Parâmetro não enviado não volta no corpo.

---

### POST /estoque/categories/{id}/merge-into/{alvoId} — Permissão: ESTOQUE_CATEGORY_MANAGE (EST-F057)

### POST /estoque/brands/{id}/merge-into/{alvoId} — Permissão: ESTOQUE_BRAND_MANAGE (EST-F057)

```
// Response 200 → { "produtosMovidos": 14 }
// 404 CATEGORY_NOT_FOUND / BRAND_NOT_FOUND · 409 CATEGORY_MERGE_SAME / BRAND_MERGE_SAME
```

Move os produtos de `id` para `alvoId` (vínculo e nome denormalizado), inclusive os legados sem
vínculo cujo texto é o nome da origem. Reaponta etapas de kit montável, itens de kit pré-montado e
pedidos de produto, e apaga `id`. Atributos da origem (cigarros, fora dos benefícios, essência, cor)
não passam ao alvo. Auditoria `CATEGORY_MERGED`/`BRAND_MERGED`.

`GET /estoque/categories` aceita `search` (trecho do nome) e as categorias têm `essencia` (EST-F060).

---

### PATCH /estoque/products/{sku}/parent-sellable — Permissão: ESTOQUE_PRODUCT_MANAGE

Libera ou bloqueia a venda do SKU **base** de um produto com variações (EST-F036).

```json
{ "parentSellable": true }   // obrigatório
// Response 200 → ProductResponse (com "parentSellable")
// 400 — campo ausente
// 404 PRODUCT_NOT_FOUND — só aceita o SKU pai
```

Padrão `false` para todos (V149). Desligado, com variações, o SKU base responde
`400 PARENT_NOT_SELLABLE` na venda (PDV, mesa, essência da sessão, checkout) e na `ENTRADA` de
estoque; `SAIDA` e `AJUSTE` passam. Sem variações, não tem efeito. Toda resposta de produto traz
`parentSellable` — é o que o PDV usa para esconder a base na busca.

### PATCH /estoque/products/{sku}/active — Permissão: ESTOQUE_PRODUCT_MANAGE

```json
{ "active": false }   // obrigatório — corpo sem o campo é 400, não um "desativar" implícito
// Response 200 → ProductResponse / 404 PRODUCT_NOT_FOUND / 400 VALIDATION_ERROR
```

Desativar **não apaga**: o SKU continua existindo, com saldo e histórico válidos. O efeito é
sobre a movimentação — produto inativo recusa `ENTRADA` (manual ou por recebimento de Compras)
com `409 PRODUCT_INACTIVE`, mas continua aceitando `SAIDA` e venda no PDV, para escoar o saldo
remanescente, e `AJUSTE`, que é o caminho de correção de inventário.

Desativar um SKU **pai** tira também as variações de circulação: um SKU de variação só conta como
ativo se ele e o produto pai estiverem ativos.

---

### POST /estoque/warehouses — Permissão: ESTOQUE_WAREHOUSE_MANAGE

```json
{
  "code": "LOJA-01",         // 2–50 chars, obrigatório, único
  "name": "Loja Centro",      // obrigatório
  "type": "LOJA_FISICA"       // obrigatório — LOJA_FISICA | ECOMMERCE | SALAO
}
// Response 201 + Location → WarehouseResponse / 409 WAREHOUSE_CODE_ALREADY_EXISTS / 400 VALIDATION_ERROR
// 409 WAREHOUSE_SALAO_ALREADY_EXISTS — já há um depósito SALAO ativo
```

**Depósito do Salão (EST-F038).** Só um `SALAO` ativo por vez (índice parcial da V157). Nenhuma migração o
cria: **criá-lo é o que liga o consumo de sessão por ele** — o mesmo vale para reativá-lo
(`PATCH …/active`) ou mudar o tipo de outro depósito para `SALAO`. Na mesma transação, todas as latas em
uso (`/estoque/open-packages`) passam para o Salão, mantendo usos, abertura e quem abriu, sem movimento
de estoque; havendo duas do mesmo SKU em caixas diferentes, a mais antiga é fechada com `REPLACED`.
Daí em diante a sessão de narguilé consome a lata do Salão seja qual for o caixa da comanda, e sem lata
fechada do sabor lá a sessão responde `409 SALAO_SEM_ESTOQUE` ("Sem lata fechada deste sabor no Salão —
traga da loja em Salão › Essências."), sem cair para o estoque da loja. Essência sem `sessionsPerUnit`
("uso da loja") continua baixando do caixa. Desativar o Salão volta o consumo para o depósito do caixa.

```json
// WarehouseResponse
{
  "id": 1,
  "code": "LOJA-01",
  "name": "Loja Centro",
  "type": "LOJA_FISICA",
  "active": true
}
```

---

### PATCH /estoque/warehouses/{code} — Permissão: ESTOQUE_WAREHOUSE_MANAGE

```json
{
  "name": "Loja Centro Reformada",  // opcional — ausente ou null = manter
  "type": "ECOMMERCE"                // opcional — LOJA_FISICA | ECOMMERCE; valor desconhecido é 400
}
// Response 200 → WarehouseResponse / 404 WAREHOUSE_NOT_FOUND / 400 VALIDATION_ERROR
```

Não altera o `code`: é a identidade pública do depósito, usada como `warehouseCode` em toda a API.

---

### PATCH /estoque/warehouses/{code}/active — Permissão: ESTOQUE_WAREHOUSE_MANAGE

```json
{ "active": false }   // obrigatório
// Response 200 → WarehouseResponse / 404 WAREHOUSE_NOT_FOUND / 400 VALIDATION_ERROR
```

Mesma regra do produto: depósito inativo recusa `ENTRADA` com `409 WAREHOUSE_INACTIVE` e continua
despachando `SAIDA`.

---

### GET /estoque/warehouses — Permissão: ESTOQUE_WAREHOUSE_READ

```
Query: page (default 0, >= 0), size (default 20, 1..100)
// Response 200 → PageResult<WarehouseResponse>, ordenado por id
// 400 VALIDATION_ERROR (page ou size fora da faixa)
```

⚠️ **Mudança de contrato no EST-C005:** antes devolvia `WarehouseResponse[]` — a lista inteira,
sem paginação. Agora devolve um `PageResult`, então os depósitos estão em `content`.

---

### GET /estoque/stock-balance — Permissão: ESTOQUE_WAREHOUSE_READ

```
Query: sku (obrigatório, 3..50), warehouseCode (obrigatório, 2..50)
// Response 200 → StockBalanceResponse / 404 WAREHOUSE_NOT_FOUND
// 400 VALIDATION_ERROR (sku ou warehouseCode em branco ou fora do tamanho)
// 400 MISSING_PARAMETER (parâmetro ausente)
```

```json
// StockBalanceResponse — quantity é 0 se ainda não houve nenhuma movimentação para o par sku/depósito
{
  "sku": "NARG-001",
  "warehouseCode": "LOJA-01",
  "quantity": 0
}
```

---

### POST /estoque/movements — Permissão: ESTOQUE_STOCK_MANAGE

```json
{
  "sku": "NARG-001",           // 3–50 chars, obrigatório
  "warehouseCode": "LOJA-01",   // obrigatório
  "type": "ENTRADA",            // obrigatório — ENTRADA | SAIDA | AJUSTE
  "quantity": 5.000,             // obrigatório; > 0 em ENTRADA/SAIDA, >= 0 em AJUSTE
  "reason": "Recebimento de fornecedor", // obrigatório, máx. 255 chars
  "unitCost": 7.50                // opcional (EST-F007) — só ENTRADA; alimenta o custo médio ponderado
}
// Response 201 + Location → StockBalanceResponse (saldo já atualizado)
// 404 PRODUCT_NOT_FOUND (SKU não existe no catálogo) / 404 WAREHOUSE_NOT_FOUND
// 400 INSUFFICIENT_STOCK (SAIDA deixaria o saldo negativo) / 400 VALIDATION_ERROR
// 400 RESERVED_STOCK (o físico bastaria, mas parte dele está reservada — EST-C016)
// 400 UNIT_COST_NOT_APPLICABLE (unitCost fora de ENTRADA, ou SKU é kit)
// 409 STOCK_UPDATE_CONFLICT (conflito de concorrência otimista — tente novamente)
// 409 DATA_INTEGRITY_VIOLATION (corrida na primeira movimentação do par — refazer resolve)
```

`unitCost` é opcional mesmo em `ENTRADA` (EST-F007) — nem toda entrada tem custo conhecido (ex.:
balanço de inventário nunca tem). Quando informado, recalcula o custo médio ponderado móvel do par
SKU/depósito (`StockBalanceResponse.averageCost`), distinto de `Pricing.costPrice` (o custo manual
do produto, usado em tempo real pelo PDV). Informado fora de `ENTRADA`, ou para um SKU que é kit
(kit não tem saldo próprio), é recusado com 400 `UNIT_COST_NOT_APPLICABLE`.

`username` **não** é enviado no corpo — é sempre o usuário autenticado (JWT), nunca informado
pelo cliente da API.

⚠️ **`quantity` tem significado diferente por tipo** (EST-C009). Em `ENTRADA` e `SAIDA` é o
**delta**: soma e subtrai, respectivamente — a saída é rejeitada com 400 se o resultado ficaria
negativo, e zerar exatamente é permitido. Em `AJUSTE` é o **saldo-alvo**: o saldo passa a valer
exatamente o valor informado, para cima ou para baixo, e zero é um alvo válido (item que acabou).
É o que permite corrigir inventário para baixo sem lançar uma `SAIDA` falsa. Baixar por `AJUSTE`
nunca devolve `INSUFFICIENT_STOCK` — é substituição, não subtração.

⚠️ **`RESERVED_STOCK` não é o mesmo que `INSUFFICIENT_STOCK`** (EST-C016), e a diferença decide o
que o operador faz. `INSUFFICIENT_STOCK` diz que **nem o saldo físico bastaria** — não há o que
fazer no caixa. `RESERVED_STOCK` diz que o físico bastaria, mas parte dele está **separada para um
pedido ainda não concluído**: a solução existe, é cancelar a reserva pelo painel e vender. A
mensagem traz o físico, o reservado, o disponível e a quantidade pedida. Um `AJUSTE` que levaria o
saldo **abaixo do reservado** responde o mesmo 400 — a contagem encontrou menos unidades do que já
foram prometidas, e quais pedidos perder é decisão humana, não arredondamento do sistema. Até
2026-08-30 esta exceção não tinha handler e saía como **500**.

Além do lançamento manual, `AJUSTE` é o tipo usado pelo fechamento de um
[balanço de inventário](#balanço-de-inventário--estoquestock-counts--permissão-estoque_stock_manage).

`ENTRADA` é recusada com 409 se o produto ou o depósito estiver **desativado** (EST-F018);
`SAIDA` e `AJUSTE` continuam permitidos.

O `sku` precisa existir no catálogo, como SKU pai ou como SKU de variação; caso contrário a
movimentação é recusada com 404 `PRODUCT_NOT_FOUND` e nada é gravado. Isso vale igualmente para
as movimentações originadas de `POST /pdv/sessions/{id}/sales` e `POST /compras/goods-receipts`,
onde um SKU desconhecido reverte a venda ou o recebimento inteiro.

```json
// StockBalanceResponse (mesmo shape de GET /estoque/stock-balance)
{
  "sku": "NARG-001",
  "warehouseCode": "LOJA-01",
  "quantity": 5.000,
  "averageCost": 7.50 // custo médio ponderado móvel (EST-F007); null até a 1ª ENTRADA com unitCost
}
```

---

### GET /estoque/analytics/abc — Permissão: ESTOQUE_PRODUCT_READ ou ESTOQUE_STOCK_MANAGE

Curva ABC e giro do consumo de um período (EST-F011) — o relatório de priorização de compra.

```
Query: from (obrigatório, ISO), to (obrigatório, ISO), warehouseCode (opcional, 2..50 — omitido agrega a loja)
// Response 200 → [{ sku, productName, consumedQuantity, consumedValue, cumulativePercent, abcClass, turnover }]
// 404 WAREHOUSE_NOT_FOUND / 400 VALIDATION_ERROR (from/to ausentes)
```

**Classifica dinheiro, não movimento.** A ordenação é por `consumedValue` (quantidade que saiu ×
custo médio vigente), então a essência cara que sai duas vezes por semana pode ser **A** e o carvão
barato que sai todo dia pode ser **C**. É essa inversão que o relatório existe para mostrar.

**A fonte é o ledger de `SAIDA`, não as vendas.** Cortesia, perda e o lado de saída de uma conversão
(`POST /estoque/conversions`) tiram mercadoria da prateleira sem virar venda — e também precisam ser
repostas. Um relatório sobre `order_item` não as veria.

`abcClass` corta em 80% e 95% do acumulado, olhando o acumulado **antes** da linha: o item que cruza
o limiar pertence à faixa que estava cruzando, então o primeiro SKU é sempre `A` mesmo quando sozinho
já passa dos 80%.

`turnover` é o consumo dividido pelo saldo atual, e vem **`null`** quando o saldo é zero — um SKU em
ruptura não tem giro infinito, tem giro desconhecido. SKU sem custo médio conhecido entra valendo
zero e cai em `C`, em vez de sumir do relatório.

---

### POST /estoque/conversions — Permissão: ESTOQUE_STOCK_MANAGE

Converte saldo de um SKU em saldo de outro **numa única transação** (EST-F025) — o caso diário do
lounge: uma lata de essência vira N sessões de narguilé.

```json
{
  "fromSku": "ESS-BLUE-LATA",   // obrigatório, 3..50
  "toSku": "SESS-BLUE",         // obrigatório, 3..50, diferente de fromSku
  "fromQuantity": 1.000,        // obrigatório, > 0 — quanto sai da origem
  "toQuantity": 5.000,          // obrigatório, > 0 — quanto entra no destino
  "warehouseCode": "LOJA-01",   // obrigatório, 2..50 — o mesmo para as duas pontas
  "reason": "Fracionamento"     // obrigatório, máx. 255
}
// Response 201 + Location (saldo do destino) → { "from": StockBalanceResponse, "to": StockBalanceResponse }
// 400 SAME_SKU_CONVERSION (origem e destino iguais)
// 400 INSUFFICIENT_STOCK / 400 RESERVED_STOCK (na SAIDA da origem) / 400 VALIDATION_ERROR
// 404 PRODUCT_NOT_FOUND / 404 WAREHOUSE_NOT_FOUND
// 409 STOCK_UPDATE_CONFLICT (concorrência otimista — refazer resolve)
```

**Por que não bastam dois `POST /estoque/movements`.** É como a operação era feita: uma `SAIDA` e uma
`ENTRADA` disparadas em sequência pelo cliente, cada uma em sua transação. Se a segunda falhasse, a
lata tinha saído do saldo e nenhuma sessão entrava — sem compensação e sem rastro de que os dois
movimentos eram um ato só. Aqui ou os dois acontecem, ou nenhum.

A **`SAIDA` é aplicada primeiro**, de propósito: é o lado que pode faltar saldo, então falta na origem
impede a entrada do destino de sequer existir.

`toQuantity` é **explícito**, e não derivado de `sessionsPerUnit` do catálogo: aquele campo é sugestão
de tela por decisão da V112, e o saldo não pode depender de um número que o admin edita no cadastro.

Não há `MovementType` novo — são uma `SAIDA` e uma `ENTRADA` comuns no ledger, com `reason` cruzado
citando o SKU do outro lado. Na trilha de auditoria a operação aparece como **um** evento
`STOCK_CONVERTED`, não dois de movimentação: o que importa auditar é que as duas pontas foram a mesma
decisão.

Kit é recusado dos dois lados (`KIT_DIRECT_ADJUSTMENT`): kit não tem saldo próprio.

> **Fronteira com a lata aberta (EST-F027).** Este endpoint continua sendo a ferramenta **genérica**
> de reembalagem entre SKUs **distintos** — comprei em fardo, vendo em unidade. A **essência saiu
> deste caminho**: o dono confirmou em 06/09/2026 que a essência *é* o produto de sessão, com
> `openRoshPrice` e `sessionsPerUnit` próprios, então origem e sessão são o mesmo SKU e o consumo
> passou a ser contado em `/estoque/open-packages`. Manter os dois caminhos para a essência deixaria
> o operador com duas verdades sobre a mesma lata.

### GET /estoque/open-packages — Permissão: ESTOQUE_PRODUCT_READ ou PDV_COMANDA_MANAGE

As latas de essência **em uso** num depósito, com o contador de sessões de cada uma (EST-F027).

```
GET /estoque/open-packages?warehouseCode=LOJA-01
// Response 200 → [ OpenPackageResponse ]
// 404 WAREHOUSE_NOT_FOUND
```

```json
// OpenPackageResponse
{
  "sku": "ESSE-ZGY-BLUEBERRY",
  "productName": "Zgy Blueberry",
  "warehouseCode": "LOJA-01",
  "uses": 3,                 // sessões já lançadas nesta lata
  "sessionsPerUnit": 5,      // cópia do cadastro no momento da ABERTURA
  "remaining": 2,
  "exhausted": false,        // EST-F037: atingiu/passou a estimativa — selo, não fim
  "openedAt": "2026-09-08T20:14:03Z",
  "openedBy": "atendente",
  "closedAt": null,          // EST-F037: preenchido só na resposta do /close
  "closeReason": null        // FINISHED | REPLACED | EXHAUSTED (antigas); nulo em uso
}
```

**A unidade sai do saldo na ABERTURA da lata, não a cada sessão.** É o que mantém o significado de
`/estoque/stock-balance` igual ao que o operador conta no balanço: *latas lacradas na prateleira*. O
consumo de dentro da lata vive aqui, e nenhum movimento é inventado — a `SAIDA` de 1 acontece no
instante físico em que alguém tira a lata da prateleira.

`sessionsPerUnit` é **cópia** do catálogo, feita na abertura, e não leitura viva: o admin pode
corrigir o cadastro no meio da noite, e uma lata pela metade não pode mudar de tamanho por isso.

**EST-F037 — `sessionsPerUnit` é estimativa, não limite.** A lata **não fecha mais sozinha** ao atingir
o número: continua recebendo sessões (`uses > sessionsPerUnit` é válido, `remaining` fica em 0 e
`exhausted` em `true`) até o atendente marcar "Acabou" (`/close`) ou repor (`/replace`).

### GET /estoque/open-packages/{sku} — Permissão: ESTOQUE_PRODUCT_READ ou PDV_COMANDA_MANAGE

```
GET /estoque/open-packages/ESSE-ZGY-BLUEBERRY?warehouseCode=LOJA-01
// Response 200 → OpenPackageResponse
// 404 OPEN_PACKAGE_NOT_FOUND — não há lata aberta deste SKU
// 404 WAREHOUSE_NOT_FOUND
```

O `404` aqui é **estado normal**, não erro: significa que nenhuma lata está aberta, e a próxima
sessão abre uma. É distinto do `400 NOT_A_PACKAGED_SESSION_PRODUCT`, que é cadastro faltando —
`sessionsPerUnit` em branco no produto.

### POST /estoque/open-packages/{sku}/replace — Permissão: ESTOQUE_STOCK_MANAGE ou PDV_COMANDA_MANAGE

"Repor essência": descarta a lata em uso e abre outra, baixando **uma** unidade do saldo.

```json
{ "warehouseCode": "LOJA-01" }   // obrigatório, 2..50
// Response 200 → OpenPackageResponse (a lata NOVA, com uses = 0)
// 400 INSUFFICIENT_STOCK — sem saldo para abrir; a lata antiga CONTINUA aberta
// 400 NOT_A_PACKAGED_SESSION_PRODUCT — SKU não é vendido por sessão, ou sem sessionsPerUnit
// 404 PRODUCT_NOT_FOUND / 404 WAREHOUSE_NOT_FOUND
```

Existe porque a lata acaba **antes** do previsto, que é o caso comum. A sobra da lata descartada
(`uses` menor que `sessionsPerUnit`) fica registrada no histórico e **não vira ajuste de estoque**: a
unidade já saiu do saldo quando a lata foi aberta, e transformar o resto em perda criaria movimento
para medir uma quantidade que ninguém mediu.

A lata nova é aberta **antes** de a velha ser fechada, mesma razão pela qual a conversão faz a `SAIDA`
primeiro: abrir baixa estoque e pode faltar saldo, e falhar depois de fechar deixaria o atendente sem
lata nenhuma no sistema, com uma na mão.

`PDV_COMANDA_MANAGE` é aceita porque **quem repõe a essência é o atendente**, que tem essa permissão
(V111) e não `ESTOQUE_STOCK_MANAGE` — exigir só a segunda deixaria o botão inalcançável justamente
para quem o aperta.

### POST /estoque/open-packages/{sku}/close — Permissão: PDV_COMANDA_MANAGE ou ESTOQUE_PRODUCT_MANAGE

EST-F037 — "Acabou": fecha a lata em uso com `FINISHED`, **sem** abrir outra e **sem** baixa. A próxima
sessão do sabor abre uma nova com `SAIDA` de 1, como quando não há lata aberta.

```json
{ "warehouseCode": "LOJA-01" }   // obrigatório, 2..50
// Response 200 → OpenPackageResponse da lata FECHADA (closedAt e closeReason = "FINISHED")
// 404 OPEN_PACKAGE_NOT_FOUND — não há lata aberta do SKU
// 404 WAREHOUSE_NOT_FOUND
```

Escreve pela mesma trava pessimista de todo uso da lata (EST-C025). Evento `OPEN_PACKAGE_FINISHED`.

### POST /estoque/transfers — Permissão: ESTOQUE_STOCK_MANAGE

EST-F039 — transfere um SKU entre depósitos **a preço de custo**, numa transação: `SAIDA` na origem e
`ENTRADA` no destino. É o Salão "comprando" latas da loja; não gera venda, pedido, caixa nem fluxo de caixa.

```json
{
  "sku": "ZOMO-50G-MENTA",                            // obrigatório, 3..50 — variação, ou base com parentSellable
  "fromWarehouseCode": "PRINCIPAL",                   // obrigatório, 2..50
  "toWarehouseCode": "SALAO",                         // obrigatório, 2..50
  "quantity": 3,                                      // obrigatório, inteiro >= 1
  "reason": "Consumo do Salão (transferência a custo)" // obrigatório, máx. 200
}
// Response 200
{ "sku": "ZOMO-50G-MENTA", "fromBalance": 7, "toBalance": 5, "unitCost": 32.00, "totalCost": 96.00 }
// 400 SAME_WAREHOUSE_TRANSFER / 400 PARENT_NOT_SELLABLE / 400 LOT_TRACKED_TRANSFER_UNSUPPORTED
// 400 INSUFFICIENT_STOCK / 400 RESERVED_STOCK (nada é movimentado) / 400 KIT_DIRECT_ADJUSTMENT / 400 VALIDATION_ERROR
// 404 PRODUCT_NOT_FOUND / 404 WAREHOUSE_NOT_FOUND
// 409 WAREHOUSE_INACTIVE (destino desativado)
```

- **Custo:** o custo médio do SKU na origem; sem ele, o `costPrice` do cadastro (variação, depois produto).
  Só a `ENTRADA` grava `unit_cost` — custo só se aplica a entrada (EST-F007) — e é ela que forma o custo
  médio do destino. `unitCost`/`totalCost` vêm nulos se o SKU não tem custo nenhum.
- **Ledger:** sem `MovementType` novo. As duas pontas guardam `counterpart_warehouse_id` (V158) e o motivo
  com a seta: `"<reason> → SALAO"` na saída, `"<reason> ← PRINCIPAL"` na entrada. A saída **não** abre
  embalagem pai (EST-F032). Evento de auditoria `STOCK_TRANSFERRED`.

### GET /estoque/transfers/summary — Permissão: ESTOQUE_PRODUCT_READ ou ESTOQUE_STOCK_MANAGE

O que entrou num depósito **por transferência** no período, a preço de custo — com `toWarehouseCode=SALAO`,
quanto o Salão consumiu de essência.

```
GET /estoque/transfers/summary?toWarehouseCode=SALAO&from=2026-10-01&to=2026-10-31
// from/to opcionais (datas inclusivas, fuso America/Sao_Paulo)
// Response 200
{ "items": [ { "sku": "ZOMO-50G-MENTA", "productName": "Zomo Menta 50g", "quantity": 12, "totalCost": 384.00 } ],
  "totalQuantity": 12, "totalCost": 384.00 }
// 400 — from depois de to / 404 WAREHOUSE_NOT_FOUND
```

### GET /estoque/open-packages/yield — Permissão: ESTOQUE_PRODUCT_READ ou PDV_COMANDA_MANAGE

EST-F037 — o rendimento real por sabor, tirado das latas **fechadas** (`FINISHED`, `REPLACED` e as
`EXHAUSTED` de antes desta feature) com **ao menos um uso** — a lata reposta logo depois de aberta, por
engano, distorceria a média.

```
GET /estoque/open-packages/yield?warehouseCode=LOJA-01&from=2026-09-01T00:00:00Z&to=2026-10-09T23:59:59Z
// from/to opcionais (ISO-8601), filtram por closedAt; sem eles, tudo
// Response 200
[ { "sku": "ZOMO-MENTA", "productName": "Zomo Menta",
    "closedCount": 5,      // latas fechadas no período, com uso
    "avgSessions": 4.6,    // média de uses, uma casa
    "totalSessions": 23,   // soma de uses
    "estimate": 5 } ]      // sessionsPerUnit ATUAL do produto (nulo sem cadastro)
// 400 — from depois de to
// 404 WAREHOUSE_NOT_FOUND
```

Pedido o depósito do Salão (EST-F038), soma as latas fechadas de **todos** os depósitos: as fechadas
antes de o Salão existir ficaram no caixa, e são elas que dão a média real.

### PUT /estoque/products/{sku}/packaging — Permissão: ESTOQUE_PRODUCT_MANAGE

Liga o SKU à embalagem que o contém (EST-F032) — o maço contém 20 cigarros, a carteira contém 10 maços.

```json
{ "parentSku": "LM-AZUL-MACO",   // obrigatório, 3..50
  "unitsPerParent": 20 }         // obrigatório, >= 2
// Response 200 → { "childSku": "LM-AZUL-UN", "parentSku": "LM-AZUL-MACO", "unitsPerParent": 20 }
// 400 INVALID_PACKAGING — kit, produto base com variações, produto com lote, ciclo, cadeia acima de 4 níveis
// 404 PRODUCT_NOT_FOUND
```

A partir daí, toda `SAIDA` do SKU que não couber no **disponível** abre o pai sozinha, em cascata
(unidade abre maço, maço abre carteira), na mesma transação da venda: `SAIDA` do pai + `ENTRADA` do
filho, motivo "Quebra automática de embalagem", com o custo médio do pai ÷ fator. Se a cadeia inteira
não cobre, `400 INSUFFICIENT_STOCK` e nada fica aberto. Ligue as **variações** (cor × embalagem), não o
produto base. Publica `PACKAGING_DEFINED`; cada quebra publica `STOCK_PACKAGE_BROKEN`.

### DELETE /estoque/products/{sku}/packaging — Permissão: ESTOQUE_PRODUCT_MANAGE

Desliga o SKU da embalagem. `204`; `404 PACKAGING_NOT_FOUND`. Saldos não mudam.

### GET /estoque/products/{sku}/packaging — Permissão: ESTOQUE_PRODUCT_READ ou PDV_READ

```
GET /estoque/products/LM-AZUL-MACO/packaging?warehouseCode=LOJA-01
// Response 200 → da mais externa para a mais interna
[ { "sku": "LM-AZUL-CART", "containsSku": "LM-AZUL-MACO", "containsUnits": 10, "available": 1 },
  { "sku": "LM-AZUL-MACO", "containsSku": "LM-AZUL-UN",   "containsUnits": 20, "available": 8 },
  { "sku": "LM-AZUL-UN",   "containsSku": null,           "containsUnits": null, "available": 15 } ]
```

`available` é nulo sem `warehouseCode`. SKU sem ligação devolve só ele.

### POST /pdv/sessions/{id}/sales/sync — Permissão: PDV_SALE_MANAGE

Fila de vendas feitas offline no caixa (PDV-F043). Cada venda na sua transação.

```json
{ "sales": [ {                                   // 1..50
    "clientSaleId": "3f1c9a2e-7b4d-4c1e-9a8f-2d6b5e0c1a7b",   // UUID gerado no caixa
    "soldAt": "2026-10-09T15:00:00Z",            // entre a abertura do caixa e agora + 5 min
    "customerId": null,
    "items":    [ { "sku": "LM-AZUL-MACO", "quantity": 1 } ],
    "payments": [ { "method": "DINHEIRO", "amount": 12.00 } ]   // só DINHEIRO, DEBITO, CREDITO
} ] }
// Response 200 — um resultado por venda, na ordem do lote
[ { "clientSaleId": "…", "status": "SYNCED",    "orderId": 55 },
  { "clientSaleId": "…", "status": "DUPLICATE", "orderId": 54 },
  { "clientSaleId": "…", "status": "REJECTED",  "rejectionId": 7, "errorCode": "INSUFFICIENT_STOCK", "message": "…" } ]
// 400 OFFLINE_PAYMENT_NOT_ALLOWED / OFFLINE_SOLD_AT_OUT_OF_WINDOW — lote inteiro recusado
// 403 SESSION_NOT_OWNED, ou desconto sem PDV_SALE_DISCOUNT
// 409 CASH_REGISTER_SESSION_CLOSED
```

`REJECTED` fica guardada para revisão e **o caixa não fecha** (`409 SESSION_HAS_PENDING_OFFLINE_SALES`)
até ela ser reenviada ou descartada. Reenviar o lote é seguro: a já registrada volta `DUPLICATE`, a já
recusada volta a mesma recusa. A venda online (`POST /pdv/sessions/{id}/sales`) aceita o mesmo
`clientSaleId`: reenvio → `200` com a venda já registrada; envio simultâneo → `409 DUPLICATE_CLIENT_SALE`.

### GET /pdv/sessions/{id}/offline-rejections — Permissão: PDV_READ

As recusadas do caixa, pendentes (`resolution: null`) e resolvidas (`RETRIED` com `orderId`, ou
`DISCARDED` com `resolutionNote`), com `items`/`payments` como chegaram.

### POST /pdv/offline-rejections/{id}/retry — Permissão: PDV_OFFLINE_REVIEW

Reenvia depois do acerto (ex.: entrada de estoque), em nome do operador do caixa. `200` com a recusa:
resolvida (`RETRIED`) ou ainda pendente com o `errorCode` novo. `404 OFFLINE_REJECTION_NOT_FOUND`,
`409 OFFLINE_REJECTION_ALREADY_RESOLVED`.

### POST /pdv/offline-rejections/{id}/discard — Permissão: PDV_OFFLINE_REVIEW

`{ "reason": "Cliente devolveu o produto" }` (obrigatório, até 255). A venda não entra; o dinheiro é
acertado fora do sistema. Mesmos 404/409.

### GET /pdv/cigarros — Permissão: PDV_READ

Central de cigarros do PDV (PDV-F041): todo produto ativo com embalagem ligada (EST-F032). PDV-F045:
mais todo produto ativo de categoria de cigarros (`cigarette = true`) **sem** embalagem — cada SKU
vendável dele (as variações ativas, ou o próprio produto sem variações) numa cadeia de **um nível**, com
`containsSku`/`containsUnits` nulos.

```
GET /pdv/cigarros?warehouseCode=LOJA-01
// Response 200
[ { "productSku": "LM", "productName": "LM",
    "lines": [ { "levels": [
      { "sku": "LM-AZUL-CART", "label": "azul · carteira", "price": 110.00, "available": 1,  "containsSku": "LM-AZUL-MACO", "containsUnits": 10 },
      { "sku": "LM-AZUL-MACO", "label": "azul · maço",     "price": 12.00,  "available": 8,  "containsSku": "LM-AZUL-UN",   "containsUnits": 20 },
      { "sku": "LM-AZUL-UN",   "label": "azul · unidade",  "price": 1.00,   "available": 15, "containsSku": null,           "containsUnits": null } ] } ] } ]
// 400 MISSING_PARAMETER — sem warehouseCode
// 404 WAREHOUSE_NOT_FOUND
```

Vende-se por `POST /pdv/sessions/{id}/sales` com o `sku` do nível. Vender além do
`available` abre a embalagem de fora sozinho (EST-F032).

### POST /pdv/cigarros/abrir — Permissão: PDV_SALE_MANAGE

PDV-F045 — o atendente abre à mão, na Central, **1 carteira em maços** ou **1 maço em soltos** (por
exemplo, maços avulsos para a vitrine), sem `ESTOQUE_STOCK_MANAGE`. Exige **caixa aberto** do operador:
o depósito é o do caixa.

```json
{ "sku": "LM-AZUL-CART",       // obrigatório: a embalagem fechada a abrir
  "quantidade": 1,             // obrigatório, 1..100
  "warehouseCode": "PRINCIPAL" } // opcional; diferente do depósito do caixa → 400 WAREHOUSE_MISMATCH
// Response 200
{ "aberto": { "sku": "LM-AZUL-CART", "available": 1 },
  "dentro": { "sku": "LM-AZUL-MACO", "available": 13 } }
// 404 PACKAGING_NOT_FOUND — o SKU não contém nada (não é parent_sku em sku_packaging)
// 404 NO_OPEN_SESSION     — o operador não tem caixa aberto
// 409 INSUFFICIENT_STOCK  — não há `quantidade` fechada DISPONÍVEL do SKU de fora
```

Numa transação: `SAIDA` de `quantidade` do SKU de fora **sem** abrir o nível de cima (diferente da venda),
`ENTRADA` de `quantidade × unitsPerParent` no de dentro com o custo médio de fora ÷ N, e
`STOCK_PACKAGE_BROKEN` com o operador e `reason = "aberto no balcão (PDV)"`.

### POST /estoque/open-packages/{sku} — Permissão: ESTOQUE_STOCK_MANAGE ou PDV_COMANDA_MANAGE

Cadastra uma lata que **já estava aberta** antes de o sistema saber dela (EST-F033) — o inventário
inicial das essências da mesa.

```json
{ "warehouseCode": "LOJA-01",   // obrigatório, 2..50
  "usesRemaining": 2,           // obrigatório, >= 1 e <= sessionsPerUnit do produto
  "openedAt": "2026-10-13",     // opcional (EST-F040), hoje ou antes — padrão: agora
  "withdraw": false }           // opcional (EST-F040) — true dá SAIDA de 1 na mesma transação
// Response 201 → OpenPackageResponse (uses = sessionsPerUnit − usesRemaining)
//   Location: /estoque/open-packages/{sku}?warehouseCode=LOJA-01
// 400 OPEN_PACKAGE_INVALID_USES — usesRemaining acima do que a lata rende (o piso é Bean Validation)
// 400 NOT_A_PACKAGED_SESSION_PRODUCT — SKU não é vendido por sessão, ou sem sessionsPerUnit
// 404 PRODUCT_NOT_FOUND / 404 WAREHOUSE_NOT_FOUND
// 409 OPEN_PACKAGE_ALREADY_OPEN — já há lata em uso do SKU no depósito (também na corrida entre dois cadastros)
// 400 INSUFFICIENT_STOCK — withdraw=true sem saldo (nada é cadastrado)
```

`openedAt` vira o `openedAt` da lata, à meia-noite do dia no fuso da loja.

**Por padrão não baixa estoque**, ao contrário de abrir e repor: a lata já saiu da prateleira, e baixar agora
tiraria do saldo uma segunda lata que continua lacrada. `withdraw: true` é o caso contrário — era uma lata
fechada do saldo, aberta agora sem passar pelo PDV: a `SAIDA` de 1 corre **antes** do cadastro, na mesma
transação. Daí em diante segue o ciclo normal — quando
esgota, a próxima sessão abre outra com `SAIDA` de 1. Para trocar uma lata já cadastrada, o caminho é
o `/replace`. Publica `OPEN_PACKAGE_REGISTERED`.

### DELETE /estoque/products/{sku} — Permissão: ESTOQUE_PRODUCT_MANAGE

Descarta um **rascunho** de produto ou kit (EST-F026).

```
DELETE /estoque/products/SKU-DRAFT
// Response 204
// 409 PRODUCT_NOT_DRAFT — produto publicado; use POST /estoque/products/{sku}/archive (EST-F054)
// 409 PRODUCT_HAS_STOCK_HISTORY — há saldo ou movimentação no SKU pai ou em alguma variação
// 404 PRODUCT_NOT_FOUND
```

Existe porque o `409 DRAFT_LIMIT_REACHED` orientava uma ação que o sistema não oferecia: dizia
"publique ou remova um rascunho", e `PATCH .../active` com `active: false` **não** libera a vaga —
`status` e `active` são eixos independentes. Cinco rascunhos abandonados desligavam o recurso para o
tenant inteiro.

**Restrito a `status: RASCUNHO`, e é o que separa "descartar um cadastro que nunca foi publicado" de
"apagar um produto do catálogo".** O segundo não existe: SKU é referenciado como texto livre por
`stock_balance`, `stock_movement`, `order_item` e `comanda_item`, **sem FK** (EST-C011), e apagar o
produto deixaria esse histórico órfão. Pelo mesmo motivo, rascunho que chegou a movimentar estoque
também é recusado.

### POST /estoque/products/{sku}/archive — Permissão: ESTOQUE_PRODUCT_MANAGE

Exclusão **lógica** de produto publicado (EST-F054). `{sku}` é o SKU **pai**; as variações vão junto.

```
POST /estoque/products/NARG-001/archive
// Response 204 — também quando já estava arquivado (idempotente)
// 409 PRODUCT_IS_DRAFT — rascunho; o caminho dele é o DELETE acima
// 404 PRODUCT_NOT_FOUND
```

`status` vira `ARQUIVADO` e grava `archived_at`/`archived_by` (V179, fora do response por ora). Não
mexe em `active` nem no saldo — produto com saldo pode ser arquivado. Auditoria `PRODUCT_ARCHIVED`
com `sku` e `name`.

| Onde | Efeito |
|---|---|
| `GET /estoque/products` (inclusive `search`, `kitComponentEligible`) | fora por padrão; `archived=true` traz só eles |
| `GET /estoque/products/by-barcode/{barcode}` | 404 (PDV e NF-e não encontram) |
| `GET /shop/catalog`, `/shop/catalog/{sku}`, opções do kit builder, salão | fora (404 no detalhe) |
| Receita de kit (EST-F015) | componente arquivado → 409 `PRODUCT_ARCHIVED`; kit que já o usa fica com disponibilidade 0 |
| `/estoque/summary`, `/estoque/stock-balance`, pontos de reposição, lista de reposição | fora; notificação de reposição não dispara |
| Venda nova (PDV, comanda, loja, troca), carrinho, `ENTRADA` manual, recebimento de Compras/NF-e, lista de reposição | 409 `PRODUCT_ARCHIVED` |
| Criar produto/variação ou trocar SKU para o SKU dele | 409 `SKU_ARCHIVED`; código de barras continua `BARCODE_ALREADY_EXISTS` |
| `GET /estoque/products/{sku}`, histórico, relatórios | **sem mudança** (`status: "ARQUIVADO"` no response) |

`SAIDA` e `AJUSTE` continuam livres — manuais e internos (consumo de reserva, contagem, abertura de
embalagem) —, e estorno/transferência também (chegam como `ENTRADA`, mas não pelos caminhos acima): o
saldo que já existe não pode ficar preso, mesma régua do produto inativo (EST-F018). `status:
ARQUIVADO` não é aceito no `POST`/`PATCH` de produto (400): só se entra e sai por `/archive` e
`/restore`.

> **Rascunho no mesmo pacote:** vitrine, salão, receita de kit, resumo e reposição passaram a filtrar
> `status = 'ATIVO'`, o que também tira de lá os rascunhos — antes só o kit builder e o valor do
> estoque os excluíam.

### POST /estoque/products/{sku}/restore — Permissão: ESTOQUE_PRODUCT_MANAGE

```
POST /estoque/products/NARG-001/restore
// Response 204 — também quando não estava arquivado (idempotente)
// 404 PRODUCT_NOT_FOUND
```

Volta para `ATIVO`, limpa `archived_at/by` e o produto reaparece em todos os lugares com o mesmo
saldo. Auditoria `PRODUCT_RESTORED`.

---

### GET /estoque/movements — Permissão: ESTOQUE_PRODUCT_READ **ou** ESTOQUE_STOCK_MANAGE

> **Mudou em 2026-08-31 (EST-C015).** Antes exigia `ESTOQUE_STOCK_MANAGE`, permissão de escrita, para
> uma leitura. O `POST` abaixo **não** mudou. Quem já chamava com `STOCK_MANAGE` continua funcionando —
> a mudança só amplia.

```
Query: sku (obrigatório, 3..50), warehouseCode (obrigatório, 2..50), page (default 0, >= 0), size (default 20, 1..100)
// Response 200 → PageResult<StockMovementResponse>
// 404 WAREHOUSE_NOT_FOUND / 400 MISSING_PARAMETER (sku ou warehouseCode ausente)
// 400 VALIDATION_ERROR (parâmetro presente mas fora da faixa)
```

```json
// PageResult<StockMovementResponse> — mais recentes primeiro (created_at DESC, id DESC)
// O desempate por id garante paginação estável: movimentos de uma mesma venda compartilham
// created_at, e sem ele a mesma linha poderia repetir entre páginas.
{
  "content": [
    {
      "id": 9,
      "sku": "NARG-001",
      "warehouseCode": "LOJA-01",
      "type": "SAIDA",
      "quantity": 2.000,
      "reason": "Venda balcão sessão #7",
      "username": "gerente",
      "createdAt": "2026-07-26T12:00:00Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

Histórico auditável do par SKU/depósito, incluindo as movimentações geradas automaticamente por
`compras` (recebimento) e `vendas-balcao` (venda) — o `reason` identifica a origem. Par sem
nenhuma movimentação devolve `content` vazio com `200`, não `404`; o `404` é reservado ao
depósito inexistente. Exige `ESTOQUE_STOCK_MANAGE` (e não `ESTOQUE_WAREHOUSE_READ`) porque o
ledger expõe **qual usuário** realizou cada movimentação.

---

### PUT /estoque/products/{sku}/reorder-point — Permissão: ESTOQUE_STOCK_MANAGE

```json
{
  "warehouseCode": "LOJA-01",  // obrigatório
  "minQuantity": 10.000,        // obrigatório, >= 0 (0 desliga o alerta)
  "criticalQuantity": 3         // opcional, 0 <= c < minQuantity
}
// Response 204 No Content (cria ou atualiza — upsert por (sku, warehouseCode))
// 404 PRODUCT_NOT_FOUND / 404 WAREHOUSE_NOT_FOUND / 400 VALIDATION_ERROR
// 422 REORDER_CRITICAL_INVALID — criticalQuantity fora de 0 <= c < minQuantity
```

`criticalQuantity` (2026-11-10): **ausente** mantém o crítico salvo enquanto ele continuar menor
que o mínimo novo (senão volta ao padrão); **`null` explícito** volta ao padrão. Padrão =
`floor(min/2)` para mínimo inteiro, `min/2` para fracionário. `GET` devolve `criticalQuantity` cru
(`null` = padrão). Níveis: `q <= crítico` CRÍTICO, `q < min` ABAIXO, `q == min` NO_LIMITE,
`q > min` OK; `min = 0` nunca alerta. No `GET /estoque/summary`, `alertasAtencao` = ABAIXO + NO_LIMITE.

Define o ponto de reposição do par SKU/depósito. A partir daí, **toda** movimentação que deixe
o saldo **no** `minQuantity` ou abaixo — manual, recebimento de compras ou venda de PDV — notifica
todos os usuários com `ESTOQUE_STOCK_MANAGE`. Sem ponto de reposição cadastrado, nenhuma
notificação é disparada. Não há endpoint para ler ou remover um ponto de reposição.

A notificação é enviada **depois** do commit da operação e **agregada por operação**: uma venda
que derruba vários SKUs abaixo do mínimo gera um único aviso listando todos eles, não um por SKU.
Operação revertida não notifica ninguém.

---

### Kit pré-montado (2026-11-10)

Kit com estoque próprio: `POST /estoque/products` com `"type": "KIT", "kitMode": "PRE_MONTADO"` e
`kitItems` (≥ 1). Movimentação, contagem, lote/validade, transferência, ponto de reposição, estoque
inicial e reserva/venda no app funcionam como num SIMPLES; a venda baixa o saldo **do kit**.
`kitMode` só com `type=KIT` (`422 KIT_MODE_INVALID`) e imutável; omitido em KIT vale `LOJA`
(receita). Pré-montado com `components` → `422 KIT_PRE_MONTADO_SEM_RECEITA`; sem `kitItems` →
`422 KIT_ITEMS_EMPTY`. `PUT/DELETE .../kit` num pré-montado → `409 KIT_PRE_MONTADO_SEM_RECEITA`.
`GET /estoque/kits/availability` devolve `buildableQuantity` = saldo disponível do kit,
`blocked=false`, `components=[]`. `pricing.costPrice` do kit = Σ `unitCost × quantity` (nulo se
algum item não tiver custo); `ProductResponse.kitMode` exposto.

```json
// KitItemRequest (kitItems[] no POST, items[] no PUT)
{ "id": 1, "name": "Essência Menta 50g", "quantity": 2, "unitCost": 10.00,
  "categoryId": 3, "brandId": 7, "description": null, "imageUrl": null }
```

- `GET /estoque/products/{sku}/kit-items` — `ESTOQUE_PRODUCT_READ`. Lista por posição, com
  `unitCost`, `categoryName`, `brandName`. `409 KIT_NOT_PRE_MONTADO` se não for pré-montado.
- `PUT /estoque/products/{sku}/kit-items` — `ESTOQUE_PRODUCT_MANAGE`. Corpo `{ "items": [...] }`,
  substitui a lista: com `id` atualiza, sem `id` cria, `id` ausente apaga; posição = índice.
  `422 KIT_ITEMS_EMPTY`, `409 KIT_NOT_PRE_MONTADO`, `404` categoria/marca inexistente.
- `GET /shop/catalog/{sku}/kit-items` — público, mesma visibilidade do detalhe do catálogo; sem custo.
- `GET /pdv/products/{sku}/kit-items` — `PDV_READ`; sem custo.

Imagem do item: `POST /estoque/products/images`, grava a URL em `imageUrl`.

---

### PUT /estoque/products/{sku}/kit — Permissão: ESTOQUE_KIT_MANAGE

```json
{
  "components": [
    { "componentSku": "CARV-001", "quantity": 2 },
    { "componentSku": "ESS-001", "quantity": 1 }
  ]
}
// Response 200 → ProductResponse (type passa a "KIT")
// 404 PRODUCT_NOT_FOUND (kitSku ou algum componentSku fora do catálogo)
// 409 KIT_RECIPE_EMPTY / KIT_HAS_VARIANTS / KIT_COMPONENT_ALREADY_IN_USE /
//     KIT_SELF_REFERENCE / DUPLICATE_KIT_COMPONENT / KIT_COMPONENT_NOT_SIMPLE
// 400 VALIDATION_ERROR
```

Define (substitui integralmente) a receita de um kit virtual (EST-F015, um nível só — §2.10 do
plano) e promove o produto a `KIT` como efeito colateral. **PUT idempotente:** chamar de novo com
um conjunto diferente de componentes substitui a receita inteira, nunca mescla. Componente
precisa ser `SIMPLES` — kit dentro de kit é proibido por construção — e o próprio SKU do kit não
pode já ser componente de outro kit nem ter variações cadastradas.

Kit nunca tem linha própria em `stock_balance`: `GET /estoque/stock-balance` para um SKU `KIT`
devolve o saldo **derivado**, `min(floor(disponível_componente / quantidade_receita))` sobre os
componentes. `GET /estoque/products/{sku}/price` devolve o custo **derivado**, soma de
`costPrice * quantity` dos componentes — o `salePrice` continua sendo o do próprio kit. Uma
venda do kit (`POST /pdv/sessions/{id}/sales`) e o reembolso correspondente
(`POST /orders/{id}/refund`) explodem transparentemente em uma movimentação de estoque por
componente, com o SKU do kit anexado ao `reason` (ex.: `"Venda balcão sessão #42 (kit
KIT-001)"`) — nenhuma mudança de contrato nesses dois endpoints.

### GET /estoque/products/{sku}/kit — Permissão: ESTOQUE_PRODUCT_READ

```json
// Response 200 → List<KitComponentResponse> (vazio se o SKU nunca foi promovido a kit)
[
  { "componentSku": "CARV-001", "quantity": 2 },
  { "componentSku": "ESS-001", "quantity": 1 }
]
// 404 PRODUCT_NOT_FOUND
```

---

### Balanço de inventário — `/estoque/stock-counts` — Permissão: ESTOQUE_STOCK_MANAGE

> Desde a V225 (EST-F064) o `POST`, o `cancel` e os `GET` aceitam `ESTOQUE_PRODUCT_READ` ou `ESTOQUE_STOCK_MANAGE` por causa da
> [contagem cega](#contagem-cega--estoquestock-counts-blind-true--permissão-estoque_product_read); o balanço
> antigo (sem `blind`) continua exigindo `ESTOQUE_STOCK_MANAGE`, conferido no controller (`403`). Nos `GET`,
> `items` só vem para quem tem `ESTOQUE_STOCK_MANAGE`. `FECHADA` passou a se chamar `APROVADA`.

O balanço (EST-F006) é uma **sessão**: abre-se para um depósito, contam-se os SKUs aos poucos, e o
fechamento aplica os ajustes de uma vez. Só pode haver **um balanço aberto por depósito** — dois
simultâneos contariam o mesmo saldo e se sobrescreveriam.

```
POST   /estoque/stock-counts            { "warehouseCode": "LOJA-01" }
POST   /estoque/stock-counts/{id}/items { "sku": "NARG-001", "countedQuantity": 37.000 }
POST   /estoque/stock-counts/{id}/close
POST   /estoque/stock-counts/{id}/cancel
GET    /estoque/stock-counts/{id}
GET    /estoque/stock-counts?warehouseCode=LOJA-01&status=ABERTA&page=0&size=20   // status opcional
```

```json
// StockCountResponse — após o fechamento
{
  "id": 50,
  "warehouseCode": "LOJA-01",
  "status": "APROVADA",           // ABERTA | EM_REVISAO | APROVADA | PARCIAL | CANCELADA
  "username": "gerente",
  "createdAt": "2026-07-27T09:00:00Z",
  "closedAt": "2026-07-27T18:00:00Z",
  "items": [
    {
      "id": 1,
      "sku": "NARG-001",
      "countedQuantity": 8.000,   // o que se contou na prateleira
      "expectedQuantity": 10.000, // saldo do sistema no fechamento — null enquanto ABERTA
      "difference": -2.000        // negativo é falta, positivo é sobra
    }
  ]
}
```

**Registrar item** é upsert por SKU: recontar sobrescreve o valor anterior em vez de criar uma
segunda linha. `countedQuantity` aceita **zero** — é o item que acabou ou sumiu, e é justamente o
que o balanço precisa registrar. SKU fora do catálogo é `404 PRODUCT_NOT_FOUND` na hora, não no
fechamento.

**Fechar** grava um `AJUSTE` (saldo-alvo, ver EST-C009) para cada item cuja contagem **divirja** do
saldo do sistema, levando o saldo ao valor contado. Item que bateu não gera movimentação — contagem
certa não polui o ledger. Tudo na mesma transação: se um SKU falhar, nenhum ajuste é aplicado e o
balanço continua aberto. Os alertas de ponto de reposição disparados pelos ajustes saem agregados
depois do commit. Fechar duas vezes é `409 STOCK_COUNT_NOT_OPEN`, não ajuste em dobro.

**Cancelar** abandona o balanço sem tocar em saldo nenhum e libera o depósito para um novo.

Erros: `404 STOCK_COUNT_NOT_FOUND`, `404 WAREHOUSE_NOT_FOUND`, `404 PRODUCT_NOT_FOUND`,
`409 STOCK_COUNT_ALREADY_OPEN`, `409 STOCK_COUNT_NOT_OPEN`. Numa contagem cega: `/close` é `409 USE_APPROVE` e
`POST /items` é `409 USE_PUT`.

---

### Contagem cega — `/estoque/stock-counts` (`blind: true`) — Permissão: ESTOQUE_PRODUCT_READ

> Toda rota aceita também `ESTOQUE_STOCK_MANAGE` (o gerente que abre a contagem consegue contá-la).

EST-F064, fatias B (até o envio) e C (revisão e aprovação). Quem conta **nunca** recebe esperado, diferença ou
vendas durante: nenhuma das rotas de contagem tem esses campos, e o `GET /{id}`/lista vem sem `items` para quem não
tem `ESTOQUE_STOCK_MANAGE`. As três rotas da revisão (`review`, `movements`, `approve`) são **só** de
`ESTOQUE_STOCK_MANAGE` e são as únicas com esperado — ver [Revisão e aprovação](#revisão-e-aprovação-da-contagem-cega--permissão-estoque_stock_manage).

```
POST /estoque/stock-counts                  { "warehouseCode": "LOJA-01", "blind": true,
                                              "scope": { "categories": [3], "brands": [], "onlyLastDiff": false },
                                              "split": true }
POST /estoque/stock-counts/{id}/assignments { "categories": [3, 4] }
GET  /estoque/stock-counts/{id}/progress
GET  /estoque/stock-counts/{id}/next?after=SKU
GET  /estoque/stock-counts/{id}/items/{sku}
GET  /estoque/stock-counts/{id}/items/by-barcode/{code}
PUT  /estoque/stock-counts/{id}/items/{sku} { "units": 8 } | { "closedBoxes": 3, "loose": 0, "scannedBoxCodes": [] }
                                            | { "packaging": { "CARTEIRA": 1, "MACO": 3, "UNIDADE": 4 } } | { "notFound": true }
POST /estoque/stock-counts/{id}/items/{sku}/skip
POST /estoque/stock-counts/{id}/pause   |   /resume
POST /estoque/stock-counts/{id}/submit
POST /estoque/stock-counts/{id}/cancel
```

- **Abrir** cria o cabeçalho (`displayNumber`, o "#12"), a foto (`stock_count_snapshot`) e um item pendente por SKU
  do escopo, na mesma transação. Escopo: produtos `ATIVO` do depósito, por categorias/marcas (vazio = tudo);
  `onlyLastDiff` fica com os que divergiram na última contagem aprovada. Fora: produto com lote, kit e base só
  estrutura. SKU controlado por caixas vira item `CAIXAS`. **Cigarro por modelo:** toda cadeia de embalagem
  (EST-F032) com pelo menos dois níveis no escopo vira **um** item `CIGARRO`, cujo `sku` é o nível mais baixo
  presente; níveis por altura na cadeia (`UNIDADE`, `MACO`, `CARTEIRA`). A foto continua com uma linha por SKU.
  Resposta `201` com o cabeçalho: `id, displayNumber, warehouseCode, status, blind, username, createdAt, snapshotAt,
  pausedAt, submittedAt, scope, split, assignments[{username, categories}]`.
- **Fila** (`/next`): pulados por último; na contagem dividida, primeiro as categorias de quem pede, depois sem dono,
  depois as dos outros; dentro, categoria → marca → nome. `after` devolve o pendente seguinte a ele, dando a volta.
  `204` quando não falta nenhum.
- **Item** (`BlindItem`): `sku, productName, variantLabel, brand, category, barcode, imageUrl, kind
  (UNIDADES|CAIXAS|CIGARRO), cigarro, position, total, counted {units, closedBoxes, loose, scannedBoxCodes,
  packaging, notFound}, skipped`. `counted` é só o que já foi digitado. `cigarro` (só no item `CIGARRO`):
  `{skus: {CARTEIRA: "...", MACO: "...", UNIDADE: "..."}}`, os SKUs dos níveis do modelo. O bip de qualquer nível
  (código do SKU de nível ou do catálogo) abre o item do modelo.
- **Contar** (`PUT`) responde só `{"status": "ACCEPTED" | "RECOUNT_REQUESTED"}`. O esperado é o saldo do depósito
  **na hora** (venda depois do início já descontada). Divergiu na primeira vez e `countAutoRecount` ligado
  (`/estoque/config`, padrão `true`): `RECOUNT_REQUESTED`, sem dizer acima ou abaixo, e o item volta à fila; na
  segunda vale o que vier. Item de caixas compara fechadas e soltas separadas. Item de cigarro manda `packaging` com
  **exatamente** os níveis do modelo e compara nível a nível (mesmo total com níveis trocados diverge).
- **Pausar** só marca `pausedAt` (não bloqueia); **enviar** passa a `EM_REVISAO` e devolve `{counted, skipped,
  notFound}` (pendentes contam como `skipped`). **Cancelar**: quem iniciou ou o gerente de estoque.
- `GET /progress` → `{total, counted, skipped, notFound, byCategory: [{categoryId, name, total, counted}]}`.

Erros: `400 STOCK_COUNT_EMPTY_SCOPE`, `400 INVALID_COUNT_ITEM` (campo do tipo errado; `packaging` fora do cigarro,
com nível desconhecido, negativo ou sem todos os níveis do modelo),
`403 STOCK_COUNT_CANCEL_FORBIDDEN`, `404 NOT_IN_SCOPE`, `404 STOCK_COUNT_NOT_FOUND`, `409 STOCK_COUNT_NOT_OPEN`,
`409 STOCK_COUNT_SCOPE_OVERLAP` (`{..., countId, displayNumber}` da contagem que já cobre os SKUs),
`409 CATEGORY_TAKEN` (`{..., categories}`).

### Revisão e aprovação da contagem cega — Permissão: ESTOQUE_STOCK_MANAGE

EST-F064, fatia C. Só o gerente; quem tem só `ESTOQUE_PRODUCT_READ` recebe 403.

```
GET  /estoque/stock-counts/{id}/review
GET  /estoque/stock-counts/{id}/items/{sku}/movements
POST /estoque/stock-counts/{id}/approve   { "items": [ { "sku": "PAPEL", "decision": "APROVADO", "reason": "SUMICO",
                                                         "reasonText": null, "recountBy": null, "extraBoxUnits": null } ],
                                            "finish": true }
```

- **`GET /review`** → `{id, displayNumber, status, startedBy, snapshotAt, submittedAt, approvedBy, approvedAt,
  totals: {items, withDiff, diffCost, diffSale, closedBoxesMissing}, items: [...]}`. Cada item: `sku, productName,
  variantLabel, category, kind, expected {total, closedBoxes, loose, packaging}, counted {…} (null se não contado),
  diffUnits, diffCost, diffSale, salesDuring, countedBy, countedAt, recounted, firstAttempt, skipped, notFound,
  flags, decision, reason, reasonText, decidedBy, recountBy`.
  - `expected` é o esperado **no momento da contagem** (`expected_at_count`); item não contado traz o da foto.
  - `diffUnits = contado − esperado`. Caixas: as fechadas a menos são as mais recentes (o total contado usou as `n`
    mais antigas); as a mais valem a mediana das fechadas na contagem ou, sem fechada para medir, a mediana da
    última composição de entrada. Cigarro: diferença por nível × unidades do nível, em unidades do nível mais baixo.
  - `diffCost`/`diffSale` usam `unit_cost`/`sale_price` da foto (cigarro: nível a nível); sem preço, zero.
  - `salesDuring`: saídas de venda (`ORDER`, `COMANDA`, `RESERVATION`) entre a foto e a contagem do item.
  - `flags`: `CAIXA_FECHADA_FALTANDO`, `SOLTAS_ABAIXO`, `SOBRA`.
- **`GET /items/{sku}/movements`** → `[{id, sku, type, quantity, reason, username, createdAt, orderNumber, boxCode}]`,
  de 7 dias antes da foto até agora, mais recentes primeiro: movimentações (`orderNumber` na venda), aberturas
  (`ABERTURA_CAIXA`) e perdas de caixa (`CAIXA_PERDIDA`). No cigarro, todos os níveis do modelo.
- **`POST /approve`** decide itens (até 2000) e/ou encerra; devolve a revisão atualizada. Aceita contagem em revisão
  (`EM_REVISAO`, ou `ABERTA` reaberta por recontagem); trava o cabeçalho (`SELECT … FOR UPDATE`).
  - `APROVADO` exige `reason` (`SUMICO`, `QUEBRA`, `VENDA_NAO_REGISTRADA`, `ERRO_ENTRADA`, `CONSUMO_INTERNO`,
    `ERRO_CONTAGEM`, `OUTRO`; `OUTRO` exige `reasonText`) e item contado. Lança na hora o ajuste: `ENTRADA` ou
    `SAIDA` do delta, motivo `Contagem #12 · SUMICO`, origem `STOCK_COUNT` (id da contagem). A saída nunca passa do
    saldo de agora. Caixas: as fechadas a menos (as mais recentes) viram `PERDIDA` antes da saída; as a mais nascem
    como caixas novas depois da entrada, do tamanho calculado ou de `extraBoxUnits`. Cigarro: um movimento por nível.
  - `IGNORADO` só registra; não mexe no estoque.
  - `RECONTAGEM` zera o item e o devolve à fila (primeiro na fila de `recountBy`, se vier); a contagem volta a
    `ABERTA` e retorna sozinha a `EM_REVISAO` quando o último item pedido é contado.
  - `finish: true`: item contado sem diferença e sem decisão vira aprovado sem movimento; com diferença e sem decisão,
    `IGNORADO`. Fica `APROVADA`, ou `PARCIAL` se houver ignorado ou recontagem pendente; grava `approvedBy`/`approvedAt`.

Erros: `400 INVALID_COUNT_DECISION` (sem motivo, `OUTRO` sem texto, aprovar item não contado), `400 VALIDATION_ERROR`,
`403`, `404 NOT_IN_SCOPE`, `404 STOCK_COUNT_NOT_FOUND`, `409 COUNT_ITEM_ALREADY_APPROVED` (item já aprovado não aceita
nova decisão), `409 STOCK_COUNT_NOT_OPEN` (contagem aberta nunca enviada, aprovada ou cancelada).

### Exportação, última contagem por categoria e perdas — Permissão: ESTOQUE_STOCK_MANAGE

EST-F064, fatia D. Quem tem só `ESTOQUE_PRODUCT_READ` recebe 403 nas três.

```
GET /estoque/stock-counts/{id}/export?format=csv|pdf
GET /estoque/stock-counts/last-by-category?warehouseCode=
GET /estoque/losses?from=&to=&warehouseCode=
```

- **`GET /{id}/export`** baixa a revisão como `contagem-12.csv` ou `contagem-12.pdf` (o número é o `displayNumber`).
  - `csv`: todos os itens, UTF-8 com BOM, separador `;`, vírgula decimal e datas no fuso da loja, para abrir direto no
    Excel em português. 23 colunas, de `SKU` a `Decidido por`. Texto começado por `=`, `+`, `-` ou `@` recebe `'` na
    frente, para o Excel não executar como fórmula. Item não contado sai com contado e diferença em branco.
  - `pdf`: totais, só os itens com diferença ou flag e as linhas de assinatura (contagem e aprovação).
  - Erros: `400 BAD_REQUEST` (outro `format`), `404 STOCK_COUNT_NOT_FOUND`.
- **`GET /last-by-category`** → `[{categoryId, name, lastApprovedAt, days}]`: cada categoria com produto contável e a
  última vez que um item dela foi contado e aceito numa contagem encerrada (`APROVADA` ou `PARCIAL`; balanço antigo
  conta). Nunca contada vem primeiro, com `lastApprovedAt` e `days` nulos; depois, da mais antiga para a mais nova.
  `days` conta dias do calendário da loja. `categoryId` nulo é "Sem categoria". Sem `warehouseCode`, todos os depósitos.
- **`GET /losses`** → o que as contagens cegas aprovadas tiraram do estoque:

```json
{
  "totalCost": 184.30, "totalSale": 402.00,
  "byPeriod":    [ { "date": "2026-12-09", "cost": 184.30, "sale": 402.00 } ],
  "topProducts": [ { "sku": "PAPEL", "productName": "Papel · King", "units": 8, "cost": 40.00, "sale": 80.00, "times": 1 } ],
  "byCategory":  [ { "categoryId": 3, "name": "Sedas", "units": 8, "cost": 40.00 } ],
  "byShift":     [ { "shift": "NOITE", "cost": 60.00 } ],
  "byOperator":  [ { "username": "ana", "name": null, "cost": 60.00, "units": 3.000 } ],
  "lostBoxes":   [ { "code": "CX-0003", "sku": "PAPEL", "productName": "Papel · King", "units": 8,
                     "lostAt": "2026-12-09T15:00:00Z", "countId": 7 } ],
  "productsWithoutCost": 0
}
```

  - Entra o item `APROVADO` com falta e motivo diferente de `ERRO_CONTAGEM`. Os valores são **positivos** e usam o custo e
    o preço da foto (cigarro: nível a nível; sem preço, zero). Sobra não abate perda. O custo da foto é o custo médio do
    depósito; sem ele, o do cadastro: o da variação, senão o do produto pai (EST-C027).
  - `productsWithoutCost`: quantos produtos têm perda no período sem custo conhecido (nulo ou zero na foto; no cigarro,
    basta um nível em falta). Maior que zero, `totalCost` está **menor que o real**, e esses produtos podem não aparecer
    em `topProducts`, que ordena por custo.
  - `from`/`to`: instantes ISO da aprovação, inclusivos e opcionais. `byPeriod`: dia do calendário da loja, sem os dias
    sem perda. `topProducts`: os 10 de maior custo; `times` é em quantas contagens faltou.
  - `byShift` (`MANHA` 6–12h, `TARDE` 12–18h, `NOITE` 18–24h, `MADRUGADA` 0–6h) e `byOperator` dividem a perda pelo tempo
    de cada sessão de caixa do depósito entre a contagem anterior do SKU e esta. **Indicam quem estava no caixa, não quem
    causou a perda.** Primeira contagem do SKU, ou intervalo sem caixa aberto, entra nos totais e fica fora dos dois: a
    soma deles pode ser menor que `totalCost`. Cada sessão conta no máximo 16h (caixa esquecido aberto).
  - `byOperator[].name` é sempre nulo: o cadastro de usuário só tem o username.
  - Erros: `400` (data inválida), `404 WAREHOUSE_NOT_FOUND`.

---

### GET /estoque/integrity/orphan-skus — Permissão: ESTOQUE_STOCK_MANAGE

```
Query: page (default 0, >= 0), size (default 20, 1..100)
// Response 200 → PageResult<OrphanSkuResponse> / 400 VALIDATION_ERROR
```

```json
// PageResult<OrphanSkuResponse> — uma linha por par SKU/depósito, ordenado por (sku, warehouseCode)
{
  "content": [
    {
      "sku": "NARG-DIGITADO-ERRADO",
      "warehouseCode": "LOJA-01",
      "quantity": 0.000,
      "movementCount": 4,
      "hasReorderPoint": false,
      "lastMovementAt": "2026-02-14T09:12:00Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

Diagnóstico de integridade (EST-C011): lista os pares SKU/depósito que têm saldo, movimentações
ou ponto de reposição gravados mas cujo `sku` **não existe no catálogo** — nem como SKU pai nem
como SKU de variação. As três tabelas de estoque guardam `sku` como texto livre, sem FK para
`product`, então até EST-C002 um SKU digitado errado criava esses registros em silêncio.

**Somente leitura, e não há endpoint de expurgo.** O destino de cada órfão — cadastrar o produto
que faltava (`POST /estoque/products`, e o SKU deixa de ser órfão) ou apagar as linhas — é
decisão humana, porque a consulta não distingue os dois casos e apagar em massa destruiria
histórico legítimo. Para o caminho DBA há o script
[`scripts/estoque-orphan-skus.sql`](../scripts/estoque-orphan-skus.sql), com o bloco de `DELETE`
comentado e a lista de SKUs a preencher à mão.

`quantity` é zero quando o órfão só tem movimentações ou só ponto de reposição, e
`lastMovementAt` é `null` quando o par nunca foi movimentado. Base íntegra devolve `content`
vazio com `200`. Exige `ESTOQUE_STOCK_MANAGE` pela mesma régua do ledger: `ESTOQUE_WAREHOUSE_READ`
não basta.

---

### GET /estoque/reservations — Permissão: ESTOQUE_RESERVATION_READ

```
Query: sku (opcional), warehouseCode (opcional), status (opcional — ACTIVE/CONSUMED/RELEASED/EXPIRED),
       page (default 0, >= 0), size (default 20, 1..100)
// Response 200 → PageResult<StockReservationResponse> / 404 WAREHOUSE_NOT_FOUND (warehouseCode inexistente)
```

```json
// PageResult<StockReservationResponse>
{
  "content": [
    {
      "id": 10,
      "sku": "NARG-001",
      "warehouseCode": "LOJA-01",
      "quantity": 2.000,
      "ownerReference": "CHECKOUT:abc",
      "status": "ACTIVE",
      "expiresAt": "2026-07-29T12:30:00Z",
      "createdAt": "2026-07-29T12:00:00Z",
      "resolvedAt": null,
      "username": "cliente@exemplo.com"
    }
  ],
  "page": 0, "size": 20, "totalElements": 1, "totalPages": 1
}
```

Listagem de reservas de estoque (EST-F013/EST-F021). `sku`, `warehouseCode` e `status` são
filtros opcionais e se combinam. **Somente leitura**: criar, consumir e liberar reserva é
orquestração interna (checkout do marketplace na Fatia 9, e a liquidação de pedido online no PDV
via `POST /pdv/sessions/{id}/orders/{orderId}/settle`), não uma operação disparada por um
operador via HTTP — daí não haver `POST`/`{id}/release` neste controller.

### GET /estoque/reservations/{id} — Permissão: ESTOQUE_RESERVATION_READ

Consulta uma reserva por id. `404 RESERVATION_NOT_FOUND` se não existir.

---

### GET /estoque/integrity/reservation-mismatch — Permissão: ESTOQUE_STOCK_MANAGE

```
Query: page (default 0, >= 0), size (default 20, 1..100)
// Response 200 → PageResult<ReservationIntegrityMismatchResponse>
```

```json
{
  "content": [
    {
      "sku": "NARG-001",
      "warehouseCode": "LOJA-01",
      "reservedQuantity": 5.000,
      "activeReservationsTotal": 3.000,
      "difference": 2.000
    }
  ],
  "page": 0, "size": 20, "totalElements": 1, "totalPages": 1
}
```

Diagnóstico de integridade (EST-C013): pares SKU/depósito cujo `stock_balance.reserved_quantity`
diverge da soma das reservas `ACTIVE` no ledger `stock_reservation` para o mesmo par. Diferente do
órfão de SKU, essa divergência não aparece em nenhuma tela — o saldo físico bate normalmente, só
o disponível é que mente. O sintoma é **estoque travado invisível**: a venda recusa por reserva e
nenhuma reserva ativa a explica (ou o inverso), mais difícil de diagnosticar que o overselling que
a reserva existe para evitar. `difference` positivo é contador acima do ledger; negativo é ledger
acima do contador. Somente leitura — a correção de cada linha é decisão humana, no mesmo espírito
de `GET /estoque/integrity/orphan-skus`. Base íntegra devolve `content` vazio com `200`.

---

## Kit montável — `/estoque/kit-templates`, `/shop/kits`, `/pdv/kits` (EST-F031 · ECM-F008 · PDV-F019)

O "Kit Mahal": o cliente escolhe um item por passo (bag, seda, piteira, tubeck, tesoura, cuia, isqueiro) e paga a **soma dos itens menos `discountPercent`**. Cada passo aponta para uma **categoria**; as opções são os produtos ativos, publicados, precificados e não-kit dessa categoria (produto com grade vira uma opção por variação ativa). Não é o kit de receita fixa (EST-F015): não tem SKU nem saldo — cada item vira uma linha comum agrupada por `kitBundleId`, e o estoque baixa item a item.

### GET /estoque/kit-templates · GET /estoque/kit-templates/{id} — Permissão: ESTOQUE_PRODUCT_READ

### POST /estoque/kit-templates · PUT /estoque/kit-templates/{id} — Permissão: ESTOQUE_KIT_TEMPLATE_MANAGE

```json
{
  "name": "Kit Mahal",              // único, sem caixa
  "description": "Monte o seu kit",
  "imageUrl": null,
  "discountPercent": 10,            // 0 ≤ x < 100
  "active": true,                   // default true
  "visibleInPos": true,             // default true
  "visibleInMarketplace": true,     // default true
  "steps": [
    { "name": "Bag",      "displayOrder": 0, "categoryId": 1, "required": true,  "maxItems": 1 },
    { "name": "Seda",     "displayOrder": 1, "categoryId": 2, "required": true,  "maxItems": 2 },
    { "name": "Piteira",  "displayOrder": 2, "categoryId": 3, "required": false, "maxItems": 1 },
    { "name": "Tubeck",   "displayOrder": 3, "categoryId": 4, "required": false, "maxItems": 1 },
    { "name": "Tesoura",  "displayOrder": 4, "categoryId": 5, "required": false, "maxItems": 1 },
    { "name": "Cuia",     "displayOrder": 5, "categoryId": 6, "required": false, "maxItems": 1 },
    { "name": "Isqueiro", "displayOrder": 6, "categoryId": 7, "required": true,  "maxItems": 1 }
  ]
}
// 201/200 → KitTemplateResponse (com ids dos passos) · 404 CATEGORY_NOT_FOUND · 409 DUPLICATE_KIT_TEMPLATE_NAME
```

`PUT` substitui o modelo inteiro: passo **com** `id` é atualizado no lugar, passo sem `id` é criado, passo ausente é removido. Mantenha o `id` dos passos — o carrinho guarda o passo de cada item, e o checkout recota por ele.

### DELETE /estoque/kit-templates/{id} — Permissão: ESTOQUE_KIT_TEMPLATE_MANAGE

`204`. Não desfaz venda nenhuma; kit que estava em carrinho passa a ser recusado no checkout (`KIT_NOT_AVAILABLE`).

### GET /shop/kits · GET /shop/kits/{id} — **Público**

Só kits ativos e com `visibleInMarketplace`. Inativo responde 404 `KIT_TEMPLATE_NOT_FOUND`.

### GET /shop/kits/{id}/steps/{stepId}/options — **Público**

```json
// 200 → [{ "sku": "SEDA-G-MENTA", "productSku": "SEDA-G", "name": "Seda Sabores",
//          "attributes": [...], "price": 7.00, "imageUrl": null, "available": true }]
```

`sku` é o que vai na escolha. `available` = saldo no depósito padrão do marketplace.

### POST /shop/kits/quote — **Público** · POST /pdv/kits/quote — Permissão: PDV_READ

```json
{ "templateId": 7, "picks": [ { "stepId": 10, "sku": "BAG-01" }, { "stepId": 20, "sku": "SEDA-01" } ] }
// 200 → { "subtotal": 50.00, "discount": 5.00, "total": 45.00,
//         "lines": [{ "sku": "BAG-01", "unitPrice": 40.00, "discountAmount": 4.00, "netAmount": 36.00, ... }] }
// 422 → code KIT_* (ver tabela de error codes)
```

O desconto é rateado por linha ao centavo (`DiscountProration`): a soma dos `discountAmount` é exatamente `discount`.

### POST /shop/cart/kits — Permissão: SHOP_CART_OWN

Mesmo corpo do quote. `201 → ShopCartResponse`. Cada chamada cria um pacote novo (`kitBundleId`). O carrinho passa a trazer `kitBundleId`, `kitTemplateId`, `kitStepId` e `discountAmount` por item, e `discountTotal` no topo; **`total` agora é líquido** (soma dos subtotais − `discountTotal`). O `POST /shop/checkout` recota cada pacote e grava o desconto de cada linha em `OrderItem.discountAmount`; pacote que não fecha mais recusa o checkout inteiro com 422.

### DELETE /shop/cart/kits/{bundleId} — Permissão: SHOP_CART_OWN

`204`. Item de kit não sai por `DELETE /shop/cart/items/{sku}` (essa rota só mexe em linha avulsa).

### GET /pdv/kits · GET /pdv/kits/{id}/steps/{stepId}/options?warehouseCode= — Permissão: PDV_READ

Kits com `visibleInPos`. Sem `warehouseCode`, `available` vem `null`.

### POST /pdv/comandas/{id}/kits — Permissão: PDV_COMANDA_MANAGE

Mesmo corpo do quote. `201 → ComandaResponse`. Uma linha por item, preço cheio em `unitPrice` e a parte do kit em `kitDiscountAmount`; `runningTotal` já é líquido. Estoque sai agora (SAIDA por item). No fechamento, o desconto do kit **soma** ao desconto de conta em cada `OrderItem.discountAmount`, o desconto de conta é rateado sobre o líquido do kit, e o desconto do kit **não conta** para o teto `pdv.sale.max-discount-percent`.

### DELETE /pdv/comandas/{id}/kits/{bundleId} — Permissão: PDV_COMANDA_MANAGE

Remove o pacote inteiro e devolve o estoque (ENTRADA por item). `DELETE /pdv/comandas/{id}/items/{itemId}` numa linha de kit responde 409 `KIT_ITEM_REMOVAL_NOT_ALLOWED`.

---

## Compras — `/compras`

### GET /compras/suppliers — Permissão: COMPRAS_READ

Lista fornecedores paginados (`page` ≥ 0, `size` entre 1 e 100 — default 0/20). Retorna
`PageResult<SupplierResponseDTO>` — até COM-C002 devolvia o record de domínio direto, o único ponto
da API assim.

```json
// SupplierResponseDTO
{
  "id": 12,
  "legalName": "Distribuidora Zomo LTDA",
  "taxId": "12345678000199",       // SÓ DÍGITOS — é como o XML da NF-e traz o emitente
  "email": "contato@zomo.com.br",  // pode ser null
  "active": true
}
```

### GET /compras/suppliers/{id} — Permissão: COMPRAS_READ

```
// Response 200 → SupplierResponseDTO
// 404 SUPPLIER_NOT_FOUND
```

### POST /compras/suppliers — Permissão: COMPRAS_SUPPLIER_MANAGE

Cadastra um fornecedor (COM-F001).

```json
{
  "legalName": "Distribuidora Zomo LTDA",  // obrigatório, máx. 150
  "taxId": "12.345.678/0001-99",           // obrigatório — com ou sem máscara
  "email": "contato@zomo.com.br"           // opcional, máx. 150
}
// Response 201 → SupplierResponseDTO
// 400 VALIDATION_ERROR — razão social ausente, ou CNPJ/CPF com número de dígitos inválido
// 409 SUPPLIER_TAX_ID_ALREADY_EXISTS
```

**Destrava uma feature já entregue.** A importação de NF-e por XML responde
`404 SUPPLIER_NOT_FOUND_BY_TAX_ID` quando o CNPJ do emitente não está cadastrado — decisão
deliberada, porque `taxId` é dado de compliance e não se cria fornecedor por dedução —, e até aqui
não havia nenhum caminho pela UI para cadastrá-lo: o único jeito era `INSERT` direto no banco.

**`taxId` é gravado só com dígitos, e a duplicidade é conferida sobre o valor normalizado.** Não é
cosmético: `findByTaxId` é comparação exata de string e é ela que a importação usa para achar o
emitente, que chega do XML **sem máscara**. Aceitar `12.345.678/0001-99` e `12345678000199` como
valores distintos criaria dois fornecedores para o mesmo CNPJ, com a `uk_supplier_tax_id` sem
enxergar a duplicidade.

CPF de 11 dígitos é aceito — produtor rural que emite nota é pessoa física. **Sem** validação de
dígito verificador, de propósito: a nota que traz esse número já foi validada pela SEFAZ, e reprovar
aqui um CNPJ que o fisco aceitou travaria o recebimento por causa de uma regra nossa.

### PATCH /compras/suppliers/{id} — Permissão: COMPRAS_SUPPLIER_MANAGE

```json
{ "legalName": "Distribuidora Zomo ME", "email": "compras@zomo.com.br" }  // campo ausente mantém
// Response 200 → SupplierResponseDTO
// 404 SUPPLIER_NOT_FOUND
```

**`taxId` não é editável**, pelo mesmo motivo que o SKU do produto também ficou fora do PATCH: é a
chave pela qual a importação de NF-e encontra o fornecedor, e trocá-lo faria os recebimentos já
registrados apontarem para um CNPJ que nunca os emitiu. Fornecedor com CNPJ errado se resolve
criando o certo e desativando o outro.

### PATCH /compras/suppliers/{id}/active — Permissão: COMPRAS_SUPPLIER_MANAGE

```json
{ "active": false }   // obrigatório
// Response 200 → SupplierResponseDTO
// 400 VALIDATION_ERROR (campo ausente) / 404 SUPPLIER_NOT_FOUND
```

Endpoint próprio, e não um campo do PATCH acima, pelo mesmo motivo de
`PATCH /estoque/products/{sku}/active` (EST-F018): desativar tem efeito operacional e merece evento
de auditoria distinto de uma correção de nome. Fornecedor inativo sai da escolha de um recebimento
novo, mas continua resolvendo os recebimentos já registrados — desativar não apaga histórico.

### POST /compras/goods-receipts — Permissão: COMPRAS_RECEIPT_MANAGE

```json
{
  "supplierId": 1,               // obrigatório
  "warehouseCode": "LOJA-01",    // obrigatório
  "items": [                      // obrigatório, não vazio
    { "sku": "NARG-001", "quantity": 12.000 }  // quantity > 0
  ]
}
// Response 201 → GoodsReceiptResponseDTO
// 404 SUPPLIER_NOT_FOUND / WAREHOUSE_NOT_FOUND / 400 VALIDATION_ERROR
```

Registra o recebimento e **dá entrada automática no estoque na mesma transação**: cada item gera
um `StockMovement` de `ENTRADA` via `EstoqueUseCase.adjustStock`, atualizando o `StockBalance`.
`username` vem do JWT, nunca do corpo.

```json
// GoodsReceiptResponseDTO
{
  "id": 1,
  "supplierId": 1,
  "warehouseCode": "LOJA-01",
  "username": "admin",
  "receivedAt": "2026-07-23T14:02:11Z",
  "items": [ { "sku": "NARG-001", "quantity": 12.000 } ]
}
```

### POST /compras/goods-receipts/nfe-preview — Permissão: COMPRAS_RECEIPT_MANAGE

EST-F005: primeira fase da importação de NF-e. Upload `multipart/form-data`, campo `file` (o XML
da NF-e). Casa o fornecedor pelo CNPJ do emitente e cada item pelo EAN (`cEAN`) contra
`Product.barcode` — **nada é persistido em `GoodsReceipt` ainda**. `400 MALFORMED_NFE_XML` (XML
malformado ou rejeitado pelo hardening contra XXE); `404 SUPPLIER_NOT_FOUND_BY_TAX_ID` (nenhum
fornecedor cadastrado com aquele CNPJ — sem criação automática, de propósito).

```json
// Response 200 → NfeImportResponseDTO
{
  "id": 1,
  "supplierId": 7,
  "emitterCnpj": "12345678000199",
  "warehouseCode": null,
  "status": "PREVIEWED",
  "goodsReceiptId": null,
  "lines": [
    {
      "id": 10, "itemNumber": 1, "supplierProductCode": "FORN-001",
      "ean": "7891234567890", "description": "Essência Menta 50g",
      "quantity": 10.000, "unitPrice": 12.50,
      "lotCode": "L2026A", "expiryDate": "2027-06-01",
      "matchStatus": "MATCHED", "matchedSku": "ESS-MENTA-50"
    },
    {
      "id": 11, "itemNumber": 2, "supplierProductCode": "FORN-002",
      "ean": null, "description": "Carvão a granel",
      "quantity": 5.000, "unitPrice": 8.00,
      "lotCode": null, "expiryDate": null,
      "matchStatus": "UNMATCHED", "matchedSku": null
    }
  ],
  "uploadedBy": "comprador1",
  "uploadedAt": "2026-08-18T14:00:00Z",
  "confirmedAt": null
}
```

Linha sem `cEAN` (ou `cEAN = "SEM GTIN"`, comum em NF-e real de item não-branded/a granel) volta
`UNMATCHED` — resolva com um override manual em `POST .../nfe-confirm` antes de confirmar.

### POST /compras/goods-receipts/nfe-confirm — Permissão: COMPRAS_RECEIPT_MANAGE

Segunda fase: confirma um import previamente aceito, cobrindo com `overrides` toda linha que
ficou `UNMATCHED` no preview, e delega para o mesmo caminho de `POST /compras/goods-receipts`. O
estoque só é debitado/creditado aqui, nunca no preview.

```json
{
  "nfeImportId": 1,          // obrigatório — id devolvido pelo preview
  "warehouseCode": "LOJA-01", // obrigatório — a NF-e não diz o depósito de destino
  "overrides": [
    { "itemNumber": 2, "sku": "CARV-GRANEL" }
  ]
}
// Response 201 → GoodsReceiptResponseDTO (mesmo shape do POST /compras/goods-receipts)
// 400 UNMATCHED_NFE_LINE (linha UNMATCHED sem override) / VALIDATION_ERROR
// 404 NFE_IMPORT_NOT_FOUND / WAREHOUSE_NOT_FOUND
// 409 NFE_IMPORT_ALREADY_PROCESSED (import já confirmado ou rejeitado)
```

---

## PDV (Vendas Balcão) — `/pdv`

### GET /pdv/sessions — Permissão: PDV_READ

Paginado (`page` ≥ 0, `size` 1–100), **das mais recentes para as mais antigas**. A ordenação entrou
em PDV-C013: antes a consulta paginava sem `ORDER BY`, e a mesma sessão podia aparecer em duas
páginas enquanto outra sumia.

Lista sessões de caixa paginadas (`page` ≥ 0, `size` entre 1 e 100 — default 0/20). Retorna
`PageResult<CashRegisterSessionResponseDTO>` (era o record de domínio até PDV-C002).

### POST /pdv/sessions — Permissão: PDV_SESSION_MANAGE

```json
{ "openingAmount": 200.00, "warehouseCode": "LOJA-01" }
// 201 + Location → CashRegisterSessionResponseDTO
// 409 SESSION_ALREADY_OPEN / 404 WAREHOUSE_NOT_FOUND / 400 VALIDATION_ERROR
```

**Uma sessão aberta por operador**, garantida por índice parcial único no schema além da checagem
de domínio. O `warehouseCode` informado aqui é o depósito de **todas** as vendas deste caixa — ele
não vai mais no corpo da venda (PDV-C004).

### GET /pdv/sessions/current — Permissão: PDV_READ

Caixa aberto do operador autenticado. `404 NO_OPEN_SESSION`.

### GET /pdv/sessions/{id} — Permissão: PDV_READ

`404 CASH_REGISTER_SESSION_NOT_FOUND`.

### POST /pdv/sessions/{id}/movements — Permissão: PDV_SESSION_MANAGE

```json
{ "type": "SANGRIA", "amount": 150.00, "reason": "depósito no cofre" }
// 201 → CashMovementResponseDTO
// 403 SESSION_NOT_OWNED / 409 CASH_REGISTER_SESSION_CLOSED / 400 VALIDATION_ERROR
```

`type ∈ {SANGRIA, SUPRIMENTO}`. `amount` é **sempre positivo** — o sentido vem do `type`, e a
resposta traz `signedAmount` com o efeito no caixa. `reason` é obrigatório: sangria sem motivo
registrado é indistinguível de desvio.

Exige sessão aberta **e do próprio operador**.

### GET /pdv/sessions/{id}/movements — Permissão: PDV_READ

`PageResult<CashMovementResponseDTO>` dos movimentos da sessão, na ordem em que aconteceram
(`id` crescente). Parâmetros `page` (≥ 0, default 0) e `size` (1–100, default 50); fora da faixa é
`400 VALIDATION_ERROR`.

> **Contrato alterado em PDV-C012** (2026-08-30): devolvia a lista na raiz do corpo e passa a
> devolver `PageResult` — os itens saíram da raiz para `content`.

### POST /pdv/sessions/{id}/activities — Permissão: PDV_SALE_MANAGE

PDV-F047 — o que o operador fez no turno além de vender. Não entra em nenhum cálculo de gaveta.

```json
{ "type": "TROCAR_DINHEIRO", "note": "Troquei 2 notas de 100 no mercado" }
// 201 → { "id": 7, "type": "TROCAR_DINHEIRO", "note": "Troquei 2 notas de 100 no mercado",
//         "username": "caixa1", "createdAt": "2026-10-13T15:02:00Z" }
// 400 (OUTRO sem note, note > 280) / 403 SESSION_NOT_OWNED / 404 CASH_REGISTER_SESSION_NOT_FOUND
// 409 CASH_REGISTER_SESSION_CLOSED
```

`type ∈ {VARRER_LOJA, PASSAR_PANO, TROCAR_DINHEIRO, REPOSICAO, LIMPEZA_BANHEIRO, OUTRO}`; `OUTRO`
exige `note`. `username` vem do token. Só na sessão **aberta** do próprio operador — com
`PDV_SESSION_CLOSE_ANY` (gerente), em qualquer uma. Publica `CASH_SESSION_ACTIVITY_REGISTERED`.

### GET /pdv/sessions/{id}/activities — Permissão: PDV_READ ou ORDER_READ

Lista as atividades da sessão, **mais recentes primeiro**, sem paginação (um turno tem dezenas).

### GET /pdv/sessions/{id}/payment-totals — Permissão: PDV_READ

Totais da sessão por forma de pagamento. As quatro formas (`DINHEIRO`, `DEBITO`, `CREDITO`, `PIX`)
aparecem sempre, mesmo zeradas. Só pagamento `CAPTURED` conta — `CORRECTED` (PDV-F030) e
`ON_ACCOUNT` (CRM-F010) ficam fora.

`refundedAmount` (PED-F004) soma os estornos feitos **nesta** sessão — o caixa aberto de quem estornou,
mesmo que o pedido seja de outra. Estorno sem sessão registrada (anterior a PED-F004, ou feito por
quem não tinha caixa aberto) conta na sessão do pedido.

```json
[ { "method": "DINHEIRO", "amount": 300.00, "refundedAmount": 0.00, "changeAmount": 12.00,
    "receivableReceived": 50.00, "netAmount": 338.00 } ]
```

| Campo | Descrição |
|---|---|
| `amount` | Bruto das vendas `CAPTURED` |
| `refundedAmount` / `changeAmount` | Estornos e troco (troco só em `DINHEIRO`) — PDV-F026 |
| `receivableReceived` | **CRM-F010** — quitação de marcado recebida nesta sessão neste método, já líquida do troco. Separado de `amount` porque não é venda. A quitação **não** é `CashMovement` (que contaria duas vezes) |
| `netAmount` | `amount + receivableReceived − refundedAmount − changeAmount`. Em `DINHEIRO`, é o que entra no esperado do fechamento |

`MARCADO` nunca aparece aqui: é dinheiro que não entrou. `404` se a sessão não existe.

### GET /pdv/sessions/{id}/summary — Permissão: PDV_READ

PDV-F038 — o total vendido do caixa, para a tela de fechamento (prévia) e para o relatório depois.

```json
{ "totals": [ /* o mesmo de /payment-totals */ ],
  "totalReceived": 1250.00,
  "totalOnAccount": 90.00,
  "receivableCashReceived": 50.00,
  "receivableReversed": 0.00 }
```

`totalReceived` é a soma dos `netAmount` de todas as formas. `totalOnAccount` é o `MARCADO` vendido na
sessão (linhas `ON_ACCOUNT`), à parte e fora do total. `404` se a sessão não existe.

V173 (caixa 62), para a tela de fechamento separar o que é dinheiro de gaveta:

| Campo | Descrição |
|---|---|
| `receivableCashReceived` | Quitações de marcado recebidas em `DINHEIRO` nesta sessão — o mesmo que `totals[DINHEIRO].receivableReceived`, já dentro do esperado |
| `receivableReversed` | Quitações lançadas nesta sessão e estornadas depois, todos os métodos. Fora do esperado e de `totalReceived` |

Lote estornado não conta em `payment-totals`, no esperado nem no teto da sangria (`receivable_payment`
com reversão em `receivable_payment_batch_reversal` fica fora das somas).

PDV-F037: a sessão (`GET /pdv/sessions/current`, `GET /pdv/sessions/{id}`) traz `horasAberto` e
`fechamentoSugerido` (aberta há 12h ou mais). É só aviso: desde então não há corte de meia-noite, e o
caixa aberto ontem continua vendendo até o dono fechar.

### GET /pdv/sessions/operators/{username}/stats — Permissão: PDV_READ

PDV-F056 — o desempenho do operador nos últimos caixas fechados, numa chamada só (a abertura do caixa
montava com a lista mais um `/summary` por sessão).

```json
// ?limit=5 (1..50, padrão 5)
{ "operator": "joana", "sessionCount": 5, "totalSold": 3120.00, "averageSold": 624.00,
  "divergenceCount": 1, "totalDifference": -2.50, "lastLeftInDrawerAmount": 100.00 }
```

`totalSold` é a soma do `totalReceived` do resumo de cada caixa. `lastLeftInDrawerAmount` é o troco
deixado no fechamento mais recente (nulo se não informado). Sem `PDV_SESSION_READ_ANY`, só o próprio
operador: outro → `403 SESSION_NOT_OWNED`.

### POST /pdv/sessions/{id}/close — Permissão: PDV_SESSION_CLOSE

```json
{ "countedAmount": 495.00, "notes": "opcional", "leftInDrawerAmount": 100.00 }
// 200 → CashRegisterSessionResponseDTO com expectedAmount, countedAmount, differenceAmount, diverges,
//       leftInDrawerAmount
// 400 LEFT_IN_DRAWER_EXCEEDS_COUNTED / 404 CASH_REGISTER_SESSION_NOT_FOUND / 409 CASH_REGISTER_SESSION_CLOSED
```

PDV-F056: `leftInDrawerAmount` (opcional) é a parte do contado que fica na gaveta como troco do próximo
turno. Não mexe no esperado nem na diferença, e não pode passar do contado.

`expectedAmount = openingAmount + vendas concluídas − sangrias + suprimentos`.

**Divergência NÃO impede o fechamento** — é registrada, exatamente como no fechamento de um balanço
de inventário. `differenceAmount` negativo significa falta na gaveta, e é um número legítimo.

`PDV_SESSION_CLOSE` fecha o **próprio** caixa. Fechar o de **outro** operador exige também
`PDV_SESSION_CLOSE_ANY` (PDV-C037, V145 — `ROLE_ADMIN`/`ROLE_DEV`); sem ela, `403 SESSION_NOT_OWNED`.
O fechamento trava a sessão (PDV-C035): dois fechamentos simultâneos, um grava e o outro recebe
`409 CASH_REGISTER_SESSION_CLOSED`. O detalhe atual do esperado está no
[README do módulo](dominios/vendas-balcao/README.md).

> ⚠️ **`expectedAmount` é aproximado nesta fase.** A conferência da gaveta deveria considerar só o
> que entrou em **dinheiro**, mas `order_payment` só existe na Fatia 3 — por ora o esperado soma
> **todas** as vendas concluídas da sessão. Enquanto a loja só receber dinheiro, o número bate; na
> primeira venda no cartão ele vai acusar uma sobra que não existe fisicamente.

### GET /pdv/pending-online-orders — Permissão: PDV_READ

Pedidos `MARKETPLACE` em `AGUARDANDO_PAGAMENTO` — a lista que o caixa consulta quando o cliente
chega à loja para retirar e pagar um pedido montado no app.

### POST /pdv/sessions/{id}/orders/{orderId}/settle — Permissão: PDV_SALE_MANAGE

> **Contrato alterado em PDV-C015.** A rota **não tinha corpo** e passou a exigir `payments`, o
> mesmo shape de `POST /pdv/sessions/{id}/sales`. Ela concluía o pedido sem registrar como o
> dinheiro entrou — era o único caminho de recebimento do projeto fora do ledger de pagamento, e o
> fechamento daquele caixa acusava sobra sem dono.

Liquida no balcão um pedido feito no aplicativo: **consome a reserva** de estoque (não dá baixa
nova, que debitaria duas vezes), **registra o pagamento recebido**, vincula o pedido à sessão de
caixa e conclui, emitindo o `orderNumber`.

O `channel` **continua `MARKETPLACE`** — foi o site que gerou a venda, e é assim que ela tem que
aparecer no relatório de conversão. O que muda é o `sessionId`, que passa a apontar para o caixa que
recebeu o dinheiro.

**Valor exato, sem troco.** Justamente porque o canal continua `MARKETPLACE`, o pedido não admite
`changeAmount` (`ck_sales_order_change_amount_by_channel`) — a tela lança o que **fica na gaveta**,
não a cédula entregue. Excedente responde `400 CHANGE_NOT_SUPPORTED`.

A cobrança de gateway que o checkout deixou aberta (`PENDING`/`GATEWAY_PIX`) é **encerrada** como
`CANCELLED`: pago no balcão, nenhum webhook vai confirmá-la.

```json
{
  "payments": [                    // obrigatório, não vazio; várias linhas = pagamento dividido
    { "method": "DINHEIRO", "amount": 44.00 }
  ]
}
// Response 200 → OrderResponseDTO
// 400 INSUFFICIENT_PAYMENT (a soma não cobre o líquido)
// 400 CHANGE_NOT_SUPPORTED (a soma passa do líquido — aqui não há troco)
```

`403 SESSION_NOT_OWNED` / `404` / `409 INVALID_STATUS_TRANSITION` se o pedido não estiver aguardando
pagamento.

> **ECM-F010.** O valor exato agora é o `totalPayable` (líquido + taxa de entrega definida no aceite),
> não mais o `netAmount` — sem entrega os dois coincidem. Pedido do app com atendimento só é
> liquidado depois de **aceito**, e **no caixa que o aceitou**: `409 PEDIDO_APP_TRANSICAO_INVALIDA` /
> `409 PEDIDO_APP_OUTRO_CAIXA`. Na retirada, a liquidação fecha o atendimento (`RETIRADO`); na
> entrega, ele continua `ACEITO` até `POST /pdv/app-orders/{id}/saiu`.

### Cashback × desconto do chefe (V197/V198) — regras comuns ao balcão, à mesa e ao offline

- **Categorias fora dos benefícios** (`cashbackExcluded=true` em `/estoque/categories`; cigarros e palheiros
  marcados no backfill da V197): a linha não gera cashback (taxa 0 mesmo com taxa por SKU ou global), o saldo
  de cashback não abate o valor dela e o desconto do chefe não incide sobre ela. A marcação é carimbada na linha
  no lançamento (`order_item`/`comanda_item.benefits_excluded`) e devolvida como `items[].cashbackExcluded`
  na comanda.
- **Base elegível:** líquido das linhas fora de `cashbackExcluded`, depois de kit e promoção.
- **Desconto do chefe:** `bossDiscountPercent` inteiro de 1 a 5 (fora disso, 400). O valor em R$ continua
  rateado nas linhas e tem que bater com `percent × base elegível`, ±R$ 0,01 por linha elegível — senão
  409 `DISCOUNT_LIMIT_EXCEEDED`. Também 409 `DISCOUNT_LIMIT_EXCEEDED`: desconto concedido sem
  `bossDiscountPercent` (online), desconto numa linha fora dos benefícios, percentual acima de
  `pdv.sale.max-discount-percent` (default agora **5**). O pedido grava `bossDiscountPercent` e **não gera
  cashback** (nem na quitação de marcado, nem no retroativo).
- **Exclusividade:** `bossDiscountPercent` com `cashbackToRedeem > 0` → 409 `BENEFIT_CONFLICT`.
- **Resgate de cashback:** qualquer operador do PDV aplica (não exige permissão de desconto). Sem teto
  percentual e sem saldo mínimo: o máximo é `min(saldo disponível, base elegível)`; acima, 422
  `CASHBACK_ABOVE_CAP`. `GET /cashback/customers/{id}/redemption-quote?amount=` recebe a base elegível e
  devolve `capPercent=100`, `minimumBalance=0`; na venda o servidor recalcula a base sozinho.
  `resgateTetoPercent`/`resgateMinimoSaldo` de `/cashback/settings` ficam só por compatibilidade.

### POST /pdv/sessions/{id}/sales — Permissão: PDV_SALE_MANAGE (+ PDV_SALE_DISCOUNT se houver desconto)

> **Contrato alterado em PDV-F004 e PDV-C004.** `unitPrice` e `warehouseCode` **saíram** do request — o depósito vem da sessão de caixa. Além disso, a venda passa a exigir que a sessão pertença ao operador autenticado (`403 SESSION_NOT_OWNED`). Sobre o preço: o preço e o custo são
> resolvidos pelo servidor a partir do catálogo (`Pricing`, V63). Aceitar preço do cliente HTTP
> tornava indistinguíveis erro de digitação, desconto autorizado e fraude.

```json
{
  "customerId": 42,                // opcional — sem cliente, sem cashback
  "items": [                       // obrigatório, não vazio
    { "sku": "NARG-001", "quantity": 2.000, "discountAmount": 4.00 }
  ],
  "bossDiscountPercent": 5         // opcional, 1–5: desconto do chefe (exige PDV_SALE_DISCOUNT)
}
// Response 201 → OrderResponseDTO
// 400 INSUFFICIENT_STOCK (saldo insuficiente para algum item) / 400 VALIDATION_ERROR
// 400 RESERVED_STOCK (o físico bastaria, mas está reservado para um pedido online)
// 403 desconto > 0 sem PDV_SALE_DISCOUNT
// 404 CASH_REGISTER_SESSION_NOT_FOUND / 404 PRODUCT_NOT_FOUND
// 409 CASH_REGISTER_SESSION_CLOSED / 409 PRODUCT_NOT_PRICED / 409 DISCOUNT_LIMIT_EXCEEDED
// 409 BENEFIT_CONFLICT (desconto do chefe + resgate de cashback)
// 409 ITEM_DISCOUNT_EXCEEDS_GROSS (desconto da linha acima do bruto dela — PDV-C016; antes era um 400 genérico)
```

Registra a venda e **dá baixa automática no estoque na mesma transação**: cada item gera um
`StockMovement` de `SAIDA`. Se qualquer item não tiver saldo, a transação inteira é revertida. A
venda nasce e termina na mesma transação (`CRIADO → CONCLUIDO`), e é na conclusão que o
`orderNumber` é emitido, de sequência própria.

`quantity` > 0; `discountAmount` ≥ 0 e não pode passar do bruto do item. Desconto concedido só como
desconto do chefe (`bossDiscountPercent`, ver a seção acima); o teto é `pdv.sale.max-discount-percent`
(default **5%**, era 10%). A venda offline (`/sales/sync`) aceita `bossDiscountPercent` opcional; sem ele,
o desconto é aceito até o teto sobre a base elegível.

Produto sem preço no catálogo **recusa a venda** com `409 PRODUCT_NOT_PRICED` — preço zero e preço
desconhecido não são a mesma coisa.

> **PDV-F008 (reserva para retirada):** o request aceita `"reserveForPickup": true` (default
> `false`) — grava `RESERVADO` em vez de `CONCLUIDO`: mercadoria já baixada e pagamento já
> capturado, só a retirada fica pendente. Com `delivery` (PDV-F022, revisto em 2026-09-30):
> `ENTREGA` grava sempre `RESERVADO` e segue a esteira; `RETIRADA` grava `CONCLUIDO`, ou
> `RESERVADO` com `reserveForPickup=true`. O antigo `400` para `delivery` + `reserveForPickup=false`
> deixou de existir. Marcar como retirado depois é
> `POST /orders/{id}/status` com `{"status": "CONCLUIDO"}` — mesmo endpoint da esteira de
> fulfillment. `RESERVADO` só é alcançável a partir de venda de balcão (`CRIADO`); pedido de
> marketplace nunca alcança esse status.

```json
// OrderResponseDTO
{
  "id": 1,
  "orderNumber": "000001000",
  "channel": "BALCAO",
  "status": "CONCLUIDO",
  "customerId": 42,
  "sessionId": 1,
  "warehouseCode": "LOJA-01",
  "grossAmount": 179.80,
  "discountAmount": 4.00,
  "cashbackRedeemed": 0.00,
  "netAmount": 175.80,
  "changeAmount": null,
  "createdAt": "2026-07-28T18:40:02Z",
  "paidAt": "2026-07-28T18:40:02Z",
  "concludedAt": "2026-07-28T18:40:02Z",
  "items": [
    {
      "id": 1, "sku": "NARG-001", "quantity": 2.000,
      "unitPrice": 89.90, "discountAmount": 4.00,
      "grossAmount": 179.80, "netAmount": 175.80,
      "cashbackPercent": null, "cashbackAmount": null
    }
  ]
}
```

Custo e margem **não** são expostos aqui: são dado de gestão, e `PDV_READ` é a permissão mais
distribuída do módulo.

#### "Marcar" — venda a prazo para cliente VIP (CRM-F010)

Uma linha de `payments` com `"method": "MARCADO"` e `"dueDate": "AAAA-MM-DD"` deixa parte ou toda a
venda para o cliente pagar depois. A venda **conclui normalmente** (a mercadoria saiu); a linha fica
`ON_ACCOUNT`, fora do caixa, e nasce um marcado em `GET /receivables`. Vale também no fechamento de
mesa (`POST /pdv/comandas/{id}/close`).

```json
{ "customerId": 42, "items": [ ... ],
  "payments": [ { "method": "DINHEIRO", "amount": 50.00 },
                { "method": "MARCADO", "amount": 30.00, "dueDate": "2026-10-31" } ] }
```

| Situação | HTTP | Código |
|---|---|---|
| Operador sem `PDV_SALE_ON_ACCOUNT` | 403 | `ON_ACCOUNT_NOT_ALLOWED` |
| Venda sem `customerId` | 400 | `CUSTOMER_REQUIRED_FOR_ON_ACCOUNT` |
| Cliente sem a tag VIP | 403 | `CUSTOMER_NOT_ELIGIBLE` |
| Cliente com marcado vencido | 409 | `CUSTOMER_HAS_OVERDUE` (corpo traz `overdueBalance`) |
| Passa do limite de crédito | 409 | `CREDIT_LIMIT_EXCEEDED` (corpo traz `channel`, `limit`, `openBalance`, `available`) |
| `dueDate` ausente ou no passado | 400 | `INVALID_DUE_DATE` |
| Mais de uma linha `MARCADO` | 400 | `DUPLICATE_ON_ACCOUNT_PAYMENT` |
| `MARCADO` onde não vale (liquidação do app, correção de pagamento, quitação) | 400 | `INVALID_PAYMENT_METHOD` |

O limite checado é o do canal (CRM-F011): a venda de balcão conta contra `BALCAO`; o fechamento de
mesa e o pagamento de sessão, contra `MESA`. Se o cliente tiver teto total, o valor também tem de
caber nele. No `409`, `channel` diz qual estourou (`BALCAO`, `MESA` ou `null` = teto total) e a
mensagem também: "Limite de mesa: cabem R$ 20,00 (…)".

Para a tela checar antes de vender: `GET /crm/customers/{id}/on-account-eligibility?channel=`. Nas
respostas de venda, `paymentStatus` vem `PENDENTE` quando há linha `MARCADO`.

### GET /pdv/sales/{id} — Permissão: PDV_READ

Retorna `OrderResponseDTO`. `404 ORDER_NOT_FOUND`.

### POST /pdv/sales/{id}/receipt/email — Permissão: PDV_SALE_MANAGE

Envia o comprovante da compra (balcão ou mesa) para o e-mail do **cliente vinculado** ao pedido — só quando o operador pede; venda presencial não manda e-mail sozinha. Não aceita endereço avulso. Envio assíncrono: `202` quer dizer que saiu para o provedor.

```json
// Response 202
{ "sentTo": "jo***@gmail.com" }
```

| Erro | Quando |
|------|--------|
| 404 | Pedido não encontrado |
| 422 `RECEIPT_EMAIL_UNAVAILABLE` | Pedido cancelado, reembolsado ou sem pagamento confirmado; sem cliente vinculado ou cliente sem e-mail |

### GET /pdv/sessions/{id}/sales — Permissão: PDV_READ

`PageResult<OrderResponseDTO>` dos pedidos da sessão, do mais recente para o mais antigo
(`page` ≥ 0, `size` 1–100). `404 CASH_REGISTER_SESSION_NOT_FOUND`.

## Pedidos do app pagos no caixa (ECM-F009 · F010 · F011) — `/shop/checkout`, `/pdv/app-orders`

O cliente monta o pedido no `frontend-market` e **paga no caixa**: na retirada, crédito, débito, Pix
ou dinheiro no balcão; na entrega, Pix que o operador cobra pelo WhatsApp e confere. O pedido chega
numa fila com aviso em tempo real, o operador **aceita no próprio caixa aberto** (definindo a taxa da
entrega), separa ou despacha e recebe pela liquidação de sempre.

Configuração (`system_config`, V174):

| Chave | Padrão | Efeito |
|---|---|---|
| `shop.checkout.modo-pagamento` | `BALCAO` | `BALCAO`: sem link de gateway, pedido vai para a fila. `GATEWAY`: fluxo InfinitePay de ECM-F004 |
| `shop.pedido.hora-limite` | `22:00` | Até que horas (America/Sao_Paulo) o pedido segura o estoque sem pagamento. Depois, é cancelado pelo varredor (cron 5 min) |

> Hoje `PUT /system/config/{key}` só aceita as chaves públicas de `SystemConfigService` — estas duas
> (como `estoque.warehouse.default-code`) são trocadas direto no banco até o painel existir.

### POST /shop/checkout — Permissão: SHOP_ORDER_OWN · Rate-limited (10 / 10 min por cliente)

Corpo **opcional**; sem corpo é retirada com preferência Pix.

```json
{
  "deliveryType": "ENTREGA",            // RETIRADA (padrão) | ENTREGA
  "address": {                          // obrigatório na ENTREGA: street, number, city, state
    "street": "Rua Amando de Barros", "number": "100", "district": "Centro",
    "city": "Botucatu", "state": "SP", "zipCode": "18600-000", "complement": null, "reference": null
  },
  "method": "MOTOBOY_LOJA",             // ENTREGA: MOTOBOY_LOJA | APP_99 | UBER_FLASH (CORREIOS recusado)
  "paymentPreference": "PIX",           // PIX | CREDITO | DEBITO | DINHEIRO — ENTREGA só PIX
  "notes": "Interfone 12"               // até 500
}
// 201 → OrderResponseDTO: checkoutUrl null (modo BALCAO), delivery.fee 0 na entrega,
//       atendimento { status: "PENDENTE", tipo, preferenciaPagamento, prazo, ... }
// 400 INVALID_DELIVERY (entrega sem endereço/método, Correios, entrega com pagamento que não seja Pix)
// 429 RATE_LIMIT_EXCEEDED
```

Taxa enviada pelo cliente é ignorada — quem define é o caixa. A reserva de estoque vale até o
`prazo` + 30 min.

### GET /shop/orders · GET /shop/orders/{id} — Permissão: SHOP_ORDER_OWN

Cada pedido do app traz `atendimento` (sem `sessionId`/`atendidoPor`): `status`, `tipo`,
`preferenciaPagamento`, `observacao`, `prazo`, `motivo` e os instantes `criadoEm`, `aceitoEm`,
`prontoEm`, `saiuEm`, `concluidoEm`, `encerradoEm`. `totalPayable` já inclui a taxa depois do aceite.
O pagamento confirmado aparece como `status: "CONCLUIDO"` do pedido.

ECM-F013: `atendimento.mensagem` é o texto da etapa (o mesmo do e-mail e da notificação), e
`atendimento.pixChave` traz a chave Pix da loja **só** na entrega aceita que ainda falta pagar. O link
da corrida vem em `delivery.trackingUrl` depois da saída. Cada etapa também vira notificação
`PEDIDO_CLIENTE` para a conta do cliente (`GET /notifications`, e pelo `GET /notifications/stream` se
o app estiver aberto), com `targetUrl` `/pedidos/{id}`: aceite, separado, saiu, entregue, recusa,
cancelamento/expiração e "pagamento confirmado" na liquidação.

### GET /shop/store-status — **Público** (ECM-F013)

O que o app consulta antes do checkout, da configuração da Central de Pedidos:

```json
{ "aberto": true, "appRecebendo": true, "entregaHabilitada": true, "retiradaHabilitada": true,
  "tempoPreparoMin": 20, "tempoEntregaMin": 40, "pedidoMinimo": 30.00, "taxaFixa": 8.00,
  "bairros": [ { "nome": "Centro", "taxa": 5.00 } ] }
```

`aberto` = app recebendo **e** dentro do horário. O checkout recusa com `409 LOJA_FECHADA`,
`MODALIDADE_INDISPONIVEL`, `PEDIDO_MINIMO` (só entrega, contra o `netAmount`) ou `FORA_DA_AREA`
(com bairros listados, o `district` do endereço tem de estar entre eles, sem diferença de acento ou
caixa). A taxa definitiva continua sendo a que a loja informa no aceite. O catálogo público
(`/shop/catalog`) passou a esconder produto com `visibleInMarketplace = false`.

Etapas do atendimento:

```
retirada: PENDENTE → ACEITO → PRONTO → RETIRADO (na liquidação)
entrega:  PENDENTE → ACEITO (taxa) → [liquidação do Pix] → SAIU_PARA_ENTREGA → ENTREGUE
finais:   RECUSADO (loja) · CANCELADO (cliente, POST /shop/orders/{id}/cancel) · EXPIRADO (prazo)
```

### GET /pdv/app-orders — Permissão: PDV_READ

`?status=PENDENTE,ACEITO&sessionId=&page=&size=`. Sem `status`: `PENDENTE`, `ACEITO`, `PRONTO`,
`SAIU_PARA_ENTREGA`. Do mais antigo ao mais novo. `PageResult<PedidoAppResponse>`:

```json
{
  "pedido": { /* OrderResponseDTO com items, delivery, totalPayable e atendimento (com sessionId/atendidoPor) */ },
  "atendimento": { "status": "PENDENTE", "tipo": "ENTREGA", "preferenciaPagamento": "PIX", "prazo": "2026-10-24T01:00:00Z" },
  "clienteId": 42, "clienteNome": "Maria", "clienteContato": "14999990000", "clienteEmail": "maria@x.com"
}
```

Aviso em tempo real: notificação `PEDIDO_APP` pelo SSE de `/notifications/stream` (para quem tem
`PDV_SALE_MANAGE`), no pedido novo e quando o cliente cancela um pedido já aceito. A tela relê a
fila ao receber.

### GET /pdv/sessions/{id}/app-orders — Permissão: PDV_READ

Os pedidos do app que **este caixa** atende (aceitos ou assumidos por ele), em andamento.

### GET /pdv/app-orders/{orderId} — Permissão: PDV_READ

`PedidoAppResponse`. `404 PEDIDO_APP_NOT_FOUND`.

### POST /pdv/app-orders/{orderId}/aceitar — Permissão: PDV_SALE_MANAGE

```json
{ "sessionId": 42, "deliveryFee": 8.00 }   // deliveryFee obrigatória na ENTREGA (0 vale), proibida na RETIRADA
```

Exige o **próprio** caixa aberto. A taxa entra em `delivery.fee`/`totalPayable` e o cliente recebe
e-mail com o total. `400 INVALID_DELIVERY` · `403 SESSION_NOT_OWNED` · `409 CASH_REGISTER_SESSION_CLOSED`
· `409 PEDIDO_APP_TRANSICAO_INVALIDA` (não está `PENDENTE`).

### POST /pdv/app-orders/{orderId}/assumir — Permissão: PDV_SALE_MANAGE

`{ "sessionId": 43 }`. Passa um pedido `ACEITO`/`PRONTO` para o próprio caixa — só quando o caixa
que aceitou já fechou (ou é do mesmo operador). `409 PEDIDO_APP_OUTRO_CAIXA`.

### POST /pdv/app-orders/{orderId}/recusar — Permissão: PDV_SALE_MANAGE

`{ "motivo": "Essência Menta acabou" }` (até 255). Cancela o pedido e devolve a reserva; vale até o
pagamento. O cliente recebe e-mail com o motivo. Pedido já aceito exige ser o dono daquele caixa.

### POST /pdv/app-orders/{orderId}/pronto · /saiu · /entregue — Permissão: PDV_SALE_MANAGE

`pronto` (sem corpo, dono do caixa): retirada separada; ou, desde o ECM-F013, entrega **já liquidada**
separada esperando o entregador (`409 PEDIDO_APP_NAO_PAGO` antes do pagamento). `saiu` (dono do caixa):
entrega **já liquidada**, a partir de `ACEITO` ou `PRONTO` (`409 PEDIDO_APP_NAO_PAGO` antes disso). Corpo
opcional `{ "linkViagem": "https://…" }` (até 500, só http/https, senão `400 INVALID_TRACKING_URL`):
gravado em `delivery.trackingUrl` e mandado ao cliente. `entregue`: fecha a entrega — não exige caixa
aberto (o motoboy pode voltar depois do fechamento). Cada etapa vira e-mail e notificação ao cliente.

ECM-F013: o `atendimento` da fila traz `mensagem` (o texto que o cliente recebeu na etapa, útil para a
mensagem pronta do WhatsApp) e, na entrega `PENDENTE`, `taxaSugerida` (a taxa do bairro na Central de
Pedidos, ou a fixa) para pré-preencher o aceite.

O pagamento é a liquidação de sempre: `POST /pdv/sessions/{id}/orders/{orderId}/settle` com o valor
exato de `totalPayable`.

## Comanda de mesa (PDV-F009) — `/pdv/comandas`

Pedidos incrementais numa sessão de caixa aberta por horas — o caso do lounge de narguilé, distinto
da venda pontual de `POST /pdv/sessions/{id}/sales`. **A baixa de estoque acontece a cada item
lançado**, não no fechamento — ver a nota de limitação conhecida no README do módulo.

### POST /pdv/comandas?sessionId= — Permissão: PDV_COMANDA_MANAGE

`tableOrCustomerLabel` é obrigatório e tem no máximo **100 caracteres** (PDV-C011) — acima disso é
`400`, não o `500` que a violação da coluna produzia antes.

```json
{ "tableOrCustomerLabel": "Mesa 4" }
```
`201` com `ComandaResponseDTO`, status `ABERTA`. `403 SESSION_NOT_OWNED`; `404 CASH_REGISTER_SESSION_NOT_FOUND`;
`409 CASH_REGISTER_SESSION_CLOSED`.

### POST /pdv/comandas/{id}/items — Permissão: PDV_COMANDA_MANAGE

```json
{ "sku": "ESS-MENTA-50", "quantity": 1 }
```
Preço e custo vêm do catálogo, igual à venda de balcão. `201` com a comanda atualizada
(`runningTotal` recalculado). `400 INSUFFICIENT_STOCK`; `400 RESERVED_STOCK`; `403 SESSION_NOT_OWNED`;
`404 COMANDA_NOT_FOUND`/`PRODUCT_NOT_FOUND`; `409 COMANDA_NOT_OPEN`/`PRODUCT_NOT_PRICED`.

### DELETE /pdv/comandas/{id}/items/{itemId} — Permissão: PDV_COMANDA_MANAGE

Remove uma linha da comanda aberta e devolve ao estoque o que ela debitou (`ENTRADA`), mantendo a
mesa aberta (PDV-F012). Devolve a `ComandaResponseDTO` atualizada.

**As linhas `TROCA` penduradas nesta saem junto** — são cortesia e não existem sem o consumo livre
que as originou. Já um `SABOR_EXTRA` pendurado **barra** a remoção: é linha própria e pode estar
sendo cobrada, e apagá-la em cascata tiraria valor da conta sem o operador pedir.

| Erro | HTTP | Código |
|---|---|---|
| Linha inexistente, ou de outra comanda | 404 | `COMANDA_ITEM_NOT_FOUND` |
| Há `SABOR_EXTRA` pendurado na linha | 409 | `LINKED_ITEM_IS_CHARGED` |
| Comanda já fechada ou cancelada | 409 | `COMANDA_NOT_OPEN` |
| Linha já cobrada num fechamento parcial (PDV-C023) — está num pedido pago; desfazer é reembolso | 400 | `ITEM_NOT_OPEN_IN_COMANDA` |

Removido um `ROSH_EXTRA` (PDV-C027), o grupo do narguilé se acerta como num recolhimento: se a sessão
e os roshs que sobraram estão todos recolhidos, os utensílios voltam; se o narguilé ficou livre, o
próximo rosh da fila já pago entra no preparo.

Reusa `PDV_COMANDA_MANAGE` sem permissão nova: quem já pode cancelar a mesa inteira não precisa de
alçada maior para remover uma linha dela.

### GET /pdv/comandas/{id} — Permissão: PDV_READ ou ORDER_READ

`ComandaResponseDTO` em **qualquer status** (PDV-F029), com os itens lançados, o `runningTotal`, os
campos do histórico (ver `GET /pdv/comandas/history`) e `orders[]` — os pedidos que a mesa gerou,
inclusive os parciais, cada um com os pagamentos:

```json
"orders": [ { "id": 500, "orderNumber": "000001000", "closedAt": "2026-10-01T01:30:00Z",
              "totalPayable": 27.50, "status": "CONCLUIDO", "payments": [ { "method": "DINHEIRO", "...": "..." } ] } ]
```
`404 COMANDA_NOT_FOUND`.

### GET /pdv/comandas/history — Permissão: PDV_READ ou ORDER_READ

`PageResult<ComandaResponseDTO>` das mesas **encerradas** (`FECHADA` e `CANCELADA`), da mais recente
para a mais antiga por `closedAt` (PDV-F029).

| Parâmetro | Descrição |
|---|---|
| `from`, `to` | ISO-8601, recortam pelo **encerramento** (`closedAt`). Cada um opcional |
| `status` | `FECHADA` ou `CANCELADA`; sem ele, as duas. `ABERTA` é `400` |
| `customerId`, `openedBy`, `closedBy`, `warehouseCode` | igualdade |
| `tableLabel` | compara sem caixa e sem espaços nas pontas ("Mesa 4" = " mesa 4 ") |
| `boughtInStore` | `true`/`false`: só as mesas que responderam isso a "comprou na loja?" (PDV-F036). Sem ele, todas, inclusive as não respondidas |
| `page`, `size` | ≥ 0 / 1–100, default 0 / 50 |

Campos que o DTO ganhou (também no detalhe):

| Campo | Descrição |
|---|---|
| `closedBy` | Quem fechou, finalizou ou cancelou. `system` na varredura automática |
| `durationMinutes` | `closedAt − openedAt`; nulo em mesa aberta |
| `cancelReason` | Motivo do cancelamento. Junção grava "Juntada à comanda #X"; varredura, "Mesa vazia esquecida (varredura automática)" |
| `orderIds` | Todos os pedidos MESA da comanda, inclusive os parciais |
| `totalPaid` | Σ `totalPayable` dos pedidos **não reembolsados** |
| `serviceFeeTotal`, `discountTotal` | Σ taxa de serviço e desconto dos mesmos pedidos |
| `courtesyTotal` | Σ quantidade × **custo** das linhas de cortesia. A cortesia é gravada a preço zero e o preço de venda não fica guardado |
| `sessionsCount` | Linhas `SESSAO` da comanda |
| `boughtInStore`, `boughtInStoreBy`, `boughtInStoreAt` | PDV-F036 — resposta a "comprou na loja?", quem respondeu e quando. `boughtInStore` nulo = não respondido |

Só no detalhe (`GET /pdv/comandas/{id}`), PDV-F035:

| Campo | Descrição |
|---|---|
| `sessions[]` | A linha do tempo de cada linha `SESSAO`/`ROSH_EXTRA`: `itemId`, `mode`, `linkedItemId`, `productName`, `pagarNoFinal`, `status`, `desistida` (recolhida sem entrega), `esperouPor` (`PAGAMENTO`, `FILA` ou nulo), os instantes `lancadaEm`, `pagaEm` (conclusão do pedido que cobrou a linha), `inicioEm`, `entregueEm`, `recolhidaEm` e as durações em minutos `esperaMin` (lançada → início), `preparoMin` (início → entregue, ou → recolhida se desistida), `naMesaMin` (entregue → recolhida), `totalMin` (lançada → recolhida). Fase que não terminou vem nula |
| `aberturaAtePrimeiraSessaoMin` | Abertura da mesa → 1ª sessão lançada |
| `ultimoRecolhimentoAteEncerramentoMin` | Último recolhimento → encerramento. Nulo com mesa aberta ou sessão no salão |

### GET /pdv/comandas/analytics — Permissão: PDV_READ ou ORDER_READ

Indicadores das mesas **FECHADAS** com encerramento entre `from` e `to` (obrigatórios, ISO-8601,
máximo **366 dias**), opcionalmente por `warehouseCode` (PDV-F029).

```json
{
  "mesas": 42, "ticketMedio": 118.50, "permanenciaMediaMin": 96,
  "receitaTotal": 4977.00, "taxaServicoTotal": 402.30, "descontoTotal": 35.00,
  "sessoesNarguile": { "quantidade": 61, "receita": 2135.00, "esperaMediaMin": 4, "preparoMedioMin": 7,
                       "naMesaMediaMin": 58, "pagasNoFinal": 3, "desistidas": 1 },
  "compraNaLoja": { "mesasComSessao": 38, "respondidas": 30, "compraram": 9, "taxaConversao": 30.00 },
  "porAtendente": [ { "username": "ana", "mesas": 20, "receita": 2400.00 } ],
  "porMesa":      [ { "tableLabel": "Mesa 4", "mesas": 7, "receita": 910.00, "permanenciaMediaMin": 110 } ],
  "porHora":      [ { "hora": 21, "mesasAbertas": 9, "receita": 1100.00 } ]
}
```

`receita` é o `totalPayable` dos pedidos não reembolsados (inclui a taxa de serviço). `porAtendente`
usa quem **abriu** a mesa; `porMesa` agrupa pelo rótulo sem caixa e sem espaços (exibe o primeiro
visto); `porHora` usa a hora de **abertura** em America/Sao_Paulo. `porAtendente` e `porMesa` vêm
por receita decrescente; `porHora`, por hora. Sem `from`/`to`, invertido ou acima de 366 dias:
`400`.

PDV-F035: as médias de `sessoesNarguile` são sobre as linhas `SESSAO` que passaram pela fase (nulas
sem nenhuma); `esperaMediaMin` ignora as pagas no final, que não esperam. PDV-F036: `compraNaLoja`
conta só mesas com sessão, e `taxaConversao` (percentual, duas casas) é `compraram / respondidas` —
"não respondido" não entra; nula sem nenhuma resposta.

### PUT /pdv/comandas/{id}/store-purchase — Permissão: PDV_COMANDA_MANAGE

PDV-F036 — `{ "boughtInStore": true, "orderId": 1234 }`. Registra se o cliente da mesa comprou algo na
loja. Uma resposta por mesa, em **qualquer status** (o front pergunta ao recolher a última sessão ou ao
encerrar, e corrige pelo histórico); responder de novo sobrescreve. Com `orderId` (opcional), liga a
venda à mesa (`comanda_compra_loja`, várias por mesa; repetir não duplica) e a resposta vale "comprou";
a venda aparece em `comprasLoja` no QR. `204`; `400` sem `boughtInStore` nem `orderId`;
`404 COMANDA_NOT_FOUND` / `ORDER_NOT_FOUND`. Evento `COMANDA_STORE_PURCHASE_RECORDED` (com `orderId`).

### POST /pdv/comandas/{id}/compra-na-loja — Permissão: PDV_COMANDA_MANAGE

PDV-F060 — a compra na loja de quem tem sessão **paga no final** em aberto entra na conta da mesa em vez
de ser cobrada no caixa. Corpo: os itens do `SaleRequest` do caixa.

```json
{ "customerId": 5,
  "items": [ { "sku": "AGUA-500", "quantity": 2 },
             { "sku": "ISQ-01", "quantity": 1, "note": "azul", "discountAmount": 1.5 } ] }
```

Cada item vira uma linha `NORMAL` com `compraNaLoja: true`, preço resolvido pelo servidor e o
`discountAmount` na linha (`storeDiscountAmount`), com as regras e o teto do caixa; desconto acima de zero
exige `PDV_SALE_DISCOUNT`. Baixa o estoque na hora (unidade inteira, depósito da comanda) e marca a mesa
como "comprou na loja" (PDV-F036). `customerId` é aceito, mas a mesa mantém o cliente dela. Não entra no
caixa até ser cobrada: no `POST …/close` parcial com `itemIds` = sessão + roshs + estas linhas, ou no
fechamento total. **As linhas `compraNaLoja` nunca entram na base da taxa de serviço.** `DELETE
…/items/{itemId}` devolve o estoque. **201** com o `ComandaResponseDTO`. Evento
`COMANDA_STORE_PURCHASE_RECORDED` com `{comandaId, boughtInStore: true, naContaDaMesa: true, skus}`.

| Erro | HTTP | Código |
|---|---|---|
| Sem itens / desconto maior que o item | 400 | validação / `ITEM_DISCOUNT_EXCEEDS_GROSS` |
| Desconto sem `PDV_SALE_DISCOUNT` | 403 | — |
| Comanda ou produto inexistente | 404 | `COMANDA_NOT_FOUND` / produto |
| Comanda fechada/cancelada | 409 | `COMANDA_NOT_OPEN` |
| Mesa sem sessão paga no final em aberto | 409 | `NO_PAY_LATER_SESSION` |
| Desconto acima do teto | 409 | `DISCOUNT_LIMIT_EXCEEDED` |

### GET /pdv/comandas — Permissão: PDV_READ

`PageResult<ComandaResponseDTO>` das comandas `ABERTA` — as "mesas ocupadas".

| Parâmetro | Obrigatório | Descrição |
|---|---|---|
| `sessionId` | não | Restringe a um caixa. **Sem ele a listagem é da loja inteira** (PDV-C007) |
| `warehouseCode` | não | Restringe a um depósito |
| `page` | não | ≥ 0, default 0 |
| `size` | não | 1–100, default 50 |

`sessionId` era obrigatório, e era isso que obrigava o cliente a listar as sessões, filtrar as
`OPEN` e disparar **uma chamada por sessão** para remontar o salão — a decisão do dono é *caixa por
atendente, mesas compartilhadas*. Não há filtro por status da sessão de caixa porque não é preciso:
desde PDV-C005 o caixa não fecha com mesa aberta, então comanda `ABERTA` já implica sessão `OPEN`.
Continua **sem checagem de posse**.

> **Contrato alterado em PDV-C007/C012** (2026-08-30): devolvia a lista na raiz do corpo e passa a
> devolver `PageResult` — os itens saíram da raiz para `content`. `size` fora da faixa é
> `400 VALIDATION_ERROR`.

### GET /pdv/comandas/service-fee — Permissão: PDV_READ

`{ "percent": 10 }` — a taxa de serviço vigente (PDV-F015). Existe porque a taxa é aplicada por
padrão no fechamento: sem consultá-la antes, a única forma de saber quanto será cobrado seria fechar
a conta. Zero significa que a casa não cobra.

### POST /pdv/comandas/{id}/close — Permissão: PDV_COMANDA_MANAGE (+ PDV_COMANDA_DISCOUNT se discountAmount > 0)

Campos opcionais além dos pagamentos:

| Campo | Default | Descrição |
|---|---|---|
| `bossDiscountPercent` | — | Desconto do chefe, 1–5 (400 fora disso), com o valor em `discountAmount`. Só no fechamento da **conta inteira**: com `itemIds`, 409 `DISCOUNT_LIMIT_EXCEEDED`. Com `cashbackToRedeem > 0`, 409 `BENEFIT_CONFLICT`. Sem ele, `discountAmount > 0` é 409 `DISCOUNT_LIMIT_EXCEEDED`. Ver "Cashback × desconto do chefe" |
| `cashbackToRedeem` | `0` | Resgate de cashback do cliente da comanda, até `min(saldo disponível, base elegível do escopo)`. Qualquer operador aplica |
| `discountAmount` | `0` | PDV-F014 — valor do desconto do chefe sobre a **conta inteira**, rateado pelo servidor só entre as linhas **elegíveis** (as `cashbackExcluded` recebem zero), proporcionalmente ao valor de cada uma. Exige `PDV_COMANDA_DISCOUNT` (403 `COMANDA_DISCOUNT_NOT_ALLOWED`) e tem que bater com `bossDiscountPercent × base elegível` (409 `DISCOUNT_LIMIT_EXCEEDED`). Maior que o total da conta é 409 `DISCOUNT_EXCEEDS_BILL` (PDV-C016; antes caía no 400 genérico, **sem** chegar ao 409 do teto). Não confundir com `surchargeAmount`, que é acréscimo **por linha** no open rosh |
| `applyServiceFee` | `true` | PDV-F015 — taxa de serviço. Vem **aplicada por omissão**, porque é o padrão do salão; `false` é o cliente recusando |
| `itemIds` | todas as abertas | PDV-F017 — **conta dividida**: as linhas que ESTE fechamento cobra. Com a lista, o pedido sai só com elas, são marcadas como cobradas e a comanda **continua ABERTA** com o resto; repita até zerar, e o último fechamento encerra a mesa. Desconto, taxa e troco incidem **só sobre o escopo**. Um `OPEN_ROSH` e as `TROCA`/`SABOR_EXTRA` ligados a ele têm que sair juntos: 409 `LINKED_ITEM_MUST_CLOSE_TOGETHER`. Linha inexistente ou já cobrada é 400 `ITEM_NOT_OPEN_IN_COMANDA` |

**O pagamento é validado contra `netAmount + serviceFeeAmount`**, não contra o líquido. A resposta
traz os dois números separados: `netAmount` é o que a loja vendeu, `totalPayable` é o que o cliente
pagou. A taxa fica **fora** do líquido de propósito — o líquido é a receita da casa, a taxa é
repasse ao garçom, e somá-la ali inflaria receita e margem.

```json
{ "payments": [{ "method": "DINHEIRO", "amount": 50.00 }] }
```
Mesmo contrato de pagamento de `POST /pdv/sessions/{id}/sales`: pelo menos uma linha, só
`DINHEIRO` pode exceder o total para gerar troco. Converte os itens acumulados num `Order`
concluído — `201`~`200` com `OrderResponseDTO`. **Sem novo débito de estoque**: já saiu item a
item em cada lançamento. `400 INSUFFICIENT_PAYMENT`; `403 SESSION_NOT_OWNED`;
`404 COMANDA_NOT_FOUND`; `409 COMANDA_NOT_OPEN`/`COMANDA_EMPTY`/`PAYMENT_EXCEEDS_ORDER_TOTAL`.

> **Conta dividida muda o significado de dois campos** (PDV-F017). `runningTotal` da comanda passa a
> somar **só as linhas em aberto** — é o "falta pagar", não o total consumido. E `comanda.orderId`
> passa a ser **o pedido que encerrou a mesa**; a lista completa dos pedidos dela sai filtrando
> `GET /orders?comandaId=` pelo `sales_order.comanda_id`, que é N→1.

### PATCH /pdv/comandas/{id} — Permissão: PDV_COMANDA_MANAGE

Troca o rótulo da mesa (PDV-F016) — o cliente mudou de lugar no salão.

```json
{ "tableOrCustomerLabel": "Mesa 7" }
```
`200` com a comanda. Nada de físico acontece: itens, depósito e sessão de origem seguem os mesmos, e
**nenhum estoque se move**. Antes disto o rótulo era imutável, e trocar de mesa só era possível
cancelando a comanda — o que devolvia tudo ao estoque — e relançando item a item.
`404 COMANDA_NOT_FOUND`; `409 COMANDA_NOT_OPEN`.

### POST /pdv/comandas/{id}/merge-into/{targetId} — Permissão: PDV_COMANDA_MANAGE

Junta esta mesa em outra (PDV-F016): as linhas em aberto passam para o destino e esta é encerrada.
`200` com a comanda **de destino**.

**PDV-F031 — origem já paga em parte também junta.** Vão as linhas em aberto **e o grupo inteiro**
(sessão e roshs) de toda sessão de narguilé ainda no salão, paga ou não, com os utensílios — que
estão alocados na sessão raiz e por isso seguem com ela. A linha cobrada que já saiu do salão fica na
origem, e os pedidos pagos continuam apontando para a origem, que termina **`FECHADA`** no último
deles (é receita, e o histórico e os indicadores só contam `FECHADA`). Sem nada cobrado, a origem
termina `CANCELADA`, como antes. Nos dois casos o motivo gravado é "Juntada à comanda #X".

**Nenhum estoque se move.** A mercadoria não voltou para a prateleira nem saiu de novo — mudou de
conta. Por isso a origem não recebe a `ENTRADA` que `POST /cancel` faria; o que distingue a junção na
trilha é o evento `COMANDA_MERGED`.

> PDV-C022: até 01/10/2026 a junção deixava **cópias** das linhas movidas na origem. A consulta
> [`dominios/vendas-balcao/diagnostico-pdv-c022.sql`](dominios/vendas-balcao/diagnostico-pdv-c022.sql)
> acha as gravadas antes da correção.

Os ids das linhas são **preservados** na mudança de comanda, então um `OPEN_ROSH` e as `TROCA` dele
chegam juntos e ainda ligados.

As duas mesas precisam estar `ABERTA` e no **mesmo depósito** (o estoque de cada linha saiu de um só).
`404 COMANDA_NOT_FOUND`; `409 COMANDA_NOT_OPEN`/`COMANDA_MERGE_NOT_ALLOWED`.

### POST /pdv/comandas/{id}/cancel — Permissão: PDV_COMANDA_MANAGE

Abandona a comanda sem cobrança, devolvendo ao estoque (`ENTRADA`) cada item já lançado. `200`
com a comanda `CANCELADA`. Corpo **opcional** `{ "reason": "Cliente desistiu" }` (≤ 500): o motivo
vai, aparado, para `cancelReason` no histórico (PDV-F029); em branco vale como ausente. `403 SESSION_NOT_OWNED`; `404 COMANDA_NOT_FOUND`; `409 COMANDA_NOT_OPEN`.

**PDV-C021 — mesa com linha já cobrada não é cancelada:** `409 COMANDA_PARTIALLY_CLOSED`. Cancelar
devolveria ao estoque mercadoria vendida e tiraria do histórico uma mesa com pedido pago. A saída é
remover as linhas ainda abertas e encerrar com `POST /pdv/comandas/{id}/finish`.

---

### PUT /pdv/comandas/{id}/itens/{itemId}/rosh-sabor — Permissão: PDV_COMANDA_MANAGE

PDV-F044 — o sabor do 2º rosh do duplo, escolhido quando a 1ª sessão acaba. Desde PDV-F044, `modo=DUPLO`
em `POST …/sessoes` (e `duplo=true` em `…/repetir`) aceita **não** mandar `essenciaRosh`/`essenciaRoshSku`/
`tierIdRosh`: o `ROSH_EXTRA` nasce cortesia a R$ 0, `NA_FILA`, sem nota e **sem baixar estoque**, com
`essenciaPendente: true` no `ComandaItemResponseDTO`. Recolher a sessão **não** promove esse rosh (ele
fica na fila, e o vaso continua preso); mandá-lo ao preparo à mão é `409 ROSH_FLAVOR_PENDING`. Desistir
dele é a remoção comum (`DELETE …/items/{itemId}`), sem nada a devolver.

`{itemId}` é o **`ROSH_EXTRA`**, não a sessão.

```json
{ "essencia": "Zomo Menta", "essenciaSku": "ZOMO-MENTA", "essenciaSku2": "ZIGY-BANANA", "tierId": 2 }
```

| Campo | Regra |
|---|---|
| `essencia` | Texto (≤150). Obrigatório sem `essenciaSku`; vazio com SKU usa o nome do produto. |
| `essenciaSku` | Opcional. Sabor (variação) do catálogo: consome um uso da lata aberta do sabor (ou abre uma), ou 1 unidade como uso da loja — o mesmo de PDV-F042. |
| `essenciaSku2` | PDV-F051 — opcional. 2º sabor da mescla: exige `essenciaSku`, outro sabor; 1 uso da lata de cada. |
| `tierId` | Opcional. Faixa do 2º rosh: ignorada se a essência tiver faixa na ficha (PDV-F050); nula usa a da sessão. O preço continua R$ 0. |

Numa transação: grava o sabor e a faixa, consome a lata e, se a sessão já está recolhida, põe o rosh em
`PREPARANDO` (com `startedAt`). Com a sessão ainda no salão, o rosh fica `NA_FILA` e o recolhimento o
promove — as duas ordens funcionam. **200** com o `ComandaResponseDTO`. Evento `COMANDA_ROSH_FLAVOR_SET`.

| Erro | HTTP | Código |
|---|---|---|
| Sem `essencia` e sem `essenciaSku` | 400 | `SESSION_ESSENCE_REQUIRED` |
| Sem `essenciaSku` com `pdv.sessao.essencia-livre-permitida=false` (PDV-F049) | 400 | `SESSION_ESSENCE_SKU_REQUIRED` |
| Sem lata fechada do sabor no Salão (EST-F038) | 409 | `SALAO_SEM_ESTOQUE` |
| SKU que não é sabor de sessão | 400 | `NOT_A_SESSION_PRODUCT`, `ESSENCE_MUST_BE_FLAVOR` |
| Mescla com o mesmo sabor / 2º sabor sem o 1º (PDV-F051) | 400 | `SAME_FLAVOR_MIX` / `SESSION_ESSENCE_SKU_REQUIRED` |
| Comanda, item ou faixa inexistente | 404 | `COMANDA_ITEM_NOT_FOUND`, `SESSION_TIER_NOT_FOUND` |
| O rosh já tem sabor (ou já saiu do salão) | 409 | `ROSH_FLAVOR_NOT_PENDING` |
| Comanda fechada/cancelada | 409 | `COMANDA_NOT_OPEN` |
| O item não é um 2º rosh | 422 | `ITEM_NOT_ROSH_EXTRA` |

> **Sessão e o Salão (EST-F038 / PDV-F049), valendo para `POST …/sessoes`, `…/repetir`, `…/rosh-extra` e
> `PUT …/rosh-sabor`.** Com depósito `SALAO` ativo, o sabor com lata consome a lata **do Salão**, não a do
> caixa da comanda; sem lata fechada lá → `409 SALAO_SEM_ESTOQUE`. Com
> `pdv.sessao.essencia-livre-permitida=false` (padrão `true`), sabor sem `essenciaSku` → `400
> SESSION_ESSENCE_SKU_REQUIRED`; repetir sem sabor novo repete o SKU da origem, e origem só em texto
> também é recusada.

> **Faixa pela essência e sessão mesclada (PDV-F050 / PDV-F051), mesmos endpoints.**
> - **Faixa:** com `essenciaSku` de produto com `sessionTierId` **ativo**, a faixa (e o preço) é a da ficha,
>   e o `tierId` do pedido é ignorado. `tierId` virou **opcional** em `POST …/sessoes`; vale só para
>   sessão em texto e essência sem faixa. Sem faixa de onde tirar → `400 SESSION_TIER_REQUIRED` ("Esta
>   essência está sem faixa — defina a faixa na ficha do produto."). No rosh (DUPLO, `…/rosh-extra`,
>   `…/rosh-sabor`), sem faixa na ficha nem no pedido, vale a da sessão. **Repetir** trocando o sabor
>   recalcula a faixa pela nova essência; sem sabor novo, copia a da origem.
> - **Mescla:** `essenciaSku2` em `POST …/sessoes`, `…/repetir` e `PUT …/rosh-sabor`; `essenciaRoshSku2`
>   no DUPLO. Exige `essenciaSku` e outro sabor (`400 SAME_FLAVOR_MIX`). Faixa = a de **maior preço**
>   entre os dois. Consome 1 uso da lata de cada sabor na mesma transação; faltou lata de qualquer um
>   (`409 SALAO_SEM_ESTOQUE`), nada é consumido. Remover/cancelar devolve os dois. Sem texto, a
>   `essencia` vira `"nome1 + nome2"`. Repetir sem sabor novo repete a mescla; com `essenciaSku` novo e
>   sem `essenciaSku2`, sai com um sabor. `ComandaItemResponseDTO.essenciaSku2` (nulo sem mescla).
>   `…/rosh-extra` não tem mescla.

---

### POST /pdv/comandas/{id}/sessoes/{itemId}/duplo — Permissão: PDV_COMANDA_MANAGE + PDV_COMANDA_COURTESY

PDV-F053 — converte em duplo a sessão lançada como simples. **Sem corpo.** Cria o mesmo 2º rosh do
`modo=DUPLO` lançado sem sabor (PDV-F044): `ROSH_EXTRA` a R$ 0, cortesia, `linkedItemId` = a sessão,
`NA_FILA` com `essenciaPendente: true`, na faixa da sessão, **sem baixar estoque** e sem alocar
utensílio (usa o narguilé da sessão). Herda o `pagarNoFinal` da sessão. O preço da sessão não muda. O
sabor vem depois por `PUT …/itens/{itemId}/rosh-sabor`, e o recolhimento da sessão promove o rosh, como
no duplo lançado.

Vale em qualquer status antes de recolher (`AGUARDANDO_PAGAMENTO`, `PREPARANDO`, `ENTREGUE`), inclusive
com a sessão já paga. Numa sessão ainda `AGUARDANDO_PAGAMENTO`, o pagamento por `itemIds` passa a exigir
os dois ids, como no duplo de sempre. **201** com o `ComandaResponseDTO`. Evento
`COMANDA_ROSH_EXTRA_ADDED` com `{comandaId, sessionItemId, duplo: true, convertido: true}`.

| Erro | HTTP | Código |
|---|---|---|
| Sem `PDV_COMANDA_COURTESY` (o 2º rosh do duplo é cortesia, PDV-C025) | 403 | `COURTESY_NOT_ALLOWED` |
| Comanda inexistente / faixa da sessão inativa | 404 | `COMANDA_NOT_FOUND` / `SESSION_TIER_NOT_FOUND` |
| Comanda fechada/cancelada | 409 | `COMANDA_NOT_OPEN` |
| Caixa da comanda fechado | 409 | `CASH_REGISTER_SESSION_CLOSED` |
| `{itemId}` não é `SESSAO` desta comanda ainda no salão (recolhida ou desistida) | 409 | `NOT_A_SESSION_LINE` |
| A sessão já tem `ROSH_EXTRA` ligado | 409 | `SESSION_ALREADY_DUPLO` |

### DELETE /pdv/comandas/{id}/sessoes/{itemId}/duplo — Permissão: PDV_COMANDA_MANAGE + PDV_COMANDA_COURTESY

PDV-F055 — desfaz o "Tornar duplo" clicado por engano. **Sem corpo.** Remove o 2º rosh cortesia ligado
à sessão enquanto ele ainda está `NA_FILA` (convertido ou lançado sem sabor). Nada foi consumido além,
talvez, do uso da lata do sabor já escolhido, que volta. Depois do preparo o caminho é a desistência.
Depois de desfazer, o `POST …/duplo` volta a funcionar. **200** com o `ComandaResponseDTO`. Evento
`COMANDA_ROSH_EXTRA_REMOVED` com `{comandaId, sessionItemId, roshItemId, desfeito: true}`.

| Erro | HTTP | Código |
|---|---|---|
| Sem `PDV_COMANDA_COURTESY` | 403 | `COURTESY_NOT_ALLOWED` |
| Comanda inexistente | 404 | `COMANDA_NOT_FOUND` |
| Comanda fechada/cancelada | 409 | `COMANDA_NOT_OPEN` |
| `{itemId}` não é `SESSAO` desta comanda | 409 | `NOT_A_SESSION_LINE` |
| Sessão sem `ROSH_EXTRA` ligado | 409 | `SESSION_NOT_DUPLO` |
| 2º rosh fora de `NA_FILA` (preparando, entregue ou recolhido) | 409 | `ROSH_ALREADY_STARTED` |
| 2º rosh cobrado (não cortesia) ou já fechado num pedido | 409 | `ROSH_ALREADY_CHARGED` |

### PUT /pdv/comandas/{id}/sessoes/{itemId} — Permissão: PDV_COMANDA_MANAGE

PDV-F058 — edita a sessão enquanto ela não foi entregue (`AGUARDANDO_PAGAMENTO`, `NA_FILA`, `PREPARANDO`).
O corpo é a configuração **completa** (é PUT), no formato do lançamento sem `modo`, `duplo` e `pagarNoFinal`:

```json
{ "tierId": 1, "essencia": "Zomo Blueberry", "essenciaSku": "ZOMO-BLUE", "essenciaSku2": null,
  "proporcao": "MEIO_A_MEIO", "vasoGrande": false, "carvao": "JUMBO", "carvaoCortesia": false,
  "adicionalIds": [7] }
```

O subtotal é recalculado com as regras do lançamento (faixa da ficha, a maior na mescla, vaso, adicionais,
jumbo com ou sem cortesia). Sabor do catálogo trocado devolve o uso da lata antiga e consome o novo
(`SALAO_SEM_ESTOQUE` como no lançamento); o mesmo SKU não mexe no estoque. Vaso trocado libera um e aloca o
outro. O 2º rosh ligado e o `pagarNoFinal` não mudam. **200** com o `ComandaResponseDTO`. Evento
`COMANDA_SESSION_EDITED` com `{comandaId, itemId, antes, depois}` (faixa, sabores, vaso, carvão, cortesia,
adicionais, subtotal).

| Erro | HTTP | Código |
|---|---|---|
| Sem `essencia` e sem `essenciaSku` / sem faixa / mescla com o mesmo sabor | 400 | `SESSION_ESSENCE_REQUIRED` / `SESSION_TIER_REQUIRED` / `SAME_FLAVOR_MIX` |
| `carvaoCortesia: true` sem `PDV_COMANDA_COURTESY` | 403 | `COURTESY_NOT_ALLOWED` |
| Comanda, faixa ou adicional inexistente | 404 | `COMANDA_NOT_FOUND` / `SESSION_TIER_NOT_FOUND` / `SESSION_ADDON_NOT_FOUND` |
| Comanda fechada/cancelada | 409 | `COMANDA_NOT_OPEN` |
| `{itemId}` não é `SESSAO` desta comanda, ou está desistida | 409 | `NOT_A_SESSION_LINE` |
| Sessão `ENTREGUE` ou `RECOLHIDO` | 409 | `SESSION_NOT_EDITABLE` |
| Sessão já paga e o subtotal recalculado é outro | 409 | `SESSION_PAID_PRICE_CHANGE` |
| Sem utensílio livre para o vaso novo / sem lata do sabor novo | 409 | `SESSION_ASSET_UNAVAILABLE` / `SALAO_SEM_ESTOQUE` |

### POST /pdv/comandas/{id}/sessoes/{itemId}/pagar-no-final — Permissão: PDV_COMANDA_MANAGE + PDV_SESSION_PAY_LATER

PDV-F059 — **sem corpo.** A sessão `AGUARDANDO_PAGAMENTO` ainda sem pedido passa a pagar no final, com o
mesmo efeito de lançá-la com `pagarNoFinal: true`: grava a marca, vai a `PREPARANDO` com o tempo contando, e
o 2º rosh ligado herda a marca. Recolher fica a receber na mesa (PDV-F063, abaixo).
**200** com o `ComandaResponseDTO`. Evento `COMANDA_SESSION_PAY_LATER` com `{comandaId, itemId, convertido: true}`.

| Erro | HTTP | Código |
|---|---|---|
| Sem `PDV_SESSION_PAY_LATER` | 403 | `SESSION_PAY_LATER_NOT_ALLOWED` |
| Comanda inexistente | 404 | `COMANDA_NOT_FOUND` |
| Comanda fechada/cancelada | 409 | `COMANDA_NOT_OPEN` |
| `{itemId}` não é `SESSAO` desta comanda | 409 | `NOT_A_SESSION_LINE` |
| Sessão fora de `AGUARDANDO_PAGAMENTO` ou já num pedido | 409 | `SESSION_NOT_AWAITING_PAYMENT` |

> **Jumbo de cortesia (PDV-F057).** `POST …/sessoes`, `POST …/repetir` e o `PUT` acima aceitam
> `carvaoCortesia` (boolean). Com `carvao = JUMBO`, o acréscimo do jumbo não entra no subtotal; com `CUBO`
> ou sem carvão é ignorado e gravado `false`. `true` exige `PDV_COMANDA_COURTESY` (403
> `COURTESY_NOT_ALLOWED`). No repetir, sem o campo o jumbo vai cobrado, mesmo com a origem de cortesia.
> `ComandaItemResponseDTO.carvaoCortesia` volta em toda linha `SESSAO`.

> **Pagar no final cobra no encerramento (PDV-F063), em `PATCH …/sessoes/{itemId}/status`.** A sessão
> `pagarNoFinal` (e o 2º rosh dela) vai de `ENTREGUE` a `RECOLHIDO` **sem pagar**: libera os utensílios,
> promove a fila, e a linha fica em aberto (`closedInOrderId` nulo, dentro do `runningTotal`). Ela é
> cobrada pelo `POST …/close` completo ("Cobrar e encerrar", junto com a compra na loja) ou pelo parcial
> com `itemIds`. O `POST …/finish` continua recusando a mesa com valor a receber
> (`409 COMANDA_HAS_OPEN_ITEMS`). `ComandaResponseDTO.amountReceivable` traz a soma a receber (linhas
> pagas no final + compra na loja em aberto, sem cortesia). O bloco abaixo vale agora só para a
> **desistência** (`PREPARANDO → RECOLHIDO`).
>
> **Duplo pago no final cobra no 2º rosh (PDV-C046), na desistência.** Desistir da
> sessão `pagarNoFinal` ainda a cobrar continua `409 SESSION_NOT_PAID_FOR_COLLECT` (PDV-F040), **exceto**
> quando ela tem um `ROSH_EXTRA` ligado ainda no salão (na fila, sabor pendente incluído; o recolhido e o
> desistido não contam). Aí ela sai sem pagar, o rosh é promovido e os utensílios só voltam com o grupo
> inteiro recolhido. Em troca, recolher o `ROSH_EXTRA` (inclusive a desistência `PREPARANDO → RECOLHIDO`)
> com a sessão raiz paga no final ainda a cobrar é `409 SESSION_NOT_PAID_FOR_COLLECT`: paga-se sessão +
> rosh (`itemIds`) e recolhe-se. Quem desistiu do rosh sem pagar o remove (`DELETE …/items/{itemId}`), e a
> sessão fica a receber, cobrada pelo pagamento dela ou no encerramento da mesa. Sem campo nem código
> novo.

## Pedidos (visão do administrador) — `/orders`

Atravessa canais: enxerga venda de balcão e pedido de marketplace na mesma superfície. Separada do
`/pdv`, que enxerga a operação de um caixa. **Aqui aparecem custo e margem**, que o DTO do PDV omite
de propósito — `PDV_READ` é a permissão mais distribuída daquele módulo.

Três permissões, porque as consequências são diferentes: ler é inócuo, avançar estágio é expedição, e
cancelar **devolve mercadoria ao estoque**.

### GET /orders — Permissão: ORDER_READ ou ONLINE_ORDER_READ

Filtros, todos opcionais: `channel` (`BALCAO`/`MARKETPLACE`), `status`, `customerId`, `from`, `to`
(ISO-8601, sobre a data de criação), `page`, `size`. Ordenado do mais recente para o mais antigo.

ECM-F012: com só `ONLINE_ORDER_READ` (Central de Pedidos), `channel` é obrigatório e só vale
`MARKETPLACE` ou `MESA`; sem ele, ou com `BALCAO`, `403`. Em `GET /orders/{id}` vale o mesmo para o
canal do pedido. Pedido `MARKETPLACE` traz `fulfillmentStatus` (a etapa do atendimento: é ela que
posiciona o pedido na Central, porque o `status` só diz se foi pago), `acceptedAt`, `acceptedBy`,
`rejectedAt` e `rejectionReasonCode`.

Cada linha traz `operatorName` (PED-F003): o usuário que operava o caixa do pedido (`null` sem
caixa, como pedido do app ainda não pago). Também vem em `GET /orders/{id}`.

`produto` (CRM fichas, fatia B): de 2 a 80 caracteres; acha o pedido com algum item que casa, sem acento e sem
caixa, no nome do item, no SKU, no nome atual do produto (ou do pai da variação) ou no nome da faixa da sessão. Fora
do tamanho, `400 INVALID_FILTER`.

### GET /orders/{id} — Permissão: ORDER_READ ou ONLINE_ORDER_READ

> PED-F004 — cada item traz `refundedQuantity` (unidades já estornadas; o próximo estorno aceita até
> `quantity − refundedQuantity`). Nas listagens o campo vem nulo.

```json
// OrderAdminResponseDTO — além dos campos do PDV:
{
  "marginAmount": 8.00,              // soma da margem dos itens; null se algum item não tem custo
  "allowedTransitions": ["CANCELADO", "SEPARADO"],
  "items": [ { "costPrice": 18.00, "marginAmount": 8.00, "...": "..." } ]
}
// 404 ORDER_NOT_FOUND
```

`marginAmount` é **nulo, não parcial**, quando algum item não tem custo congelado (pedidos anteriores
à V65): somar só os itens conhecidos produziria um número que parece a margem do pedido e não é.

CRM-F010: `paymentStatus` (`PAGO`, `PENDENTE` = marcado sem quitação, `PARCIAL`) e `receivableId`
vêm do marcado do pedido, se houver. Nas listagens `paymentStatus` fica nulo. Em `payments`, as
linhas `CORRECTED` (PDV-F030) aparecem como lastro, fora de qualquer total.

### POST /orders/{id}/accept — Permissão: ONLINE_ORDER_MANAGE ou PDV_SALE_MANAGE

ECM-F012 — fachada de `POST /pdv/app-orders/{id}/aceitar` para a Central de Pedidos. Corpo opcional:

```json
{ "sessionId": 42, "deliveryFee": 8.00 }
// 200 → OrderAdminResponseDTO com fulfillmentStatus = ACEITO, acceptedAt, acceptedBy
```

- `sessionId` omitido: o caixa aberto de quem aceita (`404 NO_OPEN_SESSION` se não houver). Quem
  aceita passa a atender o pedido, e só esse caixa o liquida.
- `deliveryFee`: obrigatória na ENTREGA (zero vale), proibida na RETIRADA (`400 INVALID_DELIVERY`).
- **Não muda o `status`**: em modo BALCAO o pedido fica `AGUARDANDO_PAGAMENTO` até a liquidação.
- `400 ORDER_NOT_MARKETPLACE`; `404 PEDIDO_APP_NOT_FOUND` (pedido do fluxo do gateway);
  `409 ORDER_ALREADY_ACCEPTED`; `409 ORDER_NOT_PENDING_ACCEPT`.

### POST /orders/{id}/reject — Permissão: ONLINE_ORDER_MANAGE ou PDV_SALE_MANAGE

ECM-F012 — fachada de `POST /pdv/app-orders/{id}/recusar`, com motivo padronizado:

```json
{ "reasonCode": "SEM_ESTOQUE", "note": "acabou a menta" }
// reasonCode: SEM_ESTOQUE | FORA_DO_HORARIO | FORA_DA_AREA | LOJA_SOBRECARREGADA | OUTRO
// 200 → OrderAdminResponseDTO com status CANCELADO, fulfillmentStatus RECUSADO, rejectedAt, rejectionReasonCode
```

Cancela o pedido e devolve a reserva, como a recusa do caixa. O motivo que o cliente lê (e-mail e
`cancelReason`, com o prefixo `Recusado pela loja: `) é o rótulo do código mais a `note` — em `OUTRO`,
só a `note`, que então é obrigatória (`400 INVALID_REJECTION`). Vale também para pedido já aceito
(exige ser o dono do caixa que aceitou), até o pagamento. Mesmos `400`/`404`/`409` do accept, menos o
`ORDER_ALREADY_ACCEPTED`.

### POST /orders/{id}/status — Permissão: ORDER_FULFILL ou ONLINE_ORDER_MANAGE

ECM-F012: com só `ONLINE_ORDER_MANAGE`, apenas pedido `MARKETPLACE` (`403` no resto). O mesmo vale
para `PATCH /orders/{id}/delivery`. Pedido do app em modo BALCAO não anda por esta rota (ele vai de
`AGUARDANDO_PAGAMENTO` direto a `CONCLUIDO` na liquidação); a etapa dele anda por
`/pdv/app-orders/{id}/pronto|saiu|entregue`.

```json
{ "status": "SEPARADO" }
// 200 → OrderAdminResponseDTO / 404 / 409 INVALID_STATUS_TRANSITION
```

`SEPARADO → ENVIADO → ENTREGUE`, nesta ordem, mais a retirada `RESERVADO → CONCLUIDO`. Consulte
`allowedTransitions` no detalhe do pedido.

**PED-C006 — esta rota só anda a esteira.** Qualquer outro destino é `409 INVALID_STATUS_TRANSITION`,
mesmo que a tabela de estados o permita: `AGUARDANDO_PAGAMENTO → PAGO/CONCLUIDO` é do webhook e da
liquidação no balcão (que gravam o pagamento, numeram o pedido e consomem a reserva), e reembolso e
cancelamento têm rota própria. A mensagem lista os destinos válidos **por esta rota**.

### POST /orders/bulk-status — Permissão: ORDER_FULFILL

O "Liberar selecionados/todos" de Vendas › Reservas. Equivale a `POST /orders/{id}/status` para cada
id, na ordem dada (ids repetidos contam uma vez): cada pedido segue a máquina de estados e é gravado
na **própria transação**, então um recusado não desfaz os outros.

```json
{ "orderIds": [101, 102, 103], "status": "CONCLUIDO" }
// 200 → { "ok": [101, 103],
//         "failed": [ { "orderId": 102, "code": "INVALID_STATUS_TRANSITION", "message": "..." } ] }
// 400 lista vazia, mais de 200 ids, id nulo ou status ausente
```

`code` em `failed` (o mesmo `errorCode` do endpoint unitário): `ORDER_NOT_FOUND`, `INVALID_STATUS_TRANSITION` ou `CONCURRENT_UPDATE`,
mais `INVALID_ORDER_STATE` para invariante de domínio de um pedido (PED-C008 — antes ela parava o
laço no meio, com os anteriores já gravados). Cada
sucesso publica `ORDER_STATUS_CHANGED` com `"bulk": true`.

### POST /orders/{id}/payments/correction — Permissão: ORDER_PAYMENT_CORRECT ou ORDER_PAYMENT_CORRECT_CLOSED

Corrige a forma de pagamento lançada errada (PIX que foi débito, dinheiro que foi crédito) **sem
apagar o registro do erro** (PDV-F030). As linhas `CAPTURED` vigentes passam a `CORRECTED` (ficam no
pedido como lastro e saem de `payment-totals` e da conferência do caixa); as informadas nascem
`CAPTURED`.

```json
{ "payments": [ { "method": "DEBITO", "amount": 80.00 } ],
  "reason": "Cliente pagou no débito, operador marcou PIX" }
// 200 → OrderAdminResponseDTO com payments
```

- A soma tem que ser **exatamente** o `totalPayable` (ou `totalPayable − marcado`, se o pedido tem
  parte marcada) — sem troco, nem em `DINHEIRO`. Se o pedido tinha troco, `changeAmount` vai a zero.
- Caixa do pedido aberto: basta `ORDER_PAYMENT_CORRECT`. Caixa já fechado: exige
  `ORDER_PAYMENT_CORRECT_CLOSED`, e a divergência por método fica registrada em
  `cash_session_adjustment` (o esperado do fechamento não é reescrito).

| Situação | HTTP | Código |
|---|---|---|
| Soma diferente do alvo | 400 | `PAYMENT_TOTAL_MISMATCH` |
| `reason` ausente ou em branco | 400 | `REASON_REQUIRED` |
| `GATEWAY_PIX` ou `MARCADO` na correção | 400 | `INVALID_PAYMENT_METHOD` |
| Caixa fechado sem `ORDER_PAYMENT_CORRECT_CLOSED` | 409 | `CASH_SESSION_CLOSED` |
| Pedido `CANCELADO`/`REEMBOLSADO` ou sem pagamento capturado | 409 | `ORDER_NOT_CORRECTABLE` |
| Pago pelo app (sem sessão, ou `GATEWAY_PIX` capturado) | 409 | `GATEWAY_PAYMENT_NOT_CORRECTABLE` |

Publica `ORDER_PAYMENT_CORRECTED` com antes/depois, motivo e `sessionWasClosed`.

### GET /orders/{id}/payment-history — Permissão: ORDER_READ

As correções do pedido, da mais antiga para a mais recente; `[]` se nunca foi corrigido.

```json
[ { "correctionId": 3, "at": "...", "by": "ana", "reason": "...",
    "before": [ /* OrderPaymentResponseDTO */ ], "after": [ /* ... */ ] } ]
```

Campos novos em `OrderPaymentResponseDTO`: `correctionId`, `originCorrectionId`, `correctedAt`,
`correctedBy` (PDV-F030) e `dueDate` (linha `MARCADO`, CRM-F010).

### POST /orders/{id}/cancel — Permissão: ORDER_CANCEL

```json
{ "reason": "cliente desistiu na entrega" }
// 200 → OrderAdminResponseDTO / 404 / 409 INVALID_STATUS_TRANSITION (já cancelado)
```

**Devolve a mercadoria ao estoque** na mesma transação: um `StockMovement` de `ENTRADA` por item, com
o `orderNumber` no motivo. Vale inclusive para pedido já entregue — cancelar um pedido entregue *é*
uma devolução, e devolução é entrada de estoque.

`reason` é obrigatório: estorno sem justificativa registrada é indistinguível de erro.

> **Ainda não acontece aqui:** estorno do **pagamento** (depende da Fatia 3, `order_payment`) e
> `REVERSED` no **cashback** (depende da Fatia 4). Marcar como reembolsado, distinto de cancelado, é
> `PDV-F007` no backlog.

### POST /orders/{id}/refund — Permissão: ORDER_REFUND ou ORDER_REFUND_OWN_SESSION

Reembolso **depois** do pagamento confirmado (PDV-F007), total ou por item (PED-F004).

```json
{
  "reason": "Cliente devolveu uma unidade com defeito",   // obrigatório
  "restock": true,                                         // só sem items; padrão true
  "itemLots": [],                                          // lote de retorno por SKU (EST-F008)
  "items": [                                               // opcional — vazio = tudo o que resta
    { "sku": "SEDA-001", "quantity": 1, "destination": "DISCARD" },
    { "sku": "ISQ-020",  "quantity": 2, "destination": "RESTOCK" }
  ]
}
// 200 → OrderAdminResponseDTO, com items[].refundedQuantity
// 403 REFUND_NOT_OWN_SESSION / 404 / 409 INVALID_STATUS_TRANSITION / 422 REFUND_QUANTITY_EXCEEDED
```

- **Sem `items`**: estorna tudo o que ainda não foi estornado. `restock=false` devolve só o dinheiro.
- **Com `items`**: só essas unidades (no máximo vendidas − já estornadas, por SKU; SKU em duas linhas
  é tirado na ordem da venda). O pedido continua `PAGO`/`CONCLUIDO`; vira `REEMBOLSADO` quando a
  última unidade sai.
- **Destino**: `RESTOCK` dá `ENTRADA` no estoque; `DISCARD` (perda/avaria) e `CUSTOMER_KEEPS` não
  mexem no saldo — a unidade já saiu na venda. Pedido de **mesa** e sessão do cardápio nunca voltam
  ao estoque: `RESTOCK` é gravado como `CUSTOMER_KEEPS`.
- **Dinheiro**: o líquido proporcional das unidades (`netAmount / quantity × unidades`), rateado entre
  as formas de pagamento pelo peso de cada uma na venda; uma linha `REFUNDED` por forma. A parte
  `MARCADO` abate o recebível em aberto (o que o cliente já pagou do marcado não volta por aqui). O
  estorno que completa o pedido devolve todo o restante, taxas de serviço e entrega incluídas, e
  cancela o marcado em aberto.
- **Caixa**: o estorno conta na sessão aberta de quem estorna (`payment-totals.refundedAmount` e
  esperado da gaveta em dinheiro). Sem caixa aberto, na sessão do pedido.
- **Cashback**: o ganho do item é revertido quando a última unidade dele é estornada; no total, todos.
- **`ORDER_REFUND_OWN_SESSION`** (vendedor): só pedido da própria sessão de caixa **aberta**.
- Publica `ORDER_REFUNDED` com `statusBefore`, `statusAfter`, `partial`, `restock` e os itens.

### POST /orders/{id}/items/exchange — Permissão: ORDER_REFUND

PED-F006 — troca unidades de um item do pedido por outro produto, no mesmo pedido e com histórico.

```json
{
  "sku": "ZOMO-50-UVA",          // item do pedido
  "quantity": 1,                 // até vendida − já estornada
  "destination": "RESTOCK",      // RESTOCK ou DISCARD
  "newSku": "ZOMO-50-MENTA",     // SKU vendável (variação ou base com parentSellable)
  "newQuantity": 1,
  "reason": "sabor errado",      // 3..255
  "settlementMethod": "PIX"      // PIX | DINHEIRO | DEBITO | CREDITO; obrigatório só com diferença
}
// 200 → OrderAdminResponseDTO com o item novo e items[].refundedQuantity
```

- **Devolvido**: líquido do item ÷ vendida × `quantity` (o unitário do estorno por item). Vira uma linha
  de `order_item_refund` marcada com a troca: conta no `refundedQuantity`, mas não volta em dinheiro.
  `RESTOCK` dá `ENTRADA` no depósito do pedido; `DISCARD` é perda, sem mexer no saldo.
- **Novo**: preço efetivo atual do `newSku` × `newQuantity`, sem desconto, com `SAIDA` no depósito do
  pedido. Entra como item novo do pedido, que segue no mesmo status.
- **Diferença = novo − devolvido**: `> 0` cria linha `CAPTURED` na forma informada, contada no caixa
  aberto de quem trocou (`capture_session_id`), não no do pedido; `< 0` cria linha `REFUNDED` no caixa
  de quem trocou (em dinheiro, sai da gaveta); `= 0` não move dinheiro.
- Publica `ORDER_ITEM_EXCHANGED` com `orderId`, `sku`, `quantity`, `destination`, `newSku`, `newQuantity`,
  `difference`, `settlementMethod` e `reason`.

| Erro | HTTP | Código |
|---|---|---|
| Corpo inválido, `settlementMethod` fora das quatro formas | 400 | `VALIDATION_ERROR` |
| Diferença ≠ 0 sem `settlementMethod` | 400 | `SETTLEMENT_METHOD_REQUIRED` |
| Sem saldo do `newSku` no depósito | 400 | `INSUFFICIENT_STOCK` (mapeamento existente) |
| `newSku` base não vendável | 400 | `PARENT_NOT_SELLABLE` (mapeamento existente) |
| Pedido ou `newSku` inexistente | 404 | `ORDER_NOT_FOUND` / `PRODUCT_NOT_FOUND` |
| Diferença a pagar, ou a devolver em dinheiro, sem caixa aberto de quem troca | 404 | `NO_OPEN_SESSION` (mapeamento existente) |
| Pedido não pago, cancelado, totalmente reembolsado ou de mesa | 409 | `ORDER_NOT_EXCHANGEABLE` |
| `sku` fora do pedido, `quantity` acima do que resta, linha que não é de catálogo, `newSku` vendido por sessão | 422 | `EXCHANGE_ITEM_INVALID` |

---

## Central de Pedidos (ECM-F013) — `/central-pedidos`

### GET /central-pedidos/config — Permissão: ONLINE_ORDER_READ ou ONLINE_CONFIG_MANAGE
### PUT /central-pedidos/config — Permissão: ONLINE_CONFIG_MANAGE

O `PUT` substitui tudo e devolve o que gravou; o `GET` sempre responde `200` (o padrão abaixo enquanto a
loja nunca salvou). Valores em reais com 2 casas; horas em `HH:MM`.

```json
{
  "appRecebendo": true, "qrRecebendo": true,
  "horarios": [ { "diaSemana": 5, "abre": "18:00", "fecha": "02:00" } ],
  "aceiteAutomatico": false, "tempoPreparoMin": 20, "tempoEntregaMin": 40, "expiracaoSolicitacaoMin": 30,
  "entrega": { "habilitada": true, "taxaFixa": 8.00, "pedidoMinimo": 30.00, "raioKm": null,
               "bairros": [ { "nome": "Centro", "taxa": 5.00 } ] },
  "retiradaHabilitada": true, "pixChave": "pix@mahal.com.br"
}
```

| Campo | Efeito |
|---|---|
| `appRecebendo`, `horarios` | Checkout do app: `409 LOJA_FECHADA` fora disso. `horarios` vazio = sempre aberto; ISO 1=seg..7=dom; `fecha` antes de `abre` vira a noite; um por dia |
| `entrega`, `retiradaHabilitada` | Checkout: `MODALIDADE_INDISPONIVEL`, `PEDIDO_MINIMO`, `FORA_DA_AREA`. `bairros[].taxa` sobrescreve `taxaFixa` na `taxaSugerida` do aceite |
| `qrRecebendo` | Nova solicitação pelo QR: `409 QR_PAUSADO` |
| `expiracaoSolicitacaoMin` | Validade da solicitação do QR (mínimo 5) |
| `pixChave` | Até 120. Vai no aviso de aceite da entrega e no `atendimento.pixChave` do app |
| `tempoPreparoMin`, `tempoEntregaMin` | Só estimativa, exposta em `GET /shop/store-status` |
| `aceiteAutomatico`, `entrega.raioKm` | **Só gravados** por ora |

Regra violada: `400 INVALID_CENTRAL_CONFIG` com todos os problemas na mensagem (horário inválido ou com
abertura igual ao fechamento, dia repetido, tempos ≤ 0, expiração < 5, valores negativos, raio ≤ 0,
bairro sem nome ou repetido, app recebendo com entrega e retirada desligadas, chave Pix > 120).
Guardado como JSON em `system_config` (`central-pedidos.config`).

### GET /central-pedidos/indicators?date=AAAA-MM-DD — Permissão: ONLINE_ORDER_READ

Dia local da loja (America/Sao_Paulo); sem `date`, hoje.

```json
{
  "porCanal": [ { "channel": "MARKETPLACE", "pedidos": 4, "receitaLiquida": 300.00, "ticketMedio": 75.00 },
                { "channel": "MESA", "pedidos": 0, "receitaLiquida": 0.00, "ticketMedio": 0.00 } ],
  "pendentesAgora": { "pedidosApp": 3, "solicitacoes": 1, "chamados": 2 },
  "recusas": { "pedidosApp": [ { "reasonCode": "OUTRO", "total": 2 } ],
               "solicitacoes": [ { "motivo": "Essência acabou", "total": 1 } ] },
  "cancelamentos": [ { "channel": "MARKETPLACE", "total": 1, "valor": 89.90 } ],
  "taxaRecusa": { "MARKETPLACE": 0.3750, "MESA": 0.0000 }
}
```

- `porCanal`: sempre os dois canais, nesta ordem; receita pela regra do `totalRevenueNet` de
  `/orders/summary` (status pagos, sem `CANCELADO`/`REEMBOLSADO`, pelo nascimento do pedido).
- `pendentesAgora`: atendimentos `PENDENTE`, solicitações pendentes ainda válidas, chamados abertos ainda válidos.
- `recusas`: pela data da recusa. Recusa de pedido do app sem código (anterior à V176) conta como `OUTRO`;
  `solicitacoes[].motivo` pode vir nulo.
- `cancelamentos`: só canais com cancelamento no dia.
- `taxaRecusa`: recusados ÷ recebidos no dia, fração com 4 casas. Recusa de pedido da véspera pode levar a mais de 1.

### PATCH /estoque/products/visibility — Permissão: ONLINE_CONFIG_MANAGE ou ESTOQUE_PRODUCT_MANAGE

```json
{ "skus": ["ESS-001", "CARV-002"], "visibleInMarketplace": false }
```

`204`. Até 500 SKUs. SKU inexistente: `404 PRODUCT_NOT_FOUND` e nenhum muda.

## CRM — `/crm`

### POST /crm/customers — Permissão: CRM_CUSTOMER_MANAGE

```json
{
  "nome": "Maria Silva",           // obrigatório, máx. 255 chars
  "contato": "11999998888",         // opcional (CRM-C005), máx. 30 chars
  "email": "maria@example.com",     // opcional (CRM-C005), formato de email quando informado, máx. 255 chars, único
  "cpf": "12345678900",             // opcional, identificador OFICIAL do cadastro, exatamente 11 chars, único
  "origem": "loja-fisica",          // opcional, máx. 100 chars
  "dataNascimento": "1990-05-17"     // opcional (CRM-F012), yyyy-MM-dd, 18 a 120 anos
}
// Response 201 + Location → CustomerResponse
// 400 CUSTOMER_UNDERAGE (menos de 18 anos) / 400 (data no futuro ou mais de 120 anos)
// 409 CUSTOMER_EMAIL_ALREADY_EXISTS / 409 CUSTOMER_CPF_ALREADY_EXISTS
// 400 VALIDATION_ERROR (nome ausente, ou email/cpf com formato inválido)
// 400 BAD_REQUEST (nenhum dos três identificadores — cpf, email, contato — foi informado)
```

> **CRM-F012:** `dataNascimento` vale também no `PUT /crm/customers/{id}` (omitida, mantém a gravada)
> e no `POST /crm/customers/lead` (só completa cliente que ainda não tem data — nunca sobrescreve).
> Volta em `CustomerResponse.dataNascimento`. É a base da automação de aniversário.

> **CRM-C005:** pelo menos um entre `cpf`, `email` e `contato` é obrigatório — não há mais um
> campo único obrigatório. Cliente sem `cpf` ("cliente leve", achado só por email/contato) é
> válido e pesquisável, mas não é elegível a cashback quando o programa existir (Fatia 4).

```json
// CustomerResponse — estagio e tags são valores reais (Kanban de atendimento e crm/tags-segmentos).
// ltv, cashback e segmento seguem como placeholders (0 / "NOVO") até os domínios de pedidos e
// cashback existirem no backend (ver crm/listagem-clientes-rfm) — não confundir "segmento"
// (RFM auto-calculado) com "estagio" (Kanban movido manualmente) nem com "tags" (livres, F007).
// Cliente recém-criado sempre vem com tags: [] (ainda não associado a nenhuma tag).
{
  "id": 1,
  "nome": "Maria Silva",
  "contato": "11999998888",
  "email": "maria@example.com",
  "cpf": "12345678900",
  "origem": "loja-fisica",
  "cadastradoEm": "2026-07-20T18:00:00Z",
  "estagio": "NOVO_LEAD",
  "ltv": 0,
  "cashback": 0,
  "segmento": "NOVO",
  "tags": []
}
```

---

### GET /crm/customers/{id} — Permissão: CRM_CUSTOMER_READ

```
// Response 200 → CustomerResponse (tags reais do cliente) / 404 CUSTOMER_NOT_FOUND
```

CRM-F010: traz `creditLimit`, `openBalance` e `overdueBalance` do "Marcar".
`creditLimit` (nunca nulo) é o teto total do cliente, se houver; senão, a soma dos limites efetivos
de balcão e mesa (CRM-F011).

---

### GET /crm/customers/lookup — Permissão: CRM_CUSTOMER_LOOKUP

```
Query: cpf (opcional), email (opcional), contato (opcional) — informe pelo menos um
// Response 200 → CustomerResponse
// 404 CUSTOMER_NOT_FOUND / 400 BAD_REQUEST (nenhum critério informado)
```

Busca pontual de balcão (CRM-F002) — o "CPF na nota?": o operador tenta achar o cliente antes de
cadastrar um novo. Permissão própria, separada de `CRM_CUSTOMER_READ`, porque achar **um** cliente
não é a mesma coisa que listar/exportar a base inteira. Quando mais de um critério vem preenchido,
a prioridade é `cpf` (identificador oficial) → `email` → `contato`. Não achando, o fluxo normal é
seguir para `POST /crm/customers` (cadastro rápido) — venda anônima de balcão nunca passa por
aqui, ela simplesmente não informa `customerId`.

---

### GET /crm/customers — Permissão: CRM_CUSTOMER_READ

```
Query: search, estagio, segmento, origem, tagId, atencao, sort, direction, page, size (máx. 100) + filtros abaixo
// Response 200 → PageResult<CustomerResponse>
// 400 INVALID_FILTER → valor inválido; a mensagem traz o nome do parâmetro
```

**CRM-F015.** Tudo opcional. Campos diferentes combinam com E; o mesmo parâmetro repetido, com OU. Datas `yyyy-MM-dd`
em dias da loja (America/Sao_Paulo), faixas inclusivas.

| Param | Regra |
|---|---|
| `periodo` | `SEMPRE` (padrão) ou `12M`: base de pedidos, gasto e ticket nos filtros, nos campos e na ordem. `ultimaCompraEm` é sempre de toda a história |
| `semComprarDias`, `comprouNosDias`, `ultimaCompraDe`, `ultimaCompraAte` | Última compra. Quem nunca comprou fica fora |
| `pedidosMin/Max`, `gastoMin/Max`, `ticketMin/Max` | Faixas |
| `fiadoAberto`, `fiadoVencido`, `limiteEstourado` | `true`. Ignorados sem `RECEIVABLE_READ` |
| `cashbackMin`, `cashbackExpiraDias` | Ignorados sem `CASHBACK_READ` |
| `produtoSku`, `categoriaId`, `marcaId`, `canal` | Comprou algum. Variação conta no produto; item todo devolvido não conta |
| `compradoDe`, `compradoAte` ou `compradoNosDias` | Janela dos quatro acima; sozinha não filtra |
| `frequentaSalao`, `salaoDe`, `salaoAte` | Teve sessão de mesa paga |
| `essenciaPropria` | Tem uso não estornado de essência própria |
| `aniversarioMes`, `aniversarioDias` | 1 a 12; de hoje até daqui a N dias (0 a 365). Nascido em 29/02 entra no dia 28 fora do ano bissexto |
| `semAniversario` | `true`: só quem não tem dia e mês de aniversário |
| `cadastradoDe`, `cadastradoAte`, `cidade`, `semTagId`, `vip`, `semTelefone`, `semEmail`, `semCpf` | Cadastro. `cidade` sem acento e sem caixa |
| `deOlho` | Qualquer marcação ativa. Ignorado sem permissão de ver a atenção |
| `possiveisDuplicados` | `true`: só quem tem par na base, com os do mesmo grupo juntos |
| `segmentoSalvoId` | Só os clientes do segmento salvo (V240), por E com os demais. Não existe: 400. Vale também no export |

`sort`: `nome`, `email`, `cadastradoEm` (padrão), `estagio`, `ultimaCompraEm`, `pedidosCount`, `ltv`, `ticketMedio`,
`openBalance`, `overdueBalance`, `cashback`, `cashbackExpiraEm`, `frequenciaDias`, `cidade`, `aniversario`, `proximaCompraEsperada`. Nulos no fim
nos dois sentidos; o id desempata. Ordem por fiado ou cashback sem a permissão volta à padrão.

Cada item traz, além dos campos de sempre: `canalPreferido`, `frequenciaDias`; `creditLimit`, `openBalance` e
`overdueBalance` (nulos sem `RECEIVABLE_READ`); `cashbackExpiraEm` e `cashbackExpiraValor` (nulos sem `CASHBACK_READ`);
`duplicado: { grupo, motivos }` só com `possiveisDuplicados=true`. `ltv` e `ticketMedio` descontam o reembolso parcial.

---

### /crm/segmentos-salvos (V240)

```
GET    /crm/segmentos-salvos        CRM_CUSTOMER_READ   → [{ id, nome, descricao, criterios, totalClientes, atualizadoEm }]
POST   /crm/segmentos-salvos        CRM_SEGMENT_MANAGE  → 201
PUT    /crm/segmentos-salvos/{id}   CRM_SEGMENT_MANAGE  → 200 (troca tudo)
DELETE /crm/segmentos-salvos/{id}   CRM_SEGMENT_MANAGE  → 204
Body: { "nome": "Sumidos", "descricao": "…", "criterios": { "semComprarDias": 60, "canal": ["BALCAO"] } }
// 400 INVALID_FILTER / 404 SEGMENT_NOT_FOUND / 409 SEGMENT_NAME_TAKEN / 409 SEGMENT_IN_USE
```

`criterios`: os parâmetros de `GET /crm/customers`, menos página, ordem e `segmentoSalvoId`; ao menos um filtro. Na
resposta os valores vêm em texto, e os que aceitam vários, em lista. `totalClientes` é contado na hora e ignora critério
que o usuário não pode ver.

---

### Aniversário sem ano (V243)

| Rota | Permissão | Resposta |
|---|---|---|
| `POST /crm/customers/{id}/aniversario` `{ "dia": 12, "mes": 3 }` | CRM_CUSTOMER_MANAGE ou CRM_LEAD_CREATE | 200 com o cliente; 409 `BIRTHDAY_ALREADY_SET` |
| `POST /crm/customers/{id}/aniversario/adiar` | as mesmas | 204; 30 dias sem perguntar |
| `POST /crm/customers/aniversario/pedir` `{ "customerIds": [1, 2] }` (até 500) | CRM_CUSTOMER_MANAGE | 204; limpa o adiamento |

`aniversarioDia` e `aniversarioMes` entram em POST, PUT e lead de clientes e em `POST /shop/register`.

---

### Contatos (V244) — Permissão: CRM_CONTACT_SEND

```
POST /crm/contatos { "chave": "uuid", "oportunidade": "resgatar", "canal": "WHATSAPP_LINK", "customerIds": [1, 2] }
  → 200 { "registrados": [{ "customerId": 1, "contatoId": 90 }], "ignorados": [{ "customerId": 2, "motivo": "OPT_OUT" }] }
DELETE /crm/contatos/{id}   → 204
// 404 CONTACT_NOT_FOUND / 409 CONTACT_UNDO_EXPIRED, CONTACT_HAS_RETURN, CONTACT_NOT_UNDOABLE
// WHATSAPP_API: 409 TEMPLATE_NOT_CONFIGURED, CHANNEL_OFFLINE, SEND_IN_PROGRESS (repetir a mesma chave depois)
// presente: 409 GIFT_NOT_AVAILABLE (inativo) / 400 fora de aniversariantes
```

Até 200 clientes. `chave` repetida devolve a mesma resposta. Canais: `WHATSAPP_LINK`, `COPIADO`, `WHATSAPP_API`. Motivos:
`OPT_OUT`, `DE_OLHO` (`BLOQUEADO` sem `CRM_CUSTOMER_ATENCAO_READ`), `SEM_TELEFONE`, `FALHA_ENVIO`, `NAO_ENCONTRADO`. Cliente ganha
`aceitaMensagens` (POST, PUT e respostas) e `ultimoContato` (lista e GET por id). Com `"presente": true`, cada registrado
traz `presente`: `CONCEDIDO`, `SEM_CPF`, `JA_RECEBEU` ou `FORA_DA_DATA`.

---

### GET e PUT /crm/oportunidades/config (V245) — Permissão: CRM_CUSTOMER_READ / CRM_OPORTUNIDADES_MANAGE

```json
{
  "limites": { "primeiraCompraValorMin": 80.00, "primeiraCompraFatorTicket": 1.5, "primeiraCompraDias": 30,
               "resgatarFatorIntervalo": 2.0, "resgatarDiasMin": 15, "maioresCompradoresPercent": 10,
               "quaseVipPercent": 15, "cashbackParadoMin": 5.00, "cashbackParadoDias": 30, "cashbackExpiraDias": 7,
               "nuncaCompraramDias": 7, "contatadoDias": 14, "retornoDias": 14 },
  "modelos": [{ "oportunidade": "resgatar", "texto": "Oi, {nome}!", "templateMeta": null, "templateIdioma": "pt_BR" }],
  "presente": { "ativo": false, "valor": 10.00, "validadeDias": 15 }
}
```

`limites` e `presente` vão inteiros; modelo ausente fica como estava. Variáveis: `{nome}`, `{favorito}`,
`{saldo_cashback}`, `{dias}`. Fora da faixa: 400 `VALIDATION_ERROR`.

---

### GET /crm/oportunidades — Permissão: CRM_CUSTOMER_READ

```json
{
  "contadorMenu": 14,
  "cartoes": [{ "oportunidade": "resgatar", "quantidade": 18, "valor": 1240.00,
                "clientes": [{ "id": 7, "nome": "Caio", "avatarUrl": null }],
                "retorno": { "contatados": 18, "voltaram": 6, "valor": 412.00 } }],
  "cadastro": { "semAniversario": 0, "nuncaCompraram": 0, "duplicados": 0, "semTelefone": 0 }
}
```

A lista de cada cartão é `GET /crm/customers?oportunidade=`: `aniversariantes` (com `aniversario=HOJE|7D|MES`),
`primeira-compra`, `resgatar`, `atrasados`, `maiores-compradores`, `quase-vip`, `cashback-parado`, `fiado-vencido` e
`nunca-compraram`. Cada item ganha o bloco `oportunidade`. Sem `RECEIVABLE_READ` ou `CASHBACK_READ`, o cartão do fiado ou
do cashback não vem, e a lista dele sai vazia.

---

### RFM (V242) — Permissão: CRM_CUSTOMER_READ

```
GET /crm/customers/{id}/rfm/historico?meses=12   → 200 [{ "mes": "2026-11", "segmento": "EM_RISCO" }]
GET /crm/rfm/matriz                              → 200 { atualizadoEm, celulas: [25], segmentos: [9] }
// 400 INVALID_FILTER / 404 CUSTOMER_NOT_FOUND
```

`GET /crm/customers` e `GET /crm/customers/{id}` trazem `nivel` (`VIP`, pela etiqueta, ou `REGULAR`),
`rfm: { r, f, m, segmento, desde }`, `intervaloMedianoDias` e `proximaCompraEsperada`. Filtros da lista: `nivel`,
`segmentoRfm` (repetível), `rfmR` e `rfmF` (1 a 5). O painel ganha `porSegmentoRfm`.

Segmentos: `SEM_COMPRAS`, `PERDIDOS`, `NOVOS`, `CAMPEOES`, `FIEIS`, `PROMISSORES`, `PRECISAM_ATENCAO`, `EM_RISCO`,
`HIBERNANDO`. Os dois primeiros não têm notas; os três primeiros ficam fora das células da matriz.

---

### /crm/customers/{id}/merge (V241) — Permissão: CRM_CUSTOMER_MERGE

```
GET  /crm/customers/{id}/merge-preview?origemId=   → 200 { destino, origem, conflitos, bloqueios, fiadoAcimaDoLimite }
POST /crm/customers/{id}/merge                     → 200 { customerId, origemId, movidos: { "sales_order": 12 } }
Body: { "origemId": 8, "campos": { "nome": "ORIGEM" }, "motivo": "cadastro repetido" }
// 400 MERGE_INVALID_FIELD / 404 CUSTOMER_NOT_FOUND
// 409 MERGE_SAME_CUSTOMER / MERGE_CPF_CONFLICT / MERGE_APP_ACCOUNT / MERGE_OPEN_COMANDA
```

`{id}` é quem fica. **Não tem volta.** Tudo o que era da origem passa para ele numa transação: fiado e cashback somam
sem lançamento novo, tags não repetem, o limite de crédito é o do destino e, com atenção nos dois, fica o nível mais alto.
A origem fica anonimizada, e `GET /crm/customers/{origem}` responde 404 `CUSTOMER_NOT_FOUND` com `mergedInto`.

`campos`: `nome`, `contato`, `email`, `cpf`, `origem`, `dataNascimento`, `cidade`, `avatarUrl` → `DESTINO` (padrão) ou
`ORIGEM`. Lado escolhido sem o dado: entra o do outro. Na prévia, `conflitos` lista só o que os dois têm diferente e os
bloqueios vêm com 200. Fiado, cashback e atenção são nulos sem a permissão de cada um.

---

### GET /crm/customers/{id}/resumo — Permissão: CRM_CUSTOMER_READ

```json
{
  "ltv": 1234.50, "pedidos": 34, "ticketMedio": 36.31, "ultimaCompraEm": "2026-11-27T21:10:00Z", "frequenciaDias": 9,
  "fiado": { "aberto": 42.57, "vencido": 14.35, "vencidoDesde": "2026-12-01" },
  "cashback": { "disponivel": 32.61, "pendente": 1.50, "expiraValor": 5.00, "expiraEm": "2026-12-20" },
  "comprasPorMes": [{ "mes": "2026-01", "total": 120.00, "pedidos": 4 }],
  "topProdutos": [{ "sku": "X", "nome": "…", "imageUrl": null, "tipo": "PRODUTO", "quantidade": 7, "total": 210.00,
                    "ultimaCompraEm": "…" }],
  "topCategorias": [{ "id": 1, "nome": "Essências", "quantidade": 12, "total": 300.00 }],
  "topMarcas": [],
  "canais": [{ "canal": "BALCAO", "pedidos": 20, "total": 700.00 }],
  "diaSemana": { "dia": 5, "pedidos": 12 },
  "faixaHoraria": { "inicio": 19, "fim": 22, "pedidos": 18 },
  "contadores": { "pedidos": 34, "marcadosAbertos": 2, "notas": 1 }
}
// 404 CUSTOMER_NOT_FOUND → não existe ou foi excluído
```

**CRM fichas, fatia B.** LTV, pedidos, ticket, última compra, frequência, fiado aberto/vencido e cashback
disponível/vencimento saem da mesma consulta de `GET /crm/customers`, então batem com a lista.
- `comprasPorMes`: sempre 12, do mais antigo ao mês atual, no fuso da loja, com os zerados.
- Tops: até 5, por total e, no empate, por quantidade. Quantidade e total já sem a parte devolvida. Variação conta
  na categoria e na marca do pai. `tipo` `SESSAO` para sessão (`SESS-*`, nome "Sessão de narguilé · faixa") e
  adicional (`ADIC-*`); o resto é `PRODUTO`.
- `canais`: por número de pedidos.
- `diaSemana` (1 = segunda … 7 = domingo; empate: o mais recente) e `faixaHoraria` (janela de 3 horas com mais
  pedidos; `fim` exclusivo e pode atravessar a meia-noite, como 23 → 2) são nulos com menos de 3 pedidos.
- `cashback.pendente`: ganho ainda na carência, sem o anulado.
- Sem `RECEIVABLE_READ`: `fiado` e `contadores.marcadosAbertos` nulos. Sem `CASHBACK_READ`: `cashback` nulo. Status 200.

---

### GET /crm/customers/{id}/timeline — Permissão: CRM_CUSTOMER_READ

```
Query: tipo (repetível; PEDIDO, FIADO_PAGAMENTO, CASHBACK, NOTA, ATENCAO, MENSAGEM; sem ele, todos), cursor, size (1–50, padrão 20)
// Response 200 → { "itens": [{ "id": "PEDIDO:500", "tipo": "PEDIDO", "em": "…", "titulo": "Pedido 000001000 · balcão",
//                  "valor": 36.31, "orderId": 500, "orderNumber": "000001000", "autor": null }], "proximoCursor": "…" }
// 400 INVALID_FILTER → tipo ou cursor inválido; 404 CUSTOMER_NOT_FOUND
```

Do mais recente ao mais antigo; `proximoCursor` nulo na última página. `id` é opaco e único na linha do tempo.
- `PEDIDO`: pedidos pagos, com o líquido do CRM; `autor` nulo (o pedido não guarda o operador).
- `FIADO_PAGAMENTO`: um por pagamento de marcados, com o total e quem recebeu.
- `CASHBACK`: agrupado por pedido e tipo de lançamento ("Ganhou cashback no pedido X (2 itens)"); `valor` com sinal.
- `NOTA`: o texto (cortado em 140) e o autor.
- `ATENCAO`: a marcação e a remoção são dois eventos. A descrição e o motivo da remoção só para
  `CRM_CUSTOMER_ATENCAO_MANAGE`.
- `MENSAGEM`: envios de automação que deram certo, com o nome da automação.

Tipo sem permissão some sem erro: `FIADO_PAGAMENTO` pede `RECEIVABLE_READ`, `CASHBACK` pede `CASHBACK_READ`, `ATENCAO`
pede `CRM_CUSTOMER_ATENCAO_READ` ou `_MANAGE`.

---

### GET /crm/customers/{id}/cashback/por-pedido — Permissão: CRM_CUSTOMER_READ

```
Query: tipo (repetível ou com vírgula; EARNED, REDEEMED, REVERSED, EXPIRED, REDEMPTION_REVERSED; sem ele, todos),
       page (padrão 0), size (1–100, padrão 20)
// Response 200 → PageResult de
{
  "chave": "3943:EARNED", "tipo": "EARNED", "orderId": 3943, "orderNumber": "000003943",
  "em": "…", "total": 1.50, "disponivelEm": "…", "expiraEm": "…", "motivo": null, "revogavel": true,
  "itens": [{ "entryId": 1, "orderItemId": 9, "sku": "SESS-1", "nome": "Sessão Tradicional", "quantidade": 1,
              "valor": 0.75, "anulado": false }]
}
// 400 INVALID_FILTER → tipo inválido; 404 CUSTOMER_NOT_FOUND (inclusive cliente excluído)
```

Fatia C das fichas. Uma linha por pedido e tipo; lançamento sem pedido fica em linha própria (`chave` `E{id}:TIPO`). Do
mais recente ao mais antigo. `total` tem sinal; o do `EARNED` é o ganho original, mesmo já estornado, e o estorno vem
na linha `REVERSED` do mesmo pedido, com o `motivo` escrito na revogação. `em`, `disponivelEm` e `expiraEm` são os
menores do grupo. `anulado`: o ganho tem estorno ou expiração. `revogavel`: `EARNED` com algum item não anulado. Sem
`CASHBACK_READ`, página vazia com 200.

---

### POST /crm/customers/{id}/cashback/por-pedido/{orderId}/revoke — Permissão: CASHBACK_ADJUST

```json
{ "motivo": "Venda cancelada no caixa" }   // obrigatório, 3 a 200 caracteres
// Response 200 → { "total": 1.50, "saldo": 4.00 }   (total revogado; saldo disponível depois)
// 400 motivo ausente ou fora do tamanho; 404 CUSTOMER_NOT_FOUND
// 409 CASHBACK_ENTRY_NOT_REVOCABLE → o pedido não tem ganho vivo desse cliente
```

Tudo ou nada: um `REVERSED` para cada ganho do pedido ainda não anulado, com o motivo em `revokeReason` (V232).
Estorna o valor cheio, mesmo a parte já resgatada, como a revogação por item. Auditado (`CASHBACK_ORDER_REVOKED`).
A revogação de um ganho só (`POST /crm/customers/{id}/cashback/{entryId}/revoke`) passou a aceitar o mesmo body,
com o `motivo` opcional.

---

### GET /crm/customers/{id}/cashback/por-mes — Permissão: CRM_CUSTOMER_READ

```
Query: meses (1–36, padrão 12)
// Response 200 → [{ "mes": "2026-01", "ganho": 5.00, "usado": 2.00, "expirado": 0.50 }, …]
// 400 INVALID_FILTER → meses fora da faixa; 404 CUSTOMER_NOT_FOUND
```

Sempre `meses` linhas, do mês mais antigo ao atual, no fuso da loja. `ganho`: ganhos lançados no mês. `usado`:
resgatado menos o resgate devolvido no mês (pode sair negativo num mês só com devolução). `expirado`: o que venceu.
O estorno de ganho (`REVERSED`) não entra. Sem `CASHBACK_READ`, lista vazia com 200.

---

### GET /crm/customers/filtros — Permissão: CRM_CUSTOMER_READ

```
// Response 200 → { "origens": ["Balcão"], "cidades": ["Recife"] }, os valores em uso
```

---

### POST /crm/customers/tags/bulk — Permissão: CRM_CUSTOMER_MANAGE ou CRM_CUSTOMER_VIP_MANAGE

```json
{ "customerIds": [1, 2, 3], "tagId": 5, "acao": "ADICIONAR" }   // ou REMOVER; até 500 clientes
// Response 200 → { "alterados": 2, "ignorados": 1 }
// 404 TAG_NOT_FOUND / 403 TAG_NOT_ALLOWED (só CRM_CUSTOMER_VIP_MANAGE e a tag não é a VIP)
```

Idempotente: quem já está como pedido, não existe ou foi excluído conta em `ignorados`. Um evento de auditoria por chamada.

---

### GET /crm/customers/export — Permissão: CRM_CUSTOMER_EXPORT

```
Query: os mesmos filtros e a mesma ordem de GET /crm/customers, sem paginação, mais ids (repetível, até 1000)
// Response 200 → text/csv;charset=UTF-8, Content-Disposition: attachment; filename="clientes.csv"
// Response 429 RATE_LIMIT_EXCEEDED → acima de 5 requisições/hora pelo mesmo usuário
```

```
Colunas (nessa ordem): id,nome,contato,email,cpf,origem,cadastradoEm,estagio
```

Não inclui `ltv`/`cashback`/`segmento` (placeholder) nem `tags` (exigiria query em lote extra — mesma decisão de evitar N+1 da listagem paginada). Arquivo gerado com quebra de linha `\r\n` (RFC 4180), campos com vírgula/aspas/quebra de linha escapados entre aspas duplas, e prefixo BOM UTF-8 (compatibilidade com Excel para acentos). Permissão dedicada (CRM-C002, separada de `CRM_CUSTOMER_READ` desde 2026-08-04) — ler clientes não dá direito a exportar a base inteira. Rate limit (bucket `crm-export`) e `AuditEvent.CUSTOMER_LIST_EXPORTED` já existiam antes disso.

---

### POST /crm/customers/{id}/notes — Permissão: CRM_CUSTOMER_MANAGE

```json
{
  "texto": "Cliente prefere contato por WhatsApp"   // obrigatório, máx. 2000 chars
}
// Response 201 + Location → CustomerNoteResponse / 404 CUSTOMER_NOT_FOUND / 400 VALIDATION_ERROR
```

```json
// CustomerNoteResponse — autor é preenchido automaticamente com o username autenticado
{
  "id": 10,
  "customerId": 1,
  "autor": "gerente",
  "texto": "Cliente prefere contato por WhatsApp",
  "criadoEm": "2026-07-20T20:00:00Z"
}
```

---

### GET /crm/customers/{id}/notes — Permissão: CRM_CUSTOMER_READ

```
// Response 200 → CustomerNoteResponse[] (mais recentes primeiro) / 404 CUSTOMER_NOT_FOUND
```

---

### GET /crm/customers/{id}/orders — Permissão: CRM_CUSTOMER_READ

```
// Placeholder: sempre retorna [] até o domínio de pedidos existir no backend.
// Response 200 → [] / 404 CUSTOMER_NOT_FOUND
```

---

### GET /crm/customers/{id}/cashback — Permissão: CRM_CUSTOMER_READ

```
// CRM-F003: extrato real do ledger de cashback, até 100 entradas mais recentes.
// Delega a CashbackUseCase.listCustomerEntries — mesma fonte de GET /cashback/customers/{id}/entries.
// Response 200 → CashbackEntryResponse[] (ver seção "Cashback — /cashback") / 404 CUSTOMER_NOT_FOUND
```

---

### PATCH /crm/customers/{id}/estagio — Permissão: CRM_CUSTOMER_MANAGE

```json
{
  "estagio": "EM_ATENDIMENTO"   // obrigatório — NOVO_LEAD | EM_ATENDIMENTO | QUALIFICADO | CLIENTE_ATIVO | INATIVO
}
// Response 200 → CustomerResponse (com o estagio já atualizado) / 404 CUSTOMER_NOT_FOUND
// 400 VALIDATION_ERROR (estagio ausente/inválido) / 400 BAD_REQUEST (estagio igual ao atual)
```

Cada transição é registrada com autor (username autenticado, nunca informado no body) e timestamp — ver `GET .../estagio/historico`.

---

### GET /crm/customers/{id}/estagio/historico — Permissão: CRM_CUSTOMER_READ

```
// Response 200 → StageTransitionResponse[] (mais recentes primeiro) / 404 CUSTOMER_NOT_FOUND
```

```json
// StageTransitionResponse
{
  "id": 20,
  "customerId": 1,
  "de": "NOVO_LEAD",
  "para": "EM_ATENDIMENTO",
  "autor": "gerente",
  "transicionadoEm": "2026-07-20T20:30:00Z"
}
```

---

### GET /crm/dashboard/overview — Permissão: CRM_CUSTOMER_READ

```
// Response 200 → CrmDashboardResponse
```

```json
// CrmDashboardResponse — ativo = estagio != INATIVO (decisão de escopo, ver crm/dashboard-overview).
// ltvMedio, disparosWhatsappMes e porSegmento são placeholders até os domínios de pedidos/cashback
// e de campanhas existirem. totalClientes, clientesAtivos e porEstagio são dados reais.
{
  "totalClientes": 42,
  "clientesAtivos": 30,
  "ltvMedio": 0,
  "disparosWhatsappMes": 0,
  "porSegmento": { "NOVO": 42 },
  "porEstagio": { "NOVO_LEAD": 20, "EM_ATENDIMENTO": 10, "QUALIFICADO": 5, "CLIENTE_ATIVO": 5, "INATIVO": 2 }
}
```

---

### POST /crm/tags — Permissão: CRM_CUSTOMER_MANAGE ou CRM_CUSTOMER_VIP_MANAGE

```json
{
  "nome": "VIP"   // obrigatório, máx. 50 chars, único
}
// Response 201 + Location → TagResponse / 409 TAG_ALREADY_EXISTS / 400 VALIDATION_ERROR
```

```json
// TagResponse
{ "id": 1, "nome": "VIP" }
```

---

> **PDV-F046:** com só `CRM_CUSTOMER_VIP_MANAGE` (o vendedor), estas três rotas aceitam apenas a tag
> `VIP` (sem diferenciar maiúsculas): criar outra tag, ou associar/remover outra, responde
> `403 TAG_NOT_ALLOWED`.

---

### GET /crm/tags — Permissão: CRM_CUSTOMER_READ

```
// Response 200 → TagSummaryResponse[]
```

```json
// TagSummaryResponse — clientesCount é dado real (contagem de associações)
{ "id": 1, "nome": "VIP", "clientesCount": 3 }
```

---

### DELETE /crm/tags/{id} — Permissão: CRM_CUSTOMER_MANAGE

```
// Remove a tag e todas as suas associações (ON DELETE CASCADE)
// Response 204 / 404 TAG_NOT_FOUND
```

---

### POST /crm/customers/{id}/tags — Permissão: CRM_CUSTOMER_MANAGE ou CRM_CUSTOMER_VIP_MANAGE

```json
{
  "tagId": 1   // obrigatório
}
// Associa a tag ao cliente (idempotente — associar de novo não duplica)
// Response 204 / 404 CUSTOMER_NOT_FOUND ou TAG_NOT_FOUND / 400 VALIDATION_ERROR
```

---

### DELETE /crm/customers/{id}/tags/{tagId} — Permissão: CRM_CUSTOMER_MANAGE ou CRM_CUSTOMER_VIP_MANAGE

```
// Response 204 / 404 CUSTOMER_NOT_FOUND ou TAG_NOT_FOUND
```

---

### GET /crm/customers/{id}/tags — Permissão: CRM_CUSTOMER_READ

```
// Response 200 → TagResponse[] / 404 CUSTOMER_NOT_FOUND
```

---

### POST /crm/automacoes — Permissão: CRM_CUSTOMER_MANAGE

```json
{
  "nome": "Boas-vindas",               // obrigatório, máx. 100 chars
  "gatilho": "MANUAL",                  // obrigatório — MANUAL | ENTRADA_ESTAGIO (só MANUAL dispara nesta versão)
  "segmentoAlvo": "NOVO_LEAD",          // um CustomerStage (Kanban), não o segmento RFM; em MANUAL, este ou segmentoSalvoId
  "segmentoSalvoId": null,              // segmento salvo (V240): MANUAL ou EVENTO, nunca junto com segmentoAlvo
  "canal": "EMAIL",                     // obrigatório — WHATSAPP | EMAIL | AMBOS
  "template": "Ola {nome}, seu saldo e {saldo}"  // obrigatório, máx. 2000 chars — placeholders não são interpolados nesta versão
}
// Response 201 + Location → CampaignAutomationResponse / 400 VALIDATION_ERROR / 403
```

```json
// CampaignAutomationResponse
{
  "id": 1,
  "nome": "Boas-vindas",
  "gatilho": "MANUAL",
  "segmentoAlvo": "NOVO_LEAD",
  "canal": "EMAIL",
  "template": "Ola {nome}, seu saldo e {saldo}",
  "ativa": true,
  "criadoEm": "2026-07-21T20:00:00Z"
}
```

---

### GET /crm/automacoes — Permissão: CRM_CUSTOMER_READ

```
// Response 200 → CampaignAutomationResponse[]
```

---

### PATCH /crm/automacoes/{id}/ativa — Permissão: CRM_CUSTOMER_MANAGE

```json
{
  "ativa": false   // obrigatório
}
// Response 200 → CampaignAutomationResponse / 404 CAMPAIGN_AUTOMATION_NOT_FOUND / 400 VALIDATION_ERROR
```

---

### DELETE /crm/automacoes/{id} — Permissão: CRM_CUSTOMER_MANAGE

```
// Remove a automação e todo o seu log de disparos (ON DELETE CASCADE)
// Response 204 / 404 CAMPAIGN_AUTOMATION_NOT_FOUND
```

---

### POST /crm/automacoes/{id}/disparar — Permissão: CRM_CUSTOMER_MANAGE

```
// Resolve os clientes cujo estagio == segmentoAlvo da automação e cria 1 CampaignLogEntry por
// cliente, status PENDENTE_INTEGRACAO. NÃO envia mensagem real — o canal de envio ainda não
// existe no backend (ver crm/integracao-canal-envio, F008).
// Response 200 → CampaignLogResponse[] (uma entrada por cliente-alvo) / 404 CAMPAIGN_AUTOMATION_NOT_FOUND
```

```json
// CampaignLogResponse — convertidoEm é sempre null nesta versão (depende do domínio de pedidos,
// inexistente — ver crm/listagem-clientes-rfm)
{
  "id": 10,
  "automationId": 1,
  "customerId": 5,
  "status": "PENDENTE_INTEGRACAO",
  "disparadoEm": "2026-07-21T20:05:00Z",
  "convertidoEm": null
}
```

---

### GET /crm/automacoes/{id}/log — Permissão: CRM_CUSTOMER_READ

```
// Response 200 → CampaignLogResponse[] (mais recentes primeiro) / 404 CAMPAIGN_AUTOMATION_NOT_FOUND
```

---

### GET /crm/canais/status — Permissão: CRM_CUSTOMER_READ

```
// Status de conexão dos canais de envio (WhatsApp/E-mail) — substitui o badge fixo
// "API WhatsApp: Conectada" hoje hardcoded no frontend. "conectado" reflete qual adapter de
// e-mail está ativo no profile (email.provider), não é um health-check de rede ao vivo.
// WhatsApp sempre reporta desconectado — não existe integração real no backend.
// Response 200 → ChannelStatusResponse[]
```

```json
[
  {
    "canal": "EMAIL",
    "conectado": true,
    "provedor": "MAILPIT",
    "detalhe": "Conectado ao Mailpit (ambiente de homologação)"
  },
  {
    "canal": "WHATSAPP",
    "conectado": false,
    "provedor": null,
    "detalhe": "Integração de WhatsApp ainda não implementada"
  }
]
```

---

## Marcados (CRM-F010) — `/receivables` e `/crm/customers/{id}/...`

Venda a prazo para cliente VIP. O marcado nasce da linha `MARCADO` na venda de balcão ou no
fechamento de mesa (ver `POST /pdv/sessions/{id}/sales`). Estados: `ABERTO → PARCIAL → QUITADO`,
`VENCIDO` (marcado pelo `ReceivableOverdueJob` às 00:05 de São Paulo) e `CANCELADO`.

**Limite por canal (CRM-F011).** Cada marcado tem um canal: `BALCAO` (sem comanda) ou `MESA` (com
comanda). O limite efetivo de um canal é a linha do cliente naquele canal →
`pdv.on-account.default-credit-limit.<balcao|mesa>` → `pdv.on-account.default-credit-limit`. A linha
sem canal (`TOTAL`) é opcional e serve de teto para a soma dos dois canais.

### GET /receivables — Permissão: RECEIVABLE_READ

`PageResult<ReceivableResponseDTO>`, um item por pedido marcado, com os itens do pedido. Ordem:
vencimento mais próximo primeiro. Filtros opcionais: `customerId`, `status`, `overdue` (true = só
em aberto vencidos), `dueFrom`/`dueTo` (data), `createdFrom`/`createdTo` (ISO-8601), `channel`
(`BALCAO`/`MESA`), `search` (trecho do nome do cliente ou do número do pedido, sem diferenciar
maiúsculas, ≤ 100), `page` (≥ 0), `size` (1–200, default 50).

```json
{ "id": 9, "customerId": 42, "customerName": "Ana", "orderId": 500, "orderNumber": "000001000",
  "comandaId": null, "channel": "BALCAO", "tableLabel": null,
  "items": [ { "orderItemId": 1, "sku": "ESS-MENTA", "productName": "...", "quantity": 1,
               "subtotal": 80.00, "mode": "NORMAL" } ],
  "amount": 30.00, "amountPaid": 10.00, "amountOpen": 20.00, "dueDate": "2026-10-31",
  "status": "PARCIAL", "daysOverdue": 0, "createdAt": "...", "createdBy": "caixa1",
  "settledAt": null, "cancelReason": null, "cancelledBy": null, "cancelledAt": null,
  "payments": [ { "id": 1, "batchId": 4, "amount": 10.00, "method": "PIX", "installments": null,
                  "channel": null, "provider": null, "cashSessionId": 7, "receivedBy": "caixa2",
                  "receivedAt": "...", "reversedAt": null, "reversedBy": null, "reversalReason": null } ] }
```

`reversedAt`/`reversedBy`/`reversalReason` (V173) vêm preenchidos quando o lote da linha foi estornado
(`POST /receivables/payment-batches/{batchId}/reverse`): a linha fica no histórico, mas não abate mais o saldo.

`items` é o pedido **inteiro** no momento do marcar, mesmo quando só parte foi marcada.

### GET /receivables/summary — Permissão: RECEIVABLE_READ

Marcados agrupados por cliente: `[{ customerId, customerName, openBalance, overdueBalance,
creditLimit, nextDueDate, count, openBalanceBalcao, openBalanceMesa }]`. Sem `status`, só os em
aberto (`ABERTO`, `PARCIAL`, `VENCIDO`); `overdue=true`, só clientes com saldo vencido. Ordem: mais
vencido primeiro. `openBalanceBalcao` + `openBalanceMesa` = `openBalance`. `creditLimit`: o teto
total, se houver; senão, a soma dos limites efetivos dos canais.

### GET /receivables/{id} — Permissão: RECEIVABLE_READ ou RECEIVABLE_RECEIVE

`ReceivableResponseDTO` com as quitações. `404 RECEIVABLE_NOT_FOUND`.

### GET /crm/customers/{id}/receivables — Permissão: RECEIVABLE_READ ou RECEIVABLE_RECEIVE

Marcados do cliente, mais recentes primeiro (aba "Marcados" da ficha).

### GET /crm/customers/{id}/on-account-eligibility — Permissão: PDV_SALE_MANAGE, PDV_COMANDA_MANAGE ou RECEIVABLE_READ

Pré-checagem do "Marcar" para o PDV:

```json
// GET /crm/customers/42/on-account-eligibility?channel=BALCAO
{ "eligible": false, "reasons": ["CUSTOMER_HAS_OVERDUE"], "creditLimit": 200.00,
  "openBalance": 50.00, "overdueBalance": 40.00, "available": 150.00, "defaultDueDate": "2026-10-31",
  "limitsByChannel": [
    { "channel": "BALCAO", "creditLimit": 200.00, "openBalance": 50.00, "available": 150.00 },
    { "channel": "MESA",   "creditLimit": null,   "openBalance": 0.00,  "available": 100.00 } ] }
```

`reasons`: `CUSTOMER_NOT_ELIGIBLE` (sem tag VIP), `ON_ACCOUNT_NOT_ALLOWED` (operador sem
`PDV_SALE_ON_ACCOUNT`), `CUSTOMER_HAS_OVERDUE`, `CREDIT_LIMIT_EXCEEDED` (nada disponível).
`defaultDueDate` vem de `pdv.on-account.default-due-days`.

- `channel` (opcional, CRM-F011): com ele, `creditLimit`, `openBalance`, `available` e o
  `CREDIT_LIMIT_EXCEEDED` são **do canal** — o PDV manda `BALCAO`, o fechamento de mesa `MESA`. Sem
  ele, do cliente inteiro: `creditLimit` = teto total ou soma dos canais; `available` = soma do que
  cabe nos canais, limitada pelo teto.
- `limitsByChannel` vem sempre, com os dois canais, inclusive para quem nunca marcou.
  `creditLimit: null` = sem limite próprio no canal (vale o padrão); `available` já considera o
  padrão e o teto total.
- `overdueBalance` é sempre do cliente inteiro: vencido em qualquer canal bloqueia os dois.

### POST /receivables/payments?sessionId= — Permissão: RECEIVABLE_RECEIVE, RECEIVABLE_READ ou RECEIVABLE_MANAGE

Até a V210 (CRM-F013) era `PDV_SALE_MANAGE`; a V210 deu `RECEIVABLE_RECEIVE` a todo perfil que a tinha.

Recebe marcado no caixa de **quem recebe**. Exige a sessão `OPEN`, do operador e de hoje (as mesmas
regras da venda).

```json
{ "customerId": 42, "payments": [ { "method": "DINHEIRO", "amount": 50.00 } ], "receivableIds": [9, 12],
  "cashConfirmed": true }
// 200 → { "batchId": 4, "applied": [ { "receivableId": 9, "amount": 20.00, "statusAfter": "QUITADO" } ],
//         "changeAmount": 0.00, "openBalanceAfter": 0.00 }
```

- Sem `receivableIds`, abate do mais antigo (vencimento, depois criação); com eles, só neles e na
  ordem dada.
- Parcial deixa o marcado `PARCIAL`; zerado, `QUITADO`.
- Só `DINHEIRO` pode passar do saldo e gera troco; os demais acima do saldo dão
  `409 PAYMENT_EXCEEDS_BALANCE`. `MARCADO` aqui é `400 INVALID_PAYMENT_METHOD`.
- O valor entra em `payment-totals` como `receivableReceived` e, em dinheiro, no esperado do
  fechamento. O cashback da parte marcada é creditado agora, proporcional.
- **`cashConfirmed` (caixa 62, V173):** com qualquer linha `DINHEIRO`, é obrigatório e `true` — o operador
  confirmou que o valor está na gaveta deste caixa. Sem ele, `400 CASH_CONFIRMATION_REQUIRED`, antes de
  gravar qualquer coisa. Nos demais métodos é ignorado. Não há método padrão: `method` ausente ou inválido
  é `400`.

`400 CASH_CONFIRMATION_REQUIRED`; `403` sessão de outro operador; `409 RECEIVABLE_NOT_OPEN`, sessão
fechada ou de dia anterior. `batchId` é numérico.

### POST /receivables/payment-batches/{batchId}/reverse — Permissão: RECEIVABLE_PAYMENT_REVERSE

V173 — estorna um recebimento de marcado lançado por engano (o caso do caixa 62: R$ 103,00 em `DINHEIRO`
gravados sem o dinheiro entrar). Estorna o **lote inteiro**, a unidade que o operador lançou.

```json
{ "reason": "Caixa 62 — DINHEIRO lançado por engano, a cliente não pagou" }   // @NotBlank, ≤ 500
// 200 → { "batchId": 4, "customerId": 24, "sessionId": 62, "sessionOpenAtReversal": false,
//         "reverted": [ { "receivableId": 9, "amount": 43.00, "statusAfter": "ABERTO" },
//                       { "receivableId": 23, "amount": 60.00, "statusAfter": "ABERTO" } ],
//         "amountsByMethod": { "DINHEIRO": 103.00 }, "openBalanceAfter": 203.00 }
```

- **Append-only:** nada em `receivable_payment` é apagado ou reescrito. O estorno é uma linha em
  `receivable_payment_batch_reversal`, e as somas do caixa ignoram o lote estornado.
- Cada marcado do lote volta a dever o que o lote abateu: `VENCIDO` se o prazo já passou, senão `PARCIAL`
  (sobrou algo pago) ou `ABERTO`; `settledAt` é limpo.
- O cashback creditado na quitação é revertido (lançamento `REVERSED` no ledger). A entrada de cashback não
  guarda o lote: o estorno escolhe a entrada sem item do mesmo pedido lançada até 5 minutos do lote,
  preferindo a de mesmo valor.
- **Caixa aberto:** o lote sai do esperado, do teto da sangria e de `payment-totals` na hora.
  **Caixa já fechado:** `expectedAmount`/`differenceAmount` gravados no fechamento **não** são
  recalculados; o estorno fica anotado (`sessionOpenAtReversal: false`) e aparece em
  `summary.receivableReversed`.
- Publica `RECEIVABLE_PAYMENT_REVERSED`.

`400` motivo ausente; `403` sem a permissão; `404 RECEIVABLE_PAYMENT_BATCH_NOT_FOUND`;
`409 RECEIVABLE_PAYMENT_ALREADY_REVERSED` (um estorno por lote); `409 RECEIVABLE_NOT_OPEN` se um marcado
do lote foi cancelado depois.

### PATCH /receivables/{id}/due-date — Permissão: RECEIVABLE_MANAGE ou RECEIVABLE_RESCHEDULE

Sem teto de prazo para nenhuma das duas (CRM-F013).

`{ "dueDate": "2026-11-15", "reason": "..." }` — renegocia o vencimento de um marcado em aberto
(hoje ou depois; `reason` obrigatório, ≤ 500). `200` com o marcado. Publica
`RECEIVABLE_DUE_DATE_CHANGED`.

### POST /receivables/{id}/cancel — Permissão: RECEIVABLE_MANAGE

`{ "reason": "Lançado no cliente errado" }` — perdão ou erro de lançamento. **Não mexe em estoque**:
para devolver a mercadoria, o caminho é o reembolso do pedido, que já cancela o marcado em aberto.
`409 RECEIVABLE_NOT_OPEN` se não está em aberto. Publica `RECEIVABLE_CANCELLED`.

### PUT /crm/customers/{id}/credit-limit — Permissão: RECEIVABLE_MANAGE ou RECEIVABLE_LIMIT_SET_CAPPED

```json
{ "creditLimit": 200.00, "channel": "BALCAO" }   // limite do balcão
{ "creditLimit": null,   "channel": "MESA" }     // mesa volta ao padrão
{ "creditLimit": 300.00 }                        // sem channel = teto total da soma dos canais
```

`creditLimit` ≥ 0, 2 casas. Cada chamada grava ou apaga **uma linha só** — não toca o outro canal
nem o teto. `null` apaga a linha: o canal volta ao padrão; o total fica sem teto. `204`. Endpoint
próprio, e não campo do `PUT /crm/customers/{id}`: o limite é decisão do gerente e o `PUT` do
cadastro regrava a ficha inteira. `400` valor negativo; `404` cliente inexistente. Publica
`CUSTOMER_CREDIT_LIMIT_CHANGED` com `channel` (`BALCAO`, `MESA` ou `TOTAL`), `before` e `after`.

**Configuração** (`system_config`, sem tela — `/system/config` só aceita chaves `auth.*`):
`pdv.on-account.default-due-days` (default `30`), `pdv.on-account.default-credit-limit` (default
`0`, ou seja, sem limite individual o cliente não marca) e, desde a V142,
`pdv.on-account.default-credit-limit.balcao` / `.mesa` (semeadas com o valor do padrão geral; sem a
chave, vale o padrão geral).

**Teto do vendedor (PDV-F046).** Com só `RECEIVABLE_LIMIT_SET_CAPPED`, `creditLimit` acima de
`pdv.on-account.attendant-max-credit-limit` (padrão `100.00`, vale por canal e para o total) responde
`422 CREDIT_LIMIT_ABOVE_CAP` ("Seu limite máximo é R$ X. Valores maiores só com um gerente."). `null`
(voltar ao padrão) é sempre aceito. Com `RECEIVABLE_MANAGE` não há teto.

### GET /pdv/config/credit-limit-cap — Permissão: PDV_SALE_MANAGE, RECEIVABLE_LIMIT_SET_CAPPED ou RECEIVABLE_MANAGE

`{ "maxCreditLimit": 100.00 }` — o teto de quem chama. `null` para o gerente (`RECEIVABLE_MANAGE`): sem teto.

### PUT /pdv/config/credit-limit-cap — Permissão: RECEIVABLE_MANAGE

`{ "maxCreditLimit": 150.00 }` (≥ 0, 2 casas) → `200 { "maxCreditLimit": 150.00 }`. Limites já dados
acima do novo teto continuam valendo. Publica `ATTENDANT_CREDIT_LIMIT_CAP_CHANGED` (`before`, `after`).

---

## Cashback — `/cashback`

CRM-F003, esta fatia cobre **ganhar** cashback (taxa por abrangência, ledger, lançamento na
conclusão da venda, expiração) e as consultas de saldo/extrato/margem. Resgate no balcão
(`CASHBACK_REDEEM`) e ajuste manual (`CASHBACK_ADJUST`) ficam para uma fatia seguinte, isolada.

### POST /cashback/rates — Permissão: CASHBACK_RATE_MANAGE

```json
{
  "scope": "CATEGORY",       // obrigatório — GLOBAL | CATEGORY | SKU
  "scopeRef": "narguile",    // obrigatório para CATEGORY/SKU; ausente para GLOBAL
  "percent": 6.5,            // obrigatório, 0–100
  "validFrom": null,         // opcional — omitido vale a partir de agora
  "validTo": null            // opcional — omitido é vigência em aberto
}
// Response 201 → CashbackRateResponse
// 409 CASHBACK_RATE_ALREADY_EXISTS (já existe taxa ativa e em aberto para a mesma abrangência)
// 400 VALIDATION_ERROR
```

```json
// CashbackRateResponse
{
  "id": 1,
  "scope": "GLOBAL",
  "scopeRef": null,
  "percent": 3.0,
  "active": true,
  "validFrom": "2026-07-29T00:00:00Z",
  "validTo": null,
  "createdAt": "2026-07-29T00:00:00Z"
}
```

---

### GET /cashback/rates — Permissão: CASHBACK_READ

```
Query params: page (default 0), size (default 20, máx 100)
// Response 200 → Page<CashbackRateResponse>
```

---

### PATCH /cashback/rates/{id} — Permissão: CASHBACK_RATE_MANAGE

```json
// Campo ausente ou nulo é mantido. Não altera scope/scopeRef.
{
  "percent": 4.0,
  "active": null,
  "validTo": null
}
// Response 200 → CashbackRateResponse / 404 CASHBACK_RATE_NOT_FOUND
```

---

### GET /cashback/rates/resolve?sku= — Permissão: CASHBACK_READ

```
// Cadeia SKU → CATEGORY → GLOBAL — devolve a regra ativa e vigente mais específica.
// Response 200 → CashbackRateResponse (body vazio se nenhuma taxa se aplica) / 404 PRODUCT_NOT_FOUND
```

---

### GET /cashback/margin-impact?maxShare= — Permissão: CASHBACK_READ

```
// Produtos cuja taxa vigente consome mais de maxShare% da margem do item (Pricing.marginPercent()).
// Response 200 → CashbackMarginImpactResponse[] / 400 VALIDATION_ERROR (maxShare ausente/fora de 0–100)
```

```json
// CashbackMarginImpactResponse
{
  "sku": "CARV-001",
  "name": "Carvão",
  "marginPercent": 18.2,
  "cashbackPercent": 3.0,
  "marginShareConsumed": 16.48   // cashbackPercent / marginPercent * 100
}
```

---

### GET /cashback/customers/{id} — Permissão: CASHBACK_READ

```
// Response 200 → CashbackBalanceResponse / 404 CUSTOMER_NOT_FOUND
```

```json
// CashbackBalanceResponse
{
  "available": "0.00",     // SUM(amount) das entradas já liberadas (available_at <= now())
  "pending": "3.00",       // ganhos EARNED ainda em carência
  "expiringSoon": "0.00",  // disponível que vence nos próximos 30 dias
  "nextExpiryAt": "2027-01-10T02:59:59Z", // fatia C das fichas: vencimento mais próximo do que ainda pode vencer
  "nextExpiryAmount": 1.50                // a sobra que vence no mesmo dia da loja; os dois nulos se nada vence
}
```
`nextExpiryAt`/`nextExpiryAmount` seguem a regra do `cashbackExpiraEm`/`cashbackExpiraValor` da lista de clientes:
ganho liberado, não anulado, só a parte ainda não resgatada.

---

### GET /cashback/customers/{id}/entries — Permissão: CASHBACK_READ

```
Query params: page (default 0), size (default 20, máx 100)
// Extrato paginado, mais recente primeiro.
// Response 200 → Page<CashbackEntryResponse> / 404 CUSTOMER_NOT_FOUND
```

```json
// CashbackEntryResponse
{
  "id": 10,
  "customerId": 42,
  "orderId": 100,
  "orderItemId": 9,
  "type": "EARNED",         // EARNED | REDEEMED | REVERSED | EXPIRED — só EARNED/EXPIRED são escritos nesta fatia
  "amount": "3.00",
  "availableAt": "2026-08-05T12:00:00Z",   // paidAt + carência (default 7 dias)
  "expiresAt": "2027-02-01T12:00:00Z",     // availableAt + expiração (default 180 dias)
  "reversesEntryId": null,
  "createdAt": "2026-07-29T12:00:00Z"
}
```

Ledger **append-only**: nenhuma linha é atualizada nem deletada. Saldo é sempre
`SUM(amount) WHERE available_at <= now()` — cobre `EARNED` (positivo) e os futuros `REDEEMED`/
`REVERSED`/`EXPIRED` (negativos, referenciando a entrada original via `reversesEntryId`).

---

## Salão — autoatendimento pelo QR — `/public/salao/{token}`, `/salao`, `/pdv`

Referência completa (regras, schema, decisões): [`dominios/vendas-balcao/salao-autoatendimento.md`](dominios/vendas-balcao/salao-autoatendimento.md).

### Público (sem login, rate limit por IP)

| Método | Rota | Resumo |
|---|---|---|
| `GET` | `/public/salao/{token}?dispositivo=` | Cardápio: faixas, essências com faixa e lata aberta ou só fechada (`disponibilidade` `ABERTA`/`FECHADA`, `destaque`, `perfis`), upgrades, adicionais, `acesso` |
| `POST` | `/public/salao/{token}/identificar` | `{cpf?, celular?}` → `{encontrado, nome, vip, faltando, mesasAbertas}` (lista resumida). `nome` = primeiro nome, sem máscara (também em `cadastrar`/`completar`) |
| `POST` | `/public/salao/{token}/cadastrar` | `{nome, celular, cpf, dataNascimento, aceite}` → 201 |
| `POST` | `/public/salao/{token}/completar` | Preenche só o que falta no cadastro |
| `POST` | `/public/salao/{token}/solicitar` | Pede a sessão. **Sem `cpf`/`celular`**, o aparelho com acesso à mesa pede no titular (acompanhante marcado). `pagarNoFinal` para qualquer cliente. Mesa livre fica ocupada no envio: `codigoMesa` já vem no pedido `PENDENTE`; recusado ou expirado sem nada lançado, a mesa fica livre |
| `GET` | `/public/salao/{token}/solicitacoes/{codigo}` | Status do pedido; `codigoMesa` em `PENDENTE` e `ACEITA` (aparelho com acesso); `pagarNoFinal` no `ACEITA` = o que o atendente confirmou (`false` = pagar no caixa agora) |
| `POST` | `/public/salao/{token}/acesso` | `{codigo, dispositivo}` — entra na mesa ocupada como acompanhante |
| `GET` | `/public/salao/{token}/mesa-atual?dispositivo=` | Consumo (toda linha de sessão com `sessao` = linha do tempo), `emAberto`, `chamados`, `ultimaSessao`, `comprasLoja`. Pedido ainda pendente: só o código, sem consumo |
| `POST` | `/public/salao/{token}/chamados` | `{tipo, formaPagamento?, dispositivo}` ou com `comandaRef` + identificação + `confirmacao` → 201 |
| `POST` | `/public/salao/{token}/entrar` | `{cpf?/celular?, confirmacao, dispositivo}` → 204 (só o titular) |
| `POST` | `/public/salao/{token}/minhas-comandas` | `{cpf?/celular?, confirmacao}` → comandas abertas completas (com `comprasLoja`) |

`sessao` (nos itens): `{status, essencia, pagarNoFinal, lancadaEm, inicioEm, entregueEm, recolhidaEm, preparoMin,
naMesaMin}` — `null` fora de `SESSAO`/`ROSH_EXTRA`; na sessão anterior à V132, só `lancadaEm`/`essencia` e `status`
nulo. `comprasLoja`: `[{id, em, itens: [{nome, quantidade, valor}], total}]` — as vendas ligadas pelo
`PUT /pdv/comandas/{id}/store-purchase` com `orderId`; `id` = número do pedido; cancelada/reembolsada fica de fora.
Confirmação: 4 últimos dígitos do celular (identificou-se pelo CPF) ou 3 primeiros do CPF (pelo celular); 5 erros em 15 min → `429 CONFIRMACAO_BLOQUEADA`.

### Admin / PDV

| Método | Rota | Permissão | Resumo |
|---|---|---|---|
| `GET`/`POST` | `/salao/mesas` | `PDV_READ` / `PDV_SESSAO_MANAGE` | Mesas do QR |
| `PUT` | `/salao/mesas/{id}` | `PDV_SESSAO_MANAGE` | Renomeia / ativa |
| `POST` | `/salao/mesas/{id}/regenerar-token` | `PDV_SESSAO_MANAGE` | Invalida o QR impresso |
| `GET` | `/salao/ocupacoes` | `PDV_READ` | Mesas ocupadas com o código (`comandaId` nulo enquanto o pedido do envio está pendente) |
| `GET` | `/salao/essencias-do-dia?data=` | `PDV_READ` | Toda essência com lata aberta ou fechada no Salão + `selecionada`; `essencia.disponibilidade` (`ABERTA`/`FECHADA`/`SEM_FAIXA`), `essencia.motivoFora`, `essencia.perfis`, `essencia.perfisConfigurados`; `origem` (`DIA`/`MODELO`) |
| `PUT` | `/salao/essencias-do-dia?data=` | `PDV_SESSAO_MANAGE` | `{skus}` — destaques; vazio = a data volta ao modelo semanal |
| `POST` | `/salao/essencias-do-dia/copiar?de=&para=` | `PDV_SESSAO_MANAGE` | Copia destaques |
| `GET` | `/salao/essencias-modelo` | `PDV_READ` | `{dias: [{diaSemana: 1..7, skus}]}` — 1 = segunda; sempre os 7 dias |
| `PUT` | `/salao/essencias-modelo/{dia}` | `PDV_SESSAO_MANAGE` | `{skus}` → modelo inteiro. Dia fora de 1..7 → 400 `SALAO_DADOS_INVALIDOS` |
| `POST` | `/salao/essencias-modelo/copiar?de=2&para=3,4` | `PDV_SESSAO_MANAGE` | Copia o modelo de um dia para outros → modelo inteiro |
| `PUT` | `/salao/essencias-perfis` | `PDV_SESSAO_MANAGE` | `{itens:[{sku, perfis}]}` → 204 |
| `GET` | `/pdv/solicitacoes-sessao?status=` | `PDV_READ` | Fila do QR; `proporcao`, `acompanhante` ("Acompanhante de …" em `cliente`) |
| `POST` | `/pdv/solicitacoes-sessao/{id}/aceitar?sessionId=&pagarNoFinal=` | `PDV_COMANDA_MANAGE` | Lança a sessão. Pagar no final: qualquer cliente pede, o atendente confirma — `pagarNoFinal=false` aceita cobrando agora; omitido = como o lead pediu; nunca impõe a quem não pediu. Pago no final exige `PDV_SESSION_PAY_LATER`. Resposta com `pagarNoFinal` (pedido) e `pagarNoFinalAceito` (decidido) |
| `POST` | `/pdv/solicitacoes-sessao/{id}/recusar` | `PDV_COMANDA_MANAGE` | `{motivo?}` |
| `GET` | `/pdv/chamados-mesa?status=ABERTO` | `PDV_READ` | Fila de chamados |
| `POST` | `/pdv/chamados-mesa/{id}/atender` | `PDV_COMANDA_MANAGE` | Idempotente |

---

## Audit Logs — `/audit-logs`

### GET /audit-logs — Permissão: AUDIT_READ

```
Query params:
  username: string  (opcional)
  action:   string  (opcional — ver /audit-logs/actions para valores válidos)
  from:     ISO-8601 datetime (ex: 2026-05-01T00:00:00Z)
  to:       ISO-8601 datetime (ex: 2026-05-31T23:59:59Z)
  page:     int (default: 0)
  size:     int (default: 20, max: 100)
```

```json
// Response 200
{
  "content": [
    {
      "id": 1,
      "who": "admin",
      "action": "USER_LOGGED_IN",
      "target": null,           // "user:joao", "role:ROLE_ADMIN", "permission:USER_READ"
      "details": null,          // JSON string com detalhes extras (pode ser null)
      "ipAddress": "192.168.1.1",
      "timestamp": "2026-05-30T16:00:00Z"
    }
  ],
  "page": 0, "size": 20, "totalElements": 500, "totalPages": 25
}
```

---

### GET /audit-logs/actions — Permissão: AUDIT_READ

Retorna todos os tipos de evento válidos para uso no filtro `?action=`.

```json
// Response 200
["ACCOUNT_LOCKED", "EMAIL_CHANGE_CONFIRMED", "LOGIN_FAILED", ...]
```

**Todos os EventType disponíveis:**

| Grupo | Eventos |
|-------|---------|
| Auth | `USER_LOGGED_IN`, `USER_LOGGED_OUT`, `USER_SESSIONS_CLEARED`, `LOGIN_FAILED`, `ACCOUNT_LOCKED`, `TOKEN_THEFT_DETECTED` |
| Lifecycle | `USER_REGISTERED`, `USER_EMAIL_VERIFIED`, `USER_CREATED`, `USER_DELETED`, `USER_UPDATED`, `USER_EMAIL_CHANGED`, `USER_ROLE_ASSIGNED`, `USER_ROLE_REMOVED`, `USER_ENABLED`, `USER_DISABLED`, `USER_PASSWORD_CHANGED` |
| Password | `PASSWORD_RESET_REQUESTED`, `PASSWORD_RESET_COMPLETED`, `USER_INVITE_ACCEPTED` |
| Email | `EMAIL_CHANGE_REQUESTED`, `EMAIL_CHANGE_CONFIRMED` |
| RBAC | `ROLE_CREATED`, `ROLE_DELETED`, `PERMISSION_CREATED`, `PERMISSION_DELETED`, `PERMISSION_ASSIGNED_TO_ROLE`, `PERMISSION_REMOVED_FROM_ROLE` |
| 2FA | `TOTP_ENABLED`, `TOTP_DISABLED`, `TOTP_BACKUP_CODES_REGENERATED`, `TOTP_REPLACED` |
| DEV | `DEV_ELEVATION_COMPLETED` |
| OAuth | `OAUTH_GOOGLE_LOGIN` |
| Segurança | `ACCESS_DENIED` |

---

## Segurança de usuários, login em etapas e novembro/2026 (V188, V189)

### Login em etapas

`POST /auth/login`, `/auth/2fa/verify` e `/auth/oauth2/google` podem devolver, em 200, uma pendência no lugar dos tokens:

```json
{ "status": "TOTP_ENROLLMENT_REQUIRED", "enrollmentToken": "...", "expiresInSeconds": 600 }
{ "status": "PASSWORD_CHANGE_REQUIRED", "passwordChangeToken": "...", "expiresInSeconds": 600 }
```

| Rota (pública, com rate limit) | Corpo | Resposta |
|---|---|---|
| `POST /auth/password-change-required` | `{ passwordChangeToken, newPassword }` | Tokens, ou `enrollmentToken` |
| `POST /auth/2fa/enroll/setup` | `{ enrollmentToken }` | `{ secret, otpauthUri }` |
| `POST /auth/2fa/enroll/confirm` | `{ enrollmentToken, code }` | `{ backupCodes, tokens }` |

Token inválido: `400 PENDING_LOGIN_TOKEN_INVALID`. Senha recusada ou código errado não gastam o token.

### Ações do admin sobre usuários

| Rota | Permissão |
|---|---|
| `POST /users/{id}/password-reset` | `USER_SECURITY_MANAGE` |
| `PUT /users/{id}/password` `{ temporaryPassword }` | `USER_SECURITY_MANAGE` |
| `GET /users/{id}/security` | `USER_SECURITY_MANAGE` |
| `PUT /users/{id}/2fa/required` `{ required }` | `USER_SECURITY_MANAGE` |
| `DELETE /users/{id}/2fa` | `USER_SECURITY_MANAGE` |
| `GET` e `DELETE /users/{id}/sessions`, `DELETE /users/{id}/sessions/{sessionId}` | `USER_SECURITY_MANAGE` |
| `PUT /users/{id}/email` `{ email }` | `USER_SECURITY_MANAGE` |
| `POST` e `DELETE /users/{id}/avatar` | `USER_UPDATE` |
| `POST /users/{id}/restore` | `USER_STATUS` |

`GET /users?deleted=true` lista as contas excluídas e exige `USER_STATUS`. `PATCH /users/{id}` aceita `fullName` e `phone`:
ausente mantém, `null` limpa.

### Cashback retroativo — Permissão: CASHBACK_ADJUST

`GET /crm/customers/{id}/cashback/retroactive/preview` e `POST /crm/customers/{id}/cashback/retroactive`
`{ expectedCreditAmount }`. Erros: `409 CASHBACK_RETROACTIVE_STALE`; `422 CASHBACK_CUSTOMER_NOT_ELIGIBLE`,
`CASHBACK_NOTHING_TO_CREDIT`, `CASHBACK_GLOBAL_RATE_MISSING`.

### Vendas

- `GET /orders/summary` traz `deliveryFeeTotal` e `serviceFeeTotal`. A soma de `/orders/analytics/payment-methods` é
  `totalRevenueNet + deliveryFeeTotal + serviceFeeTotal`.
- `DELETE /vendas/metas/{yyyy-MM}` (`SALES_GOAL_MANAGE`): 204 ou `404 SALES_GOAL_NOT_FOUND`.
- `SaleRequest.kits[].picks[]` aceita `note` e `discountAmount`. Esse desconto exige `PDV_SALE_DISCOUNT` e conta no teto.
- **Dia comercial (V218).** `GET /loja/horario` (`ORDER_READ`) traz `viradaDoDia` (`"06:00"` por padrão).
  `PUT /loja/horario/virada {"virada": "06:00"}` (`STORE_HOURS_MANAGE`) troca a virada; aceita de `00:00` a `11:59`, e
  fora disso, ou ausente, devolve 400. Venda antes da virada conta no dia anterior em `/orders/analytics/daily`,
  `/orders/analytics/hourly`, `/vendas/metas/{mes}/progresso` (janela do mês e "hoje"), no `dailyRevenue` de
  `/orders/summary` e no dia da semana do mapa de calor; a hora do mapa continua a do relógio. Os endpoints que recebem
  `from`/`to` em instante não mudam: quem chama monta o intervalo com a virada.
- `GET /orders/analytics/customers`: cada linha ganha `phoneLast4`, os 4 últimos dígitos do contato do cliente, ou `null`,
  para distinguir homônimos.
- **Produto em teste (V219, redefinido na V222).** `PUT /estoque/products/{sku}/produto-teste {"testProduct": true}`
  (`ESTOQUE_PRODUCT_MANAGE`, só SKU pai, 404 se não existe) e `testProduct` no `PATCH /estoque/products/{sku}`;
  `GET /estoque/products/produto-teste` (`ESTOQUE_PRODUCT_READ`) lista os SKUs marcados; `testProduct` vem no detalhe, no
  PATCH e nas listas do produto. **Desde a V222 produto teste é produto em avaliação de compra e as vendas dele são
  reais:** a exclusão da V219 ("venda de teste sai dos indicadores") foi retirada de todas as consultas. Marcar abre um
  teste (ver *Produtos em teste* abaixo); desmarcar sem decisão descarta o teste aberto. Mudança gera
  `PRODUCT_TEST_FLAG_CHANGED`. O selo "Em teste" chega como `testProduct` em `/orders/analytics/top-products` e em
  `topProductsByMargin` de `/financeiro/margem`.
- **Produtos em teste (V222).** Todos com `ESTOQUE_PRODUCT_MANAGE`:
  - `GET /estoque/testes?status=EM_TESTE|PARA_DECIDIR|ENCERRADO&sort=MAIS_RAPIDO|MAIS_LENTO|PERCENT_VENDIDO|PRAZO` —
    `{items: TesteResumo[], contadores: {EM_TESTE, PARA_DECIDIR, ENCERRADO}}`, sem paginação; padrão `EM_TESTE`;
    `ENCERRADO` traz os últimos 100. Ler também passa para `PARA_DECIDIR` o teste vencido que o job não pegou.
  - `GET /estoque/products/{sku}/teste` (SKU pai ou variação) — `{atual: TesteDetalhe|null, historico: [...]}`. O detalhe
    traz `metricas` (lote, vendidos, restantes, % vendido, % em 30 dias, tempo médio/mediano FIFO, ritmo semanal,
    projeção, receita, custo...), `variantes`, `serie` (um ponto por dia) e `sugestoes` (`estoqueMinimo`,
    `recompraQtd`, `precoLiquidacao`). 404 `PRODUCT_NOT_FOUND`.
  - `POST /estoque/products/{sku}/teste/decisao {veredito, observacao?, estoqueMinimo?, recompraQtd?, estenderDias?,
    acaoReprovado?}` — `APROVADO` desmarca, grava o ponto de reposição (`estoqueMinimo` obrigatório no produto simples) e,
    com `recompraQtd > 0`, põe o SKU na Lista de reposição; `OBSERVAR` exige `estenderDias` 15 ou 30 e volta a
    `EM_TESTE` com o lote original; `REPROVADO` exige `acaoReprovado` (`LIQUIDAR`, `MANTER`, `DESATIVAR_AO_ZERAR`) e
    desmarca. Responde como o GET. Erros: `400 INVALID_PRODUTO_TESTE`, `404 PRODUTO_TESTE_NOT_FOUND` (sem teste aberto),
    `409 PRODUTO_TESTE_DECIDIDO`. Auditoria `PRODUTO_TESTE_DECIDIDO`.
  - `PATCH /estoque/products/{sku}/teste {inicioEm?, prazoDias?}` — reprograma o teste aberto e recalcula; `400` com
    `prazoDias < 1`, `inicioEm` no futuro ou corpo vazio. Auditoria `PRODUTO_TESTE_ALTERADO`.
  - `GET` e `PUT /estoque/config {testePrazoDias, testeAprovarPercent, testeReprovarPercent, reposicaoSemanas,
    recompraSemanas}` — `400` se `reprovar >= aprovar`, percentuais fora de 0–100, prazo ou semanas < 1. Auditoria
    `ESTOQUE_CONFIG_UPDATED`.
  - Veredito sugerido: `APROVADO` com `percentVendido >= testeAprovarPercent` ou lote esgotado antes do prazo,
    `REPROVADO` abaixo de `testeReprovarPercent`, `OBSERVAR` entre os dois. O lote que esgota vai para `PARA_DECIDIR` na
    hora da movimentação; o vencido, pelo job das 00:10 (`ProdutoTesteVencidosJob`), com notificação.
    `GET /dashboard/atencao` ganha o tipo `PRODUTO_TESTE` (um item por teste esperando decisão, `quantidade` nula,
    `acoes: [{rotulo, link}]` com o veredito sugerido e "Ver teste").
- **Caixas (V223, V224).** Subdivisão do saldo de um SKU em caixas fechadas e abertas, como o lote (EST-F008):
  `saldo = soltas + Σ restante(ABERTA) + Σ inicial(FECHADA)`. As soltas não são guardadas, saem da conta.
  - `PUT /estoque/products/{sku}/box-controlled {"enabled": true}` (`ESTOQUE_PRODUCT_MANAGE`) → 204. Vale para produto
    sem variações ou para a variação. Ligar não cria caixa: o saldo inteiro vira soltas. Desligar esvazia as caixas
    fechadas e abertas (`VAZIA`, `closeReason = CONTROLE_DESLIGADO`) e o saldo não muda. 422
    `BOX_CONTROL_NOT_ALLOWED` com `reason`: `CIGARRO` (SKU numa embalagem de cigarro ou categoria de cigarro), `KIT`,
    `SO_ESTRUTURA` (base de produto com variações não vendável), `SESSAO`, `LOTE`. 404 `PRODUCT_NOT_FOUND`. Auditoria
    `STOCK_BOX_CONTROL_CHANGED`.
  - Entrada com composição: `boxComposition {boxes: [12, 12, 8], loose: 0}` em `POST /estoque/movements` (só
    `ENTRADA`), em cada item de `POST /compras/goods-receipts` e em cada override de `POST /compras/nfe-confirm`. Cada
    caixa ≥ 1 e `Σ boxes + loose` = quantidade, senão 400 `BOX_COMPOSITION_MISMATCH` (também quando vem em movimento
    que não é `ENTRADA`). SKU sem o interruptor ligado: 422 `BOX_CONTROL_DISABLED`. As caixas nascem `FECHADA` com
    código `CX-0001`, `CX-0002`... (sai do id, nunca reutilizado) e voltam na resposta para as etiquetas:
    `boxesCreated [{id, code, units}]` no saldo do movimento e `boxesCreated [{id, code, units, sku, productName}]` no
    primeiro item de cada SKU do recebimento/NF-e. Sem composição, a entrada entra solta, como antes.
  - Consumo em toda `SAIDA` (venda, comanda, reserva, manual): primeiro as soltas, depois a aberta mais antiga, depois
    abre a fechada mais antiga (recebimento mais antigo). Venda fracionada tira a unidade inteira de cima da caixa e o
    resto vira solto. Caixas que não cobrem não geram erro (o saldo é quem valida). Abertura por venda grava
    `openReason = VENDA`, o operador e o pedido; a manual grava `MANUAL`. Auditoria `STOCK_BOX_OPENED`.
  - `AJUSTE` (valor absoluto) em SKU controlado por caixas: 422 `BOX_CONTROLLED_ABSOLUTE_ADJUST` (a contagem cega das
    próximas fatias é o caminho). Devolução e outras `ENTRADA` sem composição voltam como soltas.
  - `POST /pdv/sessions/{id}/sales` devolve `boxesOpened [{sku, productName, code, units}]` com as caixas que a venda
    abriu.
  - `GET /estoque/products/{sku}/boxes?warehouseCode=&status=FECHADA,ABERTA` (`ESTOQUE_PRODUCT_READ`) —
    `[{id, code, sku, warehouseCode, status, initialUnits, remainingUnits, receivedAt, openedAt, openedBy, openReason,
    openOrderNumber, emptiedAt, lostAt}]`, recebimento mais antigo primeiro; sem `warehouseCode`, todos os depósitos.
  - `POST /estoque/products/{sku}/boxes/{id}/open?warehouseCode=` e `POST .../boxes/open-oldest?warehouseCode=`
    (`ESTOQUE_PRODUCT_READ`: o operador do PDV abre) → a caixa. 404 `STOCK_BOX_NOT_FOUND`, 409 `BOX_NOT_CLOSED`, 409
    `NO_CLOSED_BOX`. O saldo não muda.
  - `GET /estoque/products/{sku}/boxes/last-composition` (`ESTOQUE_PRODUCT_READ`) → `{boxes, loose}` da última entrada
    com caixas (sugestão para a próxima) ou 204.
  - `boxControlled` e `boxSummary {closed, closedUnits, open: [{code, remaining, initial}], loose}` no produto e em cada
    variação: no detalhe e nas duas listas de `GET /estoque/products`. O resumo é do depósito padrão
    (`estoque.warehouse.default-code`; na lista do catálogo, o `warehouseCode` do filtro) e, sem padrão configurado,
    a soma dos depósitos. Nulo quando o SKU não é controlado por caixas.
  - `GET /estoque/boxes/alerts?warehouseCode=` (`ESTOQUE_PRODUCT_MANAGE`) → `[{tipo, sku, productName, warehouseCode,
    boxCodes, dias}]`. `CAIXA_ABERTA_PARADA`: caixa aberta sem venda do SKU há mais de `boxIdleDays` dias, contando da
    abertura quando ela é mais recente. `CAIXAS_ABERTAS_MULTIPLAS`: mais de uma aberta do mesmo SKU no mesmo depósito
    (`dias` nulo).
  - `/estoque/config` ganha `boxIdleDays` (padrão 7, ≥ 1); no `PUT` é opcional e, ausente, mantém o atual.
- **Contagem cega (V225–V227), fatia B.** Ver [Contagem cega](#contagem-cega--estoquestock-counts-blind-true--permissão-estoque_product_read).
  `FECHADA` → `APROVADA` no balanço; `GET /estoque/stock-counts?status=`; `/estoque/config` ganha `countAutoRecount`
  (padrão `true`; ausente no `PUT`, mantém). Abrir, cancelar e consultar contagens passou a aceitar também `ESTOQUE_PRODUCT_READ`.
- **Contagem cega (V228), fatia C.** `GET /{id}/review`, `GET /{id}/items/{sku}/movements` e `POST /{id}/approve`
  (só `ESTOQUE_STOCK_MANAGE`); cigarro por modelo (item `CIGARRO`, `PUT` com `packaging`, `cigarro.skus` no item);
  `INVALID_COUNT_DECISION` (400) e `COUNT_ITEM_ALREADY_APPROVED` (409). Ver [Revisão e aprovação](#revisão-e-aprovação-da-contagem-cega--permissão-estoque_stock_manage).
- **Contagem cega, fatia D (sem migração).** `GET /estoque/stock-counts/{id}/export?format=csv|pdf`,
  `GET /estoque/stock-counts/last-by-category` e `GET /estoque/losses` (só `ESTOQUE_STOCK_MANAGE`). Ver
  [Exportação, última contagem por categoria e perdas](#exportação-última-contagem-por-categoria-e-perdas--permissão-estoque_stock_manage).
  `GET /dashboard/atencao` ganha `CONTAGEM_REVISAO`, um item por contagem em `EM_REVISAO`, **só para quem também tem
  `ESTOQUE_STOCK_MANAGE`**: título "Contagem #12 aguardando aprovação", detalhe "7 diferenças · −R$ 184,30 (custo)",
  `quantidade` = itens com diferença, `total` = diferença a custo (com sinal), link `/app/estoque/contagem?id={id}`. Nível
  `PERIGO` quando falta caixa fechada, senão `ALERTA`.
- **Catálogo › lista no servidor (V220, V221).** `GET /estoque/products` passa a filtrar, ordenar e paginar no banco
  quando vem qualquer parâmetro novo, uma ordenação nova ou lista separada por vírgula em `category`/`brand`; sem isso,
  o comportamento antigo não muda.
  - Parâmetros: `vendasDe`/`vendasAte` (dias, juntos; janela em dias comerciais, a anterior tem o mesmo tamanho),
    `warehouseCode`/`depositoId`, `situacao` (`ATIVO,SEM_ESTOQUE,INATIVO,EXCLUIDO`), `estoqueSituacao`
    (`CRITICO,ZERADO,NEGATIVO,EXCESSO`), `semVendaDias`, `nuncaVendido`, `emAlta`, `semFoto`, `semCusto`, `semEan`,
    `semCategoria`, `semMarca`, `margemBaixa` (abaixo de `precificacao.margem.baixa-percent`, padrão 20), `margemNegativa`,
    `promocao`, `superPromo`, `canal` (`PDV,MARKETPLACE,SALAO,FORA_MARKETPLACE`), `comVariacoes`, `essencia`,
    `itemSalao`, `produtoTeste`, faixas `preco|custo|margem|estoque|cobertura|vendidos` + `Min`/`Max`, `fornecedorId`
    (fornecedor da última compra), `cadastradoDe`/`Ate`, `ultimaVendaDe`/`Ate`, `atributo=Sabor:Uva`. `emAlta`, `EXCESSO`,
    `cobertura*` e `vendidos*` exigem a janela.
  - Ordenações novas: `PRECO_CUSTO`, `MARGEM_PERCENT`, `LUCRO_UNIDADE`, `ESTOQUE`, `VALOR_ESTOQUE`, `COBERTURA_DIAS`,
    `VENDIDOS_PERIODO`, `FATURAMENTO_PERIODO`, `ULTIMA_VENDA`, `CREATED_AT`, `UPDATED_AT`. Nulos no fim nos dois
    sentidos, desempate por nome e id.
  - Cada item ganha `estoqueAtual`, `vendidosPeriodo`, `vendidosPeriodoAnterior`, `faturamentoPeriodo`, `ultimaVendaEm`,
    `coberturaDias`, `lucroUnidade`, `valorEstoque`, `createdAt`, `updatedAt`, `testProduct` e, em teste, `teste:
    {diaAtual, prazoDias, percentVendido}`. Campos de venda nulos sem a janela.
  - "Venda" = status de receita dos indicadores, sem reembolsado; variação conta no pai, kit como o kit; venda de
    produto em teste conta. Valor que não dá para entender → `400 INVALID_FILTER` com o nome do parâmetro.
- **Histórico de metas.** `GET /vendas/metas?de=2025-12&ate=2026-12` (`ORDER_READ`, até 24 meses, senão
  `400 INVALID_REPORT_PERIOD`): um item por mês com `month`, `goal`/`stretchGoal` (os que valiam no mês; `null` = sem
  meta), `goalUpdatedBy`/`goalUpdatedAt`, `revenue`, `orders`, `averageTicket`, `bestDay`/`bestDayRevenue` (dia comercial;
  `null` sem venda) e `partial` (mês corrente). Mesma regra de receita do `/progresso`.
- **Mês fechado.** `PUT` e `DELETE /vendas/metas/{yyyy-MM}` de mês anterior ao corrente (dia comercial) exigem
  `?confirmarMesFechado=true`; sem ele, `409 CLOSED_MONTH_GOAL`. Com ele, além de `SALES_GOAL_UPDATED`/`_DELETED` (que
  agora levam `previousAmount`, `previousStretchAmount` e `closedMonth`), é auditado `SALES_GOAL_CLOSED_MONTH_CHANGED`.
- **Mais vendidos (carrossel).** `GET /orders/analytics/top-products` ganha `prevFrom`/`prevTo` (período anterior) e
  `kind=ESSENCIA` (sabores mais usados nas sessões: `essence_sku`/`essence_sku2` das linhas de sessão em pedido pago;
  exige `from`/`to`; `revenue` nulo). Cada item ganha `tipo` (`PRODUTO`|`SESSAO`|`ESSENCIA`), `imageUrl`, `brand`,
  `categoryName`, `estoque` (físico − reservado, somado nos depósitos), `estoqueMinimo`/`estoqueCritico` (ponto de
  reposição) — os três só na aba Produtos — e `posicaoAnterior` (`null` = fora do top 50 anterior ou sem `prevFrom`).
  Sessão antiga que congelou `SESS-n` como nome sai com o nome da faixa. Empate desempata pelo outro critério.
- **Dashboard.** `GET /dashboard/atencao`: caixa esquecido passou de 12h para **16h** (título "Caixa #407 aberto há 1 dia",
  `total` = vendido no caixa, detalhe "R$ 6.140,00 vendidos · aberto por ana"); novos `MESAS_ABERTAS` (comanda aberta há
  mais de 4h, link `/app/salao/mesas`) e `CARRINHOS` (carrinho do app com itens mexido nas últimas 24h, link
  `/app/central-pedidos/app`). `GET /dashboard/atividade`: frases de `SALES_GOAL_UPDATED`/`_DELETED` ("Meta de dezembro
  alterada: R$ 4.000 → R$ 5.000"), `CUSTOMER_CREDIT_LIMIT_CHANGED` ("Limite de crédito de Fernanda Alves: R$ 100 → R$ 200")
  e `PRODUCT_TEST_FLAG_CHANGED`; tipos novos `META_ALTERADA`, `LIMITE_CREDITO`, `PRODUTO_TESTE` e `OUTRO` (ação do feed sem
  frase própria: "Alteração registrada", nunca o código).

### Estoque

`GET /estoque/products` aceita `visibleInMarketplace`.

### E-mails que falharam — ROLE_DEV

`GET /failed-emails/{id}` devolve `{ id, type, recipient, subject, html, error, createdAt, resendCount, lastResendAt,
lastResendStatus, lastResendError }`. `POST /failed-emails/{id}/resend` devolve o mesmo corpo: 200 mesmo com nova recusa do
provedor (`lastResendStatus = FAILED`), `429` a menos de 30 s do reenvio anterior. A falha expira em 30 dias.

## Notificações — `/notifications`

Todas as rotas exigem autenticação Bearer. Operações são sempre escopadas ao usuário autenticado — não é possível ler ou marcar notificações de outro usuário.

### GET /notifications — Autenticado

Lista as notificações do usuário. Suporta filtro por não-lidas e paginação.

| Parâmetro | Tipo | Default | Descrição |
|-----------|------|---------|-----------|
| `unreadOnly` | boolean | `false` | Se `true`, retorna apenas notificações não lidas |
| `page` | int | `0` | Número da página (começa em 0) |
| `size` | int | `20` | Tamanho da página (máx. 100) |

```json
// Response 200
{
  "content": [
    {
      "id": 1,
      "type": "PASSWORD_CHANGED",
      "title": "Senha alterada",
      "body": "Sua senha foi alterada. Se não foi você, contate o suporte.",
      "read": false,
      "readAt": null,
      "createdAt": "2026-06-09T03:04:00Z"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1
}
```

---

### GET /notifications/{id} — Autenticado

Só do dono, senão `404 NOTIFICATION_NOT_FOUND`. Os alertas técnicos trazem `details` (pares rótulo e valor) e, na falha de
e-mail, `metadata.failedEmailId`.

### GET /notifications/unread-count — Autenticado

Retorna o total de notificações não lidas do usuário autenticado.

```json
// Response 200
{ "count": 3 }
```

---

### PATCH /notifications/{id}/read — Autenticado

Marca uma notificação específica como lida. Silencioso se a notificação não pertencer ao usuário autenticado (não retorna 403 — por design, para não vazar IDs).

```
// Response 204 No Content
```

---

### PATCH /notifications/read-all — Autenticado

Marca todas as notificações do usuário autenticado como lidas.

```
// Response 204 No Content
```

---

### DELETE /notifications/{id} — Autenticado

Remove permanentemente uma notificação do usuário autenticado. Silencioso se a notificação não pertencer ao usuário (não retorna 403 — por design, para não vazar IDs).

```
// Response 204 No Content
```

---

### POST /notifications/stream-ticket — Autenticado

Emite um bilhete de uso único para abrir o stream SSE (PLAT-C051).

```json
// Response 200
{ "ticket": "kK3v9c1Zx0aQ8m2s7Lb4eR6tY5uI1oP3aS0dF7gH9jK", "expiresInSeconds": 30 }
```

**Existe porque a API `EventSource` do navegador não envia headers.** Sem isto,
`GET /notifications/stream` respondia 401 para todo cliente de navegador — não por causa do token,
mas porque a requisição chegava sem autenticação nenhuma — e notificação em tempo real simplesmente
não existia. O efeito extrapolava o endpoint: o cliente reagia ao 401 refazendo a sessão, estourava
o rate limit do `/auth/refresh` e derrubava o usuário no meio de qualquer fluxo.

**Não é um token de acesso.** Vale para uma rota, um uso e 30 segundos, e é queimado na abertura —
cada reconexão precisa de um bilhete novo. A alternativa óbvia, aceitar o JWT em `?token=`, foi
recusada: query string entra em log de acesso, histórico de proxy e cabeçalho `Referer`, e o access
token vale 15 minutos em **toda** a API.

---

### GET /notifications/stream — Autenticado (Bearer **ou** `?ticket=`)

Abre uma conexão SSE (Server-Sent Events) para receber notificações em tempo real. Cada notificação persistida é enviada como evento `notification` no stream.

| Detalhe | Valor |
|---------|-------|
| Content-Type | `text/event-stream` |
| Timeout | 30 minutos |
| Nome do evento SSE | `notification` |
| Autenticação | `Authorization: Bearer` **ou** `?ticket=` de `POST /notifications/stream-ticket` |
| Rate limit | bucket `notifications-stream`, **por usuário** (30/min) — antes era por IP, e num salão atrás de um NAT um cliente em laço de reconexão consumia o balde de todos |
| Limite de streams | 10 abertos por usuário (`notification.sse.max-connections-per-user`). Acima disso, **429** `SSE_CONNECTION_LIMIT` com `Retry-After: 30` — não é sessão expirada: espere e reconecte (ECM-F013; antes saía 401) |

```
GET /notifications/stream?ticket=kK3v9c1Zx0aQ8m2s7Lb4eR6tY5uI1oP3aS0dF7gH9jK
```

O Bearer continua funcionando e tem precedência: quem consegue mandar o header (curl, integração
servidor-a-servidor) não precisa de bilhete. O caminho do bilhete só age quando não há autenticação
nenhuma no contexto.

```
// Exemplo de evento recebido
event: notification
data: {"id":42,"type":"PASSWORD_CHANGED","title":"Senha alterada","body":"...","read":false,"readAt":null,"createdAt":"2026-06-09T03:04:00Z"}
```

**ECM-F012/F013 — eventos da Central de Pedidos.** No mesmo stream, para quem tem `ONLINE_ORDER_READ`,
sai depois do commit um evento efêmero (nada é gravado) com o mínimo para a Central de Pedidos decidir se
relê. **O nome do evento SSE é o próprio tipo** (`event: ORDER_CREATED`), e o JSON repete o tipo em
`type`. `event: notification` continua reservado às notificações. Balcão não gera evento.

| `type` | Campos |
|---|---|
| `ORDER_CREATED` | `orderId`, `channel` (`MARKETPLACE`/`MESA`), `orderNumber` (nulo no pedido do app até a liquidação), `createdAt` |
| `ORDER_STATUS_CHANGED` | `orderId`, `channel`, `from`, `to` |
| `ORDER_FULFILLMENT_CHANGED` | `orderId`, `channel` (sempre `MARKETPLACE`), `from`, `to` — etapa do atendimento do pedido do app (aceite, pronto, saiu, entregue, recusa, expiração) |
| `SOLICITACAO_CREATED` | `solicitacaoId`, `mesa` |
| `SOLICITACAO_UPDATED` | `solicitacaoId`, `status` (`ACEITA`/`RECUSADA`) |
| `CHAMADO_CREATED` | `chamadoId`, `mesa`, `tipo` |
| `CHAMADO_UPDATED` | `chamadoId`, `status` |

```
event: ORDER_STATUS_CHANGED
data: {"type":"ORDER_STATUS_CHANGED","orderId":7,"channel":"MARKETPLACE","from":"AGUARDANDO_PAGAMENTO","to":"CONCLUIDO"}
```

A expiração de solicitação e de chamado do QR (30 min) é calculada na leitura, não gravada, e por isso
não gera evento. Como as notificações, o stream só alcança quem está conectado na mesma instância.

---

### GET /notifications/preferences — Autenticado

Retorna as preferências de notificação do usuário para todos os `NotificationType`. Tipos sem preferência explícita retornam com `inAppEnabled: true, emailEnabled: true` (padrão).

```json
// Response 200
[
  { "type": "PASSWORD_CHANGED", "inAppEnabled": true, "emailEnabled": true },
  { "type": "ACCOUNT_LOCKED",   "inAppEnabled": true, "emailEnabled": false },
  ...
]
```

---

### PUT /notifications/preferences/{type} — Autenticado

Atualiza a preferência de notificação para um tipo específico. O path `{type}` deve ser um valor válido de `NotificationType`.

```json
// Request body
{ "inAppEnabled": false, "emailEnabled": true }

// Response 200
{ "type": "PASSWORD_CHANGED", "inAppEnabled": false, "emailEnabled": true }
```

| Status | Condição |
|--------|----------|
| 200 | Preferência atualizada com sucesso |
| 400 `INVALID_ENUM_VALUE` | `{type}` inválido — não é um `NotificationType` reconhecido; a mensagem de erro lista os valores aceitos |
| 401 | Sem autenticação |
| 429 | Rate limit atingido — header `Retry-After: <seg>` |

---

### Tipos de notificação (`NotificationType`)

| Tipo | Evento que dispara | Quem recebe | E-mail |
|------|-------------------|-------------|--------|
| `PASSWORD_CHANGED` | `USER_PASSWORD_CHANGED`, `PASSWORD_RESET_COMPLETED`, `OAUTH_GOOGLE_LINKED` (primeiro login com Google) | o próprio usuário | ✅ alerta com data, IP e dispositivo |
| `ACCOUNT_LOCKED` | `ACCOUNT_LOCKED` | o próprio usuário | ✅ alerta com data, IP e dispositivo |
| `TOTP_ENABLED` | `TOTP_ENABLED` | o próprio usuário | ✅ alerta com data, IP e dispositivo |
| `TOTP_DISABLED` | `TOTP_DISABLED` | o próprio usuário | ✅ alerta com data, IP e dispositivo |
| `TOKEN_THEFT_DETECTED` | `TOKEN_THEFT_DETECTED` | o próprio usuário | ✅ alerta com data, IP e dispositivo |
| `EMAIL_CHANGED` | `USER_EMAIL_CHANGED` (só in-app), `EMAIL_CHANGE_CONFIRMED` | o próprio usuário | ✅ confirmação no endereço **novo** |
| `ROLE_ASSIGNED` | `USER_ROLE_ASSIGNED` | o próprio usuário | ✅ |
| `ROLE_REMOVED` | `USER_ROLE_REMOVED` | o próprio usuário | ✅ |
| `ACCOUNT_DISABLED` | `USER_DISABLED` | o próprio usuário | ✅ |
| `SYSTEM` | lote vencendo, kit bloqueado, ponto de reposição (in-app) | `ESTOQUE_STOCK_MANAGE` | ❌ |
| `ESTOQUE` | produto abaixo do ponto de reposição | `ESTOQUE_STOCK_MANAGE` | ✅ um e-mail por operação, com todos os SKUs |
| `CAIXA` | `CASH_SESSION_OPENED`, `CASH_MOVEMENT_REGISTERED`, `CASH_SESSION_CLOSED`, caixa aberto há 12h (job de hora em hora, também para o operador) | `FINANCEIRO_READ` (abertura e sangria/suprimento não vão para quem fez) | ✅ fechamento com conferência da gaveta, vendas por forma de pagamento, fiado e sangrias |
| `OPERACAO` | `ORDER_CANCELLED`, `ORDER_REFUNDED`, `ORDER_PAYMENT_CORRECTED`, `PRODUCT_PRICE_CHANGED` | `FINANCEIRO_READ` (menos quem fez) | ✅ |
| `RESUMO` | job diário às 8h (`email.digest.cron`) | `FINANCEIRO_READ` | ✅ vendas de ontem por canal, mais vendidos, caixas do dia e fiado vencido |
| `DEV` | `BUG_REPORT_CREATED`, `INTEGRATION_UPDATED`, `PAYMENT_WEBHOOK_FAILED`, eventos de segurança e de RBAC, erro 500, falha de envio de e-mail | `ROLE_DEV` | ✅ (falha de envio de e-mail só in-app); repetições agrupadas por 15 min |

Fora das preferências também: **fiado** para o cliente — comprovante ao marcar (`RECEIVABLE_CREATED`), lembrete 3 dias antes e no dia do vencimento (job às 9h, `pdv.on-account.reminder.cron`) e confirmação de pagamento (`RECEIVABLE_PAID`).

Fora das preferências: **boas-vindas** (`USER_EMAIL_VERIFIED`, `USER_CREATED`) e e-mails do **comprador** — confirmação, status, cancelamento/reembolso (só pedidos `MARKETPLACE`, com itens e valores) e comprovante do PDV (`POST /pdv/sales/{id}/receipt/email`). O motivo digitado em `/cancel` e `/refund` não vai ao cliente; só o da recusa vai. Todos os e-mails usam nome, logo e rodapé de Dados da loja; links do painel usam `email.app-base-url` (`EMAIL_APP_BASE_URL`) e os do app do cliente usam `email.market-base-url` (`EMAIL_MARKET_BASE_URL`; vazia, o e-mail sai sem o link).

> **Preferências:** o comportamento de cada coluna ("in-app" e "email") pode ser sobrescrito individualmente via `PUT /notifications/preferences/{type}`. O `NotificationEventListener` verifica as preferências antes de persistir ou enviar email.

---

## Stats — `/stats`

### GET /stats — Permissões: USER_READ **e** ROLE_READ

```json
// Response 200
{
  "totalUsers": 100,
  "activeUsers": 95,
  "disabledUsers": 5,
  "totalRoles": 3,
  "totalPermissions": 25
}
```

---

## System Config — `/system/config`

Gerenciamento de feature flags em runtime. Apenas flags da whitelist `PUBLIC_KEYS` podem ser alteradas via API (`auth.google.enabled`, `auth.google.register.enabled`, `auth.registration.enabled`, `auth.forgot-password.enabled`). Flags de sistema como `security.maintenance.enabled` e `security.2fa.required` só podem ser alteradas diretamente no banco.

### GET /system/config/public — Público

Retorna as feature flags públicas (sem autenticação). Inclui apenas as chaves da whitelist que existem no banco.

```json
// Response 200
{
  "auth.google.enabled": "true",
  "auth.google.register.enabled": "true",
  "auth.registration.enabled": "true",
  "auth.forgot-password.enabled": "true"
}
```

### GET /system/config — Autoridade: DEV_ELEVATED

Retorna todas as feature flags do banco.

```json
// Response 200
{
  "auth.google.enabled": "true",
  "auth.registration.enabled": "true",
  "security.maintenance.enabled": "false",
  "security.2fa.required": "false",
  "module.audit-logs.enabled": "true",
  "module.roles.enabled": "true"
}
```

**Erros:** `401` sem autenticação, `403` sem `DEV_ELEVATED`.

### PUT /system/config/{key} — Autoridade: DEV_ELEVATED

Atualiza uma flag da whitelist pública.

```json
// Request body
{ "value": "false" }
```

| Campo | Tipo | Validação |
|-------|------|-----------|
| `value` | string | `@NotNull`, máximo 255 caracteres |

**Responses:**
- `204 No Content` — atualizado com sucesso (evicta cache imediatamente)
- `400 INVALID_ARGUMENT` — chave não está na whitelist ou body inválido
- `401` — sem autenticação
- `403` — sem `DEV_ELEVATED`

---

## System Info — `/system/info`

### GET /system/info — Autoridade: DEV_ELEVATED

Retorna informações do ambiente ativo. Útil para diagnosticar qual perfil está rodando.

```json
// Response 200
{
  "status": "UP",
  "profile": "dev",
  "profiles": ["dev"]
}
```

**Erros:** `401` sem autenticação, `403` sem `DEV_ELEVATED`.

---

## Tipos TypeScript

```typescript
// ---- Tokens ----

interface TokenPairResponse {
  accessToken: string;
  refreshToken: string;      // também enviado como cookie HttpOnly
  tokenType: 'Bearer';
  expiresIn: number;         // segundos — 900 (15 min) em dev
}

interface TwoFactorChallengeResponse {
  status: 'PENDING_2FA';
  challengeToken: string;
  expiresInSeconds: number;  // 300 (5 min)
}

type LoginResponse = TokenPairResponse | TwoFactorChallengeResponse;

// Discriminador:
function isPending2FA(r: LoginResponse): r is TwoFactorChallengeResponse {
  return (r as TwoFactorChallengeResponse).status === 'PENDING_2FA';
}


// ---- User ----

// Retornado por GET /users, GET /users/{id}, POST /users, PATCH /users/{id}
interface UserResponse {
  id: number;
  username: string;
  enabled: boolean;
  email: string | null;
  emailVerified: boolean;
  avatarUrl: string | null;  // URL pública do avatar ou null se sem avatar
  createdAt: string;         // ISO-8601
  roles: string[];           // ex: ["ROLE_ADMIN"]
  permissions: string[];     // ex: ["USER_READ", "ROLE_READ"]
}

// Retornado por GET /users/me e PATCH /users/me
// Adiciona pendingEmail ao UserResponse (troca de email em andamento)
interface UserProfileResponse extends UserResponse {
  pendingEmail: string | null;  // não-nulo = código enviado ao novo endereço, aguardando confirmação
}

// Retornado por POST /users/me/avatar
interface AvatarUploadResponse {
  avatarUrl: string;  // nova URL — use como novo valor de UserProfileResponse.avatarUrl
}


// ---- RBAC ----

interface RoleResponse {
  id: number;
  name: string;          // sempre prefixo ROLE_
  permissions: string[];
}

interface PermissionResponse {
  id: number;
  name: string;
}


// ---- Paginação ----

interface PageResult<T> {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
}


// ---- Session ----

interface SessionInfo {
  id: number;
  createdAt: string;    // ISO-8601
  expiresAt: string;
  ipAddress: string | null;
  userAgent: string | null;
}


// ---- Audit ----

interface AuditLogEntry {
  id: number;
  who: string;
  action: string;           // EventType
  target: string | null;    // "user:x", "role:y", "permission:z"
  details: string | null;   // JSON string — parsear se precisar
  ipAddress: string | null;
  timestamp: string;        // ISO-8601
}


// ---- Stats ----

interface StatsResponse {
  totalUsers: number;
  activeUsers: number;
  disabledUsers: number;
  totalRoles: number;
  totalPermissions: number;
}


// ---- Erros ----

interface ApiError {
  message: string;
  errorCode: string;
  timestamp: string;   // ISO-8601
  path: string;
  traceId: string;
}

// 2FA Setup
interface TotpSetupResponse {
  secret: string;
  otpauthUri: string;   // renderizar como QR code
}

interface TotpConfirmResponse {
  backupCodes: string[];  // 8 códigos XXXX-XXXX-XXXX — exibir uma vez
}
```

---

## Permissões disponíveis

| Permissão | Descrição |
|-----------|-----------|
| `USER_CREATE` | Criar conta de usuário |
| `USER_READ` | Listar e visualizar usuários |
| `USER_UPDATE` | Atualizar dados básicos (admin) |
| `USER_DELETE` | Deletar conta |
| `USER_ROLE_ASSIGN` | Atribuir/remover roles |
| `USER_STATUS` | Ativar/desativar conta |
| `ROLE_CREATE` | Criar role |
| `ROLE_READ` | Listar roles |
| `ROLE_DELETE` | Deletar role |
| `ROLE_MANAGE_PERMISSIONS` | Associar/remover permissões de roles |
| `PERMISSION_CREATE` | Criar permissão |
| `PERMISSION_READ` | Listar permissões |
| `PERMISSION_DELETE` | Deletar permissão |
| `AUDIT_READ` | Ver audit logs |
| `ESTOQUE_PRODUCT_READ` | Listar produtos do estoque |
| `ESTOQUE_PRODUCT_READ` **ou** `ESTOQUE_STOCK_MANAGE` | `GET /estoque/movements` — leitura do ledger (EST-C015) |
| `ESTOQUE_PRODUCT_MANAGE` | Criar/gerenciar produtos do estoque |
| `ESTOQUE_WAREHOUSE_READ` | Listar depósitos e consultar saldo |
| `ESTOQUE_WAREHOUSE_MANAGE` | Criar/gerenciar depósitos |
| `ESTOQUE_STOCK_MANAGE` **ou** `PDV_COMANDA_MANAGE` | `POST /estoque/open-packages/{sku}` — cadastrar lata já aberta (EST-F033) |
| `ESTOQUE_STOCK_MANAGE` **ou** `PDV_COMANDA_MANAGE` | `POST /estoque/open-packages/{sku}/replace` — "Repor essência" (EST-F027). Quem repõe é o **atendente**, que tem a segunda e não a primeira |
| `ESTOQUE_PRODUCT_READ` **ou** `PDV_COMANDA_MANAGE` | `GET /estoque/open-packages` e `GET /estoque/open-packages/{sku}` — o contador da lata alimenta a tela de sessão do atendente |
| `ESTOQUE_STOCK_MANAGE` | `POST /estoque/movements`, `POST /estoque/conversions`, `PUT /estoque/products/{sku}/reorder-point`, `GET /estoque/integrity/orphan-skus`, `GET /estoque/integrity/reservation-mismatch` e o balanço antigo de `/estoque/stock-counts` (abrir, item, fechar, cancelar) e os `items` no `GET`; revisão, movimentos e aprovação da contagem cega (`review`, `items/{sku}/movements`, `approve`, `export`, `last-by-category`, EST-F064); `GET /estoque/losses` e o item `CONTAGEM_REVISAO` de `GET /dashboard/atencao` |
| `ESTOQUE_PRODUCT_READ` ou `ESTOQUE_STOCK_MANAGE` | Contagem cega até o envio (EST-F064): `POST /estoque/stock-counts` com `blind`, `assignments`, `progress`, `next`, `items/**`, `pause`/`resume`, `submit`, `cancel` da própria, `GET` de contagens sem itens |
| `ESTOQUE_RESERVATION_READ` | `GET /estoque/reservations` e `GET /estoque/reservations/{id}` |
| `ESTOQUE_KIT_MANAGE` | `PUT /estoque/products/{sku}/kit` — definir a receita de um kit |
| `ESTOQUE_PRODUCT_MANAGE` | `POST /estoque/products`, `PATCH /estoque/products/{sku}` e `.../active` |
| `ESTOQUE_WAREHOUSE_MANAGE` | `POST /estoque/warehouses`, `PATCH /estoque/warehouses/{code}` e `.../active` |
| `CRM_CUSTOMER_READ` | Leituras de `/crm/**` |
| `CRM_CUSTOMER_MANAGE` | Escritas de `/crm/**` |
| `CRM_CUSTOMER_LOOKUP` | `GET /crm/customers/lookup` — busca pontual por cpf/email/contato, separada de `CRM_CUSTOMER_READ` |
| `CRM_CUSTOMER_EXPORT` | `GET /crm/customers/export` — export CSV da base inteira, separada de `CRM_CUSTOMER_READ` |
| `CASHBACK_RATE_MANAGE` | `POST`/`PATCH /cashback/rates` — criar e alterar taxa de cashback |
| `CASHBACK_READ` | Leituras de `/cashback/**` — taxas, saldo, extrato e diagnóstico de margem |
| `COMPRAS_READ` | `GET /compras/suppliers` |
| `COMPRAS_RECEIPT_MANAGE` | `POST /compras/goods-receipts` — recebimento de mercadoria; também `POST /compras/goods-receipts/nfe-preview`/`.../nfe-confirm` — importação de NF-e (EST-F005) |
| `COMPRAS_SUPPLIER_MANAGE` | `POST /compras/suppliers`, `PATCH /compras/suppliers/{id}` e `.../active` — cadastro de fornecedor (COM-F001). Própria e não `COMPRAS_RECEIPT_MANAGE` reaproveitada: receber mercadoria é rotina de balcão, cadastrar fornecedor grava CNPJ, que é dado de compliance |
| `PDV_READ` | `GET /pdv/sessions` |
| `PDV_SALE_MANAGE` | `POST /pdv/sessions/{id}/sales` — venda com baixa de estoque |
| `PDV_COMANDA_MANAGE` | `POST /pdv/comandas` e `.../items`/`.../close`/`.../cancel` — comanda de mesa (PDV-F009) |
| `PDV_READ` **ou** `ORDER_READ` | `GET /pdv/comandas/{id}`, `/pdv/comandas/history` e `/pdv/comandas/analytics` (PDV-F029) |
| `PDV_SALE_ON_ACCOUNT` | Linha `MARCADO` na venda ou no fechamento de mesa (CRM-F010). ADMIN e, desde a V154, ATENDENTE |
| `CRM_CUSTOMER_VIP_MANAGE` | Criar/associar/remover **só a tag VIP** (PDV-F046). ADMIN, DEV e ATENDENTE |
| `RECEIVABLE_LIMIT_SET_CAPPED` | `PUT /crm/customers/{id}/credit-limit` até o teto `pdv.on-account.attendant-max-credit-limit` (PDV-F046). ADMIN, DEV e ATENDENTE |
| `ORDER_REFUND_OWN_SESSION` | `POST /orders/{id}/refund` só de pedido da própria sessão de caixa aberta (PED-F004). ATENDENTE |
| `RECEIVABLE_READ` | Leituras de `/receivables/**` (lista geral e resumo só com ela) e `GET /crm/customers/{id}/receivables` (CRM-F010). ADMIN; o ATENDENTE perdeu na V210 |
| `RECEIVABLE_RECEIVE` | Marcados de um cliente (`GET /crm/customers/{id}/receivables`), detalhe (`GET /receivables/{id}`) e `POST /receivables/payments` (CRM-F013, V210). ADMIN, DEV, ATENDENTE e todo perfil com `RECEIVABLE_READ`, `RECEIVABLE_MANAGE` ou `PDV_SALE_MANAGE` |
| `RECEIVABLE_RESCHEDULE` | `PATCH /receivables/{id}/due-date` (CRM-F013, V210). ADMIN, DEV, ATENDENTE e todo perfil com `RECEIVABLE_READ` ou `RECEIVABLE_MANAGE` |
| `RECEIVABLE_MANAGE` | Renegociar e cancelar marcado, `PUT /crm/customers/{id}/credit-limit` (CRM-F010). Só ADMIN |
| `RECEIVABLE_PAYMENT_REVERSE` | `POST /receivables/payment-batches/{batchId}/reverse` — estornar quitação de marcado lançada por engano (V173). ADMIN e DEV |
| `ORDER_PAYMENT_CORRECT` | `POST /orders/{id}/payments/correction` com o caixa do pedido aberto (PDV-F030). ADMIN e ATENDENTE |
| `ORDER_PAYMENT_CORRECT_CLOSED` | A mesma correção com o caixa já fechado (PDV-F030). Só ADMIN |
| `ECOMMERCE_READ` | Acesso ao endpoint stub `GET /ecommerce/carts` |
| `FINANCEIRO_READ` | `GET /financeiro/cash-flow` e `.../cash-flow/summary` |
| `FINANCEIRO_CASH_FLOW_MANAGE` | `POST`/`PATCH`/`DELETE /financeiro/cash-flow` — criar, editar e remover lançamento |
| `LOGISTICA_READ` | Acesso ao endpoint stub `GET /logistica/shipments` |

---

## PasswordPolicy

```
Mínimo: 8 caracteres
Máximo: 120 caracteres
Deve conter: 1 maiúscula, 1 minúscula, 1 dígito, 1 especial
Regexp: ^(?=.*[A-Z])(?=.*[a-z])(?=.*\d)(?=.*[^A-Za-z\d]).+$
```

---

## Cookie refreshToken

| Atributo | Valor |
|----------|-------|
| Name | `refreshToken` |
| Path | `/auth` |
| HttpOnly | `true` |
| SameSite | `Strict` |
| Max-Age | 604800 (7 dias) |
| Secure | `true` em hml/prod, `false` em dev |

O browser envia o cookie **automaticamente** apenas em requisições para `/auth/*`.  
No Angular: `withCredentials: true` apenas nas chamadas a `/auth/*` (login, refresh, logout, 2fa/verify).

---

## Store Integrations — `/store/integrations`

Tokens de integração da loja (Configurações > Dados da loja > Integrações). Hoje só e-mail via **Resend**. Configuração em `system_config` (`integration.email.*`), chave da API cifrada com AES-256-GCM (mesma chave do TOTP, `totp.encryption.key`) e **nunca devolvida** — só `apiKeyConfigured` e `apiKeyLast4`. As chaves `integration.*` não aparecem em `GET /system/config`.

**Precedência:** com `enabled=true` (exige chave + `fromEmail`), todos os e-mails do sistema saem pelo Resend da loja em qualquer ambiente (`RoutingEmailAdapter`). Desativada, vale o provedor do ambiente (`email.provider` = logging | mailpit | resend).

### GET /store/integrations/email — Permissão: INTEGRATION_MANAGE

```json
// Response 200
{
  "enabled": true,
  "provider": "RESEND",
  "fromEmail": "contato@mahaltabacaria.com.br",
  "fromName": "Mahal Tabacaria",
  "replyTo": null,
  "apiKeyConfigured": true,
  "apiKeyLast4": "x9Qa",
  "activeProvider": "RESEND",
  "activeProviderDetail": "Resend configurado em Dados da loja > Integrações (remetente contato@mahaltabacaria.com.br)",
  "environmentProvider": "MAILPIT",
  "mailpitUiUrl": "http://localhost:8025",
  "updatedAt": "2026-10-05T17:00:00Z",
  "updatedBy": "admin"
}
```

`environmentProvider` é o provedor do ambiente (`email.provider`), o que vale com a integração desativada. `mailpitUiUrl` (prop `mailpit.ui-url` / `MAILPIT_UI_URL`) só vem quando esse provedor é `MAILPIT`. É a caixa de entrada que o admin embute na aba "Caixa de teste" e fica `null` em prod.

### PUT /store/integrations/email — Permissão: INTEGRATION_MANAGE

```json
// Request body
{ "enabled": true, "provider": "RESEND", "fromEmail": "contato@mahaltabacaria.com.br",
  "fromName": "Mahal Tabacaria", "replyTo": null, "apiKey": "re_..." }
```

`apiKey` ausente/`null` mantém a chave salva; `""` remove. Responde como o GET. Publica `INTEGRATION_UPDATED` na auditoria (sem a chave).

**Erros:** `422 INVALID_EMAIL_INTEGRATION` — ativar sem chave ou remetente, e-mail de remetente/resposta inválido; `403` sem `INTEGRATION_MANAGE`.

### POST /store/integrations/email/test — Permissão: INTEGRATION_MANAGE

Envia exemplos com dados fictícios, **de forma síncrona**. Sem `sample`, envia um de cada (19).

- `target: "STORE"` (padrão): pela configuração salva da loja (mesmo desativada).
- `target: "ENVIRONMENT"`: pelo provedor do ambiente (Mailpit em dev/hml, log sem provedor, Resend do env em prod). Não exige a integração da loja.

```json
// Request body
{ "to": "voce@exemplo.com", "sample": "PASSWORD_RESET", "target": "STORE" }
// Response 200
[ { "sample": "PASSWORD_RESET", "success": false,
    "error": "Failed to send email: 403 {\"name\":\"validation_error\",\"message\":\"The domain is not verified\"}" } ]
```

`sample` ∈ `VERIFICATION_CODE`, `PASSWORD_RESET`, `USER_INVITE`, `EMAIL_CHANGE_REQUEST`, `EMAIL_CHANGE`, `EMAIL_CHANGE_CONFIRMED`, `WELCOME`, `CUSTOMER_WELCOME`, `ACCOUNT_CHANGE`, `PASSWORD_CHANGED`, `ACCOUNT_LOCKED`, `TOTP_STATUS`, `TOKEN_THEFT`, `PASSWORD_RESET_ALERT`, `GOOGLE_LINKED`, `ORDER_CONFIRMATION`, `ORDER_CONFIRMATION_DELIVERY`, `ORDER_STATUS_UPDATE`, `ORDER_CANCELLATION`, `ORDER_REFUND`, `PURCHASE_RECEIPT`, `RECEIVABLE_CREATED`, `RECEIVABLE_REMINDER`, `RECEIVABLE_PAID`, `CASH_SESSION_OPENED`, `CASH_MOVEMENT`, `CASH_SESSION_CLOSED`, `CASH_SESSION_STALE`, `ORDER_CANCELLED_ALERT`, `PAYMENT_CORRECTED_ALERT`, `PRICE_CHANGED_ALERT`, `DAILY_DIGEST`, `STOCK_REORDER_ALERT`, `DEV_ALERT`.

**Erros:** `400` destinatário inválido; `422 INVALID_EMAIL_INTEGRATION` sem chave/remetente salvos (só com `target=STORE`).

### GET /store/integrations/assistant — Permissão: INTEGRATION_MANAGE

Chaves de IA usadas pelo assistente do admin: **uma por provedor** — `ANTHROPIC` (Claude), `OPENAI` (ChatGPT) e `GEMINI` (Google) —, todas podendo ficar salvas. `provider` é o que responde; `fallbackProvider` (opcional) entra quando o ativo falha **antes** de mostrar qualquer coisa ao usuário (nenhum texto, nenhuma ferramenta). Em `system_config` (`integration.assistant.<provedor>.*`), cifradas como as demais e **nunca devolvidas**. Sem fallback para variável de ambiente: `source` é sempre `STORE`.

```json
// Response 200
{
  "enabled": true,
  "provider": "OPENAI",
  "fallbackProvider": "ANTHROPIC",
  "apiKeyConfigured": true,
  "apiKeyLast4": "x9Qa",
  "model": "gpt-5.5",
  "source": "STORE",
  "statusDetail": "OK — gpt-5.5",
  "providers": [
    { "provider": "ANTHROPIC", "label": "Claude (Anthropic)", "apiKeyConfigured": true,  "apiKeyLast4": "W1yz", "model": "claude-sonnet-5-5", "statusDetail": null },
    { "provider": "OPENAI",    "label": "ChatGPT (OpenAI)",   "apiKeyConfigured": true,  "apiKeyLast4": "x9Qa", "model": "gpt-5.5",           "statusDetail": "OK — gpt-5.5" },
    { "provider": "GEMINI",    "label": "Gemini (Google)",    "apiKeyConfigured": false, "apiKeyLast4": null,   "model": "gemini-3.5-flash",  "statusDetail": null }
  ],
  "updatedAt": "2026-11-09T12:00:00Z",
  "updatedBy": "admin"
}
```

`apiKeyConfigured`, `apiKeyLast4`, `model` e `statusDetail` no topo são **do provedor ativo** (compatibilidade com o card antigo). `model` de cada provedor vem da integração ou, sem escolha, de `assistente.<provedor>.model` (`claude-sonnet-5-5`, `gpt-5.5`, `gemini-3.5-flash`). `statusDetail` é o resultado do último teste daquele provedor (zera quando a chave dele muda).

### GET /store/integrations/assistant/providers — Permissão: INTEGRATION_MANAGE

`[{ "provider": "ANTHROPIC", "label": "Claude (Anthropic)", "defaultModel": "claude-sonnet-5-5" }, { "provider": "OPENAI", ... }, { "provider": "GEMINI", ... }]` — para o seletor do card.

### PUT /store/integrations/assistant — Permissão: INTEGRATION_MANAGE

```json
// Formato novo
{ "enabled": true, "provider": "OPENAI", "fallbackProvider": "ANTHROPIC",
  "providers": { "OPENAI": { "apiKey": "sk-proj-...", "model": "gpt-5.5" },
                 "GEMINI": { "apiKey": "AIza..." } } }

// Formato antigo (continua aceito): vale para o provedor ativo
{ "enabled": true, "apiKey": "sk-ant-...", "model": "claude-sonnet-5-5" }
```

- `apiKey` ausente mantém a chave salva; `""` remove. `model` ausente mantém; precisa ser do provedor (`claude-*`, `gpt-*`/`o<n>*`, `gemini-*`).
- `provider` ausente mantém o ativo. `fallbackProvider` ausente mantém a reserva; `null` remove.
- `monthlyTokenLimit` (≥ 0): teto mensal de tokens do assistente (entrada + saída, sem cache). Ausente mantém; `0` remove. Volta no GET (`null` = sem limite).
- Publica `INTEGRATION_UPDATED` (`integration=assistant`, `provider`, `historyAction`, `fields` como `providers.OPENAI.apiKey`, `provider`, `fallbackProvider`, `monthlyTokenLimit`), sem as chaves.

**Erros:** `400 INVALID_INTEGRATION` — ativar sem a chave do provedor ativo, reserva sem chave ou igual ao ativo, provedor desconhecido, modelo que não é do provedor.

### POST /store/integrations/assistant/test?provider=OPENAI — Permissão: INTEGRATION_MANAGE

Chamada mínima ao provedor com a chave salva dele, mesmo desativado; sem `provider`, testa o ativo. `{ "success": true, "error": null, "detail": "gpt-5.5" }`. Recusa do provedor volta **200** com `success=false` e o motivo em `error`. Sem chave salva: `400 INVALID_INTEGRATION`.

### GET /store/integrations/assistant/history?limit=10 — Permissão: INTEGRATION_MANAGE

Lido do audit log (`INTEGRATION_UPDATED`, alvo `integration:assistant`), mais recente primeiro, `limit` de 1 a 50.

```json
[ { "at": "2026-11-09T12:00:00Z", "user": "admin", "action": "SECRET_SET", "fields": ["apiKey", "enabled"] } ]
```

`action`: `UPDATED`, `SECRET_SET`, `SECRET_REMOVED`, `ENABLED`, `DISABLED`.

---

## Assistente de IA — `/assistente`

Chat do admin com Claude, ChatGPT ou Gemini (o provedor ativo da integração, com reserva opcional). Permissão `ASSISTENTE_USE` (V194: ROLE_ADMIN e ROLE_DEV). Com `module.assistente.enabled=false` o controller não existe e tudo responde 404 — o front esconde o bubble. Conversa ou ação de outro usuário: **404**.

**Regras do servidor:**
- As ferramentas chamam os **controllers** (não os use cases), com o `SecurityContext` do usuário: o `@PreAuthorize` e a auditoria de sempre valem. Leitura: produtos, estoque, resumo do estoque, pedidos, resumo de vendas, clientes (id + nome + agregados), tags, indicadores do CRM e ajuda de uso. Rodada 3: `comparar_periodos`, `top_produtos`, `top_categorias`, `ruptura_prevista`, `clientes_inativos` (só nome, última compra e pedidos) e `resumo_caixa` (sem o operador). As três agregações sem tela pronta (categorias, ruptura, inativos) leem por `AssistenteConsultasQuery` e exigem na ferramenta as autoridades da tela equivalente (`ORDER_READ`; `ESTOQUE_PRODUCT_READ` + `ESTOQUE_WAREHOUSE_READ`; `CRM_CUSTOMER_READ`).
- **Queda de conexão não cancela o turno**: ele termina e grava a resposta (o front relê a conversa). Só o `POST .../cancelar` ou o prazo `assistente.turno.timeout` (PT4M) interrompem. `: ping` a cada `assistente.sse.heartbeat` (PT15S) mantém a conexão viva no proxy.
- Limite mensal opcional (`monthlyTokenLimit` da integração): acima dele, 409 `ASSISTENTE_LIMITE_MENSAL` antes do stream. Tokens por resposta em `assistente_mensagem.tokens_*` (V201).
- Métricas: `assistente.turno.duracao{provedor,resultado=ok|cancelado|prazo|provedor|erro}`, `assistente.ferramenta.duracao{nome}`, `assistente.sse.queda`.
- Escritas só como **ação pendente**, guardada com parâmetros imutáveis, validade `assistente.acao.validade` (10 min) e uso único: produto como rascunho, dados cadastrais de produto (nunca preço), categoria, marca, tag, tag de cliente (adicionar/remover) e observação de cliente (append-only — não há edição de observação).
- Dados pessoais: CPF, CNPJ, telefone, e-mail, CEP e endereço são removidos do texto do usuário antes de gravar e de enviar ao modelo; as ferramentas nem copiam esses campos. O contexto da tela vai só com o path (sem query string).
- Auditoria: ações feitas por ferramenta ou confirmação levam `"origem":"ASSISTENTE"` em `details`.
- Turno em executor próprio (`assistente.executor.*`), sem transação aberta durante o stream. Rate limit: 20 mensagens a cada 5 min por usuário.
- Retenção: `AssistenteRetencaoJob` (04:30) apaga conversas sem atividade há mais de `assistente.retencao-dias` (90).

### GET /assistente/status — Permissão: ASSISTENTE_USE

`{ "habilitado": true, "configurado": true }` — `configurado` = integração ativa com chave legível.

### GET /assistente/conversas — Permissão: ASSISTENTE_USE

As 50 mais recentes do usuário: `[{ "id": "uuid", "titulo": "Vendas da semana", "atualizadaEm": "..." }]`.

### POST /assistente/conversas — Permissão: ASSISTENTE_USE

Cria vazia. **201** `{ id, titulo: null, atualizadaEm }`. O título vem da primeira mensagem.

### GET /assistente/conversas/{id} — Permissão: ASSISTENTE_USE

```json
{ "id": "uuid", "titulo": "...", "turnoEmAndamento": false, "mensagens": [
  { "id": "uuid", "papel": "usuario", "texto": "...", "blocos": [], "links": [], "acoes": [], "criadaEm": "..." },
  { "id": "uuid", "papel": "assistente", "texto": "...",
    "blocos": [{ "tipo": "tabela", "titulo": "Pedidos", "colunas": [{ "rotulo": "Total", "sensivel": true }], "linhas": [["R$ 1.234,56"]] }],
    "links": [{ "rotulo": "Ver pedido", "rota": "/app/vendas/pedidos?pedido=42" }],
    "acoes": [{ "acaoId": "uuid", "titulo": "Criar tag VIP", "campos": [{ "rotulo": "Tag", "valor": "VIP", "sensivel": false }],
                "estado": "EXECUTADA", "expiraEm": "...", "resultado": "Tag VIP criada.", "links": [] }],
    "provedor": "OPENAI", "modelo": "gpt-5.5",
    "criadaEm": "...",
    "feedback": { "nota": "NEGATIVO", "motivo": "..." } } ] }
```

`turnoEmAndamento`: o servidor ainda está escrevendo uma resposta nesta conversa (o stream pode ter caído no front; releia em instantes). Passou a `false` sem resposta nova: ela não vai chegar.

Blocos: `tabela` (`colunas` + `linhas`), `kpi` (`itens: [{ rotulo, valor, variacao?, tendencia?: "alta"|"baixa"|"estavel", sensivel }]`) e `grafico` (`forma: "linha"|"barra"`, `rotuloX`, `rotuloY`, `sensivel`, `pontos: [{ x, y }]`, até 31 pontos, `y` numérico). Campos de outro tipo não vêm. O front descarta tipos que não conhece.

Pendente vencida aparece como `EXPIRADA`. `provedor`/`modelo` dizem quem respondeu cada mensagem do assistente (a reserva pode ter entrado no lugar do ativo); `null` nas do usuário. `feedback` é `null` quando a resposta não foi avaliada e sempre `null` nas mensagens do usuário.

### PATCH /assistente/conversas/{id} — Permissão: ASSISTENTE_USE

Renomeia. Request `{ "titulo": "..." }` (1 a 80 caracteres). Os espaços são normalizados (`strip` e espaços repetidos viram um só) e dado pessoal é removido. **200** `{ id, titulo, atualizadaEm }`. `atualizadaEm` **não muda**, então a conversa não sobe no histórico.

**Erros:** `400 VALIDATION_ERROR` (vazio ou acima de 80), `404` conversa de outro usuário.

### PUT /assistente/mensagens/{id}/feedback — Permissão: ASSISTENTE_USE

Avalia uma resposta do assistente. Request `{ "nota": "POSITIVO" | "NEGATIVO" | null, "motivo": "..." }`. `motivo` é opcional, tem até 500 caracteres e passa pela remoção de dado pessoal. `nota: null` limpa a nota, o motivo e a data. **204**. Não muda `atualizadaEm` da conversa. O servidor loga `assistente.feedback nota provedor modelo`, sem o motivo.

**Erros:** `400 UNREADABLE_BODY` (nota inválida), `400 VALIDATION_ERROR` (motivo longo), `404 MENSAGEM_NAO_ENCONTRADA` (mensagem do usuário, inexistente ou de outro usuário).

### DELETE /assistente/conversas/{id} — Permissão: ASSISTENTE_USE

**204**, com mensagens e ações.

### POST /assistente/conversas/{id}/mensagens — Permissão: ASSISTENTE_USE (conferida no método)

Request `{ "texto": "...", "contexto": { "rota": "/app/vendas/pedidos", "titulo": "Pedidos" }, "substituirDesde": "uuid?" }` (texto até 4000; `contexto` pode ser `null`). Responde `text/event-stream` com `Cache-Control: no-cache, no-transform` e `X-Accel-Buffering: no`; cada evento é `event: <nome>` + `data: <json>`, e o comentário `: ping` chega a cada ~15 s enquanto o turno está aberto:

| Evento | Dados |
|---|---|
| `titulo` | `{ titulo }`: só no 1º turno, quando a conversa ganha título, e antes de qualquer `texto` |
| `texto` | `{ delta }` |
| `ferramenta` | `{ rotulo, estado: "inicio" \| "fim" }` |
| `etapa` | `{ id: "t1", rotulo, estado: "inicio" \| "fim" \| "falha" }`, junto com `ferramenta`, para a lista de passos |
| `bloco` | `tabela`, `kpi` ou `grafico` (ver GET da conversa). Saem **depois do último `texto`**, antes do `fim` (ou do `erro`) |
| `link` | `{ rotulo, rota }` — só `/app/...`; também depois do último `texto` |
| `acao` | `{ acaoId, titulo, campos: [{ rotulo, valor, sensivel }], estado: "PENDENTE", expiraEm }` |
| `fim` | `{ mensagemId, perguntaId, provedor, modelo }`: `perguntaId` é a pergunta deste turno, usada em `substituirDesde` |
| `erro` | `{ codigo, mensagem, perguntaId? }`: `PROVEDOR` (falha do provedor de IA, depois de tentada a reserva) ou `ERRO_INTERNO`. `perguntaId` vem quando a pergunta chegou a ser gravada |

**Gerar de novo / editar e reenviar:** com `substituirDesde` = `perguntaId` da **última** pergunta, essa pergunta e tudo depois dela são apagados antes do turno, e o modelo não as recebe no histórico. As ações `PENDENTE` dessas mensagens viram `EXPIRADA` (confirmar um cartão antigo responde `409 ACAO_EXPIRADA`). As linhas de ação ficam para auditoria. Refazer conta no rate limit.

**Erros antes do stream** (JSON `{ errorCode, message }`, escritos pelo próprio controller porque o `Accept` é `text/event-stream`): `403 ACCESS_DENIED`, `404 CONVERSA_NAO_ENCONTRADA`, `409 ASSISTENTE_NAO_CONFIGURADO`, `409 ASSISTENTE_OCUPADO` (já há resposta em andamento na conversa, ou executor cheio), `409 ASSISTENTE_LIMITE_MENSAL` (a loja passou do `monthlyTokenLimit` no mês), `409 SUBSTITUICAO_INVALIDA` (`substituirDesde` não é a última pergunta), `409 ACAO_JA_EXECUTADA` (uma resposta a substituir já executou uma alteração; nada é apagado), `429 RATE_LIMIT_EXCEEDED` com `Retry-After`. Falha do provedor só é conhecida depois de aberto o stream: vira evento `erro` com `codigo=PROVEDOR`, não 502.

### POST /assistente/conversas/{id}/cancelar — Permissão: ASSISTENTE_USE

Botão "Parar": o turno em andamento para no próximo ponto seguro e grava o que já tinha (o stream termina com `fim`). **204**, idempotente (sem turno, 204 também). Conversa de outro usuário: 404. Fechar o `fetch` não cancela.

### GET /assistente/uso?mes=AAAA-MM — Permissão: INTEGRATION_MANAGE

Uso do mês (padrão: o atual, no fuso da loja): `{ mes, limiteMensal, tokensNoLimite, tokensEntrada, tokensSaida, tokensCache, custoEstimado, moeda, usuarios: [{ username, respostas, tokensEntrada, tokensSaida, tokensCache, custoEstimado }] }`. `tokensNoLimite` = entrada + saída (cache não conta). Custo pelas propriedades `assistente.preco.<anthropic|openai|gemini>.entrada|saida|cache` (por milhão de tokens, moeda `assistente.preco.moeda`); `null` se faltar o preço de algum provedor usado. `mes` inválido: 400.

### GET /assistente/feedbacks?nota=NEGATIVO&limite=50 — Permissão: INTEGRATION_MANAGE

Respostas avaliadas, mais recentes primeiro: `[{ mensagemId, pergunta, resposta, nota, motivo, provedor, modelo, avaliadaEm }]`. Sem `nota`, as duas. `limite` 1 a 200. Textos já sem dado pessoal; o usuário não vem.

### POST /assistente/acoes/{acaoId}/confirmar — Permissão: ASSISTENTE_USE (+ a do recurso)

Executa exatamente o que foi guardado, como o usuário logado, pelo controller do recurso (o `@PreAuthorize` dele decide). `{ "estado": "EXECUTADA", "resultado": "Tag VIP criada.", "links": [...] }`. Sem a permissão do recurso ou erro de negócio: `estado: "FALHOU"` com o motivo. Repetir devolve o mesmo resultado sem executar de novo.

**Erros:** `409 ACAO_EXPIRADA`, `409 ACAO_EM_EXECUCAO`, `404` ação de outro usuário.

### POST /assistente/acoes/{acaoId}/recusar — Permissão: ASSISTENTE_USE

`{ "estado": "RECUSADA" }`. Idempotente; ação já decidida devolve o estado dela.


## Configuração CORS (dev)

Backend: `CORS_ALLOWED_ORIGINS=http://localhost:4200`, `CORS_ALLOW_CREDENTIALS=true` e `CORS_ALLOWED_METHODS=GET,POST,PUT,DELETE,OPTIONS,PATCH`.

```typescript
// Angular — interceptor de autenticação
// withCredentials: true é necessário em todos os endpoints que enviam ou recebem o cookie refreshToken
const authPaths = [
  '/auth/login',
  '/auth/refresh',
  '/auth/logout',
  '/auth/2fa/verify',
  '/auth/oauth2/google',  // recebe o cookie refreshToken na resposta
];

function needsCredentials(url: string): boolean {
  return authPaths.some(p => url.includes(p));
}
```

---

## Fluxo de autenticação resumido

```
── Login com usuário/senha ──────────────────────────────────────────
1. POST /auth/login
   ├─ status=PENDING_2FA  →  POST /auth/2fa/verify  →  TokenPair
   └─ TokenPair (accessToken + cookie refreshToken)

── Login com Google ─────────────────────────────────────────────────
1. Frontend obtém id_token via Google Identity Services
2. POST /auth/oauth2/google { idToken }
   └─ TokenPair (accessToken + cookie refreshToken)
   (cria conta ou vincula à existente automaticamente)

── Em cada request autenticado ──────────────────────────────────────
   Authorization: Bearer <accessToken>

── Ao receber 401 (access token expirado) ───────────────────────────
   POST /auth/refresh  (cookie enviado automaticamente)
   └─ novo TokenPair  →  repetir request original

── Ao receber REFRESH_TOKEN_EXPIRED ou REFRESH_TOKEN_REUSED ─────────
   Redirecionar para /login

── Logout ────────────────────────────────────────────────────────────
   POST /auth/logout  →  invalida token + limpa cookie
```

---

## Monitoramento — `/actuator`

| Endpoint | Acesso | Descrição |
|----------|--------|-----------|
| `GET /actuator/health` | Público | Status geral |
| `GET /actuator/health/liveness` | Público | Liveness probe (ECS/Kubernetes) |
| `GET /actuator/health/readiness` | Público | Readiness probe (inclui DB + Redis) |
| `GET /actuator/info` | Público | Metadados da aplicação |
| `GET /actuator/prometheus` | `ROLE_ADMIN` | Métricas no formato Prometheus (HML + Prod) |

O endpoint `/actuator/prometheus` pode ser usado por Grafana, Datadog, CloudWatch agent ou qualquer coletor Prometheus-compatível.

---

## Configuração do ambiente HML local

Para rodar o HML localmente com Docker Compose e ter Swagger + cookies funcionando:

```env
# .env (raiz do projeto — não versionar)
SPRING_PROFILES_ACTIVE=hml
DB_PASSWORD=postgres
REDIS_PASSWORD=hml_redis_2026
JWT_SECRET=<gere com: openssl rand -base64 32>
CORS_ALLOWED_ORIGINS=http://localhost:4200
CORS_ALLOW_CREDENTIALS=true
COOKIE_SECURE=false          # cookies funcionam em HTTP local
SWAGGER_ENABLED=true         # habilita Swagger UI em HML
TOTP_ENCRYPTION_KEY=<gere com: openssl rand -base64 32>
AVATAR_BASE_URL=http://localhost:8080/avatars
RESEND_API_KEY=<sua-chave-resend>
RESEND_FROM=noreply@seudominio.com
GOOGLE_CLIENT_ID=<seu-client-id>.apps.googleusercontent.com   # obrigatório para login com Google
```

Iniciar a stack:
```bash
docker compose up -d        # sobe PostgreSQL (5435) + Redis (6382)
./mvnw spring-boot:run      # sobe o Spring Boot em HML
```

Swagger UI disponível em: `http://localhost:8080/swagger-ui.html`

---

## Convenções

- Roles **sempre** com prefixo `ROLE_` (ex: `ROLE_ADMIN`, nunca `ADMIN`)
- Códigos de verificação de email: `[A-Z0-9]{12}` exatamente
- Código TOTP: 6 dígitos numéricos
- Backup codes: formato `XXXX-XXXX-XXXX`, X ∈ `[A-Z0-9]`, 8 códigos por usuário
- Timestamps: ISO-8601 UTC
- Paginação começa em `page=0`
- Rate limiting em endpoints de auth: `429` com header `Retry-After: <segundos>`
- Emails são enviados de forma **assíncrona** em HML/Prod — o HTTP response não espera a entrega
- Soft delete: `DELETE /users/{id}` não remove o registro — apenas marca `deleted_at`
- Valores monetários: 2 casas decimais. Nos **recebimentos** (`payments[].amount` de venda, fechamento de mesa, liquidação de pedido do app, correção de pagamento e quitação de marcado), no `discountAmount` do item e da comanda, no `surchargeAmount` e nos valores de caixa (abertura, contado, deixado na gaveta, sangria/suprimento) o servidor **arredonda** a 2 casas (HALF_UP) antes de qualquer regra — `76.28999999999999` vale `76.29`. Nos campos de cadastro (preços de sessão/adicional, `openRoshPrice`, lançamento de fluxo de caixa, além de pricing, frete e limite de crédito, que já eram assim) mais de 2 casas é `400 VALIDATION_ERROR`. Quantidades (3 casas) e percentuais (4 casas) nunca são arredondados. Um centavo de diferença real continua sendo pagamento insuficiente: o cliente deve exibir o `totalPayable` do servidor em vez de recalculá-lo
