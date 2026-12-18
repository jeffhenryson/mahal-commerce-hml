package com.cernecommerce.core.domain.model.crm;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Critérios da base de clientes (PROMPT_BACKEND_CRM_FICHAS, A4), além dos de sempre em {@link CustomerFilter}.
 * Campos diferentes combinam com E; valores do mesmo campo, com OU. Datas são dias da loja.
 *
 * @param ultimos12Meses {@code periodo=12M}: pedidos, gasto e ticket só dos últimos 12 meses, nos filtros, nos
 *        campos e na ordem. A última compra é sempre de toda a história
 * @param ids só estes clientes; nulo não filtra, vazio não devolve ninguém
 * @param rfm nível e notas (PROMPT_BACKEND_CRM_OPORTUNIDADES, A3)
 */
public record CriteriosCliente(boolean ultimos12Meses, Recencia recencia, Valores valores, Fiado fiado,
        Cashback cashback, Compra compra, Cadastro cadastro, boolean possiveisDuplicados, List<Long> ids, Rfm rfm) {

    public static final CriteriosCliente NENHUM = new CriteriosCliente(false, null, null, null, null, null, null,
            false, null);

    public CriteriosCliente {
        recencia = recencia == null ? Recencia.NENHUMA : recencia;
        valores = valores == null ? Valores.NENHUM : valores;
        fiado = fiado == null ? Fiado.NENHUM : fiado;
        cashback = cashback == null ? Cashback.NENHUM : cashback;
        compra = compra == null ? Compra.NENHUMA : compra;
        cadastro = cadastro == null ? Cadastro.NENHUM : cadastro;
        ids = ids == null ? null : List.copyOf(ids);
        rfm = rfm == null ? Rfm.NENHUM : rfm;
    }

    /** Sem os filtros de RFM. */
    public CriteriosCliente(boolean ultimos12Meses, Recencia recencia, Valores valores, Fiado fiado,
            Cashback cashback, Compra compra, Cadastro cadastro, boolean possiveisDuplicados, List<Long> ids) {
        this(ultimos12Meses, recencia, valores, fiado, cashback, compra, cadastro, possiveisDuplicados, ids, null);
    }

    /** @param r nota exata, 1 a 5; quem está em SEM_COMPRAS ou PERDIDOS não tem nota e fica fora */
    public record Rfm(NivelCliente nivel, List<SegmentoRfm> segmentos, Integer r, Integer f) {
        public static final Rfm NENHUM = new Rfm(null, null, null, null);

        public Rfm {
            segmentos = segmentos == null ? List.of() : List.copyOf(segmentos);
        }
    }

    /** Intervalo inclusivo; ponta nula não limita. */
    public record Faixa(BigDecimal min, BigDecimal max) {
        public static final Faixa LIVRE = new Faixa(null, null);
    }

    /**
     * @param semComprarDias última compra há N dias ou mais (quem nunca comprou fica fora)
     * @param comprouNosDias última compra nos últimos N dias
     */
    public record Recencia(Integer semComprarDias, Integer comprouNosDias, LocalDate ultimaDe, LocalDate ultimaAte) {
        public static final Recencia NENHUMA = new Recencia(null, null, null, null);
    }

    public record Valores(Faixa pedidos, Faixa gasto, Faixa ticket) {
        public static final Valores NENHUM = new Valores(null, null, null);

        public Valores {
            pedidos = pedidos == null ? Faixa.LIVRE : pedidos;
            gasto = gasto == null ? Faixa.LIVRE : gasto;
            ticket = ticket == null ? Faixa.LIVRE : ticket;
        }
    }

    public record Fiado(boolean aberto, boolean vencido, boolean limiteEstourado) {
        public static final Fiado NENHUM = new Fiado(false, false, false);
    }

    /** @param expiraDias tem saldo que vence em até N dias */
    public record Cashback(BigDecimal min, Integer expiraDias) {
        public static final Cashback NENHUM = new Cashback(null, null);
    }

    /**
     * @param skus    SKU do produto (conta as variações) ou de uma variação
     * @param nosDias janela relativa de skus, categorias, marcas e canais; alternativa a {@code de}/{@code ate}
     * @param salao   teve sessão de mesa na janela {@code salaoDe}/{@code salaoAte}
     */
    public record Compra(List<String> skus, List<Long> categorias, List<Long> marcas, List<String> canais,
            Integer nosDias, LocalDate de, LocalDate ate, boolean salao, LocalDate salaoDe, LocalDate salaoAte,
            boolean essenciaPropria) {
        public static final Compra NENHUMA = new Compra(null, null, null, null, null, null, null, false, null, null,
                false);

        public Compra {
            skus = skus == null ? List.of() : List.copyOf(skus);
            categorias = categorias == null ? List.of() : List.copyOf(categorias);
            marcas = marcas == null ? List.of() : List.copyOf(marcas);
            canais = canais == null ? List.of() : List.copyOf(canais);
        }
    }

    public record Cadastro(Integer aniversarioMes, Integer aniversarioDias, LocalDate de, LocalDate ate,
            List<String> cidades, List<Long> semTagIds, boolean vip, boolean deOlho, boolean semTelefone,
            boolean semEmail, boolean semCpf, boolean semAniversario) {
        public static final Cadastro NENHUM = new Cadastro(null, null, null, null, null, null, false, false, false,
                false, false, false);

        public Cadastro {
            cidades = cidades == null ? List.of() : List.copyOf(cidades);
            semTagIds = semTagIds == null ? List.of() : List.copyOf(semTagIds);
        }
    }

    public CriteriosCliente comIds(List<Long> novosIds) {
        return new CriteriosCliente(ultimos12Meses, recencia, valores, fiado, cashback, compra, cadastro,
                possiveisDuplicados, novosIds, rfm);
    }

    /** Sem permissão de ver o fiado, o filtro é ignorado. */
    public CriteriosCliente semFiado() {
        return new CriteriosCliente(ultimos12Meses, recencia, valores, null, cashback, compra, cadastro,
                possiveisDuplicados, ids, rfm);
    }

    /** Sem permissão de ver o cashback, o filtro é ignorado. */
    public CriteriosCliente semCashback() {
        return new CriteriosCliente(ultimos12Meses, recencia, valores, fiado, null, compra, cadastro,
                possiveisDuplicados, ids, rfm);
    }

    /** Sem permissão de ver a atenção, {@code deOlho} é ignorado. */
    public CriteriosCliente semDeOlho() {
        Cadastro c = cadastro;
        return new CriteriosCliente(ultimos12Meses, recencia, valores, fiado, cashback, compra,
                new Cadastro(c.aniversarioMes(), c.aniversarioDias(), c.de(), c.ate(), c.cidades(), c.semTagIds(),
                        c.vip(), false, c.semTelefone(), c.semEmail(), c.semCpf(),
                        c.semAniversario()),
                possiveisDuplicados, ids, rfm);
    }
}
