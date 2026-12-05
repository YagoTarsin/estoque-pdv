-- =====================================================================
-- V6__financas_contas_pagar_meta.sql
-- Finanças: contas a pagar (vencimento, pago/pendente, recorrência mensal) e meta mensal de faturamento.
--
-- Despesa passa a ser também "conta a pagar":
--   * vencimento  dia em que vence (no fuso do bar). Despesa lançada já paga recebe o dia do pagamento.
--   * pago_em     quando foi paga; null = pendente (vencida se o vencimento já passou).
--   * recorrente  ao pagar, gera a do mês seguinte (mesma recorrencia_id), ex.: aluguel, salário, internet.
-- No resultado do período (DRE) entra o que foi PAGO no período (regime de caixa): pago_em dentro do período.
-- As despesas que já existiam eram lançadas como pagas: viram pagas na própria data (ocorrida_em).
-- =====================================================================

alter table financeiro.despesa
    add column vencimento      date,
    add column pago_em         timestamptz,
    add column recorrente      boolean      not null default false,
    add column recorrencia_id  uuid,
    add column observacao      varchar(200);

update financeiro.despesa d
   set pago_em    = d.ocorrida_em,
       vencimento = (d.ocorrida_em at time zone coalesce((select b.fuso_horario from estabelecimento.bar b where b.id = d.bar_id), 'America/Sao_Paulo'))::date
 where d.pago_em is null;

alter table financeiro.despesa alter column vencimento set not null;

create index ix_despesa_pendente on financeiro.despesa (bar_id, vencimento) where pago_em is null and deleted_at is null;
create index ix_despesa_pago on financeiro.despesa (bar_id, pago_em) where pago_em is not null and deleted_at is null;
create unique index uk_despesa_recorrencia_mes on financeiro.despesa (recorrencia_id, vencimento)
    where recorrencia_id is not null and deleted_at is null;

comment on column financeiro.despesa.vencimento is 'Dia do vencimento (fuso do bar). Lançada já paga = dia do pagamento.';
comment on column financeiro.despesa.pago_em is 'Quando foi paga; null = pendente. O resultado do período soma as pagas no período.';
comment on column financeiro.despesa.recorrente is 'Mensal: ao pagar, cria a do mês seguinte com a mesma recorrencia_id.';
comment on index financeiro.uk_despesa_recorrencia_mes is 'Uma parcela por mês em cada recorrência (pagar duas vezes não duplica a próxima).';

-- Raiz: Meta mensal de faturamento -------------------------------------
create table financeiro.meta (
    id          uuid           not null,
    bar_id      uuid           not null,
    mes         date           not null,
    valor       numeric(12,2)  not null,
    created_at  timestamptz    not null default now(),
    created_by  uuid,
    updated_at  timestamptz    not null default now(),
    updated_by  uuid,
    constraint pk_meta primary key (id),
    constraint fk_meta_bar foreign key (bar_id) references estabelecimento.bar (id) on delete cascade,
    constraint ck_meta_mes check (extract(day from mes) = 1),
    constraint ck_meta_valor check (valor > 0)
);
create unique index uk_meta_mes on financeiro.meta (bar_id, mes);
comment on table financeiro.meta is 'Meta de faturamento (receita líquida) do mês; mes = primeiro dia do mês.';
