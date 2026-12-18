package com.cernecommerce.adapter.out.persistence.entity;

import com.cernecommerce.core.domain.model.crm.CustomerStage;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.time.LocalDate;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Entity
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@Table(name = "customers", uniqueConstraints = {
        @UniqueConstraint(name = "uk_customers_email", columnNames = "email"),
        @UniqueConstraint(name = "uk_customers_cpf", columnNames = "cpf")
}, indexes = @Index(name = "idx_customers_phone_normalized", columnList = "phone_normalized"))
public class CustomerEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    @Column(nullable = false, length = 255)
    private String nome;

    /** Opcional desde CRM-C005 — cpf ou email sozinhos já identificam o cliente. */
    @Column(length = 30)
    private String contato;

    /** {@code contato} só com dígitos e sem DDI 55 (CRM-C007) — base do lookup e da checagem de duplicidade. */
    @Column(name = "phone_normalized", length = 30)
    private String phoneNormalized;

    /** Opcional desde CRM-C005 — cliente "leve" pode ser identificado só por cpf/contato. */
    @Column(length = 255)
    private String email;

    /** Identificador OFICIAL do cadastro (CRM-C005) — único quando presente. */
    @Column(length = 11)
    private String cpf;

    @Column(length = 100)
    private String origem;

    @Column(name = "cadastrado_em", nullable = false)
    private Instant cadastradoEm;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CustomerStage estagio;

    /** CRM-F012 — opcional; base da automação de aniversário. */
    @Column(name = "data_nascimento")
    private LocalDate dataNascimento;

    /** V243 — aniversário sem o ano; com {@code dataNascimento}, o dia e o mês dela. */
    @Column(name = "aniversario_dia")
    private Integer aniversarioDia;

    @Column(name = "aniversario_mes")
    private Integer aniversarioMes;

    /** V243 — o PDV não pergunta o aniversário antes deste dia. */
    @Column(name = "perguntar_aniversario_apos")
    private LocalDate perguntarAniversarioApos;

    /** V244 — falso: fora dos contatos do CRM e das automações de marketing. */
    @org.hibernate.annotations.ColumnDefault("true")
    @Column(name = "aceita_mensagens", nullable = false)
    private boolean aceitaMensagens = true;

    /** V183 — cidade, opcional. */
    @Column(length = 100)
    private String cidade;

    /** V183 — foto do cliente (URL). */
    @Column(name = "avatar_url", length = 500)
    private String avatarUrl;

    /** V183 — segmento materializado (Novo, Recorrente, VIP, Em Risco, Inativo). */
    @Column(nullable = false, length = 20)
    private String segmento = "Novo";

    /** V183 — true: escolhido pelo operador, o job não recalcula. */
    @Column(name = "segmento_manual", nullable = false)
    private boolean segmentoManual;

    @Column(name = "segmento_calculado_em")
    private java.time.Instant segmentoCalculadoEm;

    /**
     * V206 — preenchido na exclusão do perfil (anonimização LGPD). A linha fica para os pedidos,
     * comandas e o extrato de cashback continuarem apontando para ela; listagem, busca, lookup,
     * segmentos e disparos ignoram o cliente anonimizado.
     */
    @Column(name = "anonymized_at")
    private Instant anonymizedAt;

    /** V241 — quem absorveu este cadastro numa mescla. Gravado por SQL em MesclaClientesJdbc, nunca por aqui. */
    @Column(name = "merged_into_id", insertable = false, updatable = false)
    private Long mergedIntoId;
}
