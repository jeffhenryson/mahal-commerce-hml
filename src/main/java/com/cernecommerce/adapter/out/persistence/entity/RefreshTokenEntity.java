package com.cernecommerce.adapter.out.persistence.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "refresh_tokens", indexes = {
        @Index(name = "idx_refresh_user", columnList = "user_id"),
        @Index(name = "idx_refresh_expires", columnList = "expires_at")
})
public class RefreshTokenEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false, foreignKey = @ForeignKey(name = "fk_refresh_user"))
    private UserEntity user;

    @Column(name = "token_hash", nullable = false, unique = true, length = 128)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "revoked", nullable = false)
    private boolean revoked = false;

    /** Por que foi revogado. Nulo enquanto ativo e nas linhas anteriores à V230. */
    @Enumerated(EnumType.STRING)
    @Column(name = "revocation_reason", length = 10)
    private RevocationReason revocationReason;

    /** Só o reuso de um token {@code ROTATED} indica roubo; {@code REVOKED} é sessão encerrada de propósito. */
    public enum RevocationReason { ROTATED, REVOKED }

    public void revoke(RevocationReason reason, Instant at) {
        this.revoked = true;
        this.rotatedAt = at;
        this.revocationReason = reason;
    }

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    void prePersist() {
        if (createdAt == null) createdAt = Instant.now();
    }

    @Column(name = "rotated_at")
    private Instant rotatedAt;

    /** IP do cliente no momento do login. Nullable — pode estar ausente em contextos sem request. */
    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    /** User-Agent do cliente no momento do login, truncado a 512 chars. Nullable. */
    @Column(name = "user_agent", length = 512)
    private String userAgent;
}
