package com.cernecommerce.core.domain.model.crm;

import com.cernecommerce.core.domain.exception.crm.ConfigOportunidadesInvalidaException;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Configurações › CRM (PROMPT_BACKEND_CRM_OPORTUNIDADES, E1).
 *
 * @param modelos só os textos que a loja salvou; nas outras oportunidades vale a sugestão da tela
 */
public record ConfigOportunidades(LimitesOportunidade limites, List<ModeloMensagem> modelos,
        PresenteAniversario presente) {

    private static final BigDecimal VALOR_MAX = new BigDecimal("100000");
    private static final BigDecimal FATOR_MAX = new BigDecimal("20");
    private static final BigDecimal PRESENTE_MIN = new BigDecimal("0.01");
    private static final BigDecimal PRESENTE_MAX = new BigDecimal("1000");

    public ConfigOportunidades {
        modelos = modelos == null ? List.of() : List.copyOf(modelos);
    }

    /** @throws ConfigOportunidadesInvalidaException no primeiro campo fora da faixa */
    public ConfigOportunidades validada() {
        if (limites == null || presente == null) {
            throw new ConfigOportunidadesInvalidaException("limites e presente são obrigatórios");
        }
        LimitesOportunidade l = limites;
        decimal("primeiraCompraValorMin", l.primeiraCompraValorMin(), BigDecimal.ZERO, VALOR_MAX);
        decimal("primeiraCompraFatorTicket", l.primeiraCompraFatorTicket(), BigDecimal.ONE, FATOR_MAX);
        dias("primeiraCompraDias", l.primeiraCompraDias());
        decimal("resgatarFatorIntervalo", l.resgatarFatorIntervalo(), BigDecimal.ONE, FATOR_MAX);
        dias("resgatarDiasMin", l.resgatarDiasMin());
        inteiro("maioresCompradoresPercent", l.maioresCompradoresPercent(), 50);
        inteiro("quaseVipPercent", l.quaseVipPercent(), 50);
        decimal("cashbackParadoMin", l.cashbackParadoMin(), BigDecimal.ZERO, VALOR_MAX);
        dias("cashbackParadoDias", l.cashbackParadoDias());
        dias("cashbackExpiraDias", l.cashbackExpiraDias());
        dias("nuncaCompraramDias", l.nuncaCompraramDias());
        dias("contatadoDias", l.contatadoDias());
        dias("retornoDias", l.retornoDias());
        decimal("presente.valor", presente.valor(), PRESENTE_MIN, PRESENTE_MAX);
        dias("presente.validadeDias", presente.validadeDias());

        List<ModeloMensagem> limpos = modelos.stream().map(ModeloMensagem::validado).toList();
        Set<String> vistas = new HashSet<>();
        for (ModeloMensagem m : limpos) {
            if (!vistas.add(m.oportunidade())) {
                throw new ConfigOportunidadesInvalidaException("modelos: " + m.oportunidade() + " repetida");
            }
        }
        return new ConfigOportunidades(limites, limpos, presente);
    }

    public ModeloMensagem modelo(Oportunidade oportunidade) {
        return modelos.stream().filter(m -> m.oportunidade().equals(oportunidade.codigo())).findFirst().orElse(null);
    }

    /** O que mudou para {@code nova}, para a auditoria: campo → "antes → depois". Do texto, só que mudou. */
    public Map<String, Object> mudancas(ConfigOportunidades nova) {
        Map<String, Object> antes = campos();
        Map<String, Object> mudou = new LinkedHashMap<>();
        nova.campos().forEach((campo, depois) -> {
            Object valor = antes.get(campo);
            if (!Objects.equals(valor, depois)) {
                mudou.put(campo, campo.endsWith(".texto") ? "alterado" : valor + " → " + depois);
            }
        });
        return mudou;
    }

    private Map<String, Object> campos() {
        Map<String, Object> c = new LinkedHashMap<>();
        c.put("primeiraCompraValorMin", numero(limites.primeiraCompraValorMin()));
        c.put("primeiraCompraFatorTicket", numero(limites.primeiraCompraFatorTicket()));
        c.put("primeiraCompraDias", limites.primeiraCompraDias());
        c.put("resgatarFatorIntervalo", numero(limites.resgatarFatorIntervalo()));
        c.put("resgatarDiasMin", limites.resgatarDiasMin());
        c.put("maioresCompradoresPercent", limites.maioresCompradoresPercent());
        c.put("quaseVipPercent", limites.quaseVipPercent());
        c.put("cashbackParadoMin", numero(limites.cashbackParadoMin()));
        c.put("cashbackParadoDias", limites.cashbackParadoDias());
        c.put("cashbackExpiraDias", limites.cashbackExpiraDias());
        c.put("nuncaCompraramDias", limites.nuncaCompraramDias());
        c.put("contatadoDias", limites.contatadoDias());
        c.put("retornoDias", limites.retornoDias());
        c.put("presente.ativo", presente.ativo());
        c.put("presente.valor", numero(presente.valor()));
        c.put("presente.validadeDias", presente.validadeDias());
        for (ModeloMensagem m : modelos) {
            c.put("modelo." + m.oportunidade() + ".texto", m.texto());
            c.put("modelo." + m.oportunidade() + ".template", m.templateMeta() == null ? "nenhum"
                    : m.templateMeta() + " (" + m.templateIdioma() + ")");
        }
        return c;
    }

    /** 80.00 e 80 são o mesmo valor. */
    private static String numero(BigDecimal valor) {
        return valor.stripTrailingZeros().toPlainString();
    }

    private static void dias(String campo, int valor) {
        inteiro(campo, valor, 365);
    }

    private static void inteiro(String campo, int valor, int max) {
        if (valor < 1 || valor > max) {
            throw new ConfigOportunidadesInvalidaException(campo + ": use de 1 a " + max);
        }
    }

    private static void decimal(String campo, BigDecimal valor, BigDecimal min, BigDecimal max) {
        if (valor == null || valor.compareTo(min) < 0 || valor.compareTo(max) > 0
                || valor.stripTrailingZeros().scale() > 2) {
            throw new ConfigOportunidadesInvalidaException(campo + ": use de " + min.toPlainString() + " a "
                    + max.toPlainString() + ", com até 2 casas");
        }
    }
}
