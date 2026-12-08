-- Meta ousada do mês ("unicórnio"): opcional, sempre acima da meta. Sem ela o admin usa meta + 10%.
ALTER TABLE sales_goal ADD COLUMN stretch_amount NUMERIC(14,2) NULL;
ALTER TABLE sales_goal ADD CONSTRAINT ck_sales_goal_stretch
    CHECK (stretch_amount IS NULL OR stretch_amount > amount);
