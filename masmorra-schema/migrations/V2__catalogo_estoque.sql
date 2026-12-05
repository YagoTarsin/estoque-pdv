-- =====================================================================
-- V2__catalogo_estoque.sql
-- Catálogo (categorias, produtos, combos, fichas técnicas) e estoque
-- (barris de chopp, movimentos, perdas, tipos de perda, contagens).
--
-- Tipos de produto (antes eram deduzidos de unidade/ocultar_pdv/ficha):
--   PRODUTO   vendável, baixa a própria quantidade (cerveja, refrigerante)
--   COMPOSTO  vendável com ficha técnica: baixa os insumos (drink, porção, dose de chopp); não tem estoque próprio
--   INSUMO    não aparece no PDV; consumido pelas fichas (vodka em ml, limão em un)
--   CHOPP     insumo em ml com barris; as doses são produtos COMPOSTO com ficha apontando para ele
-- =====================================================================

create schema if not exists catalogo;
create schema if not exists estoque;

-- Raiz: Categoria ------------------------------------------------------
create table catalogo.categoria (
    id               uuid         not null,
    bar_id           uuid         not null,
    nome             varchar(60)  not null,
    ordem            integer      not null default 0,
    ocultar_pdv      boolean      not null default false,
    ocultar_estoque  boolean      not null default false,
    legado_id        bigint,
    created_at       timestamptz  not null default now(),
    created_by       uuid,
    updated_at       timestamptz  not null default now(),
    updated_by       uuid,
    version          bigint       not null default 0,
    deleted_at       timestamptz,
    constraint pk_categoria primary key (id),
    constraint fk_categoria_bar foreign key (bar_id) references estabelecimento.bar (id)
);
create unique index uk_categoria_nome on catalogo.categoria (bar_id, lower(nome)) where deleted_at is null;

-- Raiz: Produto --------------------------------------------------------
create table catalogo.produto (
    id               uuid           not null,
    bar_id           uuid           not null,
    categoria_id     uuid,
    tipo             varchar(10)    not null,
    nome             varchar(80)    not null,
    unidade          varchar(2)     not null default 'UN',
    preco_venda      numeric(12,2)  not null default 0,
    preco_custo      numeric(14,6)  not null default 0,
    quantidade       numeric(14,3)  not null default 0,
    estoque_minimo   numeric(14,3)  not null default 0,
    centro_custo     varchar(15)    not null default 'BAR',
    fornecedor       varchar(80),
    foto_key         varchar(300),
    legado_id        bigint,
    created_at       timestamptz    not null default now(),
    created_by       uuid,
    updated_at       timestamptz    not null default now(),
    updated_by       uuid,
    version          bigint         not null default 0,
    deleted_at       timestamptz,
    constraint pk_produto primary key (id),
    constraint fk_produto_bar       foreign key (bar_id)       references estabelecimento.bar (id),
    constraint fk_produto_categoria foreign key (categoria_id) references catalogo.categoria (id),
    constraint ck_produto_tipo     check (tipo in ('PRODUTO', 'COMPOSTO', 'INSUMO', 'CHOPP')),
    constraint ck_produto_unidade  check (unidade in ('UN', 'ML', 'G')),
    constraint ck_produto_centro   check (centro_custo in ('BAR', 'COZINHA', 'EVENTOS', 'CUSTOS_FIXOS')),
    constraint ck_produto_precos   check (preco_venda >= 0 and preco_custo >= 0 and estoque_minimo >= 0),
    constraint ck_produto_chopp_ml check (tipo <> 'CHOPP' or unidade = 'ML')
);
create unique index uk_produto_nome on catalogo.produto (bar_id, lower(nome)) where deleted_at is null;
create index ix_produto_categoria on catalogo.produto (categoria_id);
comment on column catalogo.produto.preco_custo is 'Custo médio ponderado por unidade (por ml no chopp). COMPOSTO: calculado pela ficha na hora da venda.';
comment on column catalogo.produto.quantidade is 'Saldo em estoque na unidade do produto. COMPOSTO não usa (fica 0). Pode ficar negativo: venda não é bloqueada.';
comment on column catalogo.produto.centro_custo is 'COZINHA = item sai também na comanda da impressora da cozinha.';
comment on column catalogo.produto.foto_key is 'Chave do arquivo no S3 (a foto nunca fica no banco).';

