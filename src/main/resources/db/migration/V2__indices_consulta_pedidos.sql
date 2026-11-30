-- V2: índices para os filtros da listagem de encomendas e para as chaves estrangeiras
-- usadas ao carregar o agregado Pedido (PostgreSQL não indexa FKs automaticamente).

-- Filtros: status, cliente e prazo
create index if not exists idx_pedidos_status on pedidos (status);
create index if not exists idx_pedidos_cliente on pedidos (cliente_id);
create index if not exists idx_pedidos_prazo_entrega on pedidos (prazo_entrega);

-- Coleções do agregado
create index if not exists idx_itempedidos_pedido on itempedidos (pedido_id);
create index if not exists idx_pagamentos_pedido on pagamentos (pedido_id);
create index if not exists idx_alteracaopedidos_pedido on alteracaopedidos (pedido_id);
create index if not exists idx_necessidadematerials_pedido on necessidadematerials (pedido_id);
