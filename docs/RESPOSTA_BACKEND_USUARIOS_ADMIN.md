# Resposta do backend: usuários admin (2FA exigido, sessões e e-mail)

Resposta a `frontend-admin/Docs/PROMPT_BACKEND_USUARIOS_ADMIN.md`. **Os três itens foram implementados**, com a
migração **V230** (`V230__refresh_token_motivo_revogacao.sql`). O código foi escrito sem compilar nem rodar
testes neste ambiente. Nenhuma rota mudou: o front não precisa regenerar a API.

## 1. 500 ao confirmar o 2FA exigido

A causa era a que o documento apontou: o `UPDATE` que liga o 2FA não limpava o cache da transação, e a releitura
seguinte ainda via `enabled = false`. `TotpConfigJpaRepository.enable` agora faz flush e clear.

`POST /auth/login/2fa/enroll/confirm` devolve 200 com os tokens e os códigos de backup.

## 2. Sessão encerrada não é mais "roubo de token"

Cada refresh token revogado passa a guardar o motivo:

| Situação | Motivo | Efeito ao tentar renovar |
|---|---|---|
| Token já trocado por um novo | `ROTATED` | Roubo: derruba todas as sessões e manda o alerta, como antes |
| Sessão encerrada (admin, logout, senha temporária, limite de sessões) | `REVOKED` | Só `401 INVALID_REFRESH_TOKEN` para aquela aba |

- O mesmo alarme falso acontecia depois de um logout e ao passar do limite de sessões. A correção vale para os dois.
- Tokens revogados antes da V230 não têm motivo e continuam contando como roubo até a limpeza diária das 3h.

## 3. Links dos autenticadores no e-mail

O e-mail de 2FA exigido traz Google Authenticator e Microsoft Authenticator, cada um com Google Play e App Store.
Os outros alertas de segurança não mudaram.

## Testes

`PendingLoginFlowIT` (fluxo HTTP dos itens 1 e 2) e `ThymeleafEmailRendererTest` (item 3).
