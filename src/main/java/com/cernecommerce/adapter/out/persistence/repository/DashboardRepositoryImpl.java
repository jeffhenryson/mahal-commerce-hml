package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.dashboard.Atencao;
import com.cernecommerce.core.domain.model.dashboard.Atividade;
import com.cernecommerce.core.ports.out.dashboard.DashboardRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Repository
@Transactional(readOnly = true)
public class DashboardRepositoryImpl implements DashboardRepository {

    private static final Logger log = LoggerFactory.getLogger(DashboardRepositoryImpl.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    @PersistenceContext
    private EntityManager em;

    @Override
    public List<Atividade.Venda> vendasRecentes(Instant desde, int limite) {
        List<Object[]> linhas = em.createQuery("""
                SELECT o.id, o.netAmount, o.channel, o.customerId, o.createdAt FROM OrderEntity o
                WHERE o.status IN :paid AND o.createdAt >= :desde
                """ + VendaTeste.JPQL_O + """
                ORDER BY o.createdAt DESC
                """, Object[].class)
                .setParameter("paid", CustomerInsightsRepositoryImpl.PAID_STATUSES)
                .setParameter("desde", desde)
                .setMaxResults(limite)
                .getResultList();
        Map<Long, String> nomes = nomesClientes(linhas.stream().map(r -> (Long) r[3]).toList());
        return linhas.stream()
                .map(r -> new Atividade.Venda((Long) r[0], (BigDecimal) r[1], (String) r[2],
                        r[3] == null ? null : nomes.get((Long) r[3]), (Instant) r[4]))
                .toList();
    }

    @Override
    public List<Atividade.Evento> eventosRecentes(Set<String> acoes, Instant desde, int limite) {
        List<Object[]> linhas = em.createQuery("""
                SELECT a.action, a.timestamp, a.details FROM AuditLogEntity a
                WHERE a.action IN :acoes AND a.timestamp >= :desde ORDER BY a.timestamp DESC
                """, Object[].class)
                .setParameter("acoes", acoes)
                .setParameter("desde", desde)
                .setMaxResults(limite)
                .getResultList();

        List<Bruto> brutos = new ArrayList<>();
        Set<Long> clientes = new HashSet<>();
        Set<Long> pedidos = new HashSet<>();
        Set<String> skus = new HashSet<>();
        for (Object[] r : linhas) {
            JsonNode d = ler((String) r[2]);
            Bruto b = new Bruto((String) r[0], (Instant) r[1], valor(d), longo(d, "customerId"), longo(d, "orderId"),
                    texto(d, "sku"), campos(d));
            brutos.add(b);
            if (b.customerId() != null) clientes.add(b.customerId());
            if (b.orderId() != null) pedidos.add(b.orderId());
            if (b.sku() != null) skus.add(b.sku());
        }
        // Cashback ganho não grava o cliente: vem do pedido.
        Map<Long, Long> clienteDoPedido = clientesDosPedidos(pedidos);
        clientes.addAll(clienteDoPedido.values());
        Map<Long, String> nomes = nomesClientes(clientes);
        Map<String, String> produtos = nomesProdutos(skus);

        return brutos.stream().map(b -> {
            Long cliente = b.customerId() != null ? b.customerId()
                    : b.orderId() == null ? null : clienteDoPedido.get(b.orderId());
            return new Atividade.Evento(b.acao(), b.quando(), b.valor(), cliente == null ? null : nomes.get(cliente),
                    b.sku() == null ? null : produtos.getOrDefault(b.sku(), "produto sem nome"), b.orderId(),
                    b.campos());
        }).toList();
    }

    private record Bruto(String acao, Instant quando, BigDecimal valor, Long customerId, Long orderId, String sku,
            Map<String, String> campos) {
    }

    /** Campos de primeiro nível dos detalhes, como texto — as frases novas (meta, limite) leem daqui. */
    private static Map<String, String> campos(JsonNode d) {
        Map<String, String> out = new HashMap<>();
        if (d == null || !d.isObject()) return out;
        for (Map.Entry<String, JsonNode> c : d.properties()) {
            JsonNode v = c.getValue();
            if (v != null && !v.isNull() && v.isValueNode()) {
                out.put(c.getKey(), v.asText());
            }
        }
        return out;
    }

    @Override
    public Atencao.MarcadosVencidos marcadosVencidos(LocalDate hoje) {
        Object[] r = em.createQuery("""
                SELECT COUNT(r), COALESCE(SUM(r.amount - COALESCE(r.amountPaid, 0)), 0)
                FROM CustomerReceivableEntity r
                WHERE r.dueDate < :hoje AND r.status IN ('ABERTO', 'PARCIAL', 'VENCIDO')
                """, Object[].class).setParameter("hoje", hoje).getSingleResult();
        return new Atencao.MarcadosVencidos(((Number) r[0]).longValue(), (BigDecimal) r[1]);
    }

    @Override
    public List<Atencao.CaixaAberto> caixasAbertosAntesDe(Instant antesDe) {
        // Vendido = líquido CONCLUIDO da sessão, a mesma soma do fechamento do caixa.
        return em.createQuery("""
                SELECT s.id, s.operator, s.openedAt,
                       (SELECT COALESCE(SUM(o.netAmount), 0) FROM OrderEntity o
                        WHERE o.sessionId = s.id AND o.status = 'CONCLUIDO')
                FROM CashRegisterSessionEntity s
                WHERE s.status = 'OPEN' AND s.openedAt < :antesDe ORDER BY s.openedAt
                """, Object[].class).setParameter("antesDe", antesDe).getResultList().stream()
                .map(r -> new Atencao.CaixaAberto((Long) r[0], (String) r[1], (Instant) r[2], (BigDecimal) r[3]))
                .toList();
    }

    @Override
    public Atencao.MesasAbertas mesasAbertasAntesDe(Instant antesDe) {
        List<Object[]> linhas = em.createQuery("""
                SELECT c.tableOrCustomerLabel, c.openedAt FROM ComandaEntity c
                WHERE c.status = 'ABERTA' AND c.openedAt < :antesDe ORDER BY c.openedAt
                """, Object[].class).setParameter("antesDe", antesDe).getResultList();
        if (linhas.isEmpty()) {
            return new Atencao.MesasAbertas(0, null, null);
        }
        return new Atencao.MesasAbertas(linhas.size(), (String) linhas.get(0)[0], (Instant) linhas.get(0)[1]);
    }

    @Override
    public Atencao.Carrinhos carrinhosComItensDesde(Instant desde) {
        Object[] r = em.createQuery("""
                SELECT COUNT(c), MIN(c.updatedAt) FROM CartEntity c
                WHERE c.updatedAt >= :desde AND EXISTS (SELECT 1 FROM CartItemEntity i WHERE i.cart = c)
                """, Object[].class).setParameter("desde", desde).getSingleResult();
        return new Atencao.Carrinhos(((Number) r[0]).longValue(), (Instant) r[1]);
    }

    @Override
    public Atencao.PedidosParados pedidosAppPendentesAntesDe(Instant antesDe) {
        Object[] r = em.createQuery("""
                SELECT COUNT(p), MIN(p.criadoEm) FROM PedidoAppAtendimentoEntity p
                WHERE p.status = 'PENDENTE' AND p.criadoEm < :antesDe
                """, Object[].class).setParameter("antesDe", antesDe).getSingleResult();
        return new Atencao.PedidosParados(((Number) r[0]).longValue(), (Instant) r[1]);
    }

    private Map<Long, String> nomesClientes(Collection<Long> ids) {
        Map<Long, String> out = new HashMap<>();
        List<Long> validos = ids.stream().filter(java.util.Objects::nonNull).distinct().toList();
        if (validos.isEmpty()) return out;
        for (Object[] r : em.createQuery("SELECT c.id, c.nome FROM CustomerEntity c WHERE c.id IN :ids", Object[].class)
                .setParameter("ids", validos).getResultList()) {
            out.put((Long) r[0], (String) r[1]);
        }
        return out;
    }

    private Map<Long, Long> clientesDosPedidos(Collection<Long> orderIds) {
        Map<Long, Long> out = new HashMap<>();
        if (orderIds.isEmpty()) return out;
        for (Object[] r : em.createQuery(
                "SELECT o.id, o.customerId FROM OrderEntity o WHERE o.id IN :ids AND o.customerId IS NOT NULL",
                Object[].class).setParameter("ids", orderIds).getResultList()) {
            out.put((Long) r[0], (Long) r[1]);
        }
        return out;
    }

    private Map<String, String> nomesProdutos(Collection<String> skus) {
        Map<String, String> out = new HashMap<>();
        if (skus.isEmpty()) return out;
        for (Object[] r : em.createQuery("SELECT p.sku, p.name FROM ProductEntity p WHERE p.sku IN :skus",
                Object[].class).setParameter("skus", skus).getResultList()) {
            out.put((String) r[0], (String) r[1]);
        }
        return out;
    }

    private static JsonNode ler(String json) {
        if (json == null || json.isBlank()) return null;
        try {
            return MAPPER.readTree(json);
        } catch (Exception e) {
            log.debug("dashboard.atividade.details.invalid {}", e.getMessage());
            return null;
        }
    }

    /** {@code amount} (cashback, marcado) ou {@code moneyRefunded} + {@code onAccount} (reembolso). */
    private static BigDecimal valor(JsonNode d) {
        BigDecimal amount = decimal(d, "amount");
        if (amount != null) return amount;
        BigDecimal dinheiro = decimal(d, "moneyRefunded");
        BigDecimal marcado = decimal(d, "onAccount");
        if (dinheiro == null && marcado == null) return null;
        return (dinheiro == null ? BigDecimal.ZERO : dinheiro).add(marcado == null ? BigDecimal.ZERO : marcado);
    }

    private static BigDecimal decimal(JsonNode d, String campo) {
        if (d == null || !d.hasNonNull(campo)) return null;
        JsonNode v = d.get(campo);
        try {
            return v.isNumber() ? v.decimalValue() : new BigDecimal(v.asText());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static Long longo(JsonNode d, String campo) {
        if (d == null || !d.hasNonNull(campo)) return null;
        JsonNode v = d.get(campo);
        if (v.isNumber()) return v.longValue();
        try {
            return Long.valueOf(v.asText());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static String texto(JsonNode d, String campo) {
        return d == null || !d.hasNonNull(campo) ? null : d.get(campo).asText();
    }
}
