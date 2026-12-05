-- =====================================================================
-- R__dev_seed_exemplos.sql — mais produtos e categorias de exemplo, SÓ para desenvolvimento.
--
-- Diferente do R__dev_seed.sql, este arquivo NÃO apaga nada: só acrescenta o que ainda não existe
-- (categoria/produto/combo com o mesmo nome no bar é pulado). Pode rodar de novo sem duplicar.
-- Roda depois do R__dev_seed.sql (o Flyway ordena os repetíveis pelo nome).
--
-- Se o R__dev_seed.sql for alterado, ele recria o bar do zero e estes exemplos somem;
-- para trazê-los de volta, altere este arquivo (qualquer mudança, ex.: a data abaixo) e suba de novo.
-- Versão dos exemplos: 2026-12-04
-- =====================================================================

-- Categorias -----------------------------------------------------------
insert into catalogo.categoria (id, bar_id, nome, ordem, ocultar_pdv, ocultar_estoque)
select v.id::uuid, b.id, v.nome, v.ordem, false, false
  from estabelecimento.bar b
 cross join (values
    ('0c000000-0000-7000-8000-000000000001', 'Porções',    10),
    ('0c000000-0000-7000-8000-000000000002', 'Lanches',    11),
    ('0c000000-0000-7000-8000-000000000003', 'Vinhos',     12),
    ('0c000000-0000-7000-8000-000000000004', 'Sobremesas', 13),
    ('0c000000-0000-7000-8000-000000000005', 'Cafés',      14)
 ) as v(id, nome, ordem)
 where b.id = '01000000-0000-7000-8000-000000000001'
   and not exists (select 1 from catalogo.categoria c
                    where c.bar_id = b.id and lower(c.nome) = lower(v.nome) and c.deleted_at is null)
on conflict do nothing;

