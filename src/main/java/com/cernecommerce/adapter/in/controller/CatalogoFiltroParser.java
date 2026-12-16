package com.cernecommerce.adapter.in.controller;

import com.cernecommerce.adapter.in.dtos.request.CatalogoListaParams;
import com.cernecommerce.core.domain.exception.estoque.InvalidCatalogFilterException;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta.Atributo;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta.Canal;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta.EstoqueSituacao;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta.Faixa;
import com.cernecommerce.core.domain.model.estoque.CatalogoConsulta.Situacao;
import com.cernecommerce.core.domain.model.estoque.ProductFilter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Converte os parâmetros de texto da lista do catálogo em {@link CatalogoConsulta}. Qualquer valor que não
 * dá para entender vira 400 {@code INVALID_FILTER} com o nome do parâmetro (§1.3: "Valor inválido → 400
 * INVALID_FILTER com o nome do parâmetro").
 */
final class CatalogoFiltroParser {

    /** Teto do "sem venda há N dias": dez anos já é "nunca". */
    private static final int SEM_VENDA_DIAS_MAX = 3650;

    private CatalogoFiltroParser() {
    }

    /**
     * @param base     filtros de sempre, sem categoria e marca
     * @param category lista de categorias separadas por vírgula
     * @param brand    lista de marcas separadas por vírgula
     */
    static CatalogoConsulta parse(CatalogoListaParams params, ProductFilter base, String category, String brand) {
        CatalogoListaParams p = params == null ? CatalogoListaParams.vazio() : params;
        LocalDate vendasDe = data("vendasDe", p.vendasDe());
        LocalDate vendasAte = data("vendasAte", p.vendasAte());
        if ((vendasDe == null) != (vendasAte == null)) {
            throw new InvalidCatalogFilterException(vendasDe == null ? "vendasDe" : "vendasAte",
                    "vendasDe e vendasAte vêm juntos");
        }
        boolean janela = vendasDe != null;

        Set<EstoqueSituacao> estoqueSituacao = enums("estoqueSituacao", p.estoqueSituacao(), EstoqueSituacao.class);
        boolean emAlta = flag("emAlta", p.emAlta());
        Faixa cobertura = faixa("cobertura", p.coberturaMin(), p.coberturaMax());
        Faixa vendidos = faixa("vendidos", p.vendidosMin(), p.vendidosMax());
        if (!janela) {
            exigeJanela("emAlta", emAlta);
            exigeJanela("estoqueSituacao", estoqueSituacao.contains(EstoqueSituacao.EXCESSO));
            exigeJanela(p.coberturaMin() != null ? "coberturaMin" : "coberturaMax", !cobertura.vazia());
            exigeJanela(p.vendidosMin() != null ? "vendidosMin" : "vendidosMax", !vendidos.vazia());
        }

        String deposito = texto(p.depositoId()) != null ? texto(p.depositoId()) : texto(p.warehouseCode());

        return new CatalogoConsulta(
                base,
                lista(category),
                lista(brand),
                enums("situacao", p.situacao(), Situacao.class),
                estoqueSituacao,
                semVendaDias(p.semVendaDias()),
                flag("nuncaVendido", p.nuncaVendido()),
                emAlta,
                flag("semFoto", p.semFoto()),
                flag("semCusto", p.semCusto()),
                flag("semEan", p.semEan()),
                flag("semCategoria", p.semCategoria()),
                flag("semMarca", p.semMarca()),
                flag("margemBaixa", p.margemBaixa()),
                flag("margemNegativa", p.margemNegativa()),
                flag("promocao", p.promocao()),
                flag("superPromo", p.superPromo()),
                enums("canal", p.canal(), Canal.class),
                flag("comVariacoes", p.comVariacoes()),
                flag("essencia", p.essencia()),
                flag("itemSalao", p.itemSalao()),
                flag("produtoTeste", p.produtoTeste()),
                faixa("preco", p.precoMin(), p.precoMax()),
                faixa("custo", p.custoMin(), p.custoMax()),
                faixa("margem", p.margemMin(), p.margemMax()),
                faixa("estoque", p.estoqueMin(), p.estoqueMax()),
                cobertura,
                vendidos,
                id("fornecedorId", p.fornecedorId()),
                deposito,
                vendasDe,
                vendasAte,
                intervaloDe("cadastradoDe", "cadastradoAte", p.cadastradoDe(), p.cadastradoAte()),
                data("cadastradoAte", p.cadastradoAte()),
                intervaloDe("ultimaVendaDe", "ultimaVendaAte", p.ultimaVendaDe(), p.ultimaVendaAte()),
                data("ultimaVendaAte", p.ultimaVendaAte()),
                atributo(p.atributo()),
                flag("incluirInativos", p.incluirInativos()),
                p.aproximada() == null || p.aproximada().isBlank() || flag("aproximada", p.aproximada()));
    }

    // ------------------------------------------------------------------------------------------------

    private static void exigeJanela(String param, boolean usado) {
        if (usado) {
            throw new InvalidCatalogFilterException(param, "precisa da janela de vendas (vendasDe e vendasAte)");
        }
    }

    private static String texto(String v) {
        if (v == null) {
            return null;
        }
        String t = v.trim();
        return t.isEmpty() ? null : t;
    }

    /** Lista de nomes, em minúsculas como {@link ProductFilter} guarda categoria e marca. */
    static List<String> lista(String csv) {
        String t = texto(csv);
        if (t == null) {
            return List.of();
        }
        List<String> out = new ArrayList<>();
        for (String parte : t.split(",")) {
            String nome = parte.trim();
            if (!nome.isEmpty()) {
                out.add(nome.toLowerCase(Locale.ROOT));
            }
        }
        return out;
    }

    private static <E extends Enum<E>> Set<E> enums(String param, String csv, Class<E> tipo) {
        Set<E> out = EnumSet.noneOf(tipo);
        for (String nome : lista(csv)) {
            try {
                out.add(Enum.valueOf(tipo, nome.toUpperCase(Locale.ROOT)));
            } catch (IllegalArgumentException e) {
                throw new InvalidCatalogFilterException(param, "'" + nome + "' não é um destes: "
                        + Arrays.toString(tipo.getEnumConstants()));
            }
        }
        return out;
    }

    private static boolean flag(String param, String v) {
        String t = texto(v);
        if (t == null || t.equalsIgnoreCase("false")) {
            return false;
        }
        if (t.equalsIgnoreCase("true")) {
            return true;
        }
        throw new InvalidCatalogFilterException(param, "use true ou false");
    }

    private static BigDecimal numero(String param, String v) {
        String t = texto(v);
        if (t == null) {
            return null;
        }
        try {
            return new BigDecimal(t);
        } catch (NumberFormatException e) {
            throw new InvalidCatalogFilterException(param, "'" + t + "' não é um número");
        }
    }

    private static Faixa faixa(String nome, String min, String max) {
        BigDecimal a = numero(nome + "Min", min);
        BigDecimal b = numero(nome + "Max", max);
        if (a != null && b != null && a.compareTo(b) > 0) {
            throw new InvalidCatalogFilterException(nome + "Max", "menor que " + nome + "Min");
        }
        return new Faixa(a, b);
    }

    private static LocalDate data(String param, String v) {
        String t = texto(v);
        if (t == null) {
            return null;
        }
        try {
            return LocalDate.parse(t);
        } catch (DateTimeParseException e) {
            throw new InvalidCatalogFilterException(param, "'" + t + "' não é uma data yyyy-MM-dd");
        }
    }

    /** Lê o início do intervalo e confere que ele não vem depois do fim. */
    private static LocalDate intervaloDe(String paramDe, String paramAte, String de, String ate) {
        LocalDate a = data(paramDe, de);
        LocalDate b = data(paramAte, ate);
        if (a != null && b != null && b.isBefore(a)) {
            throw new InvalidCatalogFilterException(paramAte, "vem antes de " + paramDe);
        }
        return a;
    }

    private static Integer semVendaDias(String v) {
        String t = texto(v);
        if (t == null) {
            return null;
        }
        try {
            int n = Integer.parseInt(t);
            if (n >= 1 && n <= SEM_VENDA_DIAS_MAX) {
                return n;
            }
        } catch (NumberFormatException e) {
            // cai no erro abaixo
        }
        throw new InvalidCatalogFilterException("semVendaDias", "use um inteiro de 1 a " + SEM_VENDA_DIAS_MAX);
    }

    private static Long id(String param, String v) {
        String t = texto(v);
        if (t == null) {
            return null;
        }
        try {
            long n = Long.parseLong(t);
            if (n > 0) {
                return n;
            }
        } catch (NumberFormatException e) {
            // cai no erro abaixo
        }
        throw new InvalidCatalogFilterException(param, "'" + t + "' não é um id");
    }

    private static Atributo atributo(String v) {
        String t = texto(v);
        if (t == null) {
            return null;
        }
        int sep = t.indexOf(':');
        String nome = sep < 0 ? "" : t.substring(0, sep).trim();
        String valor = sep < 0 ? "" : t.substring(sep + 1).trim();
        if (nome.isEmpty() || valor.isEmpty()) {
            throw new InvalidCatalogFilterException("atributo", "use Nome:Valor, como Sabor:Uva");
        }
        return new Atributo(nome, valor);
    }
}
