package com.cernecommerce.core.domain.model.estoque.contagem;

/**
 * Nível do cigarro na contagem por modelo (§2.2), contado de baixo para cima na cadeia de embalagem (EST-F032): o
 * SKU sem filho é a {@link #UNIDADE}, o pai dele o {@link #MACO} e o avô a {@link #CARTEIRA}.
 */
public enum NivelCigarro {
    CARTEIRA, MACO, UNIDADE;

    /** O nível a {@code alturaDeBaixo} passos da unidade (0 = UNIDADE); vazio acima da carteira. */
    public static java.util.Optional<NivelCigarro> daAltura(int alturaDeBaixo) {
        return switch (alturaDeBaixo) {
            case 0 -> java.util.Optional.of(UNIDADE);
            case 1 -> java.util.Optional.of(MACO);
            case 2 -> java.util.Optional.of(CARTEIRA);
            default -> java.util.Optional.empty();
        };
    }
}