-- Produtos (insumos, com estoque próprio e com ficha técnica) -----------------
-- custo dos compostos fica 0: o sistema calcula pela ficha.
insert into catalogo.produto (id, bar_id, categoria_id, tipo, nome, unidade, preco_venda, preco_custo, quantidade, estoque_minimo, centro_custo)
select v.id::uuid, b.id, c.id, v.tipo, v.nome, v.unidade, v.venda::numeric, v.custo::numeric, v.qtd::numeric, v.minimo::numeric, v.centro
  from estabelecimento.bar b
 cross join (values
    -- insumos (não aparecem no PDV)
    ('0b000000-0000-7000-8000-000000000001', 'Insumos', 'INSUMO', 'Gin',                      'ML',  0,     0.090, 3000, 1000, 'BAR'),
    ('0b000000-0000-7000-8000-000000000002', 'Insumos', 'INSUMO', 'Whisky',                   'ML',  0,     0.120, 3000, 1000, 'BAR'),
    ('0b000000-0000-7000-8000-000000000003', 'Insumos', 'INSUMO', 'Tequila',                  'ML',  0,     0.100, 2000,  750, 'BAR'),
    ('0b000000-0000-7000-8000-000000000004', 'Insumos', 'INSUMO', 'Rum',                      'ML',  0,     0.050, 2000,  750, 'BAR'),
    ('0b000000-0000-7000-8000-000000000005', 'Insumos', 'INSUMO', 'Vinho tinto (garrafa)',    'ML',  0,     0.050, 6000, 1500, 'BAR'),
    ('0b000000-0000-7000-8000-000000000006', 'Insumos', 'INSUMO', 'Vinho branco (garrafa)',   'ML',  0,     0.050, 4500, 1500, 'BAR'),
    ('0b000000-0000-7000-8000-000000000007', 'Insumos', 'INSUMO', 'Água tônica',              'UN',  0,     3.200,   24,    6, 'BAR'),
    ('0b000000-0000-7000-8000-000000000008', 'Insumos', 'INSUMO', 'Hortelã',                  'G',   0,     0.050,  500,  100, 'BAR'),
    -- cervejas
    ('0b000000-0000-7000-8000-000000000011', 'Cervejas', 'PRODUTO', 'Budweiser Long Neck',      'UN', 12.00, 6.20, 48, 12, 'BAR'),
    ('0b000000-0000-7000-8000-000000000012', 'Cervejas', 'PRODUTO', 'Corona Long Neck',         'UN', 14.00, 7.50, 36, 12, 'BAR'),
    ('0b000000-0000-7000-8000-000000000013', 'Cervejas', 'PRODUTO', 'Spaten Long Neck',         'UN', 13.00, 6.80, 36, 12, 'BAR'),
    ('0b000000-0000-7000-8000-000000000014', 'Cervejas', 'PRODUTO', 'Original 600ml',           'UN', 18.00, 9.00, 24,  6, 'BAR'),
    ('0b000000-0000-7000-8000-000000000015', 'Cervejas', 'PRODUTO', 'Brahma Duplo Malte Lata',  'UN',  9.00, 4.60, 60, 12, 'BAR'),
    -- não alcoólicos e energéticos
    ('0b000000-0000-7000-8000-000000000021', 'Não alcoólicos', 'PRODUTO', 'Guaraná Antarctica Lata', 'UN',  7.00, 3.00, 36,  6, 'BAR'),
    ('0b000000-0000-7000-8000-000000000022', 'Não alcoólicos', 'PRODUTO', 'Sprite Lata',             'UN',  7.00, 3.10, 24,  6, 'BAR'),
    ('0b000000-0000-7000-8000-000000000023', 'Não alcoólicos', 'PRODUTO', 'Água com Gás',            'UN',  6.00, 1.80, 24,  6, 'BAR'),
    ('0b000000-0000-7000-8000-000000000024', 'Não alcoólicos', 'PRODUTO', 'Suco de Laranja',         'UN', 12.00, 3.50, 20,  5, 'BAR'),
    ('0b000000-0000-7000-8000-000000000025', 'Energéticos',    'PRODUTO', 'Monster Energy',          'UN', 14.00, 7.20, 24,  6, 'BAR'),
    -- doses e drinks (ficha técnica)
    ('0b000000-0000-7000-8000-000000000031', 'Doses',  'COMPOSTO', 'Dose de Whisky',   'UN', 22.00, 0, 0, 0, 'BAR'),
    ('0b000000-0000-7000-8000-000000000032', 'Doses',  'COMPOSTO', 'Dose de Gin',      'UN', 18.00, 0, 0, 0, 'BAR'),
    ('0b000000-0000-7000-8000-000000000033', 'Doses',  'COMPOSTO', 'Dose de Tequila',  'UN', 16.00, 0, 0, 0, 'BAR'),
    ('0b000000-0000-7000-8000-000000000034', 'Doses',  'COMPOSTO', 'Dose de Cachaça',  'UN',  8.00, 0, 0, 0, 'BAR'),
    ('0b000000-0000-7000-8000-000000000035', 'Drinks', 'COMPOSTO', 'Gin Tônica',       'UN', 28.00, 0, 0, 0, 'BAR'),
    ('0b000000-0000-7000-8000-000000000036', 'Drinks', 'COMPOSTO', 'Mojito',           'UN', 26.00, 0, 0, 0, 'BAR'),
    ('0b000000-0000-7000-8000-000000000037', 'Drinks', 'COMPOSTO', 'Cuba Libre',       'UN', 24.00, 0, 0, 0, 'BAR'),
    -- vinhos
    ('0b000000-0000-7000-8000-000000000041', 'Vinhos', 'COMPOSTO', 'Taça de Vinho Tinto',     'UN', 22.00,  0,    0, 0, 'BAR'),
    ('0b000000-0000-7000-8000-000000000042', 'Vinhos', 'COMPOSTO', 'Taça de Vinho Branco',    'UN', 22.00,  0,    0, 0, 'BAR'),
    ('0b000000-0000-7000-8000-000000000043', 'Vinhos', 'PRODUTO',  'Garrafa de Vinho Tinto',  'UN', 89.00, 38.00, 12, 3, 'BAR'),
    -- porções
    ('0b000000-0000-7000-8000-000000000051', 'Porções', 'PRODUTO', 'Calabresa Acebolada',  'UN', 38.00, 12.00, 30,  5, 'COZINHA'),
    ('0b000000-0000-7000-8000-000000000052', 'Porções', 'PRODUTO', 'Frango a Passarinho',  'UN', 42.00, 14.00, 25,  5, 'COZINHA'),
    ('0b000000-0000-7000-8000-000000000053', 'Porções', 'PRODUTO', 'Isca de Peixe',        'UN', 45.00, 16.00, 20,  5, 'COZINHA'),
    ('0b000000-0000-7000-8000-000000000054', 'Porções', 'PRODUTO', 'Amendoim',             'UN', 12.00,  3.00, 40, 10, 'COZINHA'),
    ('0b000000-0000-7000-8000-000000000055', 'Porções', 'PRODUTO', 'Tábua de Frios',       'UN', 55.00, 20.00, 15,  3, 'COZINHA'),
    -- lanches
    ('0b000000-0000-7000-8000-000000000061', 'Lanches', 'PRODUTO', 'X-Burguer',         'UN', 28.00, 11.00, 30,  5, 'COZINHA'),
    ('0b000000-0000-7000-8000-000000000062', 'Lanches', 'PRODUTO', 'X-Bacon',           'UN', 32.00, 13.00, 30,  5, 'COZINHA'),
    ('0b000000-0000-7000-8000-000000000063', 'Lanches', 'PRODUTO', 'Pastel de Carne',   'UN',  9.00,  3.00, 40, 10, 'COZINHA'),
    ('0b000000-0000-7000-8000-000000000064', 'Lanches', 'PRODUTO', 'Pastel de Queijo',  'UN',  9.00,  2.80, 40, 10, 'COZINHA'),
    -- sobremesas
    ('0b000000-0000-7000-8000-000000000071', 'Sobremesas', 'PRODUTO', 'Taça de Sorvete',  'UN', 16.00, 5.00, 20, 5, 'COZINHA'),
    ('0b000000-0000-7000-8000-000000000072', 'Sobremesas', 'PRODUTO', 'Petit Gâteau',     'UN', 24.00, 8.00, 15, 3, 'COZINHA'),
    ('0b000000-0000-7000-8000-000000000073', 'Sobremesas', 'PRODUTO', 'Pudim',            'UN', 12.00, 3.50, 20, 5, 'COZINHA'),
    -- cafés
    ('0b000000-0000-7000-8000-000000000081', 'Cafés', 'PRODUTO', 'Café Expresso',  'UN', 6.00, 1.20, 100, 20, 'BAR'),
    ('0b000000-0000-7000-8000-000000000082', 'Cafés', 'PRODUTO', 'Cappuccino',     'UN', 9.00, 2.50,  60, 10, 'BAR')
 ) as v(id, categoria, tipo, nome, unidade, venda, custo, qtd, minimo, centro)
  join catalogo.categoria c on c.bar_id = b.id and lower(c.nome) = lower(v.categoria) and c.deleted_at is null
 where b.id = '01000000-0000-7000-8000-000000000001'
   and not exists (select 1 from catalogo.produto p
                    where p.bar_id = b.id and lower(p.nome) = lower(v.nome) and p.deleted_at is null)
