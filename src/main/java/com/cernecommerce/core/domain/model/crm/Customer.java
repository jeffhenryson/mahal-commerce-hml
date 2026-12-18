package com.cernecommerce.core.domain.model.crm;

import java.time.Instant;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.regex.Pattern;

/**
 * Cliente do módulo CRM. Fundação sobre a qual as demais features de CRM
 * (listagem/RFM, perfil 360, kanban de estágio) são construídas.
 *
 * <h2>Identificação: CPF é oficial, email e contato são alternativos (CRM-C005)</h2>
 * <p>{@code cpf} é o identificador <b>oficial</b> do cadastro. Um cliente sem CPF — "cliente
 * leve", identificado só por {@code email} e/ou {@code contato} — é válido e pesquisável, mas não
 * é elegível a cashback quando o programa existir (Fatia 4): ver {@link #isOfficiallyRegistered()}.
 * A venda anônima de balcão continua não exigindo nenhum dos três — o gatilho para identificar é o
 * operador querer o "CPF na nota?", não a venda em si.</p>
 *
 * <p>Pelo menos um entre {@code cpf}, {@code email} e {@code contato} é obrigatório: um cliente
 * sem nenhum identificador não é encontrável de novo, e deixaria de existir na prática.</p>
 *
 * <p>{@code dataNascimento} (CRM-F012) é opcional e base da automação de aniversário. A regra de
 * idade (18 a 120 anos) é do cadastro, no serviço — não daqui: um registro lido do banco não pode
 * deixar de ser válido só porque o tempo passou.</p>
 *
 * <p>{@code aniversario} (V243) é o dia e o mês, que podem existir sem o ano. Com {@code dataNascimento}, são sempre os
 * dela. {@code perguntarAniversarioApos}: o PDV não pergunta antes deste dia; nulo para quem já tem aniversário.</p>
 *
 * <p>{@code aceitaMensagens} (V244): falso tira o cliente dos contatos do CRM e das automações de marketing. Mensagem de
 * pedido e de cobrança continua.</p>
 */
