-- =====================================================================
-- R__dev_seed_exemplos_contas.sql — contas (comandas) em aberto de exemplo, SÓ para desenvolvimento.
--
-- Igual ao app: cada item lançado baixa o estoque do produto e grava o movimento CONTA no kardex.
-- Não apaga nada. Se a primeira conta de exemplo já existir, não faz nada (pode rodar de novo sem duplicar).
-- Roda depois do R__dev_seed.sql e do R__dev_seed_exemplos.sql (o Flyway ordena os repetíveis pelo nome).
--
-- Se o R__dev_seed.sql for alterado, ele recria o bar do zero e estas contas somem;
-- para trazê-las de volta, altere este arquivo (qualquer mudança, ex.: a data abaixo) e suba de novo.
-- Versão das contas: 2026-12-04
-- =====================================================================
do $$
declare
    v_bar  constant uuid := '01000000-0000-7000-8000-000000000001';
    c      record;
    i      record;
    p      record;
    v_saldo numeric;
    v_item uuid;
begin
    if not exists (select 1 from estabelecimento.bar where id = v_bar) then
        return;
    end if;
    if exists (select 1 from conta.conta where id = '0c000000-0000-7000-8000-000000000001') then
        return;
    end if;

    -- contas: aberta há N minutos
    for c in
        select * from (values
            ('0c000000-0000-7000-8000-000000000001'::uuid, 'Mesa 4 · Carlos',     null,          130, 'admin'),
            ('0c000000-0000-7000-8000-000000000002'::uuid, 'Ana Paula',           '21987654321', 95,  'Garçom Teste'),
            ('0c000000-0000-7000-8000-000000000003'::uuid, 'Mesa 7 · Rodrigo',    null,          50,  'Garçom Teste'),
            ('0c000000-0000-7000-8000-000000000004'::uuid, 'Juliana Souza',       '21991234567', 35,  'admin'),
            ('0c000000-0000-7000-8000-000000000005'::uuid, 'Balcão · Bruno',      null,          15,  'admin'),
            ('0c000000-0000-7000-8000-000000000006'::uuid, 'Marcos Oliveira',     '21976543210', 1320, 'admin')
        ) as v(id, cliente, telefone, minutos, quem)
    loop
        insert into conta.conta (id, bar_id, cliente_nome, telefone, situacao, aberta_em, aberta_por)
        values (c.id, v_bar, c.cliente, c.telefone, 'ABERTA', now() - make_interval(mins => c.minutos), c.quem);
    end loop;

    -- itens: lançado N minutos depois da abertura da conta
    for i in
        select * from (values
            ('0c000000-0000-7000-8000-000000000001'::uuid, 'Heineken Long Neck',     4, 0),
            ('0c000000-0000-7000-8000-000000000001'::uuid, 'Calabresa Acebolada',    1, 10),
            ('0c000000-0000-7000-8000-000000000001'::uuid, 'Coca-Cola Lata',         2, 45),
            ('0c000000-0000-7000-8000-000000000001'::uuid, 'Heineken Long Neck',     3, 80),
            ('0c000000-0000-7000-8000-000000000002'::uuid, 'Corona Long Neck',       2, 0),
            ('0c000000-0000-7000-8000-000000000002'::uuid, 'Frango a Passarinho',    1, 20),
            ('0c000000-0000-7000-8000-000000000002'::uuid, 'Corona Long Neck',       2, 60),
            ('0c000000-0000-7000-8000-000000000003'::uuid, 'Brahma Lata',            6, 0),
            ('0c000000-0000-7000-8000-000000000003'::uuid, 'Amendoim',               1, 5),
            ('0c000000-0000-7000-8000-000000000004'::uuid, 'Garrafa de Vinho Tinto', 1, 0),
            ('0c000000-0000-7000-8000-000000000004'::uuid, 'Tábua de Frios',         1, 8),
            ('0c000000-0000-7000-8000-000000000004'::uuid, 'Água Mineral',           2, 20),
            ('0c000000-0000-7000-8000-000000000005'::uuid, 'Spaten Long Neck',       2, 0),
            ('0c000000-0000-7000-8000-000000000005'::uuid, 'Pastel de Carne',        2, 4),
            ('0c000000-0000-7000-8000-000000000006'::uuid, 'Stella Artois',          3, 0),
            ('0c000000-0000-7000-8000-000000000006'::uuid, 'X-Bacon',                1, 15),
            ('0c000000-0000-7000-8000-000000000006'::uuid, 'Monster Energy',         1, 70)
        ) as v(conta_id, produto, quantidade, depois)
    loop
        select pr.id, pr.nome, pr.preco_venda, pr.preco_custo into p
          from catalogo.produto pr
         where pr.bar_id = v_bar and lower(pr.nome) = lower(i.produto) and pr.tipo = 'PRODUTO' and pr.deleted_at is null
         limit 1;
        if p.id is null then
            continue;   -- produto não existe neste banco: pula o item
        end if;

        select cc.aberta_por, cc.aberta_em into c from conta.conta cc where cc.id = i.conta_id;
        v_item := gen_random_uuid();

        insert into conta.conta_item (id, conta_id, tipo, produto_id, nome, quantidade, preco_unitario, lancado_em, lancado_por)
        values (v_item, i.conta_id, 'PRODUTO', p.id, p.nome, i.quantidade, p.preco_venda,
                c.aberta_em + make_interval(mins => i.depois), c.aberta_por);

        update catalogo.produto set quantidade = quantidade - i.quantidade, updated_at = now()
         where id = p.id
        returning quantidade into v_saldo;

        insert into estoque.movimento (id, bar_id, produto_id, tipo, quantidade, custo_unitario, saldo_apos,
                                       referencia_id, ocorrido_em, usuario_nome)
        values (gen_random_uuid(), v_bar, p.id, 'CONTA', -i.quantidade, p.preco_custo, v_saldo,
                i.conta_id, c.aberta_em + make_interval(mins => i.depois), c.aberta_por);
    end loop;
end
$$;
