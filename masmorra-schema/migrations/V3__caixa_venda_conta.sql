-- =====================================================================
-- V3__caixa_venda_conta.sql
-- Caixa (turnos, sangria/reforço), vendas (com pagamentos separados) e
-- contas/comandas.
--
-- Mudanças em relação ao sistema antigo:
--   * Pagamento dividido = UMA venda com N linhas em venda_pagamento (antes eram N vendas, e cancelar
--     uma delas deixava as outras valendo).
--   * A venda guarda o turno de caixa em que entrou (antes o caixa somava as vendas por janela de horário).
--   * Cada item guarda o custo unitário do momento da venda: o CMV sai certo para combos, doses e drinks.
--   * O preço de cada item vem do cadastro (o backend não aceita preço do cliente).
-- =====================================================================

create schema if not exists caixa;
create schema if not exists venda;
create schema if not exists conta;

-- Raiz: Turno de caixa -------------------------------------------------
create table caixa.turno (
    id                   uuid           not null,
    bar_id               uuid           not null,
    situacao             varchar(10)    not null default 'ABERTO',
    aberto_em            timestamptz    not null default now(),
    troco_inicial        numeric(12,2)  not null default 0,
    operador             varchar(80)    not null,
    aberto_por           varchar(80)    not null,
    fechado_em           timestamptz,
    fechado_por          varchar(80),
    declarado_dinheiro   numeric(12,2),
    declarado_cartao     numeric(12,2),
    declarado_pix        numeric(12,2),
    observacao           varchar(500),
    legado_id            bigint,
    created_at           timestamptz    not null default now(),
    created_by           uuid,
    updated_at           timestamptz    not null default now(),
    updated_by           uuid,
    version              bigint         not null default 0,
    constraint pk_turno primary key (id),
    constraint fk_turno_bar foreign key (bar_id) references estabelecimento.bar (id),
    constraint ck_turno_situacao check (situacao in ('ABERTO', 'FECHADO')),
    constraint ck_turno_fechamento check (situacao = 'ABERTO' or fechado_em is not null)
);
create unique index uk_turno_aberto on caixa.turno (bar_id) where situacao = 'ABERTO';
create index ix_turno_bar_abertura on caixa.turno (bar_id, aberto_em desc);
comment on index caixa.uk_turno_aberto is 'Um único caixa aberto por bar (o mesmo para todos os terminais).';

create table caixa.movimento (
    id             uuid           not null,
    turno_id       uuid           not null,
    tipo           varchar(10)    not null,
    valor          numeric(12,2)  not null,
    motivo         varchar(200),
    registrado_em  timestamptz    not null default now(),
    usuario_nome   varchar(80)    not null,
    created_by     uuid,
    constraint pk_movimento_caixa primary key (id),
    constraint fk_movimento_caixa_turno foreign key (turno_id) references caixa.turno (id) on delete cascade,
    constraint ck_movimento_caixa_tipo  check (tipo in ('SANGRIA', 'REFORCO')),
    constraint ck_movimento_caixa_valor check (valor > 0)
);
create index ix_movimento_caixa_turno on caixa.movimento (turno_id);

-- Raiz: Conta (comanda) ------------------------------------------------
create table conta.conta (
    id               uuid           not null,
    bar_id           uuid           not null,
    numero           bigint         generated always as identity,
    cliente_nome     varchar(80)    not null,
    telefone         varchar(20),
    cpf              varchar(11),
    situacao         varchar(10)    not null default 'ABERTA',
    aberta_em        timestamptz    not null default now(),
    aberta_por       varchar(80)    not null,
    fechada_em       timestamptz,
    fechada_por      varchar(80),
    venda_id         uuid,
    legado_id        bigint,
    created_at       timestamptz    not null default now(),
    created_by       uuid,
    updated_at       timestamptz    not null default now(),
    updated_by       uuid,
    version          bigint         not null default 0,
    deleted_at       timestamptz,
    constraint pk_conta primary key (id),
    constraint fk_conta_bar foreign key (bar_id) references estabelecimento.bar (id),
    constraint ck_conta_situacao check (situacao in ('ABERTA', 'FECHADA', 'PERDA')),
    constraint ck_conta_cpf check (cpf ~ '^[0-9]{11}$')
);
create index ix_conta_abertas on conta.conta (bar_id) where situacao = 'ABERTA' and deleted_at is null;
comment on column conta.conta.situacao is 'FECHADA = virou venda (venda_id); PERDA = fechada como perda (vai para estoque.perda).';

