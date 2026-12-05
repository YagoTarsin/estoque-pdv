-- =====================================================================
-- R__dev_seed_exemplos_financas.sql — histórico financeiro de exemplo, SÓ para desenvolvimento.
--
-- Gera ~75 dias de movimento para a tela de Finanças ter o que mostrar:
--   * caixas fechados (18h às 2h30, fechado às segundas) com vendas, pagamentos, sangrias e pequenas diferenças;
--   * perdas de vez em quando;
--   * contas a pagar: aluguel, folha, energia, internet... (pagas, uma vencida, próximas a vencer, recorrentes);
--   * meta do mês passado e do mês atual.
-- As vendas antigas NÃO mexem no estoque (é só histórico). Sorteio com semente fixa: o resultado é sempre parecido.
-- Não apaga nada. Se o primeiro caixa de exemplo já existir, não faz nada.
-- Roda depois dos outros arquivos de exemplo (o Flyway ordena os repetíveis pelo nome).
--
-- Se o R__dev_seed.sql for alterado, ele recria o bar do zero e este histórico some;
-- para trazê-lo de volta, altere este arquivo (qualquer mudança, ex.: a data abaixo) e suba de novo.
-- Versão do histórico: 2026-12-04
-- =====================================================================
do $$
declare
    v_bar    constant uuid := '01000000-0000-7000-8000-000000000001';
    v_fuso   text;
    v_hoje   date;
    d        date;
    v_dow    int;
    n        int;
    k        int;
    j        int;
    v_qtd    int;
    v_itens  int;
    x        double precision;
    v_turno  uuid;
    v_venda  uuid;
    v_ini    timestamptz;
    v_quando timestamptz;
    v_sub    numeric;
    v_desc   numeric;
    v_tot    numeric;
    v_din    numeric;
    v_car    numeric;
    v_pix    numeric;
    v_sang   numeric;
    v_dif    numeric;
    v_total_peso numeric;
    r        record;
    v_tipo   uuid;
    m        date;
    v_venc   date;
    v_valor  numeric;
    v_rec    uuid;
    v_mes_passado numeric;
    v_atrasada date;
