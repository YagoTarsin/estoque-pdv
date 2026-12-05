-- =====================================================================
-- R__dev_seed_exemplos_receitas.sql — drinks e porções com controle real de exemplo, SÓ para desenvolvimento.
--
--   * Ingredientes da cozinha com embalagem de compra, fator de correção e validade (batata in natura, contra-filé,
--     bacon com um lote VENCIDO e outro vencendo, cheddar...).
--   * Pré-preparos: Molho da casa (produzido ontem, vence em 2 dias) e Xarope simples.
--   * Porções com ficha em peso líquido + fator: Batata Frita da Casa e Contra-filé Acebolado.
--   * Adicionais: Bacon extra, Cheddar, Dose dupla, Sem gelo.
--   * Kardex dos últimos dias (entradas, vendas, uma perda e uma contagem com diferença) para o teórico x real.
-- Não apaga nada. Se o primeiro ingrediente de exemplo já existir, não faz nada (pode rodar de novo sem duplicar).
-- Versão: 2026-12-04
-- =====================================================================
do $$
declare
    v_bar      constant uuid := '01000000-0000-7000-8000-000000000001';
    v_insumos  uuid;
    v_porcoes  uuid;
    v_vencido  uuid;
    v_hoje     date := (now() at time zone 'America/Sao_Paulo')::date;
    r          record;
    v_saldo    numeric;
