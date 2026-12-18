package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.MesclaClientesEntity;
import com.cernecommerce.core.domain.model.crm.QuantidadesCliente;
import com.cernecommerce.core.ports.out.crm.MesclaClientesRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * {@link MesclaClientesRepository} em SQL puro, que roda no Postgres e no H2.
 *
 * <p><b>Tabela nova com id de cliente</b> entra em {@link #COLUNAS} (só troca de dono) ou em {@link #TRATADAS} (regra
 * própria). {@code MesclaClientesIT} lê o schema e falha se alguma ficar de fora.</p>
 */
@Repository
@Transactional
public class MesclaClientesJdbc implements MesclaClientesRepository {

    /** Coluna que só troca de dono. {@code versao}: a linha tem {@code @Version}. */
    record Coluna(String tabela, String coluna, boolean versao) {

        String nome() {
            return tabela + "." + coluna;
        }
    }

    static final List<Coluna> COLUNAS = List.of(
            versionada("sales_order"),
            coluna("order_customer_link", "from_customer_id"),
            coluna("order_customer_link", "to_customer_id"),
            coluna("comanda", "customer_id"),
            versionada("customer_receivable"),
            coluna("receivable_payment", "customer_id"),
            coluna("receivable_payment_batch", "customer_id"),
            coluna("cashback_entry", "customer_id"),
            coluna("customer_notes", "customer_id"),
            coluna("customer_stage_transitions", "customer_id"),
            coluna("campaign_log", "customer_id"),
            coluna("customer_contact", "customer_id"),
            coluna("salao_solicitacao", "customer_id"),
            coluna("salao_mesa_ocupacao", "customer_id"),
            coluna("product_request_entries", "customer_id"),
            coluna("essence_package_usage", "customer_id"),
            coluna("cliente_atencao", "customer_id"),
            coluna("cliente_ocorrencia", "customer_id"),
            coluna("offline_sale_rejection", "customer_id"));

    /**
     * Métricas e histórico do RFM são apagados: os do destino são refeitos a partir dos pedidos.
     *
     * <p>Colunas com regra própria: tag sem repetir, limite e carrinho apagados, conta bloqueia a mescla, ponteiro da
     * origem reapontado, presente de aniversário sem repetir o ano, e o registro da mescla, que é o único a continuar citando a origem.</p>
     */
    static final Set<String> TRATADAS = Set.of("customer_tags.customer_id", "customer_credit_limit.customer_id",
            "cart.customer_id", "users.customer_id", "customers.merged_into_id", "customer_merge.origem_id",
            "customer_merge.destino_id", "customer_metrics.customer_id", "customer_segment_history.customer_id",
            "customer_birthday_gift.customer_id");

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final JdbcTemplate jdbc;
    private final EntityManager em;

    public MesclaClientesJdbc(JdbcTemplate jdbc, EntityManager em) {
        this.jdbc = jdbc;
        this.em = em;
    }

    private static Coluna coluna(String tabela, String coluna) {
        return new Coluna(tabela, coluna, false);
    }

    private static Coluna versionada(String tabela) {
        return new Coluna(tabela, "customer_id", true);
    }

