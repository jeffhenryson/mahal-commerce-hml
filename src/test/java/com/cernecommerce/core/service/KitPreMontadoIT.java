package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.model.estoque.KitMode;
import com.cernecommerce.core.domain.model.estoque.Pricing;
import com.cernecommerce.core.domain.model.estoque.ProductType;
import com.cernecommerce.core.ports.in.EstoqueUseCase;
import com.cernecommerce.core.ports.in.EstoqueUseCase.KitItemCommand;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Itens do kit pré-montado com o bean de verdade: o {@code CoreBeanConfig} montava o {@code EstoqueService} sem o
 * repositório de itens e as rotas de kit-items davam 500. O teste de unidade monta o serviço à mão e não via.
 */
@SpringBootTest
@ActiveProfiles("dev")
@Transactional
class KitPreMontadoIT {

    @Autowired EstoqueUseCase estoque;

    private static KitItemCommand item(String nome, int quantidade, String custo) {
        return new KitItemCommand(null, nome, quantidade, new BigDecimal(custo), null, null, null, null);
    }

    @Test
    void criaListaETrocaOsItens() {
        String sku = "KIT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        estoque.createProduct(sku, "Kit " + sku, null, List.of(), Pricing.empty(), null, null, false, false, null, null,
                List.of(), List.of(), null, null, null, false, false, null, null, ProductType.KIT, null, "gerente",
                null, null, null, null, KitMode.PRE_MONTADO, List.of(item("Rosh", 1, "10.00"), item("Pinça", 2, "3.00")));

        assertThat(estoque.listKitItems(sku)).extracting(i -> i.name()).containsExactly("Rosh", "Pinça");

        estoque.replaceKitItems(sku, List.of(item("Mangueira", 1, "20.00")));
        assertThat(estoque.listKitItems(sku)).extracting(i -> i.name()).containsExactly("Mangueira");
    }
}
