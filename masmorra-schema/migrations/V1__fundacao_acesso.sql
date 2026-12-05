-- =====================================================================
-- V1__fundacao_acesso.sql
-- Masmorra PDV - fundação: o bar (tenant) e o controle de acesso
-- (usuários, perfis, permissões e refresh tokens do login próprio).
--
-- Convenções (iguais às do Sereno):
--   * PK uuid (UUID v7) gerada pela aplicação, sem default no banco
--   * Raízes de agregado: bar_id, version, deleted_at (soft delete)
--   * Auditoria created_at/by, updated_at/by (created_by sem FK; nulo = sistema)
--   * Enums em varchar + CHECK; datas em timestamptz (UTC); dinheiro numeric(12,2)
--   * Unicidades por bar com índice parcial "where deleted_at is null"
--   * legado_id: id da tabela correspondente no sistema antigo (Supabase), só para a migração de dados
-- =====================================================================

create schema if not exists estabelecimento;
create schema if not exists acesso;

-- Raiz: Bar (tenant de todo o sistema) ---------------------------------
create table estabelecimento.bar (
    id             uuid         not null,
    nome           varchar(120) not null,
    nome_sistema   varchar(24)  not null default 'Masmorra',
    tema           varchar(30)  not null default 'brasa',
    fuso_horario   varchar(40)  not null default 'America/Sao_Paulo',
    cnpj           varchar(14),
    created_at     timestamptz  not null default now(),
    created_by     uuid,
    updated_at     timestamptz  not null default now(),
    updated_by     uuid,
    version        bigint       not null default 0,
    deleted_at     timestamptz,
    constraint pk_bar primary key (id),
    constraint ck_bar_cnpj check (cnpj ~ '^[0-9]{14}$')
);
comment on table estabelecimento.bar is 'Raiz do agregado Bar. Tenant: toda tabela de negócio tem bar_id.';
comment on column estabelecimento.bar.nome_sistema is 'Nome exibido no sistema (ex.: "Masmorra"); até 24 caracteres.';
comment on column estabelecimento.bar.tema is 'Tema padrão do painel; cada terminal pode trocar o seu.';
comment on column estabelecimento.bar.fuso_horario is 'Fuso IANA usado para "dia" nos relatórios e nas impressões.';

-- Referência: Permissão (catálogo fixo, versionado pelas migrações) -----
create table acesso.permissao (
    codigo     varchar(80)  not null,
    modulo     varchar(40)  not null,
    acao       varchar(20)  not null,
    descricao  varchar(200) not null,
    ordem      smallint     not null default 0,
    constraint pk_permissao primary key (codigo),
    constraint uk_permissao_modulo_acao unique (modulo, acao)
);
comment on table acesso.permissao is 'Catálogo de permissões (código = MODULO_ACAO). Novas permissões entram por migração.';

insert into acesso.permissao (codigo, modulo, acao, descricao, ordem) values
    ('VENDAS_VER',          'VENDAS',     'VER',        'Ver o PDV e as últimas vendas', 10),
    ('VENDAS_CRIAR',        'VENDAS',     'CRIAR',      'Registrar vendas de balcão', 11),
    ('VENDAS_DESCONTO',     'VENDAS',     'DESCONTO',   'Aplicar desconto em vendas e contas', 12),
    ('VENDAS_CANCELAR',     'VENDAS',     'CANCELAR',   'Cancelar vendas (devolve o estoque)', 13),
    ('CONTAS_VER',          'CONTAS',     'VER',        'Ver as contas (comandas) abertas', 20),
    ('CONTAS_CRIAR',        'CONTAS',     'CRIAR',      'Abrir contas e lançar itens', 21),
    ('CONTAS_EDITAR',       'CONTAS',     'EDITAR',     'Editar contas e alterar/remover itens', 22),
    ('CONTAS_EXCLUIR',      'CONTAS',     'EXCLUIR',    'Excluir contas vazias e fechar conta como perda', 23),
    ('CONTAS_FECHAR',       'CONTAS',     'FECHAR',     'Receber e fechar contas', 24),
    ('ESTOQUE_VER',         'ESTOQUE',    'VER',        'Ver o inventário', 30),
    ('ESTOQUE_CRIAR',       'ESTOQUE',    'CRIAR',      'Cadastrar produtos, dar entrada e registrar perdas', 31),
    ('ESTOQUE_EDITAR',      'ESTOQUE',    'EDITAR',     'Editar produtos e aplicar contagem de estoque', 32),
    ('ESTOQUE_EXCLUIR',     'ESTOQUE',    'EXCLUIR',    'Excluir produtos', 33),
    ('CAIXA_VER',           'CAIXA',      'VER',        'Ver o caixa aberto', 40),
    ('CAIXA_ABRIR',         'CAIXA',      'ABRIR',      'Abrir o caixa', 41),
    ('CAIXA_MOVIMENTAR',    'CAIXA',      'MOVIMENTAR', 'Registrar sangria e reforço', 42),
    ('CAIXA_FECHAR',        'CAIXA',      'FECHAR',     'Fechar o caixa (conferência)', 43),
    ('CAIXA_HISTORICO',     'CAIXA',      'HISTORICO',  'Ver os caixas anteriores', 44),
    ('FINANCEIRO_VER',      'FINANCEIRO', 'VER',        'Ver o financeiro e os relatórios', 50),
    ('FINANCEIRO_CRIAR',    'FINANCEIRO', 'CRIAR',      'Lançar despesas', 51),
    ('FINANCEIRO_EXCLUIR',  'FINANCEIRO', 'EXCLUIR',    'Excluir despesas', 52),
    ('CONFIG_VER',          'CONFIG',     'VER',        'Ver as configurações', 60),
    ('CONFIG_EDITAR',       'CONFIG',     'EDITAR',     'Categorias, combos, chopp, fichas técnicas, tipos de perda e aparência', 61),
    ('USUARIOS_VER',        'USUARIOS',   'VER',        'Ver usuários e perfis', 70),
    ('USUARIOS_CRIAR',      'USUARIOS',   'CRIAR',      'Cadastrar usuários e perfis', 71),
    ('USUARIOS_EDITAR',     'USUARIOS',   'EDITAR',     'Editar usuários e perfis', 72),
    ('USUARIOS_EXCLUIR',    'USUARIOS',   'EXCLUIR',    'Excluir usuários e perfis', 73);