    @Override
    public void travar(Long um, Long outro) {
        for (Long id : List.of(Math.min(um, outro), Math.max(um, outro))) {
            jdbc.queryForList("SELECT id FROM customers WHERE id = ? FOR UPDATE", Long.class, id);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public boolean temConta(Long customerId) {
        return contar("users", customerId) > 0;
    }

    @Override
    @Transactional(readOnly = true)
    public QuantidadesCliente contar(Long id) {
        return new QuantidadesCliente(contar("sales_order", id), contar("comanda", id), contar("customer_receivable", id),
                contar("cashback_entry", id), contar("customer_tags", id), contar("customer_notes", id));
    }

    private long contar(String tabela, Long customerId) {
        Long total = jdbc.queryForObject("SELECT COUNT(*) FROM " + tabela + " WHERE customer_id = ?", Long.class,
                customerId);
        return total == null ? 0 : total;
    }

    @Override
    public Map<String, List<Long>> mover(Long origemId, Long destinoId) {
        // O que o JPA ainda não gravou (a atenção encerrada) precisa estar no banco antes do SQL.
        em.flush();
        Map<String, List<Long>> movidos = new LinkedHashMap<>();
        for (Coluna c : COLUNAS) {
            List<Long> ids = jdbc.queryForList("SELECT id FROM " + c.tabela() + " WHERE " + c.coluna()
                    + " = ? ORDER BY id", Long.class, origemId);
            if (ids.isEmpty()) {
                continue;
            }
            // A versão sobe para uma gravação em andamento falhar, em vez de devolver a linha à origem.
            jdbc.update("UPDATE " + c.tabela() + " SET " + c.coluna() + " = ?"
                    + (c.versao() ? ", version = version + 1" : "") + " WHERE " + c.coluna() + " = ?", destinoId,
                    origemId);
            movidos.put("customer_id".equals(c.coluna()) ? c.tabela() : c.nome(), ids);
        }
        tags(origemId, destinoId, movidos);
        anotar(movidos, "customer_credit_limit", jdbc.update("DELETE FROM customer_credit_limit WHERE customer_id = ?",
                origemId), origemId);
        jdbc.update("DELETE FROM cart_item WHERE cart_id IN (SELECT id FROM cart WHERE customer_id = ?)", origemId);
        anotar(movidos, "cart", jdbc.update("DELETE FROM cart WHERE customer_id = ?", origemId), origemId);
        jdbc.update("DELETE FROM customer_segment_history WHERE customer_id = ?", origemId);
        jdbc.update("DELETE FROM customer_metrics WHERE customer_id = ?", origemId);
        // Os dois créditos ficam no saldo; só o registro do ano é que não pode repetir.
        jdbc.update("DELETE FROM customer_birthday_gift WHERE customer_id = ? AND ano IN"
                + " (SELECT d.ano FROM customer_birthday_gift d WHERE d.customer_id = ?)", origemId, destinoId);
        jdbc.update("UPDATE customer_birthday_gift SET customer_id = ? WHERE customer_id = ?", destinoId, origemId);
        em.clear();
        return movidos;
    }

    private void tags(Long origemId, Long destinoId, Map<String, List<Long>> movidos) {
        jdbc.update("DELETE FROM customer_tags WHERE customer_id = ? AND tag_id IN"
                + " (SELECT d.tag_id FROM customer_tags d WHERE d.customer_id = ?)", origemId, destinoId);
        List<Long> ids = jdbc.queryForList("SELECT tag_id FROM customer_tags WHERE customer_id = ? ORDER BY tag_id",
                Long.class, origemId);
        if (!ids.isEmpty()) {
            jdbc.update("UPDATE customer_tags SET customer_id = ? WHERE customer_id = ?", destinoId, origemId);
            movidos.put("customer_tags", ids);
        }
    }

    /** Linha apagada, sem id próprio que interesse: fica registrado o cliente de quem ela era. */
    private static void anotar(Map<String, List<Long>> movidos, String tabela, int linhas, Long origemId) {
        if (linhas > 0) {
            movidos.put(tabela, List.of(origemId));
        }
    }

    @Override
    public void registrar(Long origemId, Long destinoId, String motivo, Map<String, List<Long>> movidos,
            String username, Instant agora) {
        jdbc.update("UPDATE customers SET merged_into_id = ? WHERE id = ? OR merged_into_id = ?", destinoId, origemId,
                origemId);
        MesclaClientesEntity e = new MesclaClientesEntity();
        e.setOrigemId(origemId);
        e.setDestinoId(destinoId);
        e.setMotivo(motivo);
        e.setMovidos(json(movidos));
        e.setMergedBy(username);
        e.setMergedAt(agora);
        em.persist(e);
    }

    private static String json(Map<String, List<Long>> movidos) {
        try {
            return MAPPER.writeValueAsString(movidos);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Não foi possível gravar os ids da mescla", ex);
        }
    }
}