public record Customer(
    Long id,
    String nome,
    String contato,
    String email,
    String cpf,
    String origem,
    Instant cadastradoEm,
    CustomerStage estagio,
    LocalDate dataNascimento,
    String cidade,
    String avatarUrl,
    String segmento,
    boolean segmentoManual,
    Instant anonymizedAt,
    MonthDay aniversario,
    LocalDate perguntarAniversarioApos,
    boolean aceitaMensagens
) {

    /** V183 — segmentos válidos. Texto livre para o front (badge), conjunto fechado aqui. */
    public static final java.util.Set<String> SEGMENTOS = java.util.Set.of("Novo", "Recorrente", "VIP", "Em Risco",
            "Inativo");
    public static final String SEGMENTO_INICIAL = "Novo";

    /** V206 — nome que fica no lugar do original depois da exclusão (anonimização LGPD). */
    public static final String NOME_ANONIMIZADO = "Cliente excluído";

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    public Customer {
        if (nome == null || nome.isBlank()) {
            throw new IllegalArgumentException("nome é obrigatório");
        }
        boolean hasContato = contato != null && !contato.isBlank();
        boolean hasEmail = email != null && !email.isBlank();
        boolean hasCpf = cpf != null && !cpf.isBlank();
        // V206 — o cliente anonimizado perdeu todos os identificadores de propósito.
        if (!hasContato && !hasEmail && !hasCpf && anonymizedAt == null) {
            throw new IllegalArgumentException(
                    "cliente precisa de ao menos um identificador: cpf, email ou contato");
        }
        if (hasEmail && !EMAIL_PATTERN.matcher(email).matches()) {
            throw new IllegalArgumentException("email possui formato inválido");
        }
        if (estagio == null) {
            throw new IllegalArgumentException("estagio é obrigatório");
        }
        segmento = segmento == null ? SEGMENTO_INICIAL : segmento;
        if (!SEGMENTOS.contains(segmento)) {
            throw new IllegalArgumentException("segmento inválido: " + segmento);
        }
        aniversario = dataNascimento != null ? MonthDay.from(dataNascimento) : aniversario;
        perguntarAniversarioApos = aniversario != null ? null : perguntarAniversarioApos;
    }

    /** Forma anterior a V243: o aniversário é o da data completa. */
    public Customer(Long id, String nome, String contato, String email, String cpf, String origem,
            Instant cadastradoEm, CustomerStage estagio, LocalDate dataNascimento, String cidade, String avatarUrl,
            String segmento, boolean segmentoManual, Instant anonymizedAt) {
        this(id, nome, contato, email, cpf, origem, cadastradoEm, estagio, dataNascimento, cidade, avatarUrl,
                segmento, segmentoManual, anonymizedAt, null, null, true);
    }

    /** V206 — forma anterior à anonimização: cliente ativo. */
    public Customer(Long id, String nome, String contato, String email, String cpf, String origem,
            Instant cadastradoEm, CustomerStage estagio, LocalDate dataNascimento, String cidade, String avatarUrl,
            String segmento, boolean segmentoManual) {
        this(id, nome, contato, email, cpf, origem, cadastradoEm, estagio, dataNascimento, cidade, avatarUrl,
                segmento, segmentoManual, null);
    }

    /** V206 — true depois da exclusão do perfil: os dados pessoais já foram apagados. */
    public boolean isAnonymized() {
        return anonymizedAt != null;
    }

    public String firstName() {
        return nome.trim().split("\\s+")[0];
    }

    /** Forma anterior a V183 (sem cidade, avatar nem segmento). */
    public Customer(Long id, String nome, String contato, String email, String cpf, String origem,
            Instant cadastradoEm, CustomerStage estagio, LocalDate dataNascimento) {
        this(id, nome, contato, email, cpf, origem, cadastradoEm, estagio, dataNascimento, null, null, null, false);
    }

    /** Cliente sem data de nascimento — a forma anterior a CRM-F012. */
    public Customer(Long id, String nome, String contato, String email, String cpf, String origem,
            Instant cadastradoEm, CustomerStage estagio) {
        this(id, nome, contato, email, cpf, origem, cadastradoEm, estagio, null);
    }

    /** Cria um novo cliente (sem id, cadastradoEm no momento atual, estágio inicial NOVO_LEAD). */
    public static Customer create(String nome, String contato, String email, String cpf, String origem) {
        return new Customer(null, nome, contato, email, cpf, origem, Instant.now(), CustomerStage.NOVO_LEAD);
    }

    /** Reconstitui um cliente a partir de persistência. */
    public static Customer of(Long id, String nome, String contato, String email, String cpf, String origem,
            Instant cadastradoEm, CustomerStage estagio) {
        return of(id, nome, contato, email, cpf, origem, cadastradoEm, estagio, null);
    }

    /** Reconstitui um cliente a partir de persistência, com a data de nascimento (CRM-F012). */
    public static Customer of(Long id, String nome, String contato, String email, String cpf, String origem,
            Instant cadastradoEm, CustomerStage estagio, LocalDate dataNascimento) {
        return new Customer(id, nome, contato, email, cpf, origem, cadastradoEm, estagio, dataNascimento);
    }

    /**
     * Retorna uma cópia com os dados cadastrais trocados (CRM-C006) — id, data de cadastro e
     * estágio são preservados; estágio muda só pelo fluxo do kanban.
     */
    public Customer withProfile(String novoNome, String novoContato, String novoEmail, String novoCpf,
            String novaOrigem) {
        return new Customer(id, novoNome, novoContato, novoEmail, novoCpf, novaOrigem, cadastradoEm, estagio,
                dataNascimento, cidade, avatarUrl, segmento, segmentoManual, anonymizedAt, aniversario,
                perguntarAniversarioApos, aceitaMensagens);
    }

    /** Retorna uma cópia com a data de nascimento trocada (CRM-F012), e o aniversário com ela. */
    public Customer withDataNascimento(LocalDate novaDataNascimento) {
        return new Customer(id, nome, contato, email, cpf, origem, cadastradoEm, estagio, novaDataNascimento,
                cidade, avatarUrl, segmento, segmentoManual, anonymizedAt, aniversario,
                perguntarAniversarioApos, aceitaMensagens);
    }

    /**
     * Troca dia e mês. Quem já tem a data completa mantém o ano; só o perde em 29/02 de um ano que não é bissexto.
     */
    public Customer withAniversario(MonthDay novo) {
        LocalDate data = dataNascimento == null || !novo.isValidYear(dataNascimento.getYear()) ? null
                : novo.atYear(dataNascimento.getYear());
        return new Customer(id, nome, contato, email, cpf, origem, cadastradoEm, estagio, data, cidade, avatarUrl,
                segmento, segmentoManual, anonymizedAt, novo, null, aceitaMensagens);
    }

    /** O PDV volta a perguntar o aniversário neste dia; nulo, já no próximo atendimento. */
    public Customer perguntandoAniversarioApos(LocalDate dia) {
        return new Customer(id, nome, contato, email, cpf, origem, cadastradoEm, estagio, dataNascimento, cidade,
                avatarUrl, segmento, segmentoManual, anonymizedAt, aniversario, dia, aceitaMensagens);
    }

    public Customer withAceitaMensagens(boolean aceita) {
        return new Customer(id, nome, contato, email, cpf, origem, cadastradoEm, estagio, dataNascimento, cidade,
                avatarUrl, segmento, segmentoManual, anonymizedAt, aniversario, perguntarAniversarioApos, aceita);
    }

    /** Retorna uma cópia deste cliente com o estágio atualizado. */
    public Customer withEstagio(CustomerStage novoEstagio) {
        return new Customer(id, nome, contato, email, cpf, origem, cadastradoEm, novoEstagio, dataNascimento,
                cidade, avatarUrl, segmento, segmentoManual, anonymizedAt, aniversario,
                perguntarAniversarioApos, aceitaMensagens);
    }

    /** V183 — cidade e foto. Vazio vira nulo. */
    public Customer withCidadeEAvatar(String novaCidade, String novoAvatarUrl) {
        return new Customer(id, nome, contato, email, cpf, origem, cadastradoEm, estagio, dataNascimento,
                blankToNull(novaCidade), blankToNull(novoAvatarUrl), segmento, segmentoManual, anonymizedAt, aniversario,
                perguntarAniversarioApos, aceitaMensagens);
    }

    /**
     * V183 — segmento escolhido pelo operador (congela o valor: o job não recalcula). Nulo devolve o
     * cliente ao cálculo automático, mantendo o último valor até o próximo recálculo.
     */
    public Customer withSegmentoManual(String novoSegmento) {
        return novoSegmento == null
                ? new Customer(id, nome, contato, email, cpf, origem, cadastradoEm, estagio, dataNascimento, cidade,
                        avatarUrl, segmento, false, anonymizedAt, aniversario,
                        perguntarAniversarioApos, aceitaMensagens)
                : new Customer(id, nome, contato, email, cpf, origem, cadastradoEm, estagio, dataNascimento, cidade,
                        avatarUrl, novoSegmento, true, anonymizedAt, aniversario,
                        perguntarAniversarioApos, aceitaMensagens);
    }

    /** Reconstitui com todos os campos (V183). */
    public static Customer of(Long id, String nome, String contato, String email, String cpf, String origem,
            Instant cadastradoEm, CustomerStage estagio, LocalDate dataNascimento, String cidade, String avatarUrl,
            String segmento, boolean segmentoManual) {
        return of(id, nome, contato, email, cpf, origem, cadastradoEm, estagio, dataNascimento, cidade, avatarUrl,
                segmento, segmentoManual, null);
    }

    /** Reconstitui com todos os campos, incluindo a anonimização (V206). */
    public static Customer of(Long id, String nome, String contato, String email, String cpf, String origem,
            Instant cadastradoEm, CustomerStage estagio, LocalDate dataNascimento, String cidade, String avatarUrl,
            String segmento, boolean segmentoManual, Instant anonymizedAt) {
        return new Customer(id, nome, contato, email, cpf, origem, cadastradoEm, estagio, dataNascimento, cidade,
                avatarUrl, segmento, segmentoManual, anonymizedAt);
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    /**
     * Indica se este é um cadastro "oficial" (tem CPF) em vez de "leve" (só email/contato).
     *
     * <p>Existe para a Fatia 4 (cashback) usar como porta de elegibilidade — cliente leve não
     * acumula pontos — sem cada consumidor futuro reimplementar a checagem de {@code cpf}.</p>
     */
    public boolean isOfficiallyRegistered() {
        return cpf != null && !cpf.isBlank();
    }
}
