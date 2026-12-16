package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.adapter.out.persistence.entity.SearchLogEntity;
import com.cernecommerce.core.domain.model.estoque.busca.EventoBusca;
import com.cernecommerce.core.domain.model.estoque.busca.TelaBusca;
import com.cernecommerce.core.domain.model.estoque.busca.TermoSemResultado;
import com.cernecommerce.core.ports.out.estoque.EventoBuscaRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Registro de buscas (V236). A gravação é JPA; o relatório é SQL agrupado, que roda igual no Postgres e no H2: uma
 * consulta para a contagem por termo e três pequenas para as telas, os SKUs clicados e a grafia mais recente.
 */
@Repository
@Transactional
public class EventoBuscaRepositoryImpl implements EventoBuscaRepository {

    private final SearchLogJpaRepository jpaRepository;
    private final NamedParameterJdbcTemplate jdbc;

    public EventoBuscaRepositoryImpl(SearchLogJpaRepository jpaRepository, JdbcTemplate jdbc) {
        this.jpaRepository = jpaRepository;
        this.jdbc = new NamedParameterJdbcTemplate(jdbc);
    }

    @Override
    public void save(EventoBusca e) {
        SearchLogEntity s = new SearchLogEntity();
        s.setTermo(e.termo());
        s.setTermoNorm(e.termoNorm());
        s.setTela(e.tela().name());
        s.setTipo(e.tipo().name());
        s.setResultados(e.resultados());
        s.setSkuClicado(e.skuClicado());
        s.setUsuarioId(e.usuarioId());
        s.setCreatedAt(e.criadoEm());
        jpaRepository.save(s);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TermoSemResultado> agrupar(Instant de, Instant ate, TelaBusca tela, int limite) {
        MapSqlParameterSource p = new MapSqlParameterSource()
                .addValue("de", Timestamp.from(de))
                .addValue("ate", Timestamp.from(ate))
                .addValue("limite", limite);
        String janela = " WHERE s.created_at >= :de AND s.created_at < :ate";
        if (tela != null) {
            p.addValue("tela", tela.name());
            janela += " AND s.tela = :tela";
        }

        record Contagem(String norm, long vezes, Instant ultima, long clicadas) {
        }
        List<Contagem> contagens = jdbc.query("SELECT s.termo_norm, COUNT(*) AS vezes, MAX(s.created_at) AS ultima,"
                        + " SUM(CASE WHEN s.tipo = 'APROXIMADA_CLICADA' THEN 1 ELSE 0 END) AS clicadas"
                        + " FROM search_log s" + janela
                        + " GROUP BY s.termo_norm ORDER BY vezes DESC, ultima DESC, s.termo_norm ASC LIMIT :limite",
                p, (rs, i) -> new Contagem(rs.getString(1), rs.getLong(2), rs.getTimestamp(3).toInstant(),
                        rs.getLong(4)));
        if (contagens.isEmpty()) {
            return List.of();
        }
        p.addValue("termos", contagens.stream().map(Contagem::norm).toList());
        String dosTermos = janela + " AND s.termo_norm IN (:termos)";

        Map<String, List<TelaBusca>> telas = new HashMap<>();
        jdbc.query("SELECT s.termo_norm, s.tela, COUNT(*) AS n FROM search_log s" + dosTermos
                + " GROUP BY s.termo_norm, s.tela ORDER BY s.termo_norm, n DESC, s.tela", p, rs -> {
                    try {
                        telas.computeIfAbsent(rs.getString(1), k -> new ArrayList<>())
                                .add(TelaBusca.valueOf(rs.getString(2)));
                    } catch (IllegalArgumentException ignorada) {
                        // tela que saiu da lista: não aparece no relatório
                    }
                });
        Map<String, List<String>> skus = new HashMap<>();
        jdbc.query("SELECT s.termo_norm, s.sku_clicado, COUNT(*) AS n FROM search_log s" + dosTermos
                + " AND s.tipo = 'APROXIMADA_CLICADA' AND s.sku_clicado IS NOT NULL"
                + " GROUP BY s.termo_norm, s.sku_clicado ORDER BY s.termo_norm, n DESC, s.sku_clicado", p, rs -> {
                    skus.computeIfAbsent(rs.getString(1), k -> new ArrayList<>()).add(rs.getString(2));
                });
        Map<String, String> grafia = new LinkedHashMap<>();
        jdbc.query("SELECT r.termo_norm, r.termo FROM (SELECT s.termo_norm, s.termo, ROW_NUMBER() OVER"
                + " (PARTITION BY s.termo_norm ORDER BY s.created_at DESC, s.id DESC) AS rn FROM search_log s"
                + dosTermos + ") r WHERE r.rn = 1", p, rs -> {
                    grafia.put(rs.getString(1), rs.getString(2));
                });

        List<TermoSemResultado> out = new ArrayList<>(contagens.size());
        for (Contagem c : contagens) {
            out.add(new TermoSemResultado(grafia.getOrDefault(c.norm(), c.norm()), c.norm(), c.vezes(), c.ultima(),
                    telas.getOrDefault(c.norm(), List.of()), c.clicadas(), skus.getOrDefault(c.norm(), List.of()),
                    false, false));
        }
        return out;
    }

    @Override
    public long deleteOlderThan(Instant corte) {
        return jpaRepository.deleteOlderThan(corte);
    }
}
