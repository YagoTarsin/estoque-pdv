-- =====================================================================
-- V8__receitas_controle_real.sql
-- Drinks e porções com controle real dos ingredientes (o mesmo raciocínio do chopp, para a cozinha e o bar):
--
--   * Ficha técnica com PESO LÍQUIDO e FATOR DE CORREÇÃO: a ficha diz quanto vai no prato/copo (0,400 kg de batata
--     limpa); o estoque baixa o bruto = líquido x fator (casca, aparas, osso). ficha_item.fator_correcao (>= 1).
--   * Compra pela EMBALAGEM: o ingrediente diz como é comprado (Pacote de 2 kg, Garrafa de 1 L, Caixa com 12);
--     a entrada é lançada em embalagens e o sistema converte para g/ml/un.
--   * PRÉ-PREPARO (tipo PREPARO): molho da casa, xarope, carne porcionada... tem receita própria (ficha_item) e
--     RENDIMENTO (quanto uma receita rende); a PRODUÇÃO tira os ingredientes e põe o preparo no estoque, com validade.
--   * VALIDADE por LOTE: cada entrada/produção pode ter validade; o que resta de cada lote é calculado pelo saldo
--     (o mais antigo sai primeiro), e o vencido é descartado como perda "Produto vencido".
--   * ADICIONAIS: "Bacon extra", "Dose dupla", "Sem gelo"... com preço e ingredientes próprios, ligados aos itens em
--     que aparecem; a venda/conta guarda quais foram escolhidos (para baixar e devolver o estoque).
--
-- As tabelas novas apagam junto com o produto/bar (on delete cascade): no app o produto só é desativado
-- (deleted_at); o apagar de verdade é só o do seed de desenvolvimento, que recria o bar do zero.
-- =====================================================================

-- Produto: compra, fator padrão, pré-preparo -----------------------------
alter table catalogo.produto drop constraint ck_produto_tipo;
alter table catalogo.produto
    add constraint ck_produto_tipo check (tipo in ('PRODUTO', 'COMPOSTO', 'INSUMO', 'CHOPP', 'PREPARO')),
    add column embalagem_nome   varchar(30),
    add column embalagem_qtd    numeric(14,3),
    add column fator_correcao   numeric(6,3),
    add column rendimento       numeric(14,3),
    add column validade_dias    integer,
    add constraint ck_produto_compra check (
        (embalagem_qtd is null or embalagem_qtd > 0)
        and (fator_correcao is null or fator_correcao between 1 and 10)
        and (rendimento is null or rendimento > 0)
        and (validade_dias is null or validade_dias between 0 and 3650));

comment on column catalogo.produto.embalagem_nome is 'Como o ingrediente é comprado (Pacote, Garrafa, Caixa...). Com embalagem_qtd na unidade do produto.';
comment on column catalogo.produto.fator_correcao is 'Fator de correção padrão (bruto / líquido) sugerido ao pôr o ingrediente numa ficha.';
comment on column catalogo.produto.rendimento is 'PREPARO: quanto uma receita rende, na unidade do preparo (ex.: 1000 ml de molho).';
comment on column catalogo.produto.validade_dias is 'PREPARO: dias de validade depois de produzido. Ingrediente: validade sugerida na entrada.';

alter table catalogo.ficha_item
    add column fator_correcao numeric(6,3) not null default 1,
    add constraint ck_ficha_item_fator check (fator_correcao between 1 and 10 and quantidade > 0);
comment on column catalogo.ficha_item.quantidade is 'Quantidade LÍQUIDA (o que vai no prato/copo), na unidade do ingrediente.';
comment on column catalogo.ficha_item.fator_correcao is 'Bruto / líquido: o estoque baixa quantidade x fator.';

-- Kardex: produção --------------------------------------------------------
alter table estoque.movimento drop constraint ck_movimento_tipo;
alter table estoque.movimento add constraint ck_movimento_tipo check (tipo in ('ENTRADA', 'BARRIL', 'VENDA', 'CONTA', 'DEVOLUCAO',
    'CANCELAMENTO', 'PERDA', 'AJUSTE', 'CONTAGEM', 'PRODUCAO'));

-- Registro: Produção de pré-preparo --------------------------------------
create table estoque.producao (
    id             uuid           not null,
    bar_id         uuid           not null,
    produto_id     uuid           not null,
    receitas       numeric(10,3)  not null,
    previsto       numeric(14,3)  not null,
    produzido      numeric(14,3)  not null,
    custo_total    numeric(12,2)  not null,
    validade       date,
    observacao     varchar(200),
    usuario_nome   varchar(80),
    produzido_em   timestamptz    not null default now(),
    created_by     uuid,
    constraint pk_producao primary key (id),
    constraint fk_producao_bar     foreign key (bar_id)     references estabelecimento.bar (id) on delete cascade,
    constraint fk_producao_produto foreign key (produto_id) references catalogo.produto (id) on delete cascade,
    constraint ck_producao check (receitas > 0 and previsto > 0 and produzido >= 0 and custo_total >= 0)
);
create index ix_producao_produto on estoque.producao (produto_id, produzido_em);
comment on column estoque.producao.previsto is 'Receitas x rendimento da ficha. produzido = o que saiu de verdade (a diferença é o rendimento real).';

