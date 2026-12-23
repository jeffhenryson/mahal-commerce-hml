package com.cernecommerce.adapter.out.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * V246 — uso de tokens por turno do assistente. Lida e gravada só pelo {@code AssistenteUsoJdbc}; a entity existe
 * para o ddl-auto do perfil dev criar a tabela no H2 (em produção, a migration).
 */
@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "assistente_uso", indexes = {
        @Index(name = "idx_assistente_uso_criada_em", columnList = "criada_em"),
        @Index(name = "idx_assistente_uso_usuario", columnList = "username, criada_em"),
        @Index(name = "idx_assistente_uso_conversa", columnList = "conversa_id")})
public class AssistenteUsoEntity {

    @Id
    @Column(length = 36)
    private String id;

    @Column(name = "conversa_id", nullable = false, length = 36)
    private String conversaId;

    @Column(name = "mensagem_id", length = 36)
    private String mensagemId;

    @Column(nullable = false, length = 80)
    private String username;

    @Column(length = 20)
    private String provedor;

    @Column(length = 100)
    private String modelo;

    @Column(name = "tokens_entrada", nullable = false)
    private long tokensEntrada;

    @Column(name = "tokens_saida", nullable = false)
    private long tokensSaida;

    @Column(name = "tokens_cache", nullable = false)
    private long tokensCache;

    @Column(name = "tokens_cache_escrita", nullable = false)
    private long tokensCacheEscrita;

    @Column(name = "criada_em", nullable = false)
    private Instant criadaEm;
}
