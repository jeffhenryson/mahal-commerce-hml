-- Assistente de IA: registro de uso de tokens que não se apaga com a conversa.
--
-- Até aqui os tokens ficavam nas linhas de assistente_mensagem (V201), e três caminhos apagam essas linhas:
-- excluir a conversa, "gerar de novo" e a retenção de 90 dias. Turno que falhava sem gravar resposta nem chegava a
-- ser contado. Efeito: relatório subcontado e limite mensal da loja que zerava ao apagar conversas.
--
-- Uma linha por turno, sem chave estrangeira (a conversa e a mensagem podem sumir; o gasto, não):
--   tokens_entrada:       entrada processada sem cache;
--   tokens_saida:         saída, com o raciocínio;
--   tokens_cache:         entrada lida do cache (mais barata; não conta no limite mensal);
--   tokens_cache_escrita: entrada escrita no cache (no Claude, 1,25x ou 2x a entrada; conta no limite).
-- mensagem_id nula: o turno falhou ou foi cancelado sem gravar resposta.
-- Retenção própria: assistente.uso.retencao-dias (400).
CREATE TABLE assistente_uso (
    id                   VARCHAR(36)  PRIMARY KEY,
    conversa_id          VARCHAR(36)  NOT NULL,
    mensagem_id          VARCHAR(36),
    username             VARCHAR(80)  NOT NULL,
    provedor             VARCHAR(20),
    modelo               VARCHAR(100),
    tokens_entrada       BIGINT       NOT NULL DEFAULT 0,
    tokens_saida         BIGINT       NOT NULL DEFAULT 0,
    tokens_cache         BIGINT       NOT NULL DEFAULT 0,
    tokens_cache_escrita BIGINT       NOT NULL DEFAULT 0,
    criada_em            TIMESTAMPTZ  NOT NULL
);

CREATE INDEX idx_assistente_uso_criada_em ON assistente_uso (criada_em);
CREATE INDEX idx_assistente_uso_usuario ON assistente_uso (username, criada_em);
CREATE INDEX idx_assistente_uso_conversa ON assistente_uso (conversa_id);

-- O que já foi registrado pela V201. A escrita no cache vinha somada na entrada: fica lá.
INSERT INTO assistente_uso (id, conversa_id, mensagem_id, username, provedor, modelo, tokens_entrada, tokens_saida,
                            tokens_cache, tokens_cache_escrita, criada_em)
SELECT m.id, m.conversa_id, m.id, c.username, m.provedor, m.modelo, COALESCE(m.tokens_entrada, 0),
       COALESCE(m.tokens_saida, 0), COALESCE(m.tokens_cache, 0), 0, m.criada_em
FROM assistente_mensagem m
JOIN assistente_conversa c ON c.id = m.conversa_id
WHERE m.papel = 'ASSISTENTE'
  AND (m.tokens_entrada IS NOT NULL OR m.tokens_saida IS NOT NULL OR m.tokens_cache IS NOT NULL);
