package com.cernecommerce.core.domain.model.estoque.caixa;

/**
 * Estado de uma caixa ({@code stock_box}, V224). {@code FECHADA} tem todas as unidades; {@code ABERTA} está sendo
 * consumida; {@code VAZIA} acabou (ou o controle por caixas foi desligado); {@code PERDIDA} sumiu na contagem e
 * guarda as unidades que tinha.
 */
public enum StockBoxStatus {
    FECHADA, ABERTA, VAZIA, PERDIDA
}
