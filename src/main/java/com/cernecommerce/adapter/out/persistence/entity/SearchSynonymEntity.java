package com.cernecommerce.adapter.out.persistence.entity;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OrderColumn;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/** Sinônimo de busca (V235). As expansões, normalizadas e na ordem digitada, ficam em {@code search_synonym_expansion}. */
@Getter
@Setter
@NoArgsConstructor
@Entity
@EqualsAndHashCode(onlyExplicitlyIncluded = true)
@Table(name = "search_synonym",
        uniqueConstraints = @UniqueConstraint(name = "uk_search_synonym_termo_norm", columnNames = "termo_norm"))
public class SearchSynonymEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    private Long id;

    @Column(name = "termo", nullable = false, length = 60)
    private String termo;

    @Column(name = "termo_norm", nullable = false, length = 60)
    private String termoNorm;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "search_synonym_expansion", joinColumns = @JoinColumn(name = "synonym_id",
            foreignKey = @ForeignKey(name = "fk_search_synonym_expansion_synonym")))
    @OrderColumn(name = "expansion_order")
    @Column(name = "expansao", nullable = false, length = 60)
    private List<String> expandePara = new ArrayList<>();

    @Column(name = "created_by", length = 100)
    private String createdBy;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}
