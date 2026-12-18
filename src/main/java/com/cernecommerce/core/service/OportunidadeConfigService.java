package com.cernecommerce.core.service;

import com.cernecommerce.core.domain.model.config.SystemConfig;
import com.cernecommerce.core.domain.model.crm.ConfigOportunidades;
import com.cernecommerce.core.domain.model.crm.LimitesOportunidade;
import com.cernecommerce.core.domain.model.crm.ModeloMensagem;
import com.cernecommerce.core.domain.model.crm.PresenteAniversario;
import com.cernecommerce.core.ports.in.OportunidadeConfigUseCase;
import com.cernecommerce.core.ports.out.SystemConfigPort;
import com.cernecommerce.core.ports.out.crm.ModeloMensagemRepository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;

/** Ver {@link OportunidadeConfigUseCase}. Limites e presente em {@code system_config}, sob {@link #PREFIXO}. */
public class OportunidadeConfigService implements OportunidadeConfigUseCase {

    private static final String PREFIXO = "crm.oportunidades.";

    private final SystemConfigPort systemConfig;
    private final ModeloMensagemRepository modelos;
    private final Clock clock;

    public OportunidadeConfigService(SystemConfigPort systemConfig, ModeloMensagemRepository modelos, Clock clock) {
        this.systemConfig = systemConfig;
        this.modelos = modelos;
        this.clock = clock;
    }

    @Override
    @Transactional(readOnly = true)
    public ConfigOportunidades ler() {
        return new ConfigOportunidades(limites(systemConfig), modelos.listar(), presente(systemConfig));
    }

    @Override
    @Transactional
    public Salva salvar(ConfigOportunidades nova, String username) {
        ConfigOportunidades valida = nova.validada();
        ConfigOportunidades antes = ler();
        Instant agora = clock.instant().truncatedTo(ChronoUnit.MICROS);
        for (ModeloMensagem m : valida.modelos()) {
            modelos.salvar(m, username, agora);
        }
        ConfigOportunidades depois = new ConfigOportunidades(valida.limites(), modelos.listar(), valida.presente());
        // Por último, e sem reler: gravar limpa o cache de system_config, que não deve ser refeito antes do commit.
        valores(valida).forEach((chave, valor) ->
                systemConfig.save(new SystemConfig(PREFIXO + chave, valor, agora, username)));
        return new Salva(depois, antes.mudancas(depois));
    }

    static LimitesOportunidade limites(SystemConfigPort config) {
        LimitesOportunidade p = LimitesOportunidade.PADRAO;
        return new LimitesOportunidade(decimal(config, "primeira-compra-valor-min", p.primeiraCompraValorMin()),
                decimal(config, "primeira-compra-fator-ticket", p.primeiraCompraFatorTicket()),
                inteiro(config, "primeira-compra-dias", p.primeiraCompraDias()),
                decimal(config, "resgatar-fator-intervalo", p.resgatarFatorIntervalo()),
                inteiro(config, "resgatar-dias-min", p.resgatarDiasMin()),
                inteiro(config, "maiores-compradores-percent", p.maioresCompradoresPercent()),
                inteiro(config, "quase-vip-percent", p.quaseVipPercent()),
                decimal(config, "cashback-parado-min", p.cashbackParadoMin()),
                inteiro(config, "cashback-parado-dias", p.cashbackParadoDias()),
                inteiro(config, "cashback-expira-dias", p.cashbackExpiraDias()),
                inteiro(config, "nunca-compraram-dias", p.nuncaCompraramDias()),
                inteiro(config, "contatado-dias", p.contatadoDias()), inteiro(config, "retorno-dias", p.retornoDias()));
    }

    static PresenteAniversario presente(SystemConfigPort config) {
        PresenteAniversario p = PresenteAniversario.PADRAO;
        return new PresenteAniversario(config.getBoolean(PREFIXO + "presente-ativo", p.ativo()),
                decimal(config, "presente-valor", p.valor()),
                inteiro(config, "presente-validade-dias", p.validadeDias()));
    }

    /** As mesmas chaves de {@link #limites} e {@link #presente}. */
    private static Map<String, String> valores(ConfigOportunidades c) {
        LimitesOportunidade l = c.limites();
        Map<String, String> v = new LinkedHashMap<>();
        v.put("primeira-compra-valor-min", l.primeiraCompraValorMin().toPlainString());
        v.put("primeira-compra-fator-ticket", l.primeiraCompraFatorTicket().toPlainString());
        v.put("primeira-compra-dias", String.valueOf(l.primeiraCompraDias()));
        v.put("resgatar-fator-intervalo", l.resgatarFatorIntervalo().toPlainString());
        v.put("resgatar-dias-min", String.valueOf(l.resgatarDiasMin()));
        v.put("maiores-compradores-percent", String.valueOf(l.maioresCompradoresPercent()));
        v.put("quase-vip-percent", String.valueOf(l.quaseVipPercent()));
        v.put("cashback-parado-min", l.cashbackParadoMin().toPlainString());
        v.put("cashback-parado-dias", String.valueOf(l.cashbackParadoDias()));
        v.put("cashback-expira-dias", String.valueOf(l.cashbackExpiraDias()));
        v.put("nunca-compraram-dias", String.valueOf(l.nuncaCompraramDias()));
        v.put("contatado-dias", String.valueOf(l.contatadoDias()));
        v.put("retorno-dias", String.valueOf(l.retornoDias()));
        v.put("presente-ativo", String.valueOf(c.presente().ativo()));
        v.put("presente-valor", c.presente().valor().toPlainString());
        v.put("presente-validade-dias", String.valueOf(c.presente().validadeDias()));
        return v;
    }

    private static BigDecimal decimal(SystemConfigPort config, String chave, BigDecimal padrao) {
        return config.getDecimal(PREFIXO + chave, padrao);
    }

    private static int inteiro(SystemConfigPort config, String chave, int padrao) {
        return config.getInt(PREFIXO + chave, padrao);
    }
}
