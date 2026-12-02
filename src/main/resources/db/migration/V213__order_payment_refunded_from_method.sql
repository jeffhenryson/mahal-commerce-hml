-- PDV UX parte 4 — reembolso com refundMethod = DINHEIRO: devolve pela gaveta do caixa de quem estorna,
-- qualquer que tenha sido a forma original. A linha REFUNDED nasce com method = 'DINHEIRO' (a cédula sai
-- da gaveta e o esperado do caixa a desconta) e guarda aqui a forma de que o valor é descontado, para o
-- "já estornado por forma" do próximo estorno não confundir um PIX devolvido em dinheiro com dinheiro.
-- Nula = a própria method (todas as linhas anteriores).
ALTER TABLE order_payment ADD COLUMN refunded_from_method VARCHAR(20);

ALTER TABLE order_payment ADD CONSTRAINT ck_order_payment_refunded_from_method
    CHECK (refunded_from_method IS NULL
           OR (status = 'REFUNDED' AND refunded_from_method <> method));
