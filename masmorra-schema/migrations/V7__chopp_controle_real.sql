-- =====================================================================
-- V7__chopp_controle_real.sql
-- Chopp com controle real: o barril só sai da torneira quando alguém registra a TROCA, e aí o sistema
-- compara o volume do barril com o que foi vendido (soma dos copos) e separa o desperdício em:
--   * perda normal   espuma, limpeza da linha, primeiro copo: até o % esperado do chopp, proporcional
--                    ao que foi servido (com 8%: a cada 92 ml vendidos, 8 ml de perda é normal);
--   * acima do normal o que passar disso (copo servido cheio demais, chopp dado, vazamento, chopp estragado).
--
-- Chopp (catalogo.produto tipo CHOPP) ganha a configuração:
--   chopp_perda_pct     % de perda normal esperada (padrão 8)
--   chopp_barril_ml     volume do barril que o bar costuma comprar (padrão 50 L)
--   chopp_barril_custo  quanto custa esse barril (preenche o "+ barril" e o custo do copo)
--   chopp_tara_kg       peso do barril vazio, para medir pesando (opcional)
--
-- Barril:
--   situacao RESERVA     aberto, mas fora da torneira (tirado com chopp dentro; volta depois)
--   motivo_fim           SECOU, PROBLEMA (estragou, vazou...) ou RETIRADO (foi para a RESERVA)
--   trocado_em           quando a troca aconteceu (pode ser informada para trás, se esqueceram de registrar)
--   desperdicio_ml       volume - vendido no fechamento (negativo = saiu mais copo do que cabia no barril)
--   perda_normal_ml / perda_excesso_ml / custo_desperdicio: o resultado do fechamento, guardado como foi
--   troca_*              o que a troca fez com o próximo barril (para poder desfazer)
--   casco_devolvido_em   o casco (retornável) voltou para o fornecedor
-- Medição: litros restantes informados (ou pesados) no meio do barril, para ver o desperdício parcial.
-- Novo tipo de perda do sistema CHOPP_EXCESSO; o SOBRA_BARRIL passa a ser a perda normal (espuma e limpeza).
-- =====================================================================

alter table catalogo.produto
    add column chopp_perda_pct     numeric(5,2),
    add column chopp_barril_ml     numeric(12,1),
    add column chopp_barril_custo  numeric(12,2),
    add column chopp_tara_kg       numeric(6,2);

update catalogo.produto
   set chopp_perda_pct = 8, chopp_barril_ml = 50000, chopp_barril_custo = round(preco_custo * 50000, 2)
 where tipo = 'CHOPP';

alter table catalogo.produto add constraint ck_produto_chopp_config check (
    (chopp_perda_pct is null or chopp_perda_pct between 0 and 50)
    and (chopp_barril_ml is null or chopp_barril_ml > 0)
    and (chopp_barril_custo is null or chopp_barril_custo >= 0)
    and (chopp_tara_kg is null or chopp_tara_kg >= 0));

comment on column catalogo.produto.chopp_perda_pct is 'Chopp: % de perda normal (espuma, limpeza). O que passar disso na troca do barril é desperdício acima do normal.';
comment on column catalogo.produto.chopp_barril_ml is 'Chopp: volume do barril que o bar costuma comprar (padrão do "+ barril").';
comment on column catalogo.produto.chopp_barril_custo is 'Chopp: custo do barril padrão (o último barril lançado atualiza).';
comment on column catalogo.produto.chopp_tara_kg is 'Chopp: peso do barril vazio, para medir o que resta pesando.';

