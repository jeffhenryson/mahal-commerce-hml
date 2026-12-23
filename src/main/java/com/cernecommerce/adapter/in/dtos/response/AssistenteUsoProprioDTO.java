package com.cernecommerce.adapter.in.dtos.response;

/**
 * Gasto do usuário logado no mês ({@code GET /assistente/uso/meu}). {@code uso.custoEstimado} só para quem tem
 * INTEGRATION_MANAGE.
 */
public record AssistenteUsoProprioDTO(String mes, AssistenteTokensDTO uso) { }
