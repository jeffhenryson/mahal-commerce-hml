-- PDV UX parte 4 — vincular ou trocar o cliente de um pedido depois da venda (PATCH /orders/{id}/customer).
-- Append-only: cada troca é uma linha; a mais recente dá o "Cliente vinculado por X em dd/MM hh:mm" do
-- detalhe. from_customer_id nulo = a venda era anônima.
CREATE TABLE order_customer_link (
    id                BIGSERIAL    PRIMARY KEY,
    order_id          BIGINT       NOT NULL REFERENCES sales_order (id),
    from_customer_id  BIGINT       REFERENCES customers (id),
    to_customer_id    BIGINT       NOT NULL REFERENCES customers (id),
    username          VARCHAR(100) NOT NULL,
    created_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX ix_order_customer_link_order ON order_customer_link (order_id, id DESC);
