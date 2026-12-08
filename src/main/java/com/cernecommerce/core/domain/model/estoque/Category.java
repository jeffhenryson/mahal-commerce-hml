package com.cernecommerce.core.domain.model.estoque;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Categoria do catálogo.
 *
 * <p>Nasceu de um pedido concreto do admin: poder mandar uma categoria para a primeira linha do
 * app/marketplace. Isso é impossível enquanto categoria for texto livre dentro do produto — não há
 * onde pendurar "destaque" nem "ordem" de algo que não existe como registro.</p>
 *
 * <p><b>A entidade é aditiva, não substitutiva.</b> {@code product.category} continua existindo
 * como texto e continua sendo devolvido nos DTOs: o {@code mahal-market} e o próprio
 * {@code mahal-admin} leem aquele campo hoje, e trocá-lo por um id quebraria os dois de uma vez.
 * O produto ganha um vínculo opcional com esta entidade, e o texto passa a ser o nome
 * denormalizado, mantido em sincronia pelo backend.</p>
 *
 * <p>{@code featured} e {@code displayOrder} são coisas diferentes de propósito: destaque é
 * booleano e responde "aparece na primeira linha?"; ordem é a posição relativa <b>dentro</b> de
 * cada grupo. Ordenar só por um número faria "destacar" virar "editar a ordem de todo mundo".</p>
 *
 * <p>{@code cigarette} (PDV-F045) marca a categoria de cigarros: os produtos dela saem da grade do
 * PDV e são vendidos pela Central de cigarros, por carteira › maço › solto. Antes o front decidia
 * pelo nome ("cigarr"), o que quebrava com qualquer grafia nova.</p>
 *
 * <p>{@code cashbackExcluded} (V197) tira a categoria dos benefícios: os produtos dela não geram
 * cashback, o saldo de cashback não abate o valor deles e o desconto do chefe não incide sobre eles.
 * É separado de {@code cigarette} porque palheiro, por exemplo, sai dos benefícios sem ir para a
 * Central de cigarros.</p>
 *
 * <p>{@code color} (V205) é a cor da categoria no PDV, {@code "#RRGGBB"} sempre em maiúsculo: pinta a
 * borda do card do produto e a etiqueta da categoria. Nula = card neutro. É só visual: não afeta preço,
 * estoque, cashback nem desconto.</p>
 *
 * <p>{@code essencia} (EST-F060, V217) marca a categoria de essências. Antes o front decidia pelo
 * nome ("essencia"), com o mesmo problema que o {@code cigarette} resolveu. É só marcação: as regras
 * de essência da sessão continuam nos flags do produto.</p>
 */
