package com.cernecommerce.core.domain.model.crm;

import java.util.Collection;

/** VIP é quem tem a etiqueta VIP, a mesma que libera o "Marcar"; o segmento VIP fixado à mão não conta. */
public enum NivelCliente {
    VIP,
    REGULAR;

    public static NivelCliente de(Collection<String> tags) {
        return tags != null && tags.stream().anyMatch(Tag::isVipName) ? VIP : REGULAR;
    }
}
