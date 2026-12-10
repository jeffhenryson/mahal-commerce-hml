-- Por que o refresh token foi revogado. Só o reuso de um token ROTATED indica roubo; a aba antiga de uma
-- sessão encerrada (logout, admin, senha temporária, limite de sessões) tenta renovar com um REVOKED, e
-- isso derrubava o login novo do usuário e mandava um alerta falso.
--
-- Linhas já revogadas ficam com NULL e continuam tratadas como roubo: não há como saber o motivo, e a
-- limpeza diária das 3h as apaga.
ALTER TABLE refresh_tokens ADD COLUMN revocation_reason VARCHAR(10);
ALTER TABLE refresh_tokens ADD CONSTRAINT ck_refresh_tokens_revocation_reason
    CHECK (revocation_reason IS NULL OR revocation_reason IN ('ROTATED', 'REVOKED'));