public record Category(Long id, String name, boolean featured, int displayOrder, boolean active,
        boolean cigarette, boolean cashbackExcluded, String color, boolean essencia) {

    /** Forma anterior ao EST-F060, sem a marcação de essência. */
    public Category(Long id, String name, boolean featured, int displayOrder, boolean active,
            boolean cigarette, boolean cashbackExcluded, String color) {
        this(id, name, featured, displayOrder, active, cigarette, cashbackExcluded, color, false);
    }

    private static final Pattern COLOR = Pattern.compile("^#[0-9A-F]{6}$");

    public Category {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name da categoria é obrigatório");
        }
        name = name.trim();
        if (displayOrder < 0) {
            throw new IllegalArgumentException("displayOrder não pode ser negativo");
        }
        // Branco vira nulo: é assim que o withDetails("") remove a cor.
        color = (color == null || color.isBlank()) ? null : color.trim().toUpperCase(Locale.ROOT);
        if (color != null && !COLOR.matcher(color).matches()) {
            throw new IllegalArgumentException("color da categoria deve ser #RRGGBB");
        }
    }

    /** Cria uma categoria nova: sem id, ativa, sem destaque e no fim da ordem. */
    public static Category create(String name) {
        return create(name, false, 0);
    }

    /** Cria uma categoria nova (sem id, ativa) com destaque e ordem explícitos. */
    public static Category create(String name, boolean featured, int displayOrder) {
        return create(name, featured, displayOrder, false);
    }

    /** PDV-F045 — cria uma categoria nova (sem id, ativa), marcando se é de cigarros. */
    public static Category create(String name, boolean featured, int displayOrder, boolean cigarette) {
        return create(name, featured, displayOrder, cigarette, false);
    }

    /** V197 — cria uma categoria nova (sem id, ativa), marcando se é de cigarros e se sai dos benefícios. */
    public static Category create(String name, boolean featured, int displayOrder, boolean cigarette,
            boolean cashbackExcluded) {
        return create(name, featured, displayOrder, cigarette, cashbackExcluded, null);
    }

    /** V205 — cria uma categoria nova (sem id, ativa) com a cor do PDV; nula ou branca = sem cor. */
    public static Category create(String name, boolean featured, int displayOrder, boolean cigarette,
            boolean cashbackExcluded, String color) {
        return create(name, featured, displayOrder, cigarette, cashbackExcluded, color, false);
    }

    /** EST-F060 — cria uma categoria nova (sem id, ativa) marcando se é de essências. */
    public static Category create(String name, boolean featured, int displayOrder, boolean cigarette,
            boolean cashbackExcluded, String color, boolean essencia) {
        return new Category(null, name, featured, displayOrder, true, cigarette, cashbackExcluded, color, essencia);
    }

    /** Reconstitui a partir de persistência, sem a marcação de cigarros. */
    public static Category of(Long id, String name, boolean featured, int displayOrder, boolean active) {
        return of(id, name, featured, displayOrder, active, false);
    }

    /** Reconstitui a partir de persistência. */
    public static Category of(Long id, String name, boolean featured, int displayOrder, boolean active,
            boolean cigarette) {
        return of(id, name, featured, displayOrder, active, cigarette, false);
    }

    /** Reconstitui a partir de persistência, com a marcação de fora dos benefícios (V197). */
    public static Category of(Long id, String name, boolean featured, int displayOrder, boolean active,
            boolean cigarette, boolean cashbackExcluded) {
        return of(id, name, featured, displayOrder, active, cigarette, cashbackExcluded, null);
    }

    /** Reconstitui a partir de persistência, com a cor do PDV (V205). */
    public static Category of(Long id, String name, boolean featured, int displayOrder, boolean active,
            boolean cigarette, boolean cashbackExcluded, String color) {
        return of(id, name, featured, displayOrder, active, cigarette, cashbackExcluded, color, false);
    }

    /** Reconstitui a partir de persistência, com a marcação de essência (EST-F060). */
    public static Category of(Long id, String name, boolean featured, int displayOrder, boolean active,
            boolean cigarette, boolean cashbackExcluded, String color, boolean essencia) {
        return new Category(id, name, featured, displayOrder, active, cigarette, cashbackExcluded, color, essencia);
    }

    /**
     * Alteração parcial: argumento nulo significa <b>não mexer</b> — mesma semântica de
     * {@code Product.withDetails}. {@code active} fica de fora, em endpoint próprio, pelo mesmo
     * motivo de produto e depósito (EST-F018): desativar merece evento de auditoria próprio, e
     * não se confundir com uma correção de nome.
     */
    public Category withDetails(String newName, Boolean newFeatured, Integer newDisplayOrder) {
        return withDetails(newName, newFeatured, newDisplayOrder, null);
    }

    /** {@link #withDetails(String, Boolean, Integer)} com a marcação de cigarros (PDV-F045); nulo não mexe. */
    public Category withDetails(String newName, Boolean newFeatured, Integer newDisplayOrder, Boolean newCigarette) {
        return withDetails(newName, newFeatured, newDisplayOrder, newCigarette, null);
    }

    /** V197 — {@link #withDetails(String, Boolean, Integer, Boolean)} com a marcação de fora dos benefícios; nulo não mexe. */
    public Category withDetails(String newName, Boolean newFeatured, Integer newDisplayOrder, Boolean newCigarette,
            Boolean newCashbackExcluded) {
        return withDetails(newName, newFeatured, newDisplayOrder, newCigarette, newCashbackExcluded, null);
    }

    /**
     * V205 — {@link #withDetails(String, Boolean, Integer, Boolean, Boolean)} com a cor do PDV:
     * nulo não mexe, {@code ""} (ou só espaços) remove e qualquer outro valor troca.
     */
    public Category withDetails(String newName, Boolean newFeatured, Integer newDisplayOrder, Boolean newCigarette,
            Boolean newCashbackExcluded, String newColor) {
        return withDetails(newName, newFeatured, newDisplayOrder, newCigarette, newCashbackExcluded, newColor, null);
    }

    /** EST-F060 — com a marcação de essência; nulo não mexe. */
    public Category withDetails(String newName, Boolean newFeatured, Integer newDisplayOrder, Boolean newCigarette,
            Boolean newCashbackExcluded, String newColor, Boolean newEssencia) {
        return new Category(id,
                newName == null ? name : newName,
                newFeatured == null ? featured : newFeatured,
                newDisplayOrder == null ? displayOrder : newDisplayOrder,
                active,
                newCigarette == null ? cigarette : newCigarette,
                newCashbackExcluded == null ? cashbackExcluded : newCashbackExcluded,
                newColor == null ? color : newColor,
                newEssencia == null ? essencia : newEssencia);
    }

    /** Ativa ou desativa a categoria, preservando o resto. */
    public Category withActive(boolean newActive) {
        return new Category(id, name, featured, displayOrder, newActive, cigarette, cashbackExcluded, color, essencia);
    }
}
