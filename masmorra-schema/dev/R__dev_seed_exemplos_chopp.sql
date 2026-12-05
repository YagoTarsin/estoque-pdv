-- =====================================================================
-- R__dev_seed_exemplos_chopp.sql — chopp com controle real de exemplo, SÓ para desenvolvimento.
--
--   * Chopp Pilsen: 6 barris já trocados (rendimentos diferentes, um com problema), o nº 7 na torneira
--     (com uma medição de ontem) e o nº 8 cheio na fila.
--   * Chopp IPA: barril de 30 L na torneira que já "vendeu" 31,5 L (esqueceram de registrar a troca),
--     com vendas das últimas horas no kardex para testar a troca com horário para trás; um cheio na fila.
--   * Chopp de Vinho: cadastrado, sem barril (sem chopp).
-- Não apaga nada. Se o primeiro barril de exemplo já existir, não faz nada (pode rodar de novo sem duplicar).
-- Roda depois do R__dev_seed.sql (o Flyway ordena os repetíveis pelo nome).
-- Versão: 2026-12-04
-- =====================================================================
do $$
declare
    v_bar      constant uuid := '01000000-0000-7000-8000-000000000001';
    v_pilsen   constant uuid := '05000000-0000-7000-8000-000000000020';
    v_ipa      constant uuid := '0e000000-0000-7000-8000-000000000100';
    v_vinho    constant uuid := '0e000000-0000-7000-8000-000000000110';
    v_cat      uuid;
    v_normal   uuid;
    v_excesso  uuid;
    h          record;
    v_id       uuid;
    v_fim      timestamptz;
    v_ini      timestamptz;
    v_d        numeric;
    v_norm     numeric;
    v_exc      numeric;
    v_cml      numeric;
    v_pml      numeric;
    v_saldo    numeric;
    v_n        int := 0;
