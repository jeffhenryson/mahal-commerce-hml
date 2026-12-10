-- Caixas (PROMPT_BACKEND_CAIXAS_CONTAGEM §1.1): interruptor "Controlar por caixas" por SKU. O SKU mora na variação
-- ou, no produto sem variações, na base. Ligar não cria caixa (o saldo inteiro vira soltas); desligar esvazia as
-- caixas ativas com close_reason = 'CONTROLE_DESLIGADO'. Elegibilidade (cigarro, kit, só-estrutura, sessão, lote)
-- é regra da aplicação (CaixaService), não constraint.
ALTER TABLE product ADD COLUMN box_controlled BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE product_variant ADD COLUMN box_controlled BOOLEAN NOT NULL DEFAULT FALSE;
