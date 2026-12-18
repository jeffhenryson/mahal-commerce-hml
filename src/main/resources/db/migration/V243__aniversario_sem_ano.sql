-- PROMPT_BACKEND_CRM_OPORTUNIDADES, fatia C — aniversário sem o ano. A data completa continua opcional e, quando existe,
-- dia e mês são os dela (garantido no domínio, em Customer).
ALTER TABLE customers ADD COLUMN aniversario_dia INTEGER;
ALTER TABLE customers ADD COLUMN aniversario_mes INTEGER;
-- O PDV não pergunta antes deste dia.
ALTER TABLE customers ADD COLUMN perguntar_aniversario_apos DATE;

UPDATE customers
   SET aniversario_dia = CAST(EXTRACT(DAY FROM data_nascimento) AS INTEGER),
       aniversario_mes = CAST(EXTRACT(MONTH FROM data_nascimento) AS INTEGER)
 WHERE data_nascimento IS NOT NULL;

ALTER TABLE customers ADD CONSTRAINT ck_customers_aniversario CHECK (
    (aniversario_dia IS NULL AND aniversario_mes IS NULL)
    OR (aniversario_dia IS NOT NULL AND aniversario_mes IS NOT NULL
        AND aniversario_mes BETWEEN 1 AND 12 AND aniversario_dia >= 1
        AND aniversario_dia <= CASE WHEN aniversario_mes = 2 THEN 29
                                    WHEN aniversario_mes IN (4, 6, 9, 11) THEN 30 ELSE 31 END));

-- O índice da V153 era de expressão sobre data_nascimento, que nenhuma busca usa mais.
DROP INDEX IF EXISTS ix_customer_aniversario;
CREATE INDEX ix_customer_aniversario ON customers (aniversario_mes, aniversario_dia)
    WHERE aniversario_mes IS NOT NULL;
