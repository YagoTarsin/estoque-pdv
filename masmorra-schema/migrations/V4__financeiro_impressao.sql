-- =====================================================================
-- V4__financeiro_impressao.sql
-- Despesas (financeiro) e fila de impressão térmica.
--
-- Impressão: o navegador não imprime sozinho numa térmica do Windows. O backend monta o TEXTO pronto
-- (58 mm, ~32 colunas, sem acento) e grava aqui; o agente de impressão de cada terminal busca os
-- trabalhos do seu destino e imprime. Antes só os pedidos do celular passavam por fila.
-- =====================================================================

create schema if not exists financeiro;
create schema if not exists impressao;

-- Raiz: Despesa --------------------------------------------------------
create table financeiro.despesa (
    id            uuid           not null,
    bar_id        uuid           not null,
    descricao     varchar(200)   not null,
    categoria     varchar(10)    not null,
    valor         numeric(12,2)  not null,
    ocorrida_em   timestamptz    not null default now(),
    usuario_nome  varchar(80)    not null,
    legado_id     bigint,
    created_at    timestamptz    not null default now(),
    created_by    uuid,
    updated_at    timestamptz    not null default now(),
    updated_by    uuid,
    version       bigint         not null default 0,
    deleted_at    timestamptz,
    constraint pk_despesa primary key (id),
    constraint fk_despesa_bar foreign key (bar_id) references estabelecimento.bar (id),
    constraint ck_despesa_categoria check (categoria in ('FIXO', 'VARIAVEL', 'SALARIO', 'OUTRO')),
    constraint ck_despesa_valor check (valor > 0)
);
create index ix_despesa_bar_data on financeiro.despesa (bar_id, ocorrida_em) where deleted_at is null;

-- Raiz: Terminal (computador com impressora) ----------------------------
create table impressao.terminal (
    id                   uuid          not null,
    bar_id               uuid          not null,
    codigo               varchar(10)   not null,
    nome                 varchar(60)   not null,
    imprime_principal    boolean       not null default true,
    imprime_cozinha      boolean       not null default false,
    imprime_comprovante  boolean       not null default false,
    imprime_ficha        boolean       not null default false,
    token_hash           char(64),
    visto_em             timestamptz,
    created_at           timestamptz   not null default now(),
    created_by           uuid,
    updated_at           timestamptz   not null default now(),
    updated_by           uuid,
    version              bigint        not null default 0,
    deleted_at           timestamptz,
    constraint pk_terminal primary key (id),
    constraint fk_terminal_bar foreign key (bar_id) references estabelecimento.bar (id)
);
create unique index uk_terminal_codigo on impressao.terminal (bar_id, codigo) where deleted_at is null;
comment on column impressao.terminal.token_hash is 'SHA-256 do token do agente de impressão deste terminal (o token só aparece uma vez, na criação).';
comment on column impressao.terminal.imprime_comprovante is 'Imprime o comprovante não fiscal ao fechar venda/conta (antes era configuração local do PC).';

-- Registro: Trabalho de impressão --------------------------------------
create table impressao.trabalho (
    id              uuid          not null,
    bar_id          uuid          not null,
    tipo            varchar(20)   not null,
    destino         varchar(10)   not null,
    terminal_id     uuid,
    conteudo        text          not null,
    situacao        varchar(10)   not null default 'PENDENTE',
    tentativas      smallint      not null default 0,
    erro            varchar(300),
    referencia_id   uuid,
    criado_em       timestamptz   not null default now(),
    impresso_em     timestamptz,
    created_by      uuid,
    constraint pk_trabalho primary key (id),
    constraint fk_trabalho_bar      foreign key (bar_id)      references estabelecimento.bar (id),
    constraint fk_trabalho_terminal foreign key (terminal_id) references impressao.terminal (id),
    constraint ck_trabalho_tipo     check (tipo in ('COMANDA', 'COMANDA_COZINHA', 'COMPROVANTE', 'FICHA_CONSUMO', 'TESTE')),
    constraint ck_trabalho_destino  check (destino in ('PRINCIPAL', 'COZINHA')),
    constraint ck_trabalho_situacao check (situacao in ('PENDENTE', 'IMPRESSO', 'FALHOU'))
);
create index ix_trabalho_pendente on impressao.trabalho (bar_id, destino, criado_em) where situacao = 'PENDENTE';
comment on column impressao.trabalho.terminal_id is 'Terminal que deve imprimir; nulo = qualquer terminal que atenda o destino.';
comment on column impressao.trabalho.conteudo is 'Texto final, linha a linha, já no formato da bobina de 58 mm.';
