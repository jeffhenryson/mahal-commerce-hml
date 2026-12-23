package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.assistente.FeedbackRegistro;
import com.cernecommerce.core.domain.model.assistente.NotaFeedback;
import com.cernecommerce.core.domain.model.assistente.RegistroUso;
import com.cernecommerce.core.domain.model.assistente.UsoTokens;
import com.cernecommerce.core.ports.out.assistente.AssistenteUsoPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** {@link AssistenteUsoPort} em SQL padrão (Postgres e o H2 do perfil dev), sobre {@code assistente_uso} (V246). */
@Repository
public class AssistenteUsoJdbc implements AssistenteUsoPort {

    private final JdbcTemplate jdbc;

    public AssistenteUsoJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    private static final String SOMAS = "COUNT(*), COALESCE(SUM(tokens_entrada), 0), COALESCE(SUM(tokens_saida), 0), "
            + "COALESCE(SUM(tokens_cache), 0), COALESCE(SUM(tokens_cache_escrita), 0)";

    @Override
    @Transactional
    public void registrar(RegistroUso r, Instant em) {
        UsoTokens u = r.uso();
        jdbc.update("""
                INSERT INTO assistente_uso (id, conversa_id, mensagem_id, username, provedor, modelo, tokens_entrada,
                                            tokens_saida, tokens_cache, tokens_cache_escrita, criada_em)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, UUID.randomUUID().toString(), r.conversaId(), r.mensagemId(), r.username(), r.provedor(),
                r.modelo(), u.entrada(), u.saida(), u.cache(), u.cacheEscrita(), ts(em));
    }

    @Override
    @Transactional(readOnly = true)
    public long tokensNoLimite(Instant de, Instant ate) {
        Long n = jdbc.queryForObject("""
                SELECT COALESCE(SUM(tokens_entrada + tokens_cache_escrita + tokens_saida), 0)
                FROM assistente_uso
                WHERE criada_em >= ? AND criada_em < ?
                """, Long.class, ts(de), ts(ate));
        return n == null ? 0 : n;
    }

    @Override
    @Transactional(readOnly = true)
    public List<UsoAgrupado> usoPorUsuario(Instant de, Instant ate) {
        return jdbc.query("SELECT username, provedor, modelo, " + SOMAS
                + " FROM assistente_uso WHERE criada_em >= ? AND criada_em < ?"
                + " GROUP BY username, provedor, modelo ORDER BY username",
                (rs, i) -> agrupado(rs), ts(de), ts(ate));
    }

    @Override
    @Transactional(readOnly = true)
    public List<UsoAgrupado> usoDoUsuario(String username, Instant de, Instant ate) {
        return jdbc.query("SELECT username, provedor, modelo, " + SOMAS
                + " FROM assistente_uso WHERE username = ? AND criada_em >= ? AND criada_em < ?"
                + " GROUP BY username, provedor, modelo",
                (rs, i) -> agrupado(rs), username, ts(de), ts(ate));
    }

    @Override
    @Transactional(readOnly = true)
    public List<UsoTurno> usoDaConversa(String conversaId) {
        return jdbc.query("""
                SELECT mensagem_id, provedor, modelo, tokens_entrada, tokens_saida, tokens_cache, tokens_cache_escrita
                FROM assistente_uso WHERE conversa_id = ? ORDER BY criada_em, id
                """, (rs, i) -> new UsoTurno(rs.getString(1), rs.getString(2), rs.getString(3),
                        new UsoTokens(rs.getLong(4), rs.getLong(5), rs.getLong(6), rs.getLong(7))), conversaId);
    }

    @Override
    @Transactional
    public int excluirAntesDe(Instant corte) {
        return jdbc.update("DELETE FROM assistente_uso WHERE criada_em < ?", ts(corte));
    }

    private static UsoAgrupado agrupado(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new UsoAgrupado(rs.getString(1), rs.getString(2), rs.getString(3), rs.getLong(4),
                new UsoTokens(rs.getLong(5), rs.getLong(6), rs.getLong(7), rs.getLong(8)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<FeedbackRegistro> feedbacks(NotaFeedback nota, int limite) {
        String filtro = nota == null ? "m.feedback_nota IS NOT NULL" : "m.feedback_nota = ?";
        String sql = "SELECT m.id,"
                + " (SELECT u.texto FROM assistente_mensagem u WHERE u.conversa_id = m.conversa_id"
                + "    AND u.papel = 'USUARIO' AND u.criada_em <= m.criada_em ORDER BY u.criada_em DESC LIMIT 1),"
                + " m.texto, m.feedback_nota, m.feedback_motivo, m.provedor, m.modelo, m.feedback_em"
                + " FROM assistente_mensagem m"
                + " WHERE m.papel = 'ASSISTENTE' AND " + filtro
                + " ORDER BY m.feedback_em DESC LIMIT ?";
        Object[] args = nota == null ? new Object[] {limite} : new Object[] {nota.name(), limite};
        return jdbc.query(sql, (rs, i) -> {
            Timestamp em = rs.getTimestamp(8);
            return new FeedbackRegistro(rs.getString(1), rs.getString(2), rs.getString(3),
                    NotaFeedback.valueOf(rs.getString(4)), rs.getString(5), rs.getString(6), rs.getString(7),
                    em == null ? null : em.toInstant());
        }, args);
    }

    private static Timestamp ts(Instant i) {
        return Timestamp.from(i);
    }
}