-- Entidade interna de Produto (COMPOSTO): ficha técnica -------------------
create table catalogo.ficha_item (
    id           uuid           not null,
    produto_id   uuid           not null,
    insumo_id    uuid           not null,
    quantidade   numeric(14,3)  not null,
    ordem        integer        not null default 0,
    created_at   timestamptz    not null default now(),
    created_by   uuid,
    constraint pk_ficha_item primary key (id),
    constraint fk_ficha_item_produto foreign key (produto_id) references catalogo.produto (id) on delete cascade,
    constraint fk_ficha_item_insumo  foreign key (insumo_id)  references catalogo.produto (id),
    constraint ck_ficha_item_quantidade check (quantidade > 0),
    constraint ck_ficha_item_diferente  check (produto_id <> insumo_id)
);
create unique index uk_ficha_item on catalogo.ficha_item (produto_id, insumo_id);
create index ix_ficha_item_insumo on catalogo.ficha_item (insumo_id);
comment on column catalogo.ficha_item.quantidade is 'Quanto de insumo (na unidade dele) sai a cada 1 unidade vendida do produto.';

-- Raiz: Combo ----------------------------------------------------------
create table catalogo.combo (
    id                 uuid           not null,
    bar_id             uuid           not null,
    categoria_id       uuid,
    nome               varchar(80)    not null,
    preco_venda        numeric(12,2)  not null,
    produto_base_id    uuid           not null,
    quantidade_base    integer        not null,
    foto_key           varchar(300),
    legado_id          bigint,
    created_at         timestamptz    not null default now(),
    created_by         uuid,
    updated_at         timestamptz    not null default now(),
    updated_by         uuid,
    version            bigint         not null default 0,
    deleted_at         timestamptz,
    constraint pk_combo primary key (id),
    constraint fk_combo_bar       foreign key (bar_id)          references estabelecimento.bar (id),
    constraint fk_combo_categoria foreign key (categoria_id)    references catalogo.categoria (id),
    constraint fk_combo_produto   foreign key (produto_base_id) references catalogo.produto (id),
    constraint ck_combo_quantidade check (quantidade_base > 0),
    constraint ck_combo_preco      check (preco_venda >= 0)
);
create unique index uk_combo_nome on catalogo.combo (bar_id, lower(nome)) where deleted_at is null;
comment on table catalogo.combo is 'Pacote de N unidades de um produto base (ex.: Balde 6 Heineken) com preço próprio.';

-- Raiz: Barril (chopp) -------------------------------------------------
create table estoque.barril (
    id                uuid           not null,
    bar_id            uuid           not null,
    produto_id        uuid           not null,
    numero            integer        not null,
    volume_ml         numeric(12,1)  not null,
    vendido_ml        numeric(12,1)  not null default 0,
    custo             numeric(12,2)  not null default 0,
    situacao          varchar(12)    not null,
    aberto_em         timestamptz,
    esgotado_em       timestamptz,
    legado_id         bigint,
    created_at        timestamptz    not null default now(),
    created_by        uuid,
    updated_at        timestamptz    not null default now(),
    updated_by        uuid,
    version           bigint         not null default 0,
    constraint pk_barril primary key (id),
    constraint fk_barril_bar     foreign key (bar_id)     references estabelecimento.bar (id),
    constraint fk_barril_produto foreign key (produto_id) references catalogo.produto (id),
    constraint ck_barril_situacao check (situacao in ('CHEIO', 'NA_TORNEIRA', 'ESGOTADO')),
    constraint ck_barril_volume   check (volume_ml > 0 and vendido_ml >= 0 and custo >= 0)
);
create unique index uk_barril_na_torneira on estoque.barril (produto_id) where situacao = 'NA_TORNEIRA';
create index ix_barril_produto on estoque.barril (produto_id, situacao);
comment on column estoque.barril.vendido_ml is 'Pode passar de volume_ml por arredondamento; o excedente é tratado ao encerrar.';

-- Referência: Tipo de perda --------------------------------------------
create table estoque.tipo_perda (
    id                uuid         not null,
    bar_id            uuid         not null,
    nome              varchar(60)  not null,
    codigo_sistema    varchar(20),
    consumo_proprio   boolean      not null default false,
    legado_id         bigint,
    created_at        timestamptz  not null default now(),
    created_by        uuid,
    updated_at        timestamptz  not null default now(),
    updated_by        uuid,
    version           bigint       not null default 0,
    deleted_at        timestamptz,
    constraint pk_tipo_perda primary key (id),
    constraint fk_tipo_perda_bar foreign key (bar_id) references estabelecimento.bar (id),
    constraint ck_tipo_perda_sistema check (codigo_sistema in ('SOBRA_BARRIL', 'INVENTARIO'))
);
create unique index uk_tipo_perda_nome on estoque.tipo_perda (bar_id, lower(nome)) where deleted_at is null;
create unique index uk_tipo_perda_sistema on estoque.tipo_perda (bar_id, codigo_sistema) where codigo_sistema is not null and deleted_at is null;
comment on column estoque.tipo_perda.codigo_sistema is 'Tipos usados pelo próprio sistema (encerrar barril, contagem); não podem ser excluídos.';
comment on column estoque.tipo_perda.consumo_proprio is 'Consumo do dono/funcionários: no P&L sai em linha própria, não como prejuízo (antes era deduzido pelo nome).';

