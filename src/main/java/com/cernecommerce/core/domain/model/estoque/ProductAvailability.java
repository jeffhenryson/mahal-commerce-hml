package com.cernecommerce.core.domain.model.estoque;

/**
 * EST-F058 — se um SKU e um código de barras estão livres para cadastro. Arquivados contam como
 * ocupados (continuam reservando SKU e código de barras, EST-F054).
 *
 * @param sku resultado do SKU consultado; {@code null} quando não foi consultado.
 * @param barcode resultado do código de barras consultado; {@code null} quando não foi consultado.
 */
public record ProductAvailability(Check sku, Check barcode) {

    /** @param usedBy quem ocupa; {@code null} quando livre. */
    public record Check(boolean free, UsedBy usedBy) {

        public static Check livre() {
            return new Check(true, null);
        }

        public static Check ocupado(UsedBy usedBy) {
            return new Check(false, usedBy);
        }
    }

    /**
     * @param sku o SKU que de fato usa o valor — da variação, quando é ela.
     * @param name nome do produto pai.
     * @param archived se o produto pai está arquivado.
     */
    public record UsedBy(String sku, String name, boolean archived) {
    }
}