alter table estoque.barril drop constraint ck_barril_situacao;
alter table estoque.barril
    add constraint ck_barril_situacao check (situacao in ('CHEIO', 'NA_TORNEIRA', 'RESERVA', 'ESGOTADO')),
    add column motivo_fim          varchar(10),
    add column observacao_fim      varchar(200),
    add column perda_pct           numeric(5,2),
    add column desperdicio_ml      numeric(12,1),
    add column perda_normal_ml     numeric(12,1),
    add column perda_excesso_ml    numeric(12,1),
    add column custo_desperdicio   numeric(12,2),
    add column encerrado_por       varchar(80),
    add column trocado_em          timestamptz,
    add column troca_proximo_id    uuid,
    add column troca_proximo_era   varchar(12),
    add column troca_movido_ml     numeric(12,1),
    add column troca_proximo_vendido_ml numeric(12,1),
    add column casco_devolvido_em  timestamptz,
    add constraint ck_barril_motivo_fim check (motivo_fim in ('SECOU', 'PROBLEMA', 'RETIRADO'));

-- barris encerrados pelo jeito antigo: o resíduo todo já tinha virado "Sobra de barril"
update estoque.barril
   set motivo_fim = 'SECOU',
       desperdicio_ml = volume_ml - least(vendido_ml, volume_ml),
       custo_desperdicio = round((volume_ml - least(vendido_ml, volume_ml)) * custo / volume_ml, 2)
 where situacao = 'ESGOTADO';

create index ix_barril_encerrado on estoque.barril (bar_id, esgotado_em) where situacao = 'ESGOTADO';

comment on column estoque.barril.vendido_ml is 'Soma dos copos vendidos (teórico). Pode passar de volume_ml: a troca registra a diferença.';
comment on column estoque.barril.desperdicio_ml is 'Fechamento: volume_ml - vendido_ml. Negativo = saiu mais copo do que o volume (copo abaixo da medida).';
comment on column estoque.barril.troca_proximo_vendido_ml is 'Quanto o barril que entrou já tinha vendido (reserva), para devolver só o que saiu depois da troca ao desfazer.';
comment on column estoque.barril.troca_proximo_era is 'Como estava o barril que entrou na torneira nesta troca: CHEIO, RESERVA ou NOVO (desfazer a troca).';

-- Registro: Medição do barril --------------------------------------------
create table estoque.barril_medicao (
    id            uuid           not null,
    bar_id        uuid           not null,
    barril_id     uuid           not null,
    restante_ml   numeric(12,1)  not null,
    vendido_ml    numeric(12,1)  not null,
    peso_kg       numeric(6,2),
    medido_em     timestamptz    not null default now(),
    usuario_nome  varchar(80),
    created_at    timestamptz    not null default now(),
    created_by    uuid,
    constraint pk_barril_medicao primary key (id),
    constraint fk_barril_medicao_bar    foreign key (bar_id)    references estabelecimento.bar (id),
    constraint fk_barril_medicao_barril foreign key (barril_id) references estoque.barril (id) on delete cascade,
    constraint ck_barril_medicao check (restante_ml >= 0 and vendido_ml >= 0)
);
create index ix_barril_medicao on estoque.barril_medicao (barril_id, medido_em);
comment on table estoque.barril_medicao is 'Quanto restava no barril (informado ou pesado) e quanto o sistema tinha vendido nessa hora.';

-- Tipo de perda: desperdício de chopp acima do normal --------------------
alter table estoque.tipo_perda drop constraint ck_tipo_perda_sistema;
alter table estoque.tipo_perda add constraint ck_tipo_perda_sistema check (codigo_sistema in ('SOBRA_BARRIL', 'INVENTARIO', 'CHOPP_EXCESSO'));

update estoque.tipo_perda set nome = 'Espuma e limpeza do chopp', updated_at = now()
 where codigo_sistema = 'SOBRA_BARRIL' and nome = 'Sobra de barril' and deleted_at is null;

insert into estoque.tipo_perda (id, bar_id, nome, codigo_sistema, consumo_proprio)
select gen_random_uuid(), b.id, 'Desperdício de chopp', 'CHOPP_EXCESSO', false
  from estabelecimento.bar b
 where not exists (select 1 from estoque.tipo_perda t where t.bar_id = b.id and t.codigo_sistema = 'CHOPP_EXCESSO' and t.deleted_at is null);