begin
    if not exists (select 1 from estabelecimento.bar where id = v_bar) then
        return;
    end if;
    if exists (select 1 from caixa.turno where id = '0d000000-0000-7000-8000-000000000001') then
        return;
    end if;

    perform setseed(0.42);
    select fuso_horario into v_fuso from estabelecimento.bar where id = v_bar;
    v_hoje := (now() at time zone v_fuso)::date;

    -- cardápio vendável com custo (composto = soma da ficha) e peso de sorteio por categoria
    create temp table _cardapio on commit drop as
    select p.id, p.nome, p.tipo, p.preco_venda, p.centro_custo,
           case when p.tipo = 'COMPOSTO'
                then coalesce((select sum(f.quantidade * i.preco_custo) from catalogo.ficha_item f
                                 join catalogo.produto i on i.id = f.insumo_id where f.produto_id = p.id), 0)
                else p.preco_custo end as custo,
           case c.nome when 'Cervejas' then 7 when 'Chopp' then 6 when 'Drinks' then 3 when 'Doses' then 2.5
                       when 'Porções' then 2 when 'Cozinha' then 2 when 'Lanches' then 1.5 when 'Não alcoólicos' then 1.5
                       else 0.8 end as peso
      from catalogo.produto p join catalogo.categoria c on c.id = p.categoria_id
     where p.bar_id = v_bar and p.deleted_at is null and p.tipo in ('PRODUTO', 'COMPOSTO') and p.preco_venda > 0
       and not c.ocultar_pdv;

    create temp table _sorteio on commit drop as
    select c.*, sum(c.peso) over (order by c.nome rows unbounded preceding) as acumulado from _cardapio c;
    select sum(peso) into v_total_peso from _cardapio;
    if v_total_peso is null then
        return;
    end if;

    -- ------------------------------------------------------------ caixas e vendas
    for d in select generate_series(v_hoje - 75, v_hoje - 1, interval '1 day')::date loop
        v_dow := extract(isodow from d);
        continue when v_dow = 1;   -- fechado às segundas

        n := round((case v_dow when 2 then 38 when 3 then 46 when 4 then 64 when 5 then 104 when 6 then 122 else 56 end)
                   * (0.85 + 0.30 * (75 - (v_hoje - d)) / 75.0)
                   * (0.8 + random() * 0.4));
        v_ini := (d + time '18:00') at time zone v_fuso;
        v_turno := case when d = v_hoje - 75 or not exists (select 1 from caixa.turno where id = '0d000000-0000-7000-8000-000000000001')
                        then '0d000000-0000-7000-8000-000000000001'::uuid else gen_random_uuid() end;

        insert into caixa.turno (id, bar_id, situacao, aberto_em, troco_inicial, operador, aberto_por, fechado_em, fechado_por)
        values (v_turno, v_bar, 'FECHADO', v_ini, 200, 'admin', 'admin', v_ini + interval '8 hours 30 minutes', 'admin');

        v_din := 0; v_car := 0; v_pix := 0; v_sang := 0;
        for k in 1..n loop
            -- pico entre 21h e 23h
            v_quando := v_ini + make_interval(mins => 10 + floor((random() + random()) / 2 * 480)::int);
            v_venda := gen_random_uuid();
            insert into venda.venda (id, bar_id, origem, turno_id, subtotal, desconto, total, situacao, realizada_em, usuario_nome, terminal)
            values (v_venda, v_bar, case when random() < 0.35 then 'GARCOM' else 'BALCAO' end, v_turno, 0, 0, 0, 'CONCLUIDA', v_quando,
                    case when random() < 0.35 then 'Garçom Teste' else 'admin' end, '01');

            v_sub := 0;
            v_itens := 1 + floor(random() * random() * 4)::int;
            for j in 1..v_itens loop
                x := random() * v_total_peso;
                select * into r from _sorteio where acumulado >= x order by acumulado limit 1;
                v_qtd := 1 + floor(random() * random() * 3)::int;
                insert into venda.venda_item (id, venda_id, tipo, produto_id, nome, quantidade, preco_unitario, subtotal, custo_unitario, centro_custo)
                values (gen_random_uuid(), v_venda, 'PRODUTO', r.id, r.nome, v_qtd, r.preco_venda, v_qtd * r.preco_venda, r.custo, r.centro_custo);
                v_sub := v_sub + v_qtd * r.preco_venda;
            end loop;

            v_desc := case when random() < 0.05 then round(v_sub * 0.10, 2) else 0 end;
            v_tot := v_sub - v_desc;
            update venda.venda set subtotal = v_sub, desconto = v_desc, total = v_tot where id = v_venda;

            x := random();
            if x < 0.22 then
                insert into venda.pagamento (id, venda_id, metodo, valor, valor_recebido, troco)
                values (gen_random_uuid(), v_venda, 'DINHEIRO', v_tot, ceil(v_tot / 10) * 10, ceil(v_tot / 10) * 10 - v_tot);
                v_din := v_din + v_tot;
            elsif x < 0.62 then
                insert into venda.pagamento (id, venda_id, metodo, valor) values (gen_random_uuid(), v_venda, 'PIX', v_tot);
                v_pix := v_pix + v_tot;
            else
                insert into venda.pagamento (id, venda_id, metodo, tipo_cartao, valor)
                values (gen_random_uuid(), v_venda, 'CARTAO', case when random() < 0.55 then 'CREDITO' else 'DEBITO' end, v_tot);
                v_car := v_car + v_tot;
            end if;
        end loop;

        if v_din > 500 then
            v_sang := round(v_din * 0.6 / 10) * 10;
            insert into caixa.movimento (id, turno_id, tipo, valor, motivo, registrado_em, usuario_nome)
            values (gen_random_uuid(), v_turno, 'SANGRIA', v_sang, 'Retirada para o cofre', v_ini + interval '5 hours', 'admin');
        end if;

        v_dif := (array[0, 0, 0, 0, 0, -5, -10, 2, -20, 5])[1 + floor(random() * 10)::int];
        update caixa.turno
           set declarado_dinheiro = 200 + v_din - v_sang + v_dif, declarado_cartao = v_car, declarado_pix = v_pix,
               observacao = case when v_dif < -9 then 'Faltou troco no fechamento' end
         where id = v_turno;

        -- perda de vez em quando
        if random() < 0.25 then
            select id into v_tipo from estoque.tipo_perda
             where bar_id = v_bar and codigo_sistema is null order by random() limit 1;
            select * into r from _cardapio where tipo = 'PRODUTO' order by random() limit 1;
            if v_tipo is not null and r.id is not null then
                v_qtd := 1 + floor(random() * 3)::int;
                insert into estoque.perda (id, bar_id, tipo_perda_id, produto_id, descricao, quantidade, unidade, custo_total,
                                           receita_potencial, origem, ocorrida_em, usuario_nome)
                values (gen_random_uuid(), v_bar, v_tipo, r.id, r.nome, v_qtd, 'UN', round(v_qtd * r.custo, 2),
                        round(v_qtd * r.preco_venda, 2), 'MANUAL', v_ini + interval '3 hours', 'admin');
            end if;
        end if;

        -- despesas variáveis da semana, pagas no dia (compra de mercadoria NÃO é despesa: entra pelo estoque e vira CMV)
        if v_dow = 2 then
            v_valor := round((v_car * 0.025 * 6 + random() * 80)::numeric, 2);
            insert into financeiro.despesa (id, bar_id, descricao, categoria, valor, ocorrida_em, vencimento, pago_em, usuario_nome)
            values (gen_random_uuid(), v_bar, 'Taxas da maquininha', 'VARIAVEL', greatest(v_valor, 50), v_ini - interval '6 hours', d,
                    v_ini - interval '6 hours', 'admin');
        elsif v_dow = 4 then
            v_valor := round((180 + random() * 140)::numeric, 2);
            insert into financeiro.despesa (id, bar_id, descricao, categoria, valor, ocorrida_em, vencimento, pago_em, usuario_nome)
            values (gen_random_uuid(), v_bar, 'Limpeza e descartáveis', 'VARIAVEL', v_valor, v_ini - interval '5 hours', d,
                    v_ini - interval '5 hours', 'admin');
        elsif v_dow = 5 then
            insert into financeiro.despesa (id, bar_id, descricao, categoria, valor, ocorrida_em, vencimento, pago_em, usuario_nome)
            values (gen_random_uuid(), v_bar, 'Música ao vivo', 'OUTRO', 600, v_ini + interval '6 hours', d, v_ini + interval '6 hours', 'admin'),
                   (gen_random_uuid(), v_bar, 'Gelo', 'VARIAVEL', 160, v_ini - interval '2 hours', d, v_ini - interval '2 hours', 'admin');
        end if;
    end loop;

    -- ------------------------------------------------------------ contas mensais
    -- a última conta de energia que já venceu fica sem pagar (para aparecer o alerta de vencida)
    v_atrasada := case when extract(day from v_hoje) > 12 then date_trunc('month', v_hoje)::date + 11
                       else (date_trunc('month', v_hoje) - interval '1 month')::date + 11 end;
    -- (descrição, categoria, valor, dia do vencimento, recorrente, variação do valor)
    for r in
        select * from (values
            ('Aluguel do salão',        'FIXO',    5200.00,  5, true,  0.0),
            ('Folha de pagamento',      'SALARIO', 9800.00,  5, true,  0.0),
            ('Sistema e maquininha',    'FIXO',     129.90,  8, true,  0.0),
            ('Internet e telefone',     'FIXO',     189.90, 10, true,  0.0),
            ('Energia elétrica',        'FIXO',    1750.00, 12, false, 0.18),
            ('Água e esgoto',           'FIXO',     340.00, 15, false, 0.15),
            ('Contabilidade',           'FIXO',     650.00, 20, true,  0.0),
            ('Gás de cozinha',          'VARIAVEL', 390.00, 22, false, 0.10)
        ) as v(descricao, categoria, valor, dia, recorrente, variacao)
    loop
        v_rec := case when r.recorrente then gen_random_uuid() end;
        for m in select generate_series(date_trunc('month', v_hoje - 75), date_trunc('month', v_hoje), interval '1 month')::date loop
            v_venc := least(m + (r.dia - 1), (m + interval '1 month' - interval '1 day')::date);
            continue when v_venc < v_hoje - 75;
            v_valor := round((r.valor * (1 + (random() * 2 - 1) * r.variacao))::numeric, 2);
            -- o que já venceu foi pago no dia, menos a energia atrasada
            if v_venc < v_hoje and not (r.descricao = 'Energia elétrica' and v_venc = v_atrasada) then
                insert into financeiro.despesa (id, bar_id, descricao, categoria, valor, ocorrida_em, vencimento, pago_em, recorrente,
                                                recorrencia_id, usuario_nome)
                values (gen_random_uuid(), v_bar, r.descricao, r.categoria, v_valor, (v_venc + time '10:00') at time zone v_fuso, v_venc,
                        (v_venc + time '10:00') at time zone v_fuso, r.recorrente, v_rec, 'admin');
                -- recorrente paga no mês atual: a do mês seguinte já fica pendente (como o sistema faz)
                if r.recorrente and m = date_trunc('month', v_hoje)::date then
                    insert into financeiro.despesa (id, bar_id, descricao, categoria, valor, ocorrida_em, vencimento, recorrente,
                                                    recorrencia_id, usuario_nome)
                    values (gen_random_uuid(), v_bar, r.descricao, r.categoria, r.valor, now(), (v_venc + interval '1 month')::date,
                            true, v_rec, 'admin');
                end if;
            else
                insert into financeiro.despesa (id, bar_id, descricao, categoria, valor, ocorrida_em, vencimento, recorrente,
                                                recorrencia_id, usuario_nome)
                values (gen_random_uuid(), v_bar, r.descricao, r.categoria, v_valor, now(), v_venc, r.recorrente, v_rec, 'admin');
            end if;
        end loop;
    end loop;

    -- boletos avulsos a vencer
    insert into financeiro.despesa (id, bar_id, descricao, categoria, valor, ocorrida_em, vencimento, observacao, usuario_nome) values
        (gen_random_uuid(), v_bar, 'Manutenção da chopeira', 'OUTRO', 380.00, now(), v_hoje + 4, 'Troca das borrachas da torneira', 'admin'),
        (gen_random_uuid(), v_bar, 'Dedetização', 'OUTRO', 450.00, now(), v_hoje + 9, null, 'admin');

    -- ------------------------------------------------------------ metas
    select coalesce(sum(v.total), 0) into v_mes_passado
      from venda.venda v
     where v.bar_id = v_bar and v.situacao = 'CONCLUIDA'
       and v.realizada_em >= (date_trunc('month', v_hoje) - interval '1 month')::date::timestamp at time zone v_fuso
       and v.realizada_em < date_trunc('month', v_hoje)::date::timestamp at time zone v_fuso;
    if v_mes_passado > 0 then
        insert into financeiro.meta (id, bar_id, mes, valor) values
            (gen_random_uuid(), v_bar, (date_trunc('month', v_hoje) - interval '1 month')::date, round(v_mes_passado * 1.05 / 1000) * 1000),
            (gen_random_uuid(), v_bar, date_trunc('month', v_hoje)::date, round(v_mes_passado * 1.12 / 1000) * 1000)
        on conflict (bar_id, mes) do nothing;
    end if;
end
$$;
