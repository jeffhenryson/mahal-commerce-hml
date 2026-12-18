package com.cernecommerce.core.domain.model.crm;

import com.cernecommerce.core.domain.exception.crm.ConfigOportunidadesInvalidaException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.MonthDay;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ModeloMensagemTest {

    private static ModeloMensagem modelo(String texto) {
        return new ModeloMensagem("resgatar", texto, null, null);
    }

    @Test
    void montar_preencheTudo_emUmaLinha() {
        assertThat(modelo("Oi, {nome}!\n\nFaz {dias} dias.  {saldo_cashback} e {favorito}.")
                .montar("MARIA da silva", "Essência $1 {x}", new BigDecimal("1234.5"), 25L))
                .isEqualTo("Oi, Maria! Faz 25 dias. R$ 1.234,50 e Essência $1 {x}.");
    }

    /** A chave nunca chega crua na conversa. */
    @Test
    void montar_semOsDados_usaAsMesmasAlternativasDaTela() {
        assertThat(modelo("Oi, {nome}! Faz {dias} dias. {saldo_cashback} e {favorito}.")
                .montar(" ", null, BigDecimal.ZERO, null))
                .isEqualTo("Oi, tudo bem! Faz alguns dias. um saldo e o seu favorito.");
    }

    @ParameterizedTest
    @CsvSource({"ana-clara souza,Ana-Clara", "DJay,DJay", "d'ávila,D'Ávila"})
    void primeiroNome(String nome, String esperado) {
        assertThat(modelo("{nome}").montar(nome, null, null, null)).isEqualTo(esperado);
    }

    @Test
    void validado_recusaVariavelQueNaoExiste_eNormaliza() {
        assertThatThrownBy(() -> modelo("Use {cupom}").validado())
                .isInstanceOf(ConfigOportunidadesInvalidaException.class).hasMessageContaining("{cupom}");
        assertThatThrownBy(() -> modelo(" ").validado()).isInstanceOf(ConfigOportunidadesInvalidaException.class);
        assertThatThrownBy(() -> new ModeloMensagem("resgatar", "Oi", "Com Espaço", null).validado())
                .isInstanceOf(ConfigOportunidadesInvalidaException.class);
        assertThat(new ModeloMensagem("resgatar", " Oi ", " ", null).validado())
                .isEqualTo(new ModeloMensagem("resgatar", "Oi", null, "pt_BR"));
    }

    @ParameterizedTest
    @CsvSource({
            "12-01, 2026-12-31, 2026", // no mês, mesmo já tendo passado
            "01-02, 2026-12-28, 2027", // daqui a 5 dias, no ano seguinte
            "01-05, 2026-12-28,",      // daqui a 8 dias
            "01-02, 2027-01-20, 2027", // o mesmo aniversário: já recebeu em dezembro
            "02-29, 2027-02-10, 2027",
            "06-10, 2026-12-16,"})
    void anoDoPresente(String aniversario, LocalDate hoje, Integer ano) {
        assertThat(PresenteAniversario.anoDoPresente(MonthDay.parse("--" + aniversario), hoje)).isEqualTo(ano);
        assertThat(PresenteAniversario.anoDoPresente(null, hoje)).isNull();
    }

    @Test
    void config_faixas_eMudancas() {
        LimitesOportunidade p = LimitesOportunidade.PADRAO;
        ConfigOportunidades padrao = new ConfigOportunidades(p, List.of(), PresenteAniversario.PADRAO);
        assertThat(padrao.validada()).isEqualTo(padrao);

        for (PresenteAniversario ruim : List.of(new PresenteAniversario(true, BigDecimal.ZERO, 15),
                new PresenteAniversario(true, new BigDecimal("1.005"), 15),
                new PresenteAniversario(true, BigDecimal.TEN, 366))) {
            assertThatThrownBy(() -> new ConfigOportunidades(p, List.of(), ruim).validada())
                    .isInstanceOf(ConfigOportunidadesInvalidaException.class).hasMessageStartingWith("presente.");
        }
        assertThatThrownBy(() -> new ConfigOportunidades(p, List.of(modelo("a"), modelo("b")),
                PresenteAniversario.PADRAO).validada()).hasMessageContaining("repetida");

        ConfigOportunidades nova = new ConfigOportunidades(p, List.of(modelo("Oi").validado()),
                new PresenteAniversario(true, new BigDecimal("10"), 15));
        assertThat(padrao.mudancas(nova)).containsOnlyKeys("presente.ativo", "modelo.resgatar.texto",
                "modelo.resgatar.template").containsEntry("presente.ativo", "false → true");
    }
}
