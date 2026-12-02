-- PDV UX parte 4 — FECHAMENTO_CAIXA: a decisão sobre a venda em andamento ao fechar o caixa ("mantida
-- para o próximo caixa" / "descartada"). Exige nota, como OUTRO, e é uma por sessão: o PDV grava depois
-- que o caixa fecha e pode repetir a chamada. O serviço serializa com lock na sessão e devolve a
-- existente; o índice único é a rede de segurança.
ALTER TABLE cash_session_activity DROP CONSTRAINT ck_cash_session_activity_type;
ALTER TABLE cash_session_activity ADD CONSTRAINT ck_cash_session_activity_type CHECK (type IN
    ('VARRER_LOJA','PASSAR_PANO','TROCAR_DINHEIRO','REPOSICAO','LIMPEZA_BANHEIRO','OUTRO','FECHAMENTO_CAIXA'));

ALTER TABLE cash_session_activity DROP CONSTRAINT ck_cash_session_activity_outro_note;
ALTER TABLE cash_session_activity ADD CONSTRAINT ck_cash_session_activity_note_required
    CHECK (type NOT IN ('OUTRO','FECHAMENTO_CAIXA') OR note IS NOT NULL);

CREATE UNIQUE INDEX ux_cash_session_activity_fechamento
    ON cash_session_activity (session_id) WHERE type = 'FECHAMENTO_CAIXA';