begin
    if not exists (select 1 from estabelecimento.bar where id = v_bar) then
        return;
    end if;
    if exists (select 1 from catalogo.produto where id = '0f000000-0000-7000-8000-000000000101') then
        return;
    end if;

    select id into v_insumos from catalogo.categoria where bar_id = v_bar and lower(nome) = 'insumos' and deleted_at is null limit 1;
    select id into v_porcoes from catalogo.categoria where bar_id = v_bar and lower(nome) in ('porções', 'cozinha') and deleted_at is null
     order by case lower(nome) when 'porções' then 0 else 1 end limit 1;

    -- tipo de perda do sistema (o seed base não cria)
    select id into v_vencido from estoque.tipo_perda where bar_id = v_bar and codigo_sistema = 'VENCIDO' and deleted_at is null;
    if v_vencido is null then
        v_vencido := '0f000000-0000-7000-8000-000000000901';
        insert into estoque.tipo_perda (id, bar_id, nome, codigo_sistema, consumo_proprio)
        values (v_vencido, v_bar, 'Produto vencido', 'VENCIDO', false);
    end if;

    -- ingredientes da cozinha ----------------------------------------------
    insert into catalogo.produto (id, bar_id, categoria_id, tipo, nome, unidade, preco_venda, preco_custo, quantidade, estoque_minimo,
                                  centro_custo, embalagem_nome, embalagem_qtd, fator_correcao, validade_dias)
    values ('0f000000-0000-7000-8000-000000000101', v_bar, v_insumos, 'INSUMO', 'Batata in natura', 'G',  0, 0.007, 12000, 5000, 'COZINHA', 'Saco',    5000, 1.18, 10),
           ('0f000000-0000-7000-8000-000000000102', v_bar, v_insumos, 'INSUMO', 'Óleo de soja',     'ML', 0, 0.009,  9000, 2700, 'COZINHA', 'Garrafa',  900, null, null),
           ('0f000000-0000-7000-8000-000000000103', v_bar, v_insumos, 'INSUMO', 'Bacon',            'G',  0, 0.045,  1500, 1000, 'COZINHA', 'Pacote',  1000, null, 15),
           ('0f000000-0000-7000-8000-000000000104', v_bar, v_insumos, 'INSUMO', 'Cheddar',          'G',  0, 0.050,  1800,  500, 'COZINHA', 'Pote',    1500, null, 20),
           ('0f000000-0000-7000-8000-000000000105', v_bar, v_insumos, 'INSUMO', 'Contra-filé',      'G',  0, 0.055,  6000, 3000, 'COZINHA', 'Kg',      1000, 1.25, 4),
           ('0f000000-0000-7000-8000-000000000106', v_bar, v_insumos, 'INSUMO', 'Cebola',           'G',  0, 0.006,  4000, 1000, 'COZINHA', 'Saco',    3000, 1.10, 15),
           ('0f000000-0000-7000-8000-000000000107', v_bar, v_insumos, 'INSUMO', 'Maionese',         'G',  0, 0.020,  2000,  500, 'COZINHA', 'Pote',    1000, null, 60),
           ('0f000000-0000-7000-8000-000000000108', v_bar, v_insumos, 'INSUMO', 'Alho',             'G',  0, 0.030,   500,  100, 'COZINHA', 'Pacote',   200, 1.15, 30);

    -- embalagens dos ingredientes do bar que já existiam
    update catalogo.produto set embalagem_nome = 'Garrafa', embalagem_qtd = 1000
     where bar_id = v_bar and tipo = 'INSUMO' and nome in ('Vodka', 'Cachaça', 'Rum') and embalagem_nome is null;
    update catalogo.produto set embalagem_nome = 'Garrafa', embalagem_qtd = 750
     where bar_id = v_bar and tipo = 'INSUMO' and nome in ('Gin', 'Whisky', 'Tequila', 'Vinho tinto (garrafa)', 'Vinho branco (garrafa)') and embalagem_nome is null;
    update catalogo.produto set embalagem_nome = 'Saco', embalagem_qtd = 30 where bar_id = v_bar and nome = 'Limão' and tipo = 'INSUMO';
    update catalogo.produto set embalagem_nome = 'Pacote', embalagem_qtd = 1000 where bar_id = v_bar and nome = 'Açúcar' and tipo = 'INSUMO';
    update catalogo.produto set embalagem_nome = 'Pacote', embalagem_qtd = 2000, validade_dias = 90 where bar_id = v_bar and nome = 'Batata congelada';

    -- pré-preparos -----------------------------------------------------------
    insert into catalogo.produto (id, bar_id, categoria_id, tipo, nome, unidade, preco_venda, preco_custo, quantidade, estoque_minimo,
                                  centro_custo, rendimento, validade_dias)
    values ('0f000000-0000-7000-8000-000000000201', v_bar, v_insumos, 'PREPARO', 'Molho da casa',  'ML', 0, 0.015035, 600, 300, 'COZINHA', 1000, 3),
           ('0f000000-0000-7000-8000-000000000202', v_bar, v_insumos, 'PREPARO', 'Xarope simples', 'ML', 0, 0.003333, 0,   250, 'BAR',      750, 15);
    insert into catalogo.ficha_item (id, produto_id, insumo_id, quantidade, ordem, fator_correcao)
    values ('0f000000-0000-7000-8000-000000000211', '0f000000-0000-7000-8000-000000000201', '0f000000-0000-7000-8000-000000000107', 700, 0, 1),
           ('0f000000-0000-7000-8000-000000000212', '0f000000-0000-7000-8000-000000000201', '0f000000-0000-7000-8000-000000000108',  30, 1, 1.15);
    insert into catalogo.ficha_item (id, produto_id, insumo_id, quantidade, ordem, fator_correcao)
    select '0f000000-0000-7000-8000-000000000221', '0f000000-0000-7000-8000-000000000202', id, 500, 0, 1
      from catalogo.produto where bar_id = v_bar and nome = 'Açúcar' and tipo = 'INSUMO' and deleted_at is null limit 1;

    -- porções -----------------------------------------------------------------
    insert into catalogo.produto (id, bar_id, categoria_id, tipo, nome, unidade, preco_venda, preco_custo, quantidade, estoque_minimo, centro_custo)
    values ('0f000000-0000-7000-8000-000000000301', v_bar, v_porcoes, 'COMPOSTO', 'Batata Frita da Casa',  'UN', 32.00, 0, 0, 0, 'COZINHA'),
           ('0f000000-0000-7000-8000-000000000302', v_bar, v_porcoes, 'COMPOSTO', 'Contra-filé Acebolado', 'UN', 69.00, 0, 0, 0, 'COZINHA');
    insert into catalogo.ficha_item (id, produto_id, insumo_id, quantidade, ordem, fator_correcao)
    values ('0f000000-0000-7000-8000-000000000311', '0f000000-0000-7000-8000-000000000301', '0f000000-0000-7000-8000-000000000101', 400, 0, 1.18),
           ('0f000000-0000-7000-8000-000000000312', '0f000000-0000-7000-8000-000000000301', '0f000000-0000-7000-8000-000000000102',  60, 1, 1),
           ('0f000000-0000-7000-8000-000000000313', '0f000000-0000-7000-8000-000000000301', '0f000000-0000-7000-8000-000000000201',  40, 2, 1),
           ('0f000000-0000-7000-8000-000000000321', '0f000000-0000-7000-8000-000000000302', '0f000000-0000-7000-8000-000000000105', 400, 0, 1.25),
           ('0f000000-0000-7000-8000-000000000322', '0f000000-0000-7000-8000-000000000302', '0f000000-0000-7000-8000-000000000106', 150, 1, 1.10),
           ('0f000000-0000-7000-8000-000000000323', '0f000000-0000-7000-8000-000000000302', '0f000000-0000-7000-8000-000000000102',  30, 2, 1),
           ('0f000000-0000-7000-8000-000000000324', '0f000000-0000-7000-8000-000000000302', '0f000000-0000-7000-8000-000000000201',  50, 3, 1);

    -- adicionais ---------------------------------------------------------------
    insert into catalogo.adicional (id, bar_id, nome, preco_venda, ordem)
    values ('0f000000-0000-7000-8000-000000000401', v_bar, 'Bacon extra', 9.00, 1),
           ('0f000000-0000-7000-8000-000000000402', v_bar, 'Cheddar',     7.00, 2),
           ('0f000000-0000-7000-8000-000000000403', v_bar, 'Dose dupla',  8.00, 3),
           ('0f000000-0000-7000-8000-000000000404', v_bar, 'Sem gelo',    0.00, 4);
    insert into catalogo.adicional_item (id, adicional_id, insumo_id, quantidade, ordem)
    values ('0f000000-0000-7000-8000-000000000411', '0f000000-0000-7000-8000-000000000401', '0f000000-0000-7000-8000-000000000103', 80, 0),
           ('0f000000-0000-7000-8000-000000000412', '0f000000-0000-7000-8000-000000000402', '0f000000-0000-7000-8000-000000000104', 60, 0);
    insert into catalogo.adicional_item (id, adicional_id, insumo_id, quantidade, ordem)
    select '0f000000-0000-7000-8000-000000000413', '0f000000-0000-7000-8000-000000000403', id, 50, 0
      from catalogo.produto where bar_id = v_bar and nome = 'Cachaça' and tipo = 'INSUMO' and deleted_at is null limit 1;
    insert into catalogo.adicional_produto (adicional_id, produto_id)
    values ('0f000000-0000-7000-8000-000000000401', '0f000000-0000-7000-8000-000000000301'),
           ('0f000000-0000-7000-8000-000000000401', '0f000000-0000-7000-8000-000000000302'),
           ('0f000000-0000-7000-8000-000000000402', '0f000000-0000-7000-8000-000000000301');
    insert into catalogo.adicional_produto (adicional_id, produto_id)
    select a.id, p.id from (values ('0f000000-0000-7000-8000-000000000403'::uuid, 'Caipirinha'), ('0f000000-0000-7000-8000-000000000404'::uuid, 'Caipirinha'),
                                   ('0f000000-0000-7000-8000-000000000404'::uuid, 'Caipivodka'), ('0f000000-0000-7000-8000-000000000404'::uuid, 'Mojito')) a(id, nome)
      join catalogo.produto p on p.bar_id = v_bar and p.nome = a.nome and p.deleted_at is null;

    -- produção do molho ontem e lotes com validade ------------------------------
    insert into estoque.producao (id, bar_id, produto_id, receitas, previsto, produzido, custo_total, validade, usuario_nome, produzido_em)
    values ('0f000000-0000-7000-8000-000000000501', v_bar, '0f000000-0000-7000-8000-000000000201', 1, 1000, 1000, 15.04, v_hoje + 2, 'admin', now() - interval '1 day');
    insert into estoque.lote (id, bar_id, produto_id, quantidade, validade, origem, origem_id, entrou_em)
    values ('0f000000-0000-7000-8000-000000000601', v_bar, '0f000000-0000-7000-8000-000000000103',  500, v_hoje - 1,  'ENTRADA', null, now() - interval '16 days'),
           ('0f000000-0000-7000-8000-000000000602', v_bar, '0f000000-0000-7000-8000-000000000103', 1000, v_hoje + 2,  'ENTRADA', null, now() - interval '13 days'),
           ('0f000000-0000-7000-8000-000000000603', v_bar, '0f000000-0000-7000-8000-000000000104', 1800, v_hoje + 20, 'ENTRADA', null, now() - interval '2 days'),
           ('0f000000-0000-7000-8000-000000000604', v_bar, '0f000000-0000-7000-8000-000000000105', 6000, v_hoje + 3,  'ENTRADA', null, now() - interval '1 day'),
           ('0f000000-0000-7000-8000-000000000605', v_bar, '0f000000-0000-7000-8000-000000000201', 1000, v_hoje + 2,  'PRODUCAO', '0f000000-0000-7000-8000-000000000501', now() - interval '1 day');

    -- kardex dos últimos dias: batata (entradas, 15 porções, uma perda, contagem com 620 g a menos) e contra-filé
    for r in
        select * from (values
            ('0f000000-0000-7000-8000-000000000101'::uuid, 'ENTRADA',   10000::numeric, 7, 'Saco 5 kg x 2'),
            ('0f000000-0000-7000-8000-000000000101'::uuid, 'VENDA',     -2832,          6, null),
            ('0f000000-0000-7000-8000-000000000101'::uuid, 'ENTRADA',   10000,          5, 'Saco 5 kg x 2'),
            ('0f000000-0000-7000-8000-000000000101'::uuid, 'VENDA',     -2360,          4, null),
            ('0f000000-0000-7000-8000-000000000101'::uuid, 'PERDA',     -300,           3, 'Batata estragada'),
            ('0f000000-0000-7000-8000-000000000101'::uuid, 'VENDA',     -1888,          2, null),
            ('0f000000-0000-7000-8000-000000000101'::uuid, 'CONTAGEM',  -620,           1, 'Contagem'),
            ('0f000000-0000-7000-8000-000000000105'::uuid, 'ENTRADA',   11000,          6, 'Kg x 11'),
            ('0f000000-0000-7000-8000-000000000105'::uuid, 'VENDA',     -5000,          3, null)
        ) as x(produto, tipo, qtd, dias, obs)
    loop
        insert into estoque.movimento (id, bar_id, produto_id, tipo, quantidade, custo_unitario, saldo_apos, observacao, ocorrido_em, usuario_nome)
        values (gen_random_uuid(), v_bar, r.produto, r.tipo, r.qtd,
                (select preco_custo from catalogo.produto where id = r.produto), 0, r.obs, now() - make_interval(days => r.dias), 'admin');
    end loop;
    -- saldo depois de cada movimento (em ordem)
    update estoque.movimento m set saldo_apos = s.saldo
      from (select id, sum(quantidade) over (partition by produto_id order by ocorrido_em) as saldo
              from estoque.movimento where produto_id in ('0f000000-0000-7000-8000-000000000101', '0f000000-0000-7000-8000-000000000105')) s
     where s.id = m.id;
end
$$;
