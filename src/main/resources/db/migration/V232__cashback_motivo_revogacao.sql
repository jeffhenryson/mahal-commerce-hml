-- Fatia C das fichas do CRM: o motivo que o admin escreve ao revogar um ganho de cashback (3 a 200 caracteres).
-- Fica em coluna própria: `reason` guarda só códigos do sistema (CUSTOMER_DELETED, V206).
-- Lançamentos antigos ficam com NULL.
ALTER TABLE cashback_entry ADD COLUMN revoke_reason VARCHAR(200);
