package com.cernecommerce.core.domain.model.crm;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/** Que valor fica em cada campo quando dois cadastros viram um. */
class CampoMesclaTest {

    private static final Instant ANTES = Instant.parse("2026-01-01T12:00:00Z");
    private static final Instant DEPOIS = Instant.parse("2026-06-01T12:00:00Z");

    private static Customer cliente(Long id, String nome, String contato, String email, String cpf, Instant cadastro) {
        return Customer.of(id, nome, contato, email, cpf, "Balcão", cadastro, CustomerStage.NOVO_LEAD);
    }

    @Test
    void semEscolha_ficaODestino_eOVazioVemDaOrigem() {
        Customer destino = cliente(1L, "Ana", "83999990000", null, null, DEPOIS).withEstagio(CustomerStage.INATIVO);
        Customer origem = cliente(2L, "Ana Maria", "83988880000", "ana@x.com", "12345678901", ANTES)
                .withDataNascimento(LocalDate.parse("1990-05-10"));

        Customer junto = CampoMescla.juntar(destino, origem, Map.of());

        assertThat(junto.id()).isEqualTo(1L);
        assertThat(junto.nome()).isEqualTo("Ana");
        assertThat(junto.contato()).isEqualTo("83999990000");
        assertThat(junto.email()).isEqualTo("ana@x.com");
        assertThat(junto.cpf()).isEqualTo("12345678901");
        assertThat(junto.dataNascimento()).isEqualTo(LocalDate.parse("1990-05-10"));
        assertThat(junto.estagio()).isEqualTo(CustomerStage.INATIVO);
        assertThat(junto.cadastradoEm()).isEqualTo(ANTES);
        assertThat(junto.isAnonymized()).isFalse();
    }

    @Test
    void ladoEscolhidoVazio_naoApagaODadoDoOutro() {
        Customer destino = cliente(1L, "Ana", "83999990000", null, null, ANTES);
        Customer origem = cliente(2L, "Ana Maria", null, "ana@x.com", null, DEPOIS);

        Customer junto = CampoMescla.juntar(destino, origem, Map.of(CampoMescla.NOME, LadoMescla.ORIGEM,
                CampoMescla.CONTATO, LadoMescla.ORIGEM, CampoMescla.EMAIL, LadoMescla.DESTINO));

        assertThat(junto.nome()).isEqualTo("Ana Maria");
        assertThat(junto.contato()).isEqualTo("83999990000");
        assertThat(junto.email()).isEqualTo("ana@x.com");
        assertThat(junto.cadastradoEm()).isEqualTo(ANTES);
    }

    @Test
    void conflito_soQuandoOsDoisTem_eOValorMudaDeVerdade() {
        Customer destino = cliente(1L, "Ana", "(83) 99999-0000", "ANA@x.com", null, ANTES);
        Customer origem = cliente(2L, "Ana Maria", "83999990000", "ana@x.com", "12345678901", ANTES);

        assertThat(CampoMescla.conflitos(destino, origem)).containsExactly(CampoMescla.NOME);
    }
}
