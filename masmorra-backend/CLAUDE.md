# CLAUDE.md — masmorra-backend

API do Masmorra PDV (refatoração do `masmorra-bar` Python + RPCs do Supabase). Responda e documente em português (pt-BR);
nomes de código de domínio em português sem acento.

## Arquitetura (igual ao Sereno)
```
<contexto>/domain/model            records + regras puras (SEM Spring)
<contexto>/application/port/out    repositórios (interfaces)
<contexto>/application/service     casos de uso (@Service @Transactional)
<contexto>/adapter/in/web          controllers (@PreAuthorize com os códigos do catálogo)
<contexto>/adapter/out/persistence *JdbcRepositorio extends JdbcSuporte (SQL direto)
shared/domain | shared/infra       exceções, Ids (UUID v7), Validador, Dinheiro, JWT, ExcecaoHandler, JdbcSuporte
```
`ArquiteturaTest` (ArchUnit): domínio sem Spring; application não conhece adapter; adapter.in ⇄ adapter.out isolados;
contextos só se enxergam via `shared`.

## Convenções
- Tenant = `bar_id`, SEMPRE de `UsuarioAutenticado.barId()` (claim `bid`), nunca do cliente. Toda SQL filtra por bar e `deleted_at is null`.
- Auditoria: `usuario_nome` (claim `nome`) nas tabelas de fato (venda, perda, caixa...); `created_by/updated_by` = id do usuário.
- Edição com `version` (409 VERSAO_CONFLITANTE). Erros: 404 `NaoEncontradoException`, 422 `NegocioException`/`ValidacaoException`
  (campos), 409 `DuplicidadeException`/`ConflitoNegocioException`, 403 sem permissão.
- **Preço e custo vêm sempre do banco**, nunca do corpo da requisição (o sistema antigo confiava no preço enviado pelo app).
- Dinheiro em `BigDecimal` (`Dinheiro.reais`), datas em `Instant` (o banco é `timestamptz`; "dia" dos relatórios no fuso do bar).
- Commits em PT-BR `<tipo>: <descrição>`, sem Co-Authored-By. Só commitar quando pedirem.

## Login
`/auth/login {login, senha}` → `{accessToken (15 min), refreshToken (30 dias, rotativo)}`. 5 erros = bloqueio de 15 min.
Senha migrada do sistema antigo chega como `LEGADO:salt$sha256` e vira BCrypt no primeiro login (`SenhaLegada`).
Seed dev: `admin`/`masmorra` (Administrador, perfil de permissões fixas) e `garcom`/`garcom`.
