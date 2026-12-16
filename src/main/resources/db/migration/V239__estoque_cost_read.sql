-- Ficha rápida do produto (PROMPT_BACKEND_CRM_FICHAS, fatia D): ver custo, margem e lucro nos endpoints da ficha.
-- Sem ela a resposta vem 200 com esses campos nulos. A lista e o detalhe do catálogo continuam como estão.
-- ROLE_GERENTE não é criado pelo sistema: só recebe se a loja tiver um com este nome (como na V231).
INSERT INTO permissions (name) VALUES ('ESTOQUE_COST_READ') ON CONFLICT (name) DO NOTHING;
INSERT INTO role_permissions (role_id, permission_id)
SELECT r.id, p.id
FROM roles r, permissions p
WHERE r.name IN ('ROLE_ADMIN', 'ROLE_DEV', 'ROLE_GERENTE')
  AND p.name = 'ESTOQUE_COST_READ'
ON CONFLICT DO NOTHING;