-- Registro: Perda ------------------------------------------------------
create table estoque.perda (
    id                  uuid           not null,
    bar_id              uuid           not null,
    tipo_perda_id       uuid           not null,
    produto_id          uuid,
    descricao           varchar(200)   not null,
    quantidade          numeric(14,3)  not null,
    unidade             varchar(2)     not null,
    custo_total         numeric(12,2)  not null default 0,
    receita_potencial   numeric(12,2)  not null default 0,
    origem              varchar(10)    not null,
    origem_id           uuid,
    ocorrida_em         timestamptz    not null default now(),
    usuario_nome        varchar(80),
    legado_id           bigint,
    created_at          timestamptz    not null default now(),
    created_by          uuid,
    constraint pk_perda primary key (id),
    constraint fk_perda_bar     foreign key (bar_id)        references estabelecimento.bar (id),
    constraint fk_perda_tipo    foreign key (tipo_perda_id) references estoque.tipo_perda (id),
    constraint fk_perda_produto foreign key (produto_id)    references catalogo.produto (id),
    constraint ck_perda_origem  check (origem in ('MANUAL', 'BARRIL', 'CONTAGEM', 'CONTA')),
    constraint ck_perda_unidade check (unidade in ('UN', 'ML', 'G'))
);
create index ix_perda_bar_data on estoque.perda (bar_id, ocorrida_em);
comment on column estoque.perda.origem_id is 'Barril, contagem ou conta que gerou a perda.';

-- Registro: Movimento de estoque (kardex) ------------------------------
create table estoque.movimento (
    id              uuid           not null,
    bar_id          uuid           not null,
    produto_id      uuid           not null,
    tipo            varchar(15)    not null,
    quantidade      numeric(14,3)  not null,
    custo_unitario  numeric(14,6),
    saldo_apos      numeric(14,3)  not null,
    referencia_id   uuid,
    observacao      varchar(200),
    ocorrido_em     timestamptz    not null default now(),
    usuario_nome    varchar(80),
    created_by      uuid,
    constraint pk_movimento primary key (id),
    constraint fk_movimento_bar     foreign key (bar_id)     references estabelecimento.bar (id),
    constraint fk_movimento_produto foreign key (produto_id) references catalogo.produto (id),
    constraint ck_movimento_tipo check (tipo in ('ENTRADA', 'BARRIL', 'VENDA', 'CONTA', 'DEVOLUCAO',
                                                 'CANCELAMENTO', 'PERDA', 'AJUSTE', 'CONTAGEM'))
);
create index ix_movimento_produto on estoque.movimento (produto_id, ocorrido_em);
create index ix_movimento_bar_data on estoque.movimento (bar_id, ocorrido_em);
comment on table estoque.movimento is 'Toda alteração de saldo de produto (quantidade com sinal). Novo: o sistema antigo não guardava histórico de estoque.';

-- Registro: Contagem de estoque ----------------------------------------
create table estoque.contagem (
    id             uuid           not null,
    bar_id         uuid           not null,
    realizada_em   timestamptz    not null default now(),
    itens          integer        not null,
    faltas         integer        not null,
    sobras         integer        not null,
    custo_faltas   numeric(12,2)  not null,
    usuario_nome   varchar(80),
    created_by     uuid,
    constraint pk_contagem primary key (id),
    constraint fk_contagem_bar foreign key (bar_id) references estabelecimento.bar (id)
);

create table estoque.contagem_item (
    id              uuid           not null,
    contagem_id     uuid           not null,
    produto_id      uuid           not null,
    sistema         numeric(14,3)  not null,
    contado         numeric(14,3)  not null,
    diferenca       numeric(14,3)  not null,
    constraint pk_contagem_item primary key (id),
    constraint fk_contagem_item_contagem foreign key (contagem_id) references estoque.contagem (id) on delete cascade,
    constraint fk_contagem_item_produto  foreign key (produto_id)  references catalogo.produto (id)
);
create index ix_contagem_item_contagem on estoque.contagem_item (contagem_id);
