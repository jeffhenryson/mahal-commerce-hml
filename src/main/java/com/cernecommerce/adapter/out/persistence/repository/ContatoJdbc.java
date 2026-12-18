package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.crm.CalculadoraRetorno.Entrada;
import com.cernecommerce.core.domain.model.crm.CalculadoraRetorno.Retorno;
import com.cernecommerce.core.domain.model.crm.CanalContato;
import com.cernecommerce.core.domain.model.crm.ContatoCliente;
import com.cernecommerce.core.domain.model.crm.ResultadoContatos;
import com.cernecommerce.core.domain.model.crm.UltimoContato;
import com.cernecommerce.core.ports.out.crm.ContatoRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.RoundingMode;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** {@link ContatoRepository} em SQL que roda no Postgres e no H2. Pedido pago e líquido: {@link PedidoPagoSql}. */
@Repository
@Transactional
public class ContatoJdbc implements ContatoRepository {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final String CONTATO = "SELECT k.id, k.customer_id, k.oportunidade, k.canal, k.enviado_por,"
            + " k.enviado_em, k.retorno_ate, k.desfeito_em, k.voltou_em, k.presente_entry_id FROM customer_contact k";

    private static final RowMapper<ContatoCliente> PARA_CONTATO = (rs, i) -> new ContatoCliente(rs.getLong("id"),
            rs.getLong("customer_id"), rs.getString("oportunidade"), CanalContato.valueOf(rs.getString("canal")),
            rs.getString("enviado_por"), instante(rs, "enviado_em"), instante(rs, "retorno_ate"),
            instante(rs, "desfeito_em"), instante(rs, "voltou_em"), rs.getObject("presente_entry_id", Long.class));

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate nomeado;

    public ContatoJdbc(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
        this.nomeado = new NamedParameterJdbcTemplate(jdbc);
    }

    @Override
    public boolean abrirEnvio(String chave, String username, Instant agora) {
        return jdbc.update("INSERT INTO customer_contact_envio (chave, enviado_por, criado_em) VALUES (?, ?, ?)"
                + " ON CONFLICT DO NOTHING", chave, username, Timestamp.from(agora)) == 1;
    }

