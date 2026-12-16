package com.cernecommerce.adapter.out.persistence.repository;

import com.cernecommerce.core.domain.model.estoque.busca.Sinonimos;
import com.cernecommerce.core.ports.out.estoque.BuscaAchaQuery;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * {@code achaHoje} do relatório de buscas sem resultado: o mesmo casamento exato do catálogo
 * ({@link CatalogoListaJdbc#condicaoDeBusca}, com sinônimos e sem o fallback), fora os arquivados, como a lista padrão.
 */
@Repository
public class BuscaAchaJdbc implements BuscaAchaQuery {

    private final NamedParameterJdbcTemplate jdbc;

    public BuscaAchaJdbc(JdbcTemplate jdbc) {
        this.jdbc = new NamedParameterJdbcTemplate(jdbc);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean acha(String termo, Sinonimos sinonimos) {
        MapSqlParameterSource p = new MapSqlParameterSource();
        String condicao = CatalogoListaJdbc.condicaoDeBusca(termo, p, false,
                sinonimos == null ? Sinonimos.NENHUM : sinonimos);
        if (condicao.isEmpty()) {
            return false;
        }
        List<Integer> um = jdbc.queryForList("SELECT 1 FROM product p WHERE (p.status IS NULL OR p.status <> 'ARQUIVADO')"
                + condicao + " LIMIT 1", p, Integer.class);
        return !um.isEmpty();
    }
}