on conflict do nothing;

-- Fichas técnicas (quanto de cada insumo sai por unidade vendida) --------------
insert into catalogo.ficha_item (id, produto_id, insumo_id, quantidade, ordem)
select v.id::uuid, p.id, i.id, v.qtd::numeric, v.ordem
  from (values
    ('0d000000-0000-7000-8000-000000000001', 'Dose de Whisky',        'Whisky',                  50, 1),
    ('0d000000-0000-7000-8000-000000000002', 'Dose de Gin',           'Gin',                     50, 1),
    ('0d000000-0000-7000-8000-000000000003', 'Dose de Tequila',       'Tequila',                 50, 1),
    ('0d000000-0000-7000-8000-000000000004', 'Dose de Cachaça',       'Cachaça',                 50, 1),
    ('0d000000-0000-7000-8000-000000000011', 'Gin Tônica',            'Gin',                     60, 1),
    ('0d000000-0000-7000-8000-000000000012', 'Gin Tônica',            'Água tônica',              1, 2),
    ('0d000000-0000-7000-8000-000000000013', 'Gin Tônica',            'Limão',                    1, 3),
    ('0d000000-0000-7000-8000-000000000021', 'Mojito',                'Rum',                     50, 1),
    ('0d000000-0000-7000-8000-000000000022', 'Mojito',                'Hortelã',                 10, 2),
    ('0d000000-0000-7000-8000-000000000023', 'Mojito',                'Limão',                    1, 3),
    ('0d000000-0000-7000-8000-000000000024', 'Mojito',                'Açúcar',                  15, 4),
    ('0d000000-0000-7000-8000-000000000031', 'Cuba Libre',            'Rum',                     50, 1),
    ('0d000000-0000-7000-8000-000000000032', 'Cuba Libre',            'Coca-Cola Lata',           1, 2),
    ('0d000000-0000-7000-8000-000000000033', 'Cuba Libre',            'Limão',                    1, 3),
    ('0d000000-0000-7000-8000-000000000041', 'Taça de Vinho Tinto',   'Vinho tinto (garrafa)',  150, 1),
    ('0d000000-0000-7000-8000-000000000042', 'Taça de Vinho Branco',  'Vinho branco (garrafa)', 150, 1)
 ) as v(id, produto, insumo, qtd, ordem)
  join catalogo.produto p on p.bar_id = '01000000-0000-7000-8000-000000000001' and lower(p.nome) = lower(v.produto) and p.deleted_at is null
  join catalogo.produto i on i.bar_id = '01000000-0000-7000-8000-000000000001' and lower(i.nome) = lower(v.insumo)  and i.deleted_at is null
 where p.tipo = 'COMPOSTO'
   and i.tipo <> 'COMPOSTO'
   and not exists (select 1 from catalogo.ficha_item f where f.produto_id = p.id and f.insumo_id = i.id)
on conflict do nothing;

-- Baldes (combo de um produto com estoque próprio) ------------------------
insert into catalogo.combo (id, bar_id, categoria_id, nome, preco_venda, produto_base_id, quantidade_base)
select v.id::uuid, b.id, c.id, v.nome, v.preco::numeric, p.id, v.qtd
  from estabelecimento.bar b
 cross join (values
    ('0e000000-0000-7000-8000-000000000001', 'Balde 6 Budweiser', 60.00, 'Budweiser Long Neck', 6),
    ('0e000000-0000-7000-8000-000000000002', 'Balde 5 Corona',    62.00, 'Corona Long Neck',    5)
 ) as v(id, nome, preco, base, qtd)
  join catalogo.categoria c on c.bar_id = b.id and lower(c.nome) = 'baldes' and c.deleted_at is null
  join catalogo.produto p   on p.bar_id = b.id and lower(p.nome) = lower(v.base) and p.deleted_at is null and p.tipo = 'PRODUTO'
 where b.id = '01000000-0000-7000-8000-000000000001'
   and not exists (select 1 from catalogo.combo x
                    where x.bar_id = b.id and lower(x.nome) = lower(v.nome) and x.deleted_at is null)
on conflict do nothing;