-- Registro: Lote com validade ---------------------------------------------
create table estoque.lote (
    id            uuid           not null,
    bar_id        uuid           not null,
    produto_id    uuid           not null,
    quantidade    numeric(14,3)  not null,
    validade      date           not null,
    origem        varchar(10)    not null,
    origem_id     uuid,
    descartado_em timestamptz,
    entrou_em     timestamptz    not null default now(),
    created_by    uuid,
    constraint pk_lote primary key (id),
    constraint fk_lote_bar     foreign key (bar_id)     references estabelecimento.bar (id) on delete cascade,
    constraint fk_lote_produto foreign key (produto_id) references catalogo.produto (id) on delete cascade,
    constraint ck_lote check (quantidade > 0 and origem in ('ENTRADA', 'PRODUCAO'))
);
create index ix_lote_produto on estoque.lote (produto_id, entrou_em);
comment on table estoque.lote is 'Entradas com validade. Quanto resta de cada lote sai do saldo do produto: o mais antigo é usado primeiro.';

-- Adicionais ---------------------------------------------------------------
create table catalogo.adicional (
    id           uuid           not null,
    bar_id       uuid           not null,
    nome         varchar(60)    not null,
    preco_venda  numeric(12,2)  not null default 0,
    ordem        integer        not null default 0,
    created_at   timestamptz    not null default now(),
    created_by   uuid,
    updated_at   timestamptz    not null default now(),
    updated_by   uuid,
    deleted_at   timestamptz,
    version      bigint         not null default 0,
    constraint pk_adicional primary key (id),
    constraint fk_adicional_bar foreign key (bar_id) references estabelecimento.bar (id) on delete cascade,
    constraint ck_adicional_preco check (preco_venda >= 0)
);
create unique index uk_adicional_nome on catalogo.adicional (bar_id, lower(nome)) where deleted_at is null;

create table catalogo.adicional_item (
    id              uuid           not null,
    adicional_id    uuid           not null,
    insumo_id       uuid           not null,
    quantidade      numeric(14,3)  not null,
    fator_correcao  numeric(6,3)   not null default 1,
    ordem           integer        not null default 0,
    constraint pk_adicional_item primary key (id),
    constraint fk_adicional_item_adicional foreign key (adicional_id) references catalogo.adicional (id) on delete cascade,
    constraint fk_adicional_item_insumo    foreign key (insumo_id)    references catalogo.produto (id) on delete cascade,
    constraint ck_adicional_item check (quantidade > 0 and fator_correcao between 1 and 10)
);
create index ix_adicional_item on catalogo.adicional_item (adicional_id);

create table catalogo.adicional_produto (
    adicional_id  uuid  not null,
    produto_id    uuid  not null,
    constraint pk_adicional_produto primary key (adicional_id, produto_id),
    constraint fk_adicional_produto_adicional foreign key (adicional_id) references catalogo.adicional (id) on delete cascade,
    constraint fk_adicional_produto_produto   foreign key (produto_id)   references catalogo.produto (id) on delete cascade
);
create index ix_adicional_produto on catalogo.adicional_produto (produto_id);
comment on table catalogo.adicional is 'Opção escolhida na venda (Bacon extra, Dose dupla, Sem gelo): soma o preço e baixa os ingredientes dela.';

-- Itens de venda e de conta guardam os adicionais escolhidos -------------
alter table venda.venda_item
    alter column nome type varchar(200),
    add column adicionais varchar(800);
alter table conta.conta_item
    alter column nome type varchar(200),
    add column adicionais varchar(800);
comment on column venda.venda_item.adicionais is 'Ids dos adicionais escolhidos, separados por vírgula (o nome do item já traz o texto: "Batata (+ Bacon extra)").';
comment on column conta.conta_item.adicionais is 'Ids dos adicionais escolhidos, separados por vírgula.';

-- Tipo de perda: produto vencido -------------------------------------------
alter table estoque.tipo_perda drop constraint ck_tipo_perda_sistema;
alter table estoque.tipo_perda add constraint ck_tipo_perda_sistema
    check (codigo_sistema in ('SOBRA_BARRIL', 'INVENTARIO', 'CHOPP_EXCESSO', 'VENCIDO'));
insert into estoque.tipo_perda (id, bar_id, nome, codigo_sistema, consumo_proprio)
select gen_random_uuid(), b.id, 'Produto vencido', 'VENCIDO', false
  from estabelecimento.bar b
 where not exists (select 1 from estoque.tipo_perda t where t.bar_id = b.id and t.codigo_sistema = 'VENCIDO' and t.deleted_at is null)
   and not exists (select 1 from estoque.tipo_perda t where t.bar_id = b.id and lower(t.nome) = 'produto vencido' and t.deleted_at is null);
alter table estoque.perda drop constraint ck_perda_origem;
alter table estoque.perda add constraint ck_perda_origem check (origem in ('MANUAL', 'BARRIL', 'CONTAGEM', 'CONTA', 'LOTE'));
