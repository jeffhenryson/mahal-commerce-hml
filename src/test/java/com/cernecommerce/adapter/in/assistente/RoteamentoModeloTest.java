package com.cernecommerce.adapter.in.assistente;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class RoteamentoModeloTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "quanto vendi hoje?",
            "estoque da essência de menta",
            "produtos da marca Zomo",
            "e o segundo?",
            "quais clientes estão inativos?",
            "caixa de hoje",
            "Quantos Pedidos Do App Ontem?"})
    void consulta_curta_e_simples(String pergunta) {
        assertThat(RoteamentoModelo.simples(pergunta)).as(pergunta).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "crie a tag VIP",
            "cadastre o produto Rosh Preto",
            "altere a descrição do produto ESS-001",
            "adicione a tag VIP no cliente 12",
            "remova a tag do cliente",
            "anote que o cliente prefere menta",
            "troque o preço do ESS-001",
            "compare as vendas com o mês passado",
            "por que as vendas caíram?",
            "porque caiu o faturamento",
            "o que você sugere para aumentar o ticket?",
            "qual a tendência das vendas?",
            "me explique esse número",
            "recomende produtos para repor",
            "análise das vendas da semana"})
    void escrita_ou_analise_vai_ao_modelo_principal(String pergunta) {
        assertThat(RoteamentoModelo.simples(pergunta)).as(pergunta).isFalse();
    }

    @Test
    void pergunta_longa_vazia_ou_nula_nao_e_simples() {
        assertThat(RoteamentoModelo.simples("quanto vendi " + "x".repeat(RoteamentoModelo.TAMANHO_MAX))).isFalse();
        assertThat(RoteamentoModelo.simples("   ")).isFalse();
        assertThat(RoteamentoModelo.simples(null)).isFalse();
    }
}
