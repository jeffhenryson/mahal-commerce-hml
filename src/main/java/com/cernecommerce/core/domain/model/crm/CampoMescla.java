package com.cernecommerce.core.domain.model.crm;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.function.UnaryOperator;

/**
 * Campos do cadastro que a mescla de clientes junta. A regra é uma só: vale o lado escolhido (o destino, sem
 * escolha), e <b>vazio nunca vence</b> — se o lado escolhido não tem o dado, entra o do outro.
 */
public enum CampoMescla {
    NOME("nome", Customer::nome, UnaryOperator.identity()),
    CONTATO("contato", Customer::contato, CustomerIdentifiers::normalizePhone),
    EMAIL("email", Customer::email, CustomerIdentifiers::normalizeEmailForMatch),
    CPF("cpf", Customer::cpf, CustomerIdentifiers::digitsOrNull),
    ORIGEM("origem", Customer::origem, UnaryOperator.identity()),
    DATA_NASCIMENTO("dataNascimento", c -> c.dataNascimento() == null ? null : c.dataNascimento().toString(),
            UnaryOperator.identity()),
    CIDADE("cidade", Customer::cidade, v -> v.toLowerCase(Locale.ROOT)),
    AVATAR_URL("avatarUrl", Customer::avatarUrl, UnaryOperator.identity());

    private final String chave;
    private final Function<Customer, String> leitor;
    private final UnaryOperator<String> comparavel;

    CampoMescla(String chave, Function<Customer, String> leitor, UnaryOperator<String> comparavel) {
        this.chave = chave;
        this.leitor = leitor;
        this.comparavel = comparavel;
    }

    /** O nome do campo na API. */
    public String chave() {
        return chave;
    }

    public static Optional<CampoMescla> porChave(String chave) {
        return Arrays.stream(values()).filter(c -> c.chave.equals(chave)).findFirst();
    }

    /** Valor em texto, ou nulo quando o cliente não o tem. */
    public String valor(Customer cliente) {
        String valor = leitor.apply(cliente);
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    /** Os dois têm o campo e ele não é o mesmo (telefone só pelos dígitos, e-mail e cidade sem caixa). */
    public boolean conflita(Customer destino, Customer origem) {
        String d = valor(destino);
        String o = valor(origem);
        return d != null && o != null && !Objects.equals(comparavel.apply(d), comparavel.apply(o));
    }

    public static List<CampoMescla> conflitos(Customer destino, Customer origem) {
        return Arrays.stream(values()).filter(c -> c.conflita(destino, origem)).toList();
    }

    /**
     * O cadastro que fica: id, estágio e segmento do destino, e a data de cadastro mais antiga das duas.
     */
    public static Customer juntar(Customer destino, Customer origem, Map<CampoMescla, LadoMescla> escolhas) {
        Function<CampoMescla, Customer> fonte = campo -> {
            boolean daOrigem = escolhas.get(campo) == LadoMescla.ORIGEM;
            Customer escolhido = daOrigem ? origem : destino;
            return campo.valor(escolhido) != null ? escolhido : daOrigem ? destino : origem;
        };
        Instant cadastro = origem.cadastradoEm() != null && (destino.cadastradoEm() == null
                || origem.cadastradoEm().isBefore(destino.cadastradoEm())) ? origem.cadastradoEm()
                : destino.cadastradoEm();
        return Customer.of(destino.id(), fonte.apply(NOME).nome(), fonte.apply(CONTATO).contato(),
                fonte.apply(EMAIL).email(), fonte.apply(CPF).cpf(), fonte.apply(ORIGEM).origem(), cadastro,
                destino.estagio(), fonte.apply(DATA_NASCIMENTO).dataNascimento(), fonte.apply(CIDADE).cidade(),
                fonte.apply(AVATAR_URL).avatarUrl(), destino.segmento(), destino.segmentoManual());
    }
}