begin
    if not exists (select 1 from estabelecimento.bar where id = v_bar)
       or not exists (select 1 from catalogo.produto where id = v_pilsen) then
        return;
    end if;
    if exists (select 1 from estoque.barril where id = '0e000000-0000-7000-8000-000000000001') then
        return;
    end if;

    select id into v_cat from catalogo.categoria where bar_id = v_bar and lower(nome) = 'chopp' and deleted_at is null limit 1;

    -- tipos de perda do sistema (o seed base cria só o "Sobra de barril")
    update estoque.tipo_perda set nome = 'Espuma e limpeza do chopp'
     where bar_id = v_bar and codigo_sistema = 'SOBRA_BARRIL' and nome = 'Sobra de barril';
    select id into v_normal from estoque.tipo_perda where bar_id = v_bar and codigo_sistema = 'SOBRA_BARRIL' and deleted_at is null;
    select id into v_excesso from estoque.tipo_perda where bar_id = v_bar and codigo_sistema = 'CHOPP_EXCESSO' and deleted_at is null;
    if v_excesso is null then
        v_excesso := '0e000000-0000-7000-8000-000000000090';
        insert into estoque.tipo_perda (id, bar_id, nome, codigo_sistema, consumo_proprio)
        values (v_excesso, v_bar, 'Desperdício de chopp', 'CHOPP_EXCESSO', false);
    end if;

    -- configuração do Pilsen; os barris ativos do seed base viram nº 7 (torneira) e nº 8 (fila)
    update catalogo.produto set chopp_perda_pct = 8, chopp_barril_ml = 50000, chopp_barril_custo = 450, chopp_tara_kg = 13,
                                estoque_minimo = 50000
     where id = v_pilsen;
    update estoque.barril set numero = 7 where id = '08000000-0000-7000-8000-000000000001';
    update estoque.barril set numero = 8 where id = '08000000-0000-7000-8000-000000000002';

    -- IPA e Vinho com seus copos
    insert into catalogo.produto (id, bar_id, categoria_id, tipo, nome, unidade, preco_venda, preco_custo, quantidade, estoque_minimo,
                                  centro_custo, fornecedor, chopp_perda_pct, chopp_barril_ml, chopp_barril_custo, chopp_tara_kg)
    values (v_ipa,   v_bar, v_cat, 'CHOPP', 'Chopp IPA',      'ML', 0, 0.014, 28500, 30000, 'BAR', 'Cervejaria Serra', 10, 30000, 420, 10),
           (v_vinho, v_bar, v_cat, 'CHOPP', 'Chopp de Vinho', 'ML', 0, 0.011,     0,     0, 'BAR', null,               8, 30000, 330, null);
    insert into catalogo.produto (id, bar_id, categoria_id, tipo, nome, unidade, preco_venda, preco_custo, quantidade, estoque_minimo, centro_custo)
    values ('0e000000-0000-7000-8000-000000000101', v_bar, v_cat, 'COMPOSTO', 'Chopp IPA 300ml',      'UN', 16.00, 0, 0, 0, 'BAR'),
           ('0e000000-0000-7000-8000-000000000102', v_bar, v_cat, 'COMPOSTO', 'Chopp IPA 500ml',      'UN', 24.00, 0, 0, 0, 'BAR'),
           ('0e000000-0000-7000-8000-000000000111', v_bar, v_cat, 'COMPOSTO', 'Chopp de Vinho 300ml', 'UN', 15.00, 0, 0, 0, 'BAR');
    insert into catalogo.ficha_item (id, produto_id, insumo_id, quantidade, ordem)
    values ('0e000000-0000-7000-8000-000000000201', '0e000000-0000-7000-8000-000000000101', v_ipa, 300, 1),
           ('0e000000-0000-7000-8000-000000000202', '0e000000-0000-7000-8000-000000000102', v_ipa, 500, 1),
           ('0e000000-0000-7000-8000-000000000211', '0e000000-0000-7000-8000-000000000111', v_vinho, 300, 1);

    -- histórico: barris já trocados (mesma conta da troca: perda normal proporcional ao vendido, até o desperdício)
    for h in
        select * from (values
            (v_pilsen, 1, 50000::numeric, 46300::numeric, 450::numeric, 8::numeric,  44, 'SECOU',    null::text,                      true),
            (v_pilsen, 2, 50000,          45100,          450,          8,           38, 'SECOU',    null,                            true),
            (v_pilsen, 3, 50000,          42000,          450,          8,           31, 'SECOU',    null,                            true),
            (v_pilsen, 4, 50000,          21000,          450,          8,           25, 'PROBLEMA', 'Vazou pela válvula durante a noite', true),
            (v_pilsen, 5, 50000,          46000,          460,          8,           17, 'SECOU',    null,                            false),
            (v_pilsen, 6, 50000,          44500,          460,          8,            6, 'SECOU',    null,                            false),
            (v_ipa,    1, 30000,          26900,          420,          10,          27, 'SECOU',    null,                            true),
            (v_ipa,    2, 30000,          25500,          420,          10,          15, 'SECOU',    null,                            false),
            (v_ipa,    3, 30000,          27200,          420,          10,           7, 'SECOU',    null,                            false)
        ) as x(chopp, numero, volume, vendido, custo, pct, dias_atras, motivo, obs, casco)
    loop
        v_n := v_n + 1;
        v_id  := ('0e000000-0000-7000-8000-' || lpad(v_n::text, 12, '0'))::uuid;
        v_fim := date_trunc('hour', now()) - make_interval(days => h.dias_atras) - interval '3 hours';
        v_ini := v_fim - make_interval(days => case when h.chopp = v_ipa then 7 else 5 end);
        v_d    := h.volume - h.vendido;
        v_norm := least(v_d, round(h.vendido * h.pct / (100 - h.pct), 1));
        v_exc  := v_d - v_norm;
        v_cml  := h.custo / h.volume;
        select min(p.preco_venda / f.quantidade) into v_pml
          from catalogo.ficha_item f join catalogo.produto p on p.id = f.produto_id
         where f.insumo_id = h.chopp and p.deleted_at is null;

        insert into estoque.barril (id, bar_id, produto_id, numero, volume_ml, vendido_ml, custo, situacao, aberto_em, esgotado_em,
                                    motivo_fim, observacao_fim, perda_pct, desperdicio_ml, perda_normal_ml, perda_excesso_ml,
                                    custo_desperdicio, encerrado_por, trocado_em, casco_devolvido_em)
        values (v_id, v_bar, h.chopp, h.numero, h.volume, h.vendido, h.custo, 'ESGOTADO', v_ini, v_fim,
                h.motivo, h.obs, h.pct, v_d, v_norm, v_exc, round(v_d * v_cml, 2), 'admin', v_fim,
                case when h.casco then v_fim + interval '2 days' end);

        insert into estoque.perda (id, bar_id, tipo_perda_id, produto_id, descricao, quantidade, unidade, custo_total,
                                   receita_potencial, origem, origem_id, ocorrida_em, usuario_nome)
        values (gen_random_uuid(), v_bar, v_normal, h.chopp, 'Barril nº ' || h.numero || ': espuma e limpeza (normal)',
                v_norm, 'ML', round(v_norm * v_cml, 2), 0, 'BARRIL', v_id, v_fim, 'admin');
        if v_exc > 0 then
            insert into estoque.perda (id, bar_id, tipo_perda_id, produto_id, descricao, quantidade, unidade, custo_total,
                                       receita_potencial, origem, origem_id, ocorrida_em, usuario_nome)
            values (gen_random_uuid(), v_bar, v_excesso, h.chopp,
                    'Barril nº ' || h.numero || case when h.motivo = 'PROBLEMA' then ': problema - ' || h.obs else ': acima do normal' end,
                    v_exc, 'ML', round(v_exc * v_cml, 2), round(v_exc * coalesce(v_pml, 0), 2), 'BARRIL', v_id, v_fim, 'admin');
        end if;
    end loop;

    -- Pilsen nº 7 (torneira): medição de ontem, quando o sistema tinha vendido 8 L
    insert into estoque.barril_medicao (id, bar_id, barril_id, restante_ml, vendido_ml, peso_kg, medido_em, usuario_nome)
    values ('0e000000-0000-7000-8000-000000000301', v_bar, '08000000-0000-7000-8000-000000000001', 41000, 8000, 54.4,
            now() - interval '1 day', 'admin');

    -- IPA nº 4 na torneira: 31,5 L vendidos num barril de 30 L; nº 5 cheio
    insert into estoque.barril (id, bar_id, produto_id, numero, volume_ml, vendido_ml, custo, situacao, aberto_em)
    values ('0e000000-0000-7000-8000-000000000020', v_bar, v_ipa, 4, 30000, 31500, 420, 'NA_TORNEIRA', date_trunc('hour', now()) - interval '6 days'),
           ('0e000000-0000-7000-8000-000000000021', v_bar, v_ipa, 5, 30000,     0, 420, 'CHEIO',       null);

    -- vendas de IPA das últimas 4 horas no kardex (a cada 20 min, alternando 300 e 500 ml = 4,8 L)
    v_saldo := 28500 + 4800;
    for v_n in 1..12 loop
        v_d := case when v_n % 2 = 0 then 500 else 300 end;
        v_saldo := v_saldo - v_d;
        insert into estoque.movimento (id, bar_id, produto_id, tipo, quantidade, custo_unitario, saldo_apos, ocorrido_em, usuario_nome)
        values (gen_random_uuid(), v_bar, v_ipa, 'VENDA', -v_d, 0.014, v_saldo,
                now() - interval '4 hours' + make_interval(mins => v_n * 20 - 10), 'admin');
    end loop;
end
$$;