create table conta.conta_item (
    id               uuid           not null,
    conta_id         uuid           not null,
    tipo             varchar(10)    not null,
    produto_id       uuid,
    combo_id         uuid,
    nome             varchar(80)    not null,
    quantidade       integer        not null,
    preco_unitario   numeric(12,2)  not null,
    lancado_em       timestamptz    not null default now(),
    lancado_por      varchar(80)    not null,
    created_by       uuid,
    constraint pk_conta_item primary key (id),
    constraint fk_conta_item_conta   foreign key (conta_id)   references conta.conta (id) on delete cascade,
    constraint fk_conta_item_produto foreign key (produto_id) references catalogo.produto (id),
    constraint fk_conta_item_combo   foreign key (combo_id)   references catalogo.combo (id),
    constraint ck_conta_item_tipo check ((tipo = 'PRODUTO' and produto_id is not null and combo_id is null)
                                      or (tipo = 'COMBO' and combo_id is not null and produto_id is null)),
    constraint ck_conta_item_quantidade check (quantidade > 0)
);
create index ix_conta_item_conta on conta.conta_item (conta_id);

-- Raiz: Venda ----------------------------------------------------------
create table venda.venda (
    id                    uuid           not null,
    bar_id                uuid           not null,
    numero                bigint         generated always as identity,
    origem                varchar(10)    not null,
    turno_id              uuid,
    conta_id              uuid,
    subtotal              numeric(12,2)  not null,
    desconto              numeric(12,2)  not null default 0,
    total                 numeric(12,2)  not null,
    situacao              varchar(10)    not null default 'CONCLUIDA',
    realizada_em          timestamptz    not null default now(),
    usuario_nome          varchar(80)    not null,
    terminal              varchar(40),
    cancelada_em          timestamptz,
    cancelada_por         varchar(80),
    motivo_cancelamento   varchar(200),
    legado_id             bigint,
    created_at            timestamptz    not null default now(),
    created_by            uuid,
    updated_at            timestamptz    not null default now(),
    updated_by            uuid,
    version               bigint         not null default 0,
    constraint pk_venda primary key (id),
    constraint fk_venda_bar   foreign key (bar_id)   references estabelecimento.bar (id),
    constraint fk_venda_turno foreign key (turno_id) references caixa.turno (id),
    constraint fk_venda_conta foreign key (conta_id) references conta.conta (id),
    constraint ck_venda_origem   check (origem in ('BALCAO', 'CONTA', 'GARCOM')),
    constraint ck_venda_situacao check (situacao in ('CONCLUIDA', 'CANCELADA')),
    constraint ck_venda_valores  check (subtotal >= 0 and desconto >= 0 and desconto <= subtotal and total = subtotal - desconto)
);
create index ix_venda_bar_data on venda.venda (bar_id, realizada_em desc);
create index ix_venda_turno on venda.venda (turno_id);
create unique index uk_venda_conta on venda.venda (conta_id) where conta_id is not null;
comment on index venda.uk_venda_conta is 'Uma conta vira no máximo uma venda (antes dava para fechar a mesma conta duas vezes).';

alter table conta.conta add constraint fk_conta_venda foreign key (venda_id) references venda.venda (id);

create table venda.venda_item (
    id               uuid           not null,
    venda_id         uuid           not null,
    tipo             varchar(10)    not null,
    produto_id       uuid,
    combo_id         uuid,
    nome             varchar(80)    not null,
    quantidade       integer        not null,
    preco_unitario   numeric(12,2)  not null,
    subtotal         numeric(12,2)  not null,
    custo_unitario   numeric(14,6)  not null default 0,
    centro_custo     varchar(15)    not null default 'BAR',
    constraint pk_venda_item primary key (id),
    constraint fk_venda_item_venda   foreign key (venda_id)   references venda.venda (id) on delete cascade,
    constraint fk_venda_item_produto foreign key (produto_id) references catalogo.produto (id),
    constraint fk_venda_item_combo   foreign key (combo_id)   references catalogo.combo (id),
    constraint ck_venda_item_tipo check ((tipo = 'PRODUTO' and produto_id is not null and combo_id is null)
                                      or (tipo = 'COMBO' and combo_id is not null and produto_id is null)),
    constraint ck_venda_item_quantidade check (quantidade > 0)
);
create index ix_venda_item_venda on venda.venda_item (venda_id);
comment on column venda.venda_item.custo_unitario is 'Custo do item no momento da venda (CMV). Combo = base x quantidade; composto = soma da ficha.';

create table venda.pagamento (
    id               uuid           not null,
    venda_id         uuid           not null,
    metodo           varchar(10)    not null,
    tipo_cartao      varchar(10),
    valor            numeric(12,2)  not null,
    valor_recebido   numeric(12,2),
    troco            numeric(12,2),
    transacao_ref    varchar(100),
    constraint pk_pagamento primary key (id),
    constraint fk_pagamento_venda foreign key (venda_id) references venda.venda (id) on delete cascade,
    constraint ck_pagamento_metodo check (metodo in ('DINHEIRO', 'CARTAO', 'PIX')),
    constraint ck_pagamento_cartao check ((metodo = 'CARTAO') = (tipo_cartao is not null)),
    constraint ck_pagamento_tipo_cartao check (tipo_cartao in ('CREDITO', 'DEBITO')),
    constraint ck_pagamento_valor check (valor > 0)
);
create index ix_pagamento_venda on venda.pagamento (venda_id);
comment on column venda.pagamento.valor_recebido is 'Só dinheiro: quanto o cliente entregou (o troco é a diferença).';