-- Raiz: Perfil ---------------------------------------------------------
create table acesso.perfil (
    id                uuid         not null,
    bar_id            uuid         not null,
    nome              varchar(60)  not null,
    descricao         varchar(300),
    permissoes_fixas  boolean      not null default false,
    created_at        timestamptz  not null default now(),
    created_by        uuid,
    updated_at        timestamptz  not null default now(),
    updated_by        uuid,
    version           bigint       not null default 0,
    deleted_at        timestamptz,
    constraint pk_perfil primary key (id),
    constraint fk_perfil_bar foreign key (bar_id) references estabelecimento.bar (id)
);
create unique index uk_perfil_nome on acesso.perfil (bar_id, lower(nome)) where deleted_at is null;
comment on column acesso.perfil.permissoes_fixas is 'Administrador: tem TODAS as permissões do catálogo, não pode ser editado nem excluído.';

create table acesso.perfil_permissao (
    perfil_id         uuid        not null,
    permissao_codigo  varchar(80) not null,
    created_at        timestamptz not null default now(),
    created_by        uuid,
    constraint pk_perfil_permissao primary key (perfil_id, permissao_codigo),
    constraint fk_perfil_permissao_perfil    foreign key (perfil_id)        references acesso.perfil (id) on delete cascade,
    constraint fk_perfil_permissao_permissao foreign key (permissao_codigo) references acesso.permissao (codigo)
);

-- Raiz: Usuário --------------------------------------------------------
create table acesso.usuario (
    id                 uuid         not null,
    bar_id             uuid         not null,
    perfil_id          uuid         not null,
    nome               varchar(80)  not null,
    login              varchar(60)  not null,
    senha_hash         varchar(255) not null,
    situacao           varchar(20)  not null default 'ATIVO',
    tentativas_falhas  smallint     not null default 0,
    bloqueado_ate      timestamptz,
    ultimo_login_em    timestamptz,
    legado_id          bigint,
    created_at         timestamptz  not null default now(),
    created_by         uuid,
    updated_at         timestamptz  not null default now(),
    updated_by         uuid,
    version            bigint       not null default 0,
    deleted_at         timestamptz,
    constraint pk_usuario primary key (id),
    constraint fk_usuario_bar    foreign key (bar_id)    references estabelecimento.bar (id),
    constraint fk_usuario_perfil foreign key (perfil_id) references acesso.perfil (id),
    constraint ck_usuario_situacao check (situacao in ('ATIVO', 'INATIVO')),
    constraint ck_usuario_login check (login = lower(login) and login ~ '^[a-z0-9._-]{2,60}$'),
    constraint ck_usuario_tentativas check (tentativas_falhas >= 0)
);
create unique index uk_usuario_login on acesso.usuario (login) where deleted_at is null;
create index ix_usuario_bar on acesso.usuario (bar_id);
comment on column acesso.usuario.nome is 'Nome exibido (vai para a auditoria das vendas, do caixa e das impressões).';
comment on column acesso.usuario.login is 'Usado para entrar; único no sistema inteiro, minúsculo.';
comment on column acesso.usuario.senha_hash is 'BCrypt. Usuários migrados chegam com "LEGADO:salt$sha256" e o hash é trocado por BCrypt no primeiro login.';

-- Infra de autenticação: refresh tokens (rotativos, guardados como hash) --
create table acesso.refresh_token (
    id               uuid         not null,
    usuario_id       uuid         not null,
    familia_id       uuid         not null,
    token_hash       char(64)     not null,
    emitido_em       timestamptz  not null default now(),
    expira_em        timestamptz  not null,
    revogado_em      timestamptz,
    substituido_por  uuid,
    terminal         varchar(40),
    user_agent       varchar(300),
    constraint pk_refresh_token primary key (id),
    constraint fk_refresh_token_usuario foreign key (usuario_id) references acesso.usuario (id) on delete cascade,
    constraint fk_refresh_token_substituto foreign key (substituido_por) references acesso.refresh_token (id),
    constraint ck_refresh_token_validade check (expira_em > emitido_em)
);
create unique index uk_refresh_token_hash on acesso.refresh_token (token_hash);
create index ix_refresh_token_usuario_ativo on acesso.refresh_token (usuario_id) where revogado_em is null;
create index ix_refresh_token_familia on acesso.refresh_token (familia_id);
comment on column acesso.refresh_token.token_hash is 'SHA-256 do token; o valor original só existe no cliente.';
comment on column acesso.refresh_token.familia_id is 'Cadeia de rotação: reuso de um token já trocado revoga a família inteira.';
