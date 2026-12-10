package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.exception.estoque.WarehouseNotFoundException;
import com.cernecommerce.core.domain.model.estoque.contagem.DiferencaItem;
import com.cernecommerce.core.domain.model.estoque.contagem.ItemContagem;
import com.cernecommerce.core.domain.model.estoque.contagem.Perdas;
import com.cernecommerce.core.domain.model.loja.DiaComercial;
import com.cernecommerce.core.ports.in.PerdasUseCase;
import com.cernecommerce.core.ports.out.estoque.ContagemCegaRepository;
import com.cernecommerce.core.ports.out.estoque.ContagemCegaRepository.ProdutoDoItem;
import com.cernecommerce.core.ports.out.estoque.PerdasRepository;
import com.cernecommerce.core.ports.out.estoque.PerdasRepository.ContagemDoSku;
import com.cernecommerce.core.ports.out.estoque.PerdasRepository.ItemAprovado;
import com.cernecommerce.core.ports.out.estoque.PerdasRepository.PrecoNaContagem;
import com.cernecommerce.core.ports.out.estoque.WarehouseRepository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Junta o que {@link Perdas#apurar} precisa: diferença em R$ de cada item, o intervalo dele e as sessões do caixa. */
public class PerdasService implements PerdasUseCase {

    private final PerdasRepository repo;
    private final ContagemCegaRepository contagens;
    private final WarehouseRepository warehouses;

    public PerdasService(PerdasRepository repo, ContagemCegaRepository contagens, WarehouseRepository warehouses) {
        this.repo = repo;
        this.contagens = contagens;
        this.warehouses = warehouses;
    }

    private record Chave(Long countId, String sku) {
    }

    @Override
    @Transactional(readOnly = true)
    public Perdas perdas(Instant from, Instant to, String warehouseCode) {
        Long warehouseId = warehouseCode == null || warehouseCode.isBlank() ? null
                : warehouses.findByCode(warehouseCode).orElseThrow(() -> new WarehouseNotFoundException(warehouseCode))
                        .id();
        List<ItemAprovado> itens = repo.aprovadosComFalta(from, to, warehouseId);
        List<Perdas.CaixaPerdida> caixas = repo.caixasPerdidas(from, to, warehouseId);

        Set<String> skus = new HashSet<>();
        itens.forEach(i -> skus.add(i.item().sku()));
        caixas.forEach(c -> skus.add(c.sku()));
        Map<String, ProdutoDoItem> produtos = contagens.produtos(skus);

        List<Perdas.Perda> perdas = montar(itens, produtos);
        return Perdas.apurar(perdas, sessoes(perdas), caixas.stream()
                .map(c -> new Perdas.CaixaPerdida(c.code(), c.sku(), nome(produtos.get(c.sku()), c.sku()), c.units(),
                        c.lostAt(), c.countId()))
                .toList(), DiaComercial.ZONA_LOJA);
    }

    private List<Perdas.Perda> montar(List<ItemAprovado> itens, Map<String, ProdutoDoItem> produtos) {
        if (itens.isEmpty()) {
            return List.of();
        }
        Map<Chave, PrecoNaContagem> precos = new HashMap<>();
        repo.precos(itens.stream().map(ItemAprovado::countId).collect(Collectors.toSet()))
                .forEach(p -> precos.put(new Chave(p.countId(), p.sku()), p));
        Map<String, List<ContagemDoSku>> historico = repo
                .contagensDe(itens.stream().map(i -> i.item().sku()).collect(Collectors.toSet())).stream()
                .collect(Collectors.groupingBy(ContagemDoSku::sku));
        Map<Long, String> categorias = contagens.nomesDasCategorias(itens.stream().map(i -> i.item().categoryId())
                .filter(Objects::nonNull).collect(Collectors.toSet()));

        List<Perdas.Perda> out = new ArrayList<>();
        for (ItemAprovado a : itens) {
            ItemContagem i = a.item();
            // Só falta entra aqui, e o tamanho da caixa a mais só importa na sobra.
            DiferencaItem d = DiferencaItem.de(i, null);
            if (d.diffUnits().signum() >= 0) {
                continue;
            }
            Function<String, BigDecimal> custoDoSku = sku -> {
                PrecoNaContagem p = precos.get(new Chave(a.countId(), sku));
                return p == null ? null : p.unitCost();
            };
            BigDecimal custo = d.emReais(i, custoDoSku);
            BigDecimal venda = d.emReais(i, sku -> {
                PrecoNaContagem p = precos.get(new Chave(a.countId(), sku));
                return p == null ? null : p.salePrice();
            });
            Instant anterior = historico.getOrDefault(i.sku(), List.of()).stream()
                    .filter(c -> c.warehouseId().equals(a.warehouseId()) && !c.countId().equals(a.countId())
                            && c.at().isBefore(i.countedAt()))
                    .map(ContagemDoSku::at).max(Comparator.naturalOrder()).orElse(null);
            out.add(new Perdas.Perda(a.warehouseId(), i.sku(), nome(produtos.get(i.sku()), i.sku()), i.categoryId(),
                    i.categoryId() == null ? "Sem categoria" : categorias.getOrDefault(i.categoryId(),
                            "Categoria removida"),
                    d.diffUnits().negate(), perdido(custo), perdido(venda), d.faltaSemPreco(i, custoDoSku),
                    i.decisao().decidedAt(), anterior, i.countedAt()));
        }
        return out;
    }

    /** No cigarro os níveis têm preços próprios: faltar em um e sobrar em outro pode dar valor positivo. */
    private static BigDecimal perdido(BigDecimal diferenca) {
        return diferenca.negate().max(BigDecimal.ZERO);
    }

    private List<Perdas.Sessao> sessoes(List<Perdas.Perda> perdas) {
        List<Perdas.Perda> comIntervalo = perdas.stream().filter(p -> p.desde() != null).toList();
        if (comIntervalo.isEmpty()) {
            return List.of();
        }
        return repo.sessoes(
                comIntervalo.stream().map(Perdas.Perda::desde).min(Comparator.naturalOrder()).orElseThrow(),
                comIntervalo.stream().map(Perdas.Perda::ate).max(Comparator.naturalOrder()).orElseThrow());
    }

    private static String nome(ProdutoDoItem p, String sku) {
        if (p == null) {
            return sku;
        }
        return p.variantLabel() == null || p.variantLabel().isBlank() ? p.productName()
                : p.productName() + " · " + p.variantLabel();
    }
}
