# CLAUDE.md — masmorra-schema

Schema do Masmorra PDV (refatoração do `masmorra-bar` Python/PyQt6 + Supabase para Spring Boot + Vue no padrão Sereno).
Responda e documente em português (pt-BR); nomes de tabelas/colunas em português sem acento.

- Este repositório é o ÚNICO que altera o banco (Flyway). Backend e frontend só conectam.
- Migração nova = `migrations/V<n>__descricao.sql`. Enquanto nenhuma versão estiver em uso no bar, as V1..V4 ainda podem
  ser ajustadas; a partir do primeiro uso real, **nunca edite uma migração aplicada**.
- Toda raiz: `id uuid`, `bar_id`, auditoria, `version`, `deleted_at` (registros de fato, como venda e perda, não têm `deleted_at`).
- Teste rápido sem Docker: aplique os arquivos em ordem com `psql -v ON_ERROR_STOP=1 -f ...` num banco vazio.