    @Override
    public void fecharEnvio(String chave, ResultadoContatos resposta) {
        try {
            jdbc.update("UPDATE customer_contact_envio SET resposta = ? WHERE chave = ?",
                    MAPPER.writeValueAsString(resposta), chave);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("resposta do envio " + chave + " não virou JSON", e);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ResultadoContatos> resposta(String chave) {
        return jdbc.query("SELECT resposta FROM customer_contact_envio WHERE chave = ?", (rs, i) -> rs.getString(1),
                chave).stream().filter(Objects::nonNull).findFirst().map(json -> {
                    try {
                        return MAPPER.readValue(json, ResultadoContatos.class);
                    } catch (JsonProcessingException e) {
                        throw new IllegalStateException("resposta guardada do envio " + chave + " ilegível", e);
                    }
                });
    }

    @Override
    public Long inserir(ContatoCliente c) {
        GeneratedKeyHolder chave = new GeneratedKeyHolder();
        nomeado.update("INSERT INTO customer_contact (customer_id, oportunidade, canal, enviado_por, enviado_em,"
                + " retorno_ate, presente_entry_id) VALUES (:cliente, :oportunidade, :canal, :por, :em, :ate, :presente)",
                new MapSqlParameterSource("cliente", c.customerId()).addValue("oportunidade", c.oportunidade())
                        .addValue("canal", c.canal().name()).addValue("por", c.enviadoPor())
                        .addValue("em", Timestamp.from(c.enviadoEm()))
                        .addValue("ate", Timestamp.from(c.retornoAte()))
                        .addValue("presente", c.presenteEntryId(), Types.BIGINT), chave, new String[] {"id"});
        return Objects.requireNonNull(chave.getKey()).longValue();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ContatoCliente> buscar(Long id) {
        return jdbc.query(CONTATO + " WHERE k.id = ?", PARA_CONTATO, id).stream().findFirst();
    }

    @Override
    public void desfazer(Long id, Instant agora) {
        jdbc.update("UPDATE customer_contact SET desfeito_em = ? WHERE id = ? AND desfeito_em IS NULL",
                Timestamp.from(agora), id);
    }

    @Override
    public void remover(Long id) {
        jdbc.update("DELETE FROM customer_contact WHERE id = ?", id);
    }

    @Override
    public void travarCliente(Long customerId) {
        jdbc.queryForList("SELECT id FROM customers WHERE id = ? FOR UPDATE", Long.class, customerId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean recebeuPresente(Long customerId, int ano) {
        return !jdbc.queryForList("SELECT id FROM customer_birthday_gift WHERE customer_id = ? AND ano = ?",
                Long.class, customerId, ano).isEmpty();
    }

    @Override
    public void registrarPresente(Long customerId, int ano, Long entryId, Instant agora) {
        jdbc.update("INSERT INTO customer_birthday_gift (customer_id, ano, entry_id, criado_em) VALUES (?, ?, ?, ?)",
                customerId, ano, entryId, Timestamp.from(agora));
    }

    @Override
    public void liberarPresente(Long entryId) {
        jdbc.update("DELETE FROM customer_birthday_gift WHERE entry_id = ?", entryId);
    }

    @Override
    public List<ContatoCliente> travarDoCliente(Long customerId) {
        return jdbc.query(CONTATO + " WHERE k.customer_id = ? AND k.desfeito_em IS NULL ORDER BY k.id FOR UPDATE",
                PARA_CONTATO, customerId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Long> clientesContatadosDesde(Instant desde) {
        return jdbc.queryForList("SELECT DISTINCT k.customer_id FROM customer_contact k"
                + " WHERE k.desfeito_em IS NULL AND k.enviado_em >= ? ORDER BY k.customer_id", Long.class,
                Timestamp.from(desde));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Entrada> compras(Long customerId, Instant desde) {
        return jdbc.query("SELECT o.id, o.sold_at, " + PedidoPagoSql.LIQUIDO + " AS liquido FROM sales_order o"
                + " LEFT JOIN " + PedidoPagoSql.REEMBOLSOS + " rb ON rb.order_id = o.id"
                + " WHERE o.customer_id = ? AND o.sold_at >= ? AND o.status IN " + PedidoPagoSql.STATUS,
                (rs, i) -> new Entrada(rs.getLong("id"), instante(rs, "sold_at"),
                        rs.getBigDecimal("liquido").setScale(2, RoundingMode.HALF_UP)),
                customerId, Timestamp.from(desde));
    }

    @Override
    @Transactional(readOnly = true)
    public List<Entrada> pagamentosDeMarcado(Long customerId, Instant desde) {
        return jdbc.query("SELECT p.received_at, p.amount FROM receivable_payment p"
                + " WHERE p.customer_id = ? AND p.received_at >= ? AND NOT EXISTS (SELECT 1"
                + " FROM receivable_payment_batch_reversal v WHERE v.batch_id = p.batch_id)",
                (rs, i) -> new Entrada(null, instante(rs, "received_at"), rs.getBigDecimal("amount")),
                customerId, Timestamp.from(desde));
    }

    @Override
    public void gravarRetornos(Collection<ContatoCliente> contatos, Map<Long, Retorno> retornos) {
        for (ContatoCliente c : contatos) {
            Retorno r = retornos.get(c.id());
            if (r != null) {
                jdbc.update("UPDATE customer_contact SET voltou_em = ?, pedido_retorno_id = ?, valor_retorno = ?"
                        + " WHERE id = ?", Timestamp.from(r.em()), r.orderId(), r.valor(), c.id());
            } else if (c.voltouEm() != null) {
                jdbc.update("UPDATE customer_contact SET voltou_em = NULL, pedido_retorno_id = NULL,"
                        + " valor_retorno = NULL WHERE id = ?", c.id());
            }
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Long, UltimoContato> ultimos(Collection<Long> customerIds) {
        Map<Long, UltimoContato> out = new HashMap<>();
        if (customerIds.isEmpty()) {
            return out;
        }
        nomeado.query("SELECT DISTINCT ON (k.customer_id) k.customer_id, k.enviado_em, k.id, k.oportunidade, k.canal,"
                + " k.enviado_por FROM customer_contact k WHERE k.customer_id IN (:ids) AND k.desfeito_em IS NULL"
                + " ORDER BY k.customer_id, k.enviado_em DESC, k.id DESC",
                new MapSqlParameterSource("ids", customerIds), rs -> {
                    out.put(rs.getLong("customer_id"), new UltimoContato(rs.getLong("id"),
                            instante(rs, "enviado_em"), rs.getString("oportunidade"),
                            CanalContato.valueOf(rs.getString("canal")), rs.getString("enviado_por")));
                });
        return out;
    }

    @Override
    public void apagar(Long customerId) {
        jdbc.update("DELETE FROM customer_contact WHERE customer_id = ?", customerId);
        jdbc.update("DELETE FROM customer_birthday_gift WHERE customer_id = ?", customerId);
    }

    private static Instant instante(ResultSet rs, String coluna) throws SQLException {
        Timestamp t = rs.getTimestamp(coluna);
        return t == null ? null : t.toInstant();
    }
}
