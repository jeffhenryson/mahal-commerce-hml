package com.cernecommerce.core.domain.exception.estoque;

/**
 * EST-F057 — mesclar uma categoria ou marca nela mesma. 409 com {@link #code()}:
 * {@code CATEGORY_MERGE_SAME} ou {@code BRAND_MERGE_SAME}.
 */
public class MergeIntoSelfException extends RuntimeException {

    public enum Kind { CATEGORY, BRAND }

    private final Kind kind;

    public MergeIntoSelfException(Kind kind, Long id) {
        super((kind == Kind.CATEGORY ? "Categoria" : "Marca") + " não pode ser mesclada nela mesma: " + id);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    public String code() {
        return kind.name() + "_MERGE_SAME";
    }
}
